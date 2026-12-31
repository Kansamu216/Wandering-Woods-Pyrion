package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CurrentReturnGameTest {
    private static final LossaTrials SITE = LossaTrials.GUARD;
    private static final String RIDE = "pyrion:lossa_ascent";
    private static final String SEALS = "pyrion_lossa_seals";
    private static final Vec3 DRIFT = new Vec3(.08, 0, -.04);

    @GameTest(template = "kiln_test", batch = "pyrion_current_return", timeoutTicks = 1200)
    public static void returnFromGuardCache(GameTestHelper test) {
        NaturalWorld.enable(test);
        var level = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var pos = SITE.cache;
        var original = level.getBlockState(pos);
        var seals = LossaSeals.visit(level);
        var open = new LossaSeals();
        for (var site : LossaTrials.SITES) open.record(site);
        var registry = level.registryAccess();
        var ready = original.setValue(RainCache.STAGE, 2);
        int cx = SITE.center.getX() >> 4, cz = SITE.center.getZ() >> 4;
        boolean forced = level.setChunkForced(cx, cz, true);
        try {
            level.getDataStorage().set(SEALS, LossaSeals.load(open.save(new CompoundTag(), registry), registry));
            level.setBlockAndUpdate(pos, ready);
            var diver = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "CurrentReturn"));
            diver.setPos(pos.above().getCenter());
            diver.baseTick();
            diver.baseTick();
            ready.useWithoutItem(level, diver, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
            var ride = diver.getPersistentData().getCompound(RIDE);
            long now = level.getGameTime();
            test.assertTrue(ride.getLong("Until") == now + 240 && ride.getLong("From") == pos.asLong(),
                    "Empty hand did not start the 12-second current");
            ride.putLong("Until", now + 37);
            var saved = diver.saveWithoutId(new CompoundTag());
            var resumed = reload(level, saved);
            resumed.setDeltaMovement(DRIFT);
            LossaSeals.tick(resumed);
            test.assertTrue(resumed.getDeltaMovement().equals(DRIFT.add(0, .38, 0))
                    && resumed.getPersistentData().getCompound(RIDE).getLong("Until") == now + 37,
                    "First tick after load lost steering, lift or the original deadline");
            for (long left : new long[] {0, 241}) {
                ride.putLong("Until", now + left);
                stopped(test, reload(level, diver.saveWithoutId(new CompoundTag())), "Invalid deadline " + left);
            }

            blockedAscent(test, level, resumed);
            leavingWater(test, level, saved);
            var traveler = reload(level, saved);
            traveler.setServerLevel(test.getLevel());
            stopped(test, traveler, "Changed dimension");
            traveler.setServerLevel(level);
            stopped(test, traveler, "Returned to woods");

            var rider = reload(level, saved);
            level.setBlockAndUpdate(pos, ready.setValue(RainCache.STAGE, 1));
            stopped(test, rider, "Cache rolled back to unclaimed");
            level.setBlockAndUpdate(pos, ready);
            test.assertTrue(SITE.start(level), "Guard rematch failed to start");
            try {
                stopped(test, reload(level, saved), "Guard restarted during reload");
            } finally {
                if (level.getEntity(SITE.guardianId(0)) instanceof LossaGuardian guard) SITE.abandon(level, guard);
            }
        } finally {
            level.setBlockAndUpdate(pos, original);
            level.getDataStorage().set(SEALS, seals);
            if (forced) level.setChunkForced(cx, cz, false);
        }
        test.succeed();
    }

    private static FakePlayer reload(ServerLevel level, CompoundTag saved) {
        var player = new FakePlayer(level, new GameProfile(saved.getUUID("UUID"), "CurrentReturn"));
        player.load(saved.copy());
        player.baseTick();
        return player;
    }

    private static void blockedAscent(GameTestHelper test, ServerLevel level, FakePlayer player) {
        var roof = SITE.cache.above(4);
        var original = level.getBlockState(roof);
        try {
            level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
            player.move(MoverType.SELF, player.getDeltaMovement());
            player.baseTick();
            double gap = roof.getY() - player.getBoundingBox().maxY;
            test.assertTrue(gap > 0 && gap < .38, "Expected a clear first step just below the ceiling");
            var approaching = player.saveWithoutId(new CompoundTag());
            stopped(test, player, "Next step would hit the ceiling");
            player = reload(level, approaching);
            player.move(MoverType.SELF, new Vec3(0, .38, 0));
            test.assertTrue(player.verticalCollision && level.getBlockState(roof).is(Blocks.STONE),
                    "Vanilla movement did not meet the intact roof");
            for (int i = 0; i < 4; i++) {
                player.baseTick();
                stopped(test, player, "Repeated head impact");
            }
        } finally {
            level.setBlockAndUpdate(roof, original);
        }
        stopped(test, player, "Roof removed");
    }

    private static void leavingWater(GameTestHelper test, ServerLevel level, CompoundTag saved) {
        var player = reload(level, saved);
        player.baseTick();
        var eyes = player.blockPosition().above(2);
        var original = level.getBlockState(eyes);
        var above = level.getBlockState(eyes.above());
        try {
            level.setBlockAndUpdate(eyes, Blocks.AIR.defaultBlockState());
            player.baseTick();
            test.assertTrue(player.isInWater(), "Feet should still be submerged");
            stopped(test, player, "Eyes entered an air pocket");
            level.setBlockAndUpdate(eyes.above(), Blocks.AIR.defaultBlockState());
            var dry = reload(level, saved);
            dry.setPos(eyes.getBottomCenter());
            dry.baseTick();
            test.assertFalse(dry.isInWaterOrBubble(), "Expected a dry landing");
            stopped(test, dry, "Left the water");
            test.assertFalse(LossaSeals.embark(level, SITE.cache, dry), "Dry player started a current");
        } finally {
            level.setBlockAndUpdate(eyes.above(), above);
            level.setBlockAndUpdate(eyes, original);
        }
        player.baseTick();
        player.baseTick();
        stopped(test, player, "Re-entered water");
    }

    private static void stopped(GameTestHelper test, FakePlayer player, String reason) {
        player.hurtMarked = false;
        player.setDeltaMovement(DRIFT);
        LossaSeals.tick(player);
        test.assertTrue(!player.getPersistentData().contains(RIDE) && !player.hurtMarked
                && player.getDeltaMovement().equals(DRIFT), reason + " retained the current or changed velocity");
    }
}
