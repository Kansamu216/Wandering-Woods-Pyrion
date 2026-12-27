package dev.kansamu.pyrion.forge.encounter;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The Forge noise generator lacks CrownGlade, ForgeCourt and LossaArena.
 * Prepare their playable cores only in newly generated chunks, never on a visit to an old save. */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ChallengeTerrain {
    private static final Map<ServerLevel, Set<ChunkPos>> PENDING = new HashMap<>();

    private ChallengeTerrain() {}

    @SubscribeEvent
    public static void generated(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level)
                || level.dimension() != ChallengeSite.WOODS) return;
        // ChunkEvent.Load can fire before FULL. Defer world access until the server tick ends.
        ChunkPos chunk = event.getChunk().getPos();
        for (var site : ChallengeSite.SITES) {
            if (near(chunk, site)) {
                PENDING.computeIfAbsent(level, ignored -> new HashSet<>()).add(chunk);
                return;
            }
        }
    }

    private static boolean near(ChunkPos chunk, ChallengeSite site) {
        return Math.abs(chunk.getMiddleBlockX() - site.center.getX()) <= site.radius + 8
                && Math.abs(chunk.getMiddleBlockZ() - site.center.getZ()) <= site.radius + 8;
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
        for (var chunk : chunks) {
            if (!level.getChunkSource().hasChunk(chunk.x, chunk.z)) continue;
            for (var site : ChallengeSite.SITES) {
                if (near(chunk, site)) prepare(level, chunk, site);
            }
        }
    }

    static void prepare(ServerLevel level, ChunkPos chunk, ChallengeSite site) {
        if (level.dimension() != ChallengeSite.WOODS) return;
        var center = site.center;
        int y = center.getY();
        int floor = site.water() ? site.bottom - 1 : y - 1;
        int ceiling = site.water() ? Math.min(62, site.top) : y + (site == ChallengeSite.STAG ? 5 : 9);
        Block ground = site == ChallengeSite.STAG ? Blocks.MOSS_BLOCK : Blocks.MOSSY_STONE_BRICKS;
        Block fill = site.water() ? Blocks.WATER : Blocks.AIR;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                int dx = x - center.getX(), dz = z - center.getZ();
                if (dx * dx + dz * dz > site.radius * site.radius) continue;
                for (int h = floor; h <= ceiling; h++) {
                    pos.set(x, h, z);
                    Block target = pos.equals(site.seal) ? site.block() : h == floor ? ground : fill;
                    var old = level.getBlockState(pos);
                    if (old.is(target) || old.hasBlockEntity() || old.getDestroySpeed(level, pos) < 0) continue;
                    level.setBlock(pos, target.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
    }
}
