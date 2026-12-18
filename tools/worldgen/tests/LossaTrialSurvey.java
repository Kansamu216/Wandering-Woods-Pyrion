package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.util.FakePlayer;

final class LossaTrialSurvey {
    static void check(GameTestHelper test, ServerLevel level) {
        trial(test, level, LossaTrials.MARLIN, Pyrion.TIDE_PEARL.get(), HorizonMaterials.MOON_FAN.get());
        trial(test, level, LossaTrials.GUARD, HorizonMaterials.PEARL_LAMP.get(), Pyrion.TIDE_PEARL.get());
        trial(test, level, LossaTrials.EEL, HorizonMaterials.REEF_WOOD.get(), HorizonMaterials.SUN_SPONGE.get());
        System.out.println("LOSSA salvage=2 trials=3 victories=6 payouts=3");
    }

    private static void water(GameTestHelper test, ServerLevel level, BlockPos pos, LossaTrials site) {
        var state = level.getBlockState(pos);
        if (!state.getFluidState().is(FluidTags.WATER) || !state.getFluidState().isSource()
                || !state.getCollisionShape(level, pos).isEmpty()) {
            test.fail("Blocked " + site + " swim lane at " + pos + " by " + state);
        }
    }

    private static void terrain(GameTestHelper test, ServerLevel level, LossaTrials site) {
        var center = site.center;
        int depth = site.top - site.bottom + 1;
        test.assertTrue(site.radius >= 24 && depth >= 30 && site.bottom < center.getY() && center.getY() < site.top
                && site.cache.equals(center.offset(0, -8, -8)) && LossaTrials.at(site.cache) == site,
                "Invalid trial geometry " + site);
        var pos = new BlockPos.MutableBlockPos();
        int fullColumns = 0;
        for (int dx = -site.radius; dx <= site.radius; dx++) {
            for (int dz = -site.radius; dz <= site.radius; dz++) {
                int square = dx * dx + dz * dz;
                if (square > site.radius * site.radius) continue;
                boolean central = square <= 13 * 13;
                boolean pedestal = dx * dx + (dz + 8) * (dz + 8) <= 25;
                boolean full = true;
                for (int y = site.bottom; y <= site.top; y++) {
                    pos.set(center.getX() + dx, y, center.getZ() + dz);
                    if (Tidewillow.water(level.getBlockState(pos))) continue;
                    full = false;
                    if (central && (!pedestal || y > site.cache.getY())) water(test, level, pos, site);
                    if (!central) break;
                }
                if (full) fullColumns++;
                if (central && site == LossaTrials.MARLIN) {
                    for (int y = Lossa.SEA; y < Lossa.SEA + 8; y++) {
                        if (!level.isEmptyBlock(pos.set(center.getX() + dx, y, center.getZ() + dz))) {
                            test.fail("Obstructed marlin breach at " + pos);
                        }
                    }
                }
            }
        }
        test.assertTrue(fullColumns >= site.radius * site.radius * 1.65, "Narrow basin " + site + " columns=" + fullColumns);
        for (int y = site.bottom - 1; y < site.cache.getY(); y++) {
            var support = site.cache.atY(y);
            test.assertTrue(level.getBlockState(support).isFaceSturdy(level, support, Direction.UP),
                    "Unsupported cache at " + support);
        }
        for (int h = 1; h <= 4; h++) water(test, level, site.cache.above(h), site);

        // Swim from the preceding landmark to the spawn and back at the same elevation.
        int reach = switch (site) {
            case MARLIN, GUARD -> 18;
            case EEL -> 22;
        };
        for (int step = 0; step <= reach; step++) {
            for (int side = -1; side <= 1; side++) {
                int dx = site == LossaTrials.GUARD ? -step : side;
                int dz = site == LossaTrials.GUARD ? step / 5 + side : -step;
                for (int y = -2; y <= 3; y++) water(test, level, center.offset(dx, y, dz), site);
            }
        }
        if (site == LossaTrials.GUARD) {
            test.assertTrue(level.getBlockState(center.offset(0, 15, 24)).is(Blocks.CHISELED_QUARTZ_BLOCK),
                    "Missing sunken colonnade");
            for (int y = -3; y <= 4; y++) water(test, level, center.offset(16, y, 16), site);
        }
        System.out.println("LOSSA " + site + " depth=" + depth + " clear_columns=" + fullColumns);
    }

    private static void trial(GameTestHelper test, ServerLevel level, LossaTrials site, ItemLike reward, ItemLike drop) {
        var center = site.center;
        terrain(test, level, site);
        var original = level.getBlockState(site.cache);
        test.assertTrue(original.is(LossaTrials.CACHE.get()) && original.getValue(RainCache.RICH)
                && original.getValue(RainCache.STAGE) == 0 && !original.getValue(LossaCache.ACTIVE)
                && original.getFluidState().isSource(), "Missing sealed underwater cache for " + site);
        var area = new AABB(center.getX() - site.radius, site.bottom, center.getZ() - site.radius,
                center.getX() + site.radius + 1, site.top + 1, center.getZ() + site.radius + 1);
        test.assertTrue(level.getEntitiesOfClass(LossaGuardian.class, area).isEmpty(), "Occupied trial " + site);
        int cx = center.getX() >> 4, cz = center.getZ() >> 4;
        boolean forced = level.setChunkForced(cx, cz, true);
        try {
            var diver = diver(level, site.cache);
            interact(level, site.cache, diver);
            test.assertTrue(FieldJournal.discoveries(diver).contains("lossa"),
                    "Finding a seal before mining a pearl should reveal the dive notes");
            test.assertTrue(diver.getInventory().isEmpty() && level.getBlockState(site.cache) == original,
                    "Empty hand bypassed seal at " + site);
            diver.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Pyrion.TOTEM.get()));
            for (int round = 0; round < 2; round++) {
                interact(level, site.cache, diver);
                var bosses = level.getEntitiesOfClass(LossaGuardian.class, area);
                test.assertTrue(bosses.size() == 1 && bosses.getFirst().kind() == site.kind && site.occupied(level)
                        && LossaTrials.guarded(level, center), "Failed to awaken " + site + " on round " + round);
                test.assertTrue(LossaTrials.guarded(level, center.atY(site.bottom))
                        && LossaTrials.guarded(level, center.atY(site.top))
                        && LossaTrials.guarded(level, center.south(site.radius))
                        && !LossaTrials.guarded(level, center.south(site.radius + 1))
                        && !LossaTrials.guarded(level, center.atY(site.bottom - 3)), "Protection bounds " + site);
                var boss = bosses.getFirst();
                if (site == LossaTrials.GUARD && round == 0) {
                    var tide = ((LossaGuardCombat)boss.behavior).tide;
                    for (int i = 0; i < tide.cores.length; i++) {
                        var stone = BlockPos.containing(tide.stone(i));
                        var port = BlockPos.containing(tide.port(i));
                        test.assertTrue(level.isWaterAt(stone) && level.isWaterAt(port),
                                "Pillar or firing port buried in the ruins: " + stone + ", " + port);
                        var ray = level.clip(new ClipContext(tide.port(i), center.getCenter(),
                                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
                        test.assertTrue(ray.getType() == HitResult.Type.MISS,
                                "Blocked pearl firing lane at " + port);
                        var cover = tide.stone(i).add(tide.stone(i).subtract(tide.port(i)).normalize().scale(3));
                        var shot = level.clip(new ClipContext(tide.port(i), cover,
                                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
                        test.assertTrue(shot.getType() == HitResult.Type.MISS && level.isWaterAt(BlockPos.containing(cover)),
                                "No clear swim lane behind pearl " + i + " at " + cover);
                    }
                    checkTideShots(test, level, boss, tide);
                }
                if (site == LossaTrials.EEL && round == 0) {
                    var eel = (LossaEel)boss.behavior;
                    for (int t = 0; t < 120; t++) {
                        boss.tickCount++;
                        eel.updateSpine();
                        double span = boss.position().distanceTo(eel.links[LossaEel.LINKS - 1].position());
                        test.assertTrue(span >= 17 && span <= 22, "Resting tail folded back on itself, span=" + span);
                    }
                }
                interact(level, site.cache, diver);
                var repeated = level.getEntitiesOfClass(LossaGuardian.class, area);
                test.assertTrue(repeated.size() == 1 && repeated.getFirst() == boss && boss.isAlive()
                        && level.getBlockState(site.cache).getValue(LossaCache.ACTIVE), "Duplicate activation " + site);
                diver.setPos(center.east(2).getBottomCenter());
                diver.baseTick();
                test.assertTrue(boss.hurt(level.damageSources().playerAttack(diver), 500) && boss.isDeadOrDying(),
                        "Underwater player could not defeat " + site);
                var loot = level.getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(2),
                        item -> item.getItem().is(drop.asItem()));
                test.assertTrue(loot.size() == 1 && loot.getFirst().getItem().getCount() == 1,
                        "Incorrect player kill drop for " + site + " on round " + round);
                loot.getFirst().discard();
                boss.discard();
                diver.setPos(site.cache.above().getCenter());
                var unlocked = level.getBlockState(site.cache);
                test.assertTrue(!unlocked.getValue(LossaCache.ACTIVE) && !LossaTrials.guarded(level, center)
                        && unlocked.getValue(RainCache.STAGE) == (round == 0 ? 1 : 2), "Victory state " + site);
                if (round == 0) claimOnce(test, level, site.cache, reward);
                else assertEmpty(test, level, site.cache);
            }
        } finally {
            level.getEntitiesOfClass(LossaGuardian.class, area).forEach(LossaGuardian::discard);
            level.setBlockAndUpdate(site.cache, original);
            if (forced) level.setChunkForced(cx, cz, false);
        }
    }

    static void claimOnce(GameTestHelper test, ServerLevel level, BlockPos pos, ItemLike expected) {
        var first = diver(level, pos);
        interact(level, pos, first);
        test.assertTrue(first.getInventory().countItem(expected.asItem()) > 0
                && level.getBlockState(pos).getValue(RainCache.STAGE) == 2, "Missing " + expected + " at " + pos);
        assertEmpty(test, level, pos);
    }

    private static void assertEmpty(GameTestHelper test, ServerLevel level, BlockPos pos) {
        var second = diver(level, pos);
        interact(level, pos, second);
        test.assertTrue(second.getInventory().isEmpty() && level.getBlockState(pos).getValue(RainCache.STAGE) == 2,
                "Another diver claimed the cache again at " + pos);
    }

    private static void checkTideShots(GameTestHelper test, ServerLevel level, LossaGuardian boss, LossaTide tide) {
        // NeoForge's FakePlayer is invulnerable. Record the hit before that damage filter.
        var swimmer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "TideSurvey")) {
            int impacts;
            @Override public boolean hurt(DamageSource source, float amount) {
                test.assertTrue(source.getEntity() == boss && amount == 11, "Unexpected pearl damage");
                impacts++;
                return true;
            }
        };
        var players = List.of(swimmer);
        var initial = boss.center.above().getCenter();
        for (int i = 0; i < tide.cores.length; i++) {
            boss.begin(LossaGuardian.Move.TIDECALL);
            swimmer.setPos(initial);
            swimmer.baseTick();
            int age = LossaTide.RISE + i * LossaTide.PERIOD;
            tide.channel(level, swimmer, age);
            if (i < 2) {
                swimmer.setPos(initial.add(0, i == 0 ? -4 : 4, 0));
                swimmer.baseTick();
            }
            test.assertTrue(boss.participant(swimmer), "Target left water during dodge");
            for (int t = 0; t < LossaTide.PERIOD - LossaTide.RELEASE; t++) {
                tide.advanceBolt(level, players, i, t);
            }
            test.assertTrue(swimmer.impacts == (i == 2 ? 1 : 0)
                    && boss.boltDirection().lengthSqr() == 0, "Incorrect shot collision at " + tide.port(i));
        }
        boss.begin(LossaGuardian.Move.SWIM);
    }

    private static FakePlayer diver(ServerLevel level, BlockPos pos) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "LossaSurvey"));
        player.setPos(pos.above().getCenter());
        return player;
    }

    private static void interact(ServerLevel level, BlockPos pos, FakePlayer player) {
        var state = level.getBlockState(pos);
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var result = state.useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        if (result == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            state.useWithoutItem(level, player, hit);
        }
    }
}
