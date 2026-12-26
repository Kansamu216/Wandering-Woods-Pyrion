package dev.kansamu.pyrion;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static dev.kansamu.pyrion.TrailClient.*;
import static dev.kansamu.pyrion.TrailBag.log;

/** Fresh survival trip only. Same footing and sight lines as TrailRegional, without harvesting. */
final class TrailGuideTour {
    private record Stop(String key, BlockPos feet, BlockPos target) {}
    private static final BlockPos MEADOW = new BlockPos(ElanRootway.X, 152, 34);
    private static final BlockPos ARCH = new BlockPos(SovaIceway.X, SovaIceway.ICE, SovaIceway.Z);
    private static final BlockPos MOUTH = new BlockPos(-692, 66, 2373);
    private static final Stop[] STOPS = {
        new Stop("trail_elan", MEADOW, MEADOW.west(2)),
        new Stop("trail_sova", ARCH.offset(3,1,-1), ARCH.offset(5,2,-1)),
        new Stop("trail_canyon", MOUTH.offset(2,1,0), MOUTH.offset(4,2,0))
    };
    private static Vec3 origin;
    private static float yaw, pitch;
    private static int current, settled;

    static boolean enabled() {
        return Boolean.getBoolean("pyrion.trail") && Boolean.getBoolean("pyrion.guideTour")
                && TrailRestore.SOURCE.isEmpty();
    }

    static void begin(ServerPlayer p) {
        TrailGuide.record(p, "woods");
        origin = p.position();
        yaw = p.getYRot();
        pitch = p.getXRot();
        current = 0;
        move(p);
    }

    private static boolean teleport(ServerPlayer p, Vec3 pos, float y, float x) {
        p.serverLevel().getChunkAt(BlockPos.containing(pos));
        if (!p.teleportTo(p.serverLevel(), pos.x, pos.y, pos.z, Set.of(), y, x)) return false;
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        return true;
    }

    private static boolean clear(ServerPlayer player, BlockPos pos) {
        var world = player.serverLevel();
        var state = world.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(world, pos).isEmpty()
                && !state.is(Blocks.POWDER_SNOW) && !state.is(Blocks.FIRE) && !state.is(Blocks.SOUL_FIRE);
    }

    private static void move(ServerPlayer p) {
        var world = p.serverLevel();
        settled = 0;
        while (current < STOPS.length) {
            var stop = STOPS[current];
            var feet = stop.feet();
            world.getChunkAt(feet);
            var pos = Vec3.atBottomCenterOf(feet);
            var delta = stop.target().getCenter().subtract(pos.add(0, p.getEyeHeight(), 0));
            float y = (float)Math.toDegrees(Math.atan2(-delta.x, delta.z));
            float x = (float)-Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
            if (world.getBlockState(feet.below()).isFaceSturdy(world, feet.below(), Direction.UP)
                    && clear(p, feet) && clear(p, feet.above())
                    && !world.getBlockState(feet.below()).is(Blocks.MAGMA_BLOCK)
                    && !world.isEmptyBlock(stop.target())
                    && teleport(p, pos, y, x)) return;
            log("GUIDE skip=" + stop.key() + " unsafe or missing landmark");
            current++;
        }
        TrailBag.check(teleport(p, origin, yaw, pitch), "guide tour return failed");
    }

    static void tick(Minecraft mc) {
        if (current == STOPS.length) {
            if (mc.player.position().distanceToSqr(origin) < 1 && mc.level.hasChunkAt(BlockPos.containing(origin))
                    && ticks > 10) run(mc, 4, TrailClient::sampleAndReturn);
            else if (ticks > 180) run(mc, 4, p -> {
                TrailBag.check(teleport(p, origin, yaw, pitch), "guide tour return retry failed");
                sampleAndReturn(p);
            });
            return;
        }
        var stop = STOPS[current];
        boolean ready = mc.player.position().distanceToSqr(Vec3.atBottomCenterOf(stop.feet())) < 0.5
                && mc.level.hasChunkAt(stop.feet()) && mc.level.hasChunkAt(stop.target())
                && !mc.level.isEmptyBlock(stop.target())
                && mc.player.getLookAngle().dot(stop.target().getCenter().subtract(mc.player.getEyePosition()).normalize()) > .97;
        settled = ready ? settled + 1 : 0;
        int linger = Boolean.getBoolean("pyrion.audioTour") ? 255 : 40;
        if (settled < linger && ticks < linger + 140) return;
        boolean captured = settled >= linger;
        if (captured) photo(mc, stop.key());
        else log("GUIDE timeout=" + stop.key());
        run(mc, 23, p -> {
            TrailGuide.record(p, (captured ? "visit_" : "timeout_") + stop.key());
            current++;
            move(p);
        });
    }
}
