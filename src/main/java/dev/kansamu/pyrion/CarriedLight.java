package dev.kansamu.pyrion;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Merge carried lights into the current client light layer without placing blocks or affecting spawns. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class CarriedLight {
    private record Sources(LayerLightEventListener engine, Long2IntOpenHashMap levels) {}
    private static volatile Sources active;
    private static float lastOpen;
    private static float open;

    static float opening(float partial) {
        float t = lastOpen + (open - lastOpen) * partial;
        return t * t * (3 - 2 * t);
    }

    public static int emission(Object engine, long pos, int original) {
        var snapshot = active;
        // An integrated server uses the same mixin but has its own light engine.
        if (snapshot == null || snapshot.engine != engine) return original;
        return Math.max(original, snapshot.levels.get(pos));
    }

    @SubscribeEvent
    public static void update(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        var level = client.level;
        if (level == null || client.player == null) {
            active = null;
            lastOpen = open = 0;
            return;
        }
        if (client.isPaused()) return;
        lastOpen = open;
        boolean holding = client.player.isHolding(Pyrion.LANTERN.get().asItem());
        open = Math.clamp(open + (holding ? .125f : -.125f), 0f, 1f);
        if ((level.getGameTime() & 1) != 0) return;
        var engine = level.getLightEngine().getLayerListener(LightLayer.BLOCK);
        var old = active;
        if (old != null && old.engine != engine) old = null;
        var lights = new Long2IntOpenHashMap();
        for (var player : level.players()) {
            if (client.player.distanceToSqr(player) > 48 * 48) continue;
            int strength = PyrionLantern.carriedLight(player);
            if (strength == 0) continue;
            var pos = BlockPos.containing(player.getX(), player.getY() + player.getBbHeight() * .55, player.getZ());
            if (!level.hasChunkAt(pos) || level.getBlockState(pos).isSolidRender(level, pos)) continue;
            lights.put(pos.asLong(), Math.max(strength, lights.get(pos.asLong())));
        }
        if (old == null && lights.isEmpty()) {
            active = null;
            return;
        }
        boolean refresh = level.getGameTime() % 40 == 0;
        if (old != null && !refresh && old.levels.equals(lights)) return;
        active = lights.isEmpty() ? null : new Sources(engine, lights);
        if (old != null) {
            for (long key : old.levels.keySet()) {
                if (!lights.containsKey(key)) engine.checkBlock(BlockPos.of(key));
            }
        }
        for (long key : lights.keySet()) {
            if (refresh || old == null || old.levels.get(key) != lights.get(key)) engine.checkBlock(BlockPos.of(key));
        }
    }
}
