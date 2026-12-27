package dev.kansamu.pyrion.forge.portal;

import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.GROVE_SILL;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.PYRION_TOTEM;
import dev.kansamu.pyrion.shared.PyrionIds;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.MinecraftServer;

/** Server-thread entrance search. Work in small ticketed groups while the player stays at the gate. */
final class GroveArrival {
    private static final BlockPos ARRIVAL = new BlockPos(0, 76, 0);
    private static final int SEARCH_LIMIT = 400;
    private static final TicketType<BlockPos> SEARCH = TicketType.create("pyrion_grove_search",
            Comparator.comparingLong(BlockPos::asLong), SEARCH_LIMIT + 20);
    private static final Map<UUID, GroveArrival> JOBS = new HashMap<>();
    private static final ResourceKey<Biome> HIGHWOOD = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "highwood"));
    private static final int[] RINGS = {0, 48, 112, 224, 448, 896};
    private static final int[][] DIRECTIONS = {{0,1},{1,0},{0,-1},{-1,0},{1,1},{-1,1},{1,-1},{-1,-1}};
    private final ServerLevel woods;
    private final BlockPos sill;
    private final ArrayDeque<ChunkPos> pending = new ArrayDeque<>();
    private final ArrayList<ChunkPos> active = new ArrayList<>();
    private final GroveLanding landing;
    private final BlockPos ticket;
    private int samples;
    private int age;
    private int wait;
    private int sites;
    private BlockPos focus;
    private BlockPos destination;
    private boolean onTrail;
    private boolean returning;
    private boolean checkingNeighbors;

    GroveArrival(ServerLevel woods, BlockPos sill, BlockPos ticket) {
        this.woods = woods;
        this.sill = sill.immutable();
        this.ticket = ticket;
        this.landing = GroveLanding.get(woods);
    }

    static void begin(ServerPlayer player, ServerLevel woods, BlockPos sill) {
        if (JOBS.containsKey(player.getUUID())) return;
        JOBS.put(player.getUUID(), new GroveArrival(woods, sill, new BlockPos(player.getId(), 0, 0)));
    }

    static void stop() { JOBS.clear(); }

    static void tick(MinecraftServer server) {
        // Players already in a pre-gate forest can walk back to the landing without re-entering.
        if (server.getTickCount() % 80 == 0) {
            var woods = server.getLevel(GroveTravel.WOODS);
            if (woods != null && !woods.players().isEmpty()) {
                var landing = GroveLanding.get(woods);
                if (landing.anchor() != null && landing.exit() == null && woods.isLoaded(landing.anchor())) {
                    landing.establish(woods, landing.anchor());
                }
            }
        }
        if (JOBS.isEmpty()) return;
        for (var id : java.util.List.copyOf(JOBS.keySet())) {
            var job = JOBS.get(id);
            var player = server.getPlayerList().getPlayer(id);
            if (player == null || !job.valid(player)) {
                JOBS.remove(id);
                job.release();
                if (player != null) GroveTravel.message(player, "cancel");
                continue;
            }
            if (!job.advance()) {
                if (job.age == 40) GroveTravel.message(player, "search");
                continue;
            }
            JOBS.remove(id);
            try {
                var spot = job.result();
                if (spot != null && (!job.woods.isLoaded(spot) || !GroveTravel.safe(job.woods, spot))) spot = null;
                if (spot == null) {
                    GroveTravel.unsafe(player);
                } else if (GroveTravel.arrive(player, job.woods, job.sill, spot, job.onTrail)) {
                    player.getPersistentData().remove("pyrion:highwood_landing");
                }
            } finally {
                job.release();
            }
        }
    }

    private boolean valid(ServerPlayer player) {
        var from = player.serverLevel();
        return from.dimension() == Level.OVERWORLD && player.isAlive() && !player.isSpectator()
                && !player.isPassenger() && !player.isVehicle() && player.isHolding(PYRION_TOTEM.get())
                && sill.closerToCenterThan(player.position(), 8) && from.getBlockState(sill).is(GROVE_SILL.get())
                && GroveFrame.matches(from, sill);
    }

    /** One height query per tick. A landward plateau gets a small, bounded search window. */
    private boolean chooseSite() {
        int index = samples++;
        int ring = index == 0 ? 0 : 1 + (index - 1) / DIRECTIONS.length;
        if (ring >= RINGS.length || sites >= 3) return false;
        var vector = DIRECTIONS[Math.max(0, index - 1) % DIRECTIONS.length];
        var probe = ARRIVAL.offset(vector[0] * RINGS[ring], 0, vector[1] * RINGS[ring]);
        if (!woods.getWorldBorder().isWithinBounds(probe)) return true;
        var cache = woods.getChunkSource();
        int y = cache.getGenerator().getBaseHeight(probe.getX(), probe.getZ(), Heightmap.Types.OCEAN_FLOOR_WG,
                woods, cache.randomState());
        if (y < woods.getSeaLevel()) return true;
        if (!woods.getUncachedNoiseBiome(probe.getX() >> 2, y >> 2, probe.getZ() >> 2).is(HIGHWOOD)) return true;
        focus = probe.atY(y);
        sites++;
        var origin = new ChunkPos(focus);
        int radius = sites == 1 ? 2 : 1;
        for (int r = 0; r <= radius; r++) {
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
                var chunk = new ChunkPos(origin.x + x, origin.z + z);
                if (woods.getWorldBorder().isWithinBounds(chunk.getMiddleBlockPosition(y))) pending.add(chunk);
            }
        }
        return true;
    }

    boolean advance() {
        age++;
        // If another player found the entrance first, retire this search and follow that anchor.
        if (!returning && landing.anchor() != null) {
            release();
            returning = true;
            focus = landing.anchor();
            if (!woods.getWorldBorder().isWithinBounds(focus) || woods.isOutsideBuildHeight(focus)) return true;
            pending.add(new ChunkPos(focus));
            if (landing.exit() != null && !new ChunkPos(focus).equals(new ChunkPos(landing.exit()))) {
                pending.add(new ChunkPos(landing.exit()));
            }
        }
        var cache = woods.getChunkSource();
        if (pending.isEmpty() && active.isEmpty()) return age >= SEARCH_LIMIT || !chooseSite();
        for (int i = 0; i < 3 && !pending.isEmpty(); i++) {
            var chunk = pending.removeFirst();
            active.add(chunk);
            cache.addRegionTicket(SEARCH, chunk, 0, ticket);
        }
        if (!pending.isEmpty()) return false;
        boolean loading = active.stream().anyMatch(c -> cache.getChunkNow(c.x, c.z) == null);
        if (returning) return checkLanding(loading);
        if (loading && age < SEARCH_LIMIT && (++wait < 160 || wait % 20 != 0)) return false;
        BlockPos start = ARRIVAL;
        destination = focus.equals(start) && woods.isLoaded(start) && GroveTravel.safe(woods, start)
                ? start : GroveTravel.nearbyTrail(woods, focus, sites == 1 ? 2 : 1);
        onTrail = destination != null;
        if (destination == null && loading && age < SEARCH_LIMIT) return false;
        if (destination == null) destination = GroveTravel.loadedSurface(woods, focus);
        if (destination != null && woods.isLoaded(destination) && woods.getBiome(destination).is(HIGHWOOD)
                && GroveTravel.safe(woods, destination) && landing.establish(woods, destination)) {
            return true;
        }
        destination = null;
        release();
        return false;
    }

    private boolean checkLanding(boolean loading) {
        if (loading) return age >= SEARCH_LIMIT;
        if (!checkingNeighbors && (landing.exit() == null || !GroveTravel.safe(woods, focus))) {
            checkingNeighbors = true;
            int radius = landing.exit() == null ? 12 : GroveLanding.RADIUS;
            for (int x = (focus.getX() - radius) >> 4; x <= (focus.getX() + radius) >> 4; x++) {
                for (int z = (focus.getZ() - radius) >> 4; z <= (focus.getZ() + radius) >> 4; z++) {
                    var chunk = new ChunkPos(x, z);
                    if (!active.contains(chunk) && woods.getWorldBorder().isWithinBounds(chunk)) pending.add(chunk);
                }
            }
            if (!pending.isEmpty()) return false;
        }
        destination = landing.establish(woods, focus) ? landing.nearby(woods) : null;
        onTrail = destination != null && paved(destination);
        return true;
    }

    private boolean paved(BlockPos feet) {
        var floor = woods.getBlockState(feet.below());
        return floor.is(net.minecraft.world.level.block.Blocks.COARSE_DIRT)
                || floor.is(net.minecraft.world.level.block.Blocks.ROOTED_DIRT);
    }

    BlockPos result() { return destination; }

    void release() {
        for (var chunk : active) woods.getChunkSource().removeRegionTicket(SEARCH, chunk, 0, ticket);
        pending.clear();
        active.clear();
        wait = 0;
    }
}
