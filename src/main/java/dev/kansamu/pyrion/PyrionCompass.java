package dev.kansamu.pyrion;

import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

final class PyrionCompass extends Item {
    static final int RADIUS = 8;
    static final int RICH = 120;
    private static final String[] HEADINGS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
    private static final Set<ServerPlayer> AIR = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerPlayer, Reading> HELD = new WeakHashMap<>();

    PyrionCompass() { super(new Properties().stacksTo(1)); }

    // Only the bearing crosses the network. The concentration field stays on the server.
    record Fix(ResourceLocation dimension, ChunkPos origin, ChunkPos target, boolean rich, boolean ore) implements CustomPacketPayload {
        static final Type<Fix> TYPE = new Type<>(Pyrion.id("compass_fix"));
        private static final StreamCodec<ByteBuf, ChunkPos> CHUNK = ByteBufCodecs.VAR_LONG.map(ChunkPos::new, ChunkPos::toLong);
        static final StreamCodec<ByteBuf, Fix> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Fix::dimension, CHUNK, Fix::origin,
                CHUNK, Fix::target, ByteBufCodecs.BOOL, Fix::rich, ByteBufCodecs.BOOL, Fix::ore, Fix::new);

        @Override public Type<Fix> type() { return TYPE; }

        boolean applies(Player player) {
            return dimension.equals(player.level().dimension().location()) && origin.equals(player.chunkPosition());
        }

        boolean arrived() { return target.equals(origin); }

        double dx(Player player) { return target.getMiddleBlockX() - player.getX(); }
        double dz(Player player) { return target.getMiddleBlockZ() - player.getZ(); }

        Component hint(Player player) {
            if (ore && arrived()) return Component.translatable(rich ? "compass.pyrion.ore_here" : "compass.pyrion.ore_none");
            if (arrived()) return Component.translatable(rich ? "compass.pyrion.here" : "compass.pyrion.peak");
            double x = dx(player), z = dz(player);
            int heading = Math.floorMod((int) Math.round(Math.atan2(x, -z) * 4 / Math.PI), 8);
            return Component.translatable(ore ? "compass.pyrion.ore" : rich ? "compass.pyrion.rich" : "compass.pyrion.stronger",
                    Component.translatable("compass.pyrion." + HEADINGS[heading]), Math.round(Math.hypot(x, z)));
        }
    }

    static Fix survey(ServerLevel level, ChunkPos origin) {
        var dimension = level.dimension().location();
        String id = dimension.toString();
        long seed = level.getSeed();
        int best = PyrionConcentration.sample(seed, id, origin.x, origin.z);
        if (best >= RICH) return new Fix(dimension, origin, origin, true, false);
        ChunkPos target = origin;
        int distance = 0;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int d = dx * dx + dz * dz;
                if (d == 0 || d > RADIUS * RADIUS || (best >= RICH && d > distance)) continue;
                int x = origin.x + dx, z = origin.z + dz;
                int value = PyrionConcentration.sample(seed, id, x, z);
                // Closest rich chunk, otherwise the strongest local peak. Never load terrain.
                boolean closer = d < distance;
                if (best >= RICH) {
                    if (value < RICH || (!closer && value <= best)) continue;
                } else if (value < best || (value == best && !closer)) continue;
                var candidate = new ChunkPos(x, z);
                if (!level.getWorldBorder().isWithinBounds(candidate.getMiddleBlockPosition(0))) continue;
                target = candidate;
                distance = d;
                best = value;
            }
        }
        return new Fix(dimension, origin, target, best >= RICH, false);
    }

    // A palette can still contain an ore after the last block has been mined.
    private static BlockPos findSample(LevelChunk chunk) {
        var sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            var section = sections[index];
            if (!section.maybeHas(state -> state.is(Pyrion.ORE.get()) || state.is(Pyrion.RICH.get()))) continue;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        var state = section.getBlockState(x, y, z);
                        if (state.is(Pyrion.ORE.get()) || state.is(Pyrion.RICH.get())) {
                            return chunk.getPos().getBlockAt(x, chunk.getMinBuildHeight() + index * 16 + y, z);
                        }
                    }
                }
            }
        }
        return null;
    }

    // Keep a server-only witness so a companion mining the last ore changes the needle
    // without another click. A normal check reads just one block in an already loaded chunk.
    record Reading(Fix fix, BlockPos sample, long retryAt) {
        boolean current(ServerLevel level) {
            if (!fix.ore()) return true;
            if (sample == null) return level.getGameTime() < retryAt;
            var chunk = level.getChunkSource().getChunkNow(fix.target().x, fix.target().z);
            if (chunk == null) return false;
            var state = chunk.getBlockState(sample);
            return state.is(Pyrion.ORE.get()) || state.is(Pyrion.RICH.get());
        }
    }

    private static final List<ChunkPos> OFFSETS = ChunkPos.rangeClosed(new ChunkPos(0, 0), 2)
            .sorted(java.util.Comparator.comparingInt(p -> p.x * p.x + p.z * p.z)).toList();

    static Reading readOre(ServerLevel level, ChunkPos origin) {
        for (var offset : OFFSETS) {
            var chunk = level.getChunkSource().getChunkNow(origin.x + offset.x, origin.z + offset.z);
            if (chunk == null) continue;
            var pos = findSample(chunk);
            if (pos != null && level.getWorldBorder().isWithinBounds(pos)) {
                return new Reading(new Fix(level.dimension().location(), origin, chunk.getPos(), true, true), pos, 0);
            }
        }
        return new Reading(new Fix(level.dimension().location(), origin, origin, false, true),
                null, level.getGameTime() + 100);
    }

    static Fix findOre(ServerLevel level, ChunkPos origin) {
        return readOre(level, origin).fix();
    }

    private static Fix update(ServerPlayer player) {
        var last = HELD.get(player);
        var level = player.serverLevel();
        if (last != null && last.fix().applies(player) && last.current(level)) return last.fix();
        var reading = AIR.contains(player) ? new Reading(survey(level, player.chunkPosition()), null, 0)
                : readOre(level, player.chunkPosition());
        HELD.put(player, reading);
        if (last == null || !last.fix().equals(reading.fix())) PacketDistributor.sendToPlayer(player, reading.fix());
        return reading.fix();
    }

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 5 != 0) return;
        if (player.isAlive() && !player.isSpectator() && player.isHolding(Pyrion.COMPASS.get())) update(player);
        else HELD.remove(player);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            if (server.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.pass(player.getItemInHand(hand));
            if (server.isShiftKeyDown() && WorkshopKnowledge.known(server).contains("echo")) {
                if (!AIR.remove(server)) AIR.add(server);
            }
            server.getCooldowns().addCooldown(this, 10);
            HELD.remove(server);
            var fix = update(server);
            WorkshopReading.note(server, fix.hint(server));
            PyrionSounds.gauge(server, fix.arrived() ? 1.15f : .94f);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        text.add(Component.translatable("compass.pyrion.hint"));
    }
}
