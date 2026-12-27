package dev.kansamu.pyrion.forge.encounter;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** The Forge noise generator lacks CrownGlade, ForgeCourt and LossaArena.
 * Prepare their playable cores only in newly generated chunks, never on a visit to an old save. */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ChallengeTerrain {
    private static final Map<ServerLevel, Map<ChunkPos, LevelChunk>> PENDING = new HashMap<>();

    private ChallengeTerrain() {}

    @SubscribeEvent
    public static void generated(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level)
                || level.dimension() != ChallengeSite.WOODS
                || !(event.getChunk() instanceof LevelChunk fresh)) return;
        // ChunkEvent.Load can fire before FULL. Defer world access until the server tick ends.
        ChunkPos chunk = fresh.getPos();
        for (var site : ChallengeSite.SITES) {
            if (near(chunk, site)) {
                PENDING.computeIfAbsent(level, ignored -> new HashMap<>()).put(chunk, fresh);
                return;
            }
        }
    }

    static boolean near(ChunkPos chunk, ChallengeSite site) {
        int reach = ChallengeApproach.reach(site);
        return Math.abs(chunk.getMiddleBlockX() - site.center.getX()) <= reach + 8
                && Math.abs(chunk.getMiddleBlockZ() - site.center.getZ()) <= reach + 8;
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) PENDING.remove(level);
    }

    @SubscribeEvent
    public static void populate(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var chunks = PENDING.remove(level);
        if (chunks == null) return;
        for (var fresh : chunks.values()) {
            var chunk = fresh.getPos();
            // A previously unloaded chunk at the same coordinates is no longer ours.
            if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) != fresh) continue;
            for (var site : ChallengeSite.SITES) {
                if (near(chunk, site)) prepare(level, fresh, site);
            }
        }
    }

    private static void prepare(ServerLevel level, LevelChunk fresh, ChallengeSite site) {
        ChunkPos chunk = fresh.getPos();
        var center = site.center;
        var pos = new BlockPos.MutableBlockPos();
        ChallengeApproach.Column column = (y, target) -> {
            pos.setY(y);
            var old = fresh.getBlockState(pos);
            if (old == target.defaultBlockState() || old.hasBlockEntity() || old.getDestroySpeed(level, pos) < 0) return;
            level.setBlock(pos, target.defaultBlockState(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        };
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                int dx = x - center.getX(), dz = z - center.getZ();
                pos.set(x, 0, z);
                ChallengeApproach.place(site, dx, dz, fresh.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) + 1,
                        level.getSeaLevel(), column);
            }
        }
    }
}
