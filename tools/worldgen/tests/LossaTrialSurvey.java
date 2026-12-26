package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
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
        BossCombatSurvey.forest(test, level);
        lockedFinale(test, level);
        trial(test, level, LossaTrials.GUARD, HorizonMaterials.PEARL_LAMP.get(), Pyrion.TIDE_PEARL.get());
        lockedFinale(test, level);
        trial(test, level, LossaTrials.EEL, HorizonMaterials.REEF_WOOD.get(), HorizonMaterials.SUN_SPONGE.get());
        test.assertTrue(LossaSeals.visit(level).duetReady() && !LossaSeals.visit(level).open(), "Finale and lift must unlock separately");
        trial(test, level, LossaTrials.MARLIN, Pyrion.TIDE_PEARL.get(), HorizonMaterials.MOON_FAN.get());
        var seals = LossaSeals.visit(level);
        test.assertTrue(seals.open() && LossaSeals.load(seals.save(new CompoundTag(), level.registryAccess()),
                level.registryAccess()).open(), "Three trials did not unlock a persistent return current");
        for (var site : LossaTrials.SITES) verifyAscent(test, level, site);
        var traveler = diver(level, LossaTrials.EEL.cache);
        traveler.baseTick();
        traveler.baseTick();
        test.assertTrue(LossaSeals.count(FieldJournal.discoveries(traveler)) == 0, "Late arrival inherited another diver's kills");
        for (var site : LossaTrials.SITES) {
            LossaSeals.reward(traveler, site, true, true);
            LossaSeals.reward(traveler, site, true, true);
            test.assertTrue(traveler.getInventory().countItem(LossaSeals.relic(site)) == 2, "Rematch failed " + site);
        }
        test.assertTrue(LossaSeals.count(FieldJournal.discoveries(traveler)) == 3, "Rematch counted twice");
        traveler.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Pyrion.TIDE_CONCH.get()));
        traveler.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Pyrion.STORM_BARB.get(),2));
        traveler.setShiftKeyDown(true);
        var conch = traveler.getMainHandItem();
        test.assertTrue(conch.use(level, traveler, InteractionHand.MAIN_HAND).getResult().consumesAction()
                && traveler.hasEffect(net.minecraft.world.effect.MobEffects.DOLPHINS_GRACE)
                && traveler.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)
                && traveler.getOffhandItem().getCount() == 1, "Call did not spend one offering");
        test.assertFalse(conch.use(level, traveler, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "Call ignored cooldown");
        test.assertTrue(traveler.getOffhandItem().getCount() == 1, "Cooldown spent a second offering");
        System.out.println("LOSSA salvage=2 trials=3 victories=6 payouts=3 personal=3 route=open conch=verified");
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
                boolean conductor = site == LossaTrials.EEL && Math.abs(dx) == 12 && dz == 3;
                boolean full = true;
                for (int y = site.bottom; y <= site.top; y++) {
                    pos.set(center.getX() + dx, y, center.getZ() + dz);
                    if (Tidewillow.water(level.getBlockState(pos))) continue;
                    full = false;
                    if (central && (!conductor || y > center.getY() - 9) && (!pedestal || y > site.cache.getY())) water(test, level, pos, site);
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

        if (site == LossaTrials.EEL) {
            for (int i = 0; i < 3; i++) {
                var spike = LossaRift.anchor(i);
                test.assertTrue(level.getBlockState(spike).is(Blocks.LIGHTNING_ROD)
                        && level.getFluidState(spike).isSource(), "Missing waterlogged conductor " + spike);
                for (int h = 1; h <= 4; h++) water(test, level, spike.above(h), site);
            }
            for (int i = 0; i < 2; i++) {
                for (int y = -3; y <= 3; y++) for (int z = -3; z <= 3; z++)
                    water(test, level, LossaRift.mouth(i).offset(0, y, z), site);
            }
        }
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
            interact(level, site.cache, diver);
            var idle = (LossaGuardian)level.getEntity(site.guardianId(0));
            test.assertTrue(idle != null, "Failed to start retreat check " + site);
            var timeout = idle.saveWithoutId(new CompoundTag());
            timeout.putInt("EmptyTicks", ArenaPresence.GRACE - 2);
            idle.discard();
            idle = restore(test, level, site, timeout);
            idle.customServerAiStep();
            test.assertTrue(site.occupied(level) && LossaTrials.guarded(level, center), "Early timeout " + site);
            idle.customServerAiStep();
            test.assertTrue(!site.occupied(level) && level.getBlockState(site.cache) == original,
                    "Retreat left a guardian, lock or payout " + site);
            for (int round = 0; round < 2; round++) {
                if (site == LossaTrials.EEL && round == 1) {
                    var east = LossaRift.mouth(1);
                    var water = level.getBlockState(east);
                    level.setBlockAndUpdate(east, Blocks.BASALT.defaultBlockState());
                    try {
                        interact(level, site.cache, diver);
                        var alternate = level.getEntity(site.guardianId(0));
                        test.assertTrue(alternate != null && alternate.getBoundingBox().contains(LossaRift.mouth(0).getCenter())
                                && level.getBlockState(east).is(Blocks.BASALT), "Blocked east mouth did not preserve terrain and use west");
                    } finally {
                        level.setBlockAndUpdate(east, water);
                    }
                } else interact(level, site.cache, diver);
                var bosses = level.getEntitiesOfClass(LossaGuardian.class, area);
                int expectedBosses = site.duo() ? 2 : 1;
                test.assertTrue(bosses.size() == expectedBosses && bosses.stream().allMatch(site::matches)
                        && bosses.stream().allMatch(LossaGuardian::isAlive) && site.occupied(level)
                        && LossaTrials.guarded(level, center), "Failed to awaken " + site + " on round " + round);
                test.assertTrue(LossaTrials.guarded(level, center.atY(site.bottom))
                        && LossaTrials.guarded(level, center.atY(site.top))
                        && LossaTrials.guarded(level, center.south(site.radius))
                        && !LossaTrials.guarded(level, center.south(site.radius + 1))
                        && !LossaTrials.guarded(level, center.atY(site.bottom - 3)), "Protection bounds " + site);
                var boss = bosses.get(site.duo() ? round : 0);
                if (site == LossaTrials.GUARD && round == 0) {
                    checkTideLanes(test, level, boss);
                }
                if (site == LossaTrials.EEL && round == 0) {
                    var eel = (LossaEel)boss.behavior;
                    for (int t = 0; t < 120; t++) {
                        boss.tickCount++;
                        eel.updateSpine();
                        double span = boss.position().distanceTo(eel.links[LossaEel.LINKS - 1].position());
                        test.assertTrue(span >= LossaEel.LINKS * LossaEel.PITCH * .8 && span <= LossaEel.LINKS * LossaEel.PITCH + .1, "Resting tail folded back on itself, span=" + span);
                    }
                }
                interact(level, site.cache, diver);
                var repeated = level.getEntitiesOfClass(LossaGuardian.class, area);
                test.assertTrue(repeated.size() == expectedBosses && repeated.containsAll(bosses) && boss.isAlive()
                        && level.getBlockState(site.cache).getValue(LossaCache.ACTIVE), "Duplicate activation " + site);
                diver.setPos(center.east(2).getBottomCenter());
                diver.baseTick();
                var strike = level.damageSources().playerAttack(diver);
                if (site == LossaTrials.EEL) {
                    boss.hurt(strike, 1000);
                    test.assertTrue(boss.isAlive() && boss.damageLimit() < .001, "Hit skipped the live circuit");
                    boss.invulnerableTime = 0;
                    boss.begin(LossaGuardian.Move.CHARGE);
                    var eel = (LossaEel)boss.behavior;
                    eel.updateSpine();
                    test.assertTrue(!boss.hurt(strike,1000), "Head bypassed first circuit");
                    if (round == 0) {
                        test.assertTrue(eel.links[6].hurt(strike,6), "Circuit counter stalled at floor");
                    } else {
                        var rod = LossaRift.anchor(0).getCenter();
                        boss.setPos(rod.add(1, 1.9 - boss.getBbHeight() * .5, 0));
                        boss.begin(LossaGuardian.Move.DASH);
                        boss.reach(10);
                        eel.updateSpine();
                        eel.afterMove(level, rod.add(-1, 1.9, 0), false);
                    }
                    test.assertTrue(eel.grounded && boss.move() == LossaGuardian.Move.RECOVER, "Circuit still charged");
                    boss.invulnerableTime = 0;
                    boss.hurt(strike,1000);
                    test.assertTrue(boss.isAlive() && eel.damageLimit() < .001 && !eel.carapaceBroken,
                            "One early interrupt bypassed the final circuit");
                    boss.invulnerableTime = 0;
                    boss.begin(LossaGuardian.Move.CHARGE);
                    eel.updateSpine();
                    test.assertTrue(eel.links[14].hurt(strike, 6) && eel.carapaceBroken, "Last electrode did not release the final gate");
                    boss.invulnerableTime = 0;
                }
                if (round == 1) {
                    BossCombatSurvey.defeat(test, level, boss);
                } else if (site == LossaTrials.GUARD) {
                    test.assertTrue(boss.hurt(strike, 1000) && boss.getHealth() == boss.getMaxHealth() / 2,
                            "A lethal strike skipped the guard's shield fracture");
                    boss.engage(level, diver);
                    test.assertTrue(boss.breached() && boss.move() == LossaGuardian.Move.RUPTURE,
                            "Guard did not enter the second phase");
                    // The timed combat test covers the animation. Resume here to verify death and loot.
                    LossaGuardGameTest.breakSluice(test, boss, diver);
                    boss.begin(LossaGuardian.Move.SWIM);
                    boss.invulnerableTime = 0;
                }
                if (site.duo() && round == 0) {
                    var companion = LossaTrials.companion(level, boss);
                    test.assertTrue(companion != null && boss.sharedLife() && companion.sharedLife()
                            && boss.getMaxHealth() == 840 && companion.getHealth() == boss.getHealth(),
                            "Expected the shared-life Lossa duet");
                    test.assertTrue(boss.hurt(strike, 30) && boss.getHealth() < 840
                            && boss.getHealth() == companion.getHealth(), "Duet damage did not propagate");
                    // Cross the first threshold in small steps so the hit cannot consume the entire ward.
                    for (int hit = 0; hit < 48 && boss.getHealth() > 630; hit++) {
                        boss.invulnerableTime = 0;
                        test.assertTrue(boss.hurt(strike, 16), "Duet stopped accepting damage");
                    }
                    test.assertTrue(boss.getHealth() == 630 && companion.getHealth() == 630
                            && boss.ward() > 0 && companion.ward() == boss.ward(), "Missing shared first ward");
                    boss.invulnerableTime = 0;
                    boss.hurt(strike, 12);
                    test.assertTrue(boss.ward() > 0 && boss.marked() == boss.duoSlot(), "Ward not marked");
                    float remaining = boss.ward();
                    var saved = boss.saveWithoutId(new CompoundTag());
                    var savedPartner = companion.saveWithoutId(new CompoundTag());
                    boss.discard();
                    companion.discard();
                    if (!site.arenaLoaded(level)) {
                        LossaTrials.CACHE.get().tick(level.getBlockState(site.cache), level, site.cache, level.random);
                        test.assertTrue(LossaTrials.guarded(level, center), "Partial load unlocked the cache");
                    }
                    companion = restore(test, level, site, savedPartner);
                    if (!site.arenaLoaded(level)) {
                        for (int tick = 0; tick <= 100; tick++) companion.customServerAiStep();
                        test.assertTrue(companion.isAlive(), "Slow partner load discarded the marked pair");
                    }
                    test.assertFalse(companion.hurt(strike, 12), "Solo reload broke the ward");
                    boss = restore(test, level, site, saved);
                    test.assertTrue(boss.ward() == remaining && companion.ward() == remaining
                            && boss.marked() == boss.duoSlot() && companion.marked() == boss.duoSlot()
                            && !site.start(level), "Reload lost the mark or allowed a duplicate trial");
                    companion.hurt(strike, 12);
                    test.assertTrue(boss.ward() == 0 && companion.ward() == 0 && boss.getHealth() == 462
                            && companion.getHealth() == 462, "Switching targets failed to break the ward");
                    test.assertTrue(LossaTrials.guarded(level, center) && level.getBlockState(site.cache).getValue(RainCache.STAGE)
                            == (round == 0 ? 0 : 2), "Breaking the ward advanced the cache");
                    test.assertTrue(level.getEntitiesOfClass(ItemEntity.class, area,
                            item -> item.getItem().is(drop.asItem())).isEmpty(), "Ward break dropped loot");
                    companion.invulnerableTime = 0;
                    companion.hurt(strike, 1000);
                    test.assertTrue(boss.getHealth() == 294 && companion.getHealth() == 294 && boss.ward() > 0,
                            "Heavy hit skipped second exchange");
                    boss.invulnerableTime = 0;
                    boss.hurt(strike, 12);
                    companion.invulnerableTime = 0;
                    companion.hurt(strike, 12);
                    test.assertTrue(boss.ward() == 0 && boss.getHealth() == 126 && companion.getHealth() == 126,
                            "Missing second counter payout");
                    companion.invulnerableTime = 0;
                    test.assertTrue(companion.hurt(strike, 1000) && companion.isDeadOrDying()
                            && boss.isDeadOrDying() && !site.occupied(level), "Shared defeat failed for " + site);
                } else if (round == 0) {
                    test.assertTrue(boss.hurt(strike, 1000) && boss.isDeadOrDying(),
                            "Underwater player could not defeat " + site);
                }
                if (round == 0) {
                    test.assertTrue(diver.getInventory().countItem(LossaSeals.relic(site)) == 1
                            && FieldJournal.discoveries(diver).contains(LossaSeals.mark(site)),
                            "Missing participant's personal reward for " + site);
                    LossaTrials.victory(boss, strike);
                    test.assertTrue(diver.getInventory().countItem(LossaSeals.relic(site)) == 1,
                            "Repeated victory callback gave a second reward");
                }
                if (site.duo()) {
                    var pairLoot = level.getEntitiesOfClass(ItemEntity.class, area,
                            item -> item.getItem().is(drop.asItem()));
                    test.assertTrue(pairLoot.stream().mapToInt(item -> item.getItem().getCount()).sum() == 2,
                            "Incorrect linked player kill drop for " + site + " on round " + round);
                    pairLoot.forEach(ItemEntity::discard);
                } else {
                    var loot = level.getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(2),
                            item -> item.getItem().is(drop.asItem()));
                    test.assertTrue(loot.size() == 1 && loot.getFirst().getItem().getCount() == 1,
                            "Incorrect player kill drop for " + site + " on round " + round);
                    loot.getFirst().discard();
                }
                level.getEntitiesOfClass(LossaGuardian.class, area).stream()
                        .filter(site::matches).forEach(LossaGuardian::discard);
                diver.setPos(site.cache.above().getCenter());
                var unlocked = level.getBlockState(site.cache);
                test.assertTrue(!unlocked.getValue(LossaCache.ACTIVE) && !LossaTrials.guarded(level, center)
                        && unlocked.getValue(RainCache.STAGE) == (round == 0 ? 1 : 2), "Victory state " + site);
                if (round == 0) {
                    reloadCache(test, level, site);
                    test.assertFalse(site.start(level), "Reactivation overwrote pending loot " + site);
                    claimOnce(test, level, site.cache, reward);
                    reloadCache(test, level, site);
                }
                assertEmpty(test, level, site.cache);
                if (site == LossaTrials.MARLIN && round == 0) {
                    var late = diver(level, site.cache);
                    late.baseTick();
                    late.baseTick();
                    interact(level, site.cache, late);
                    LossaSeals.tick(late);
                    test.assertTrue(late.getDeltaMovement().y >= .35 && late.getInventory().isEmpty()
                            && LossaSeals.count(FieldJournal.discoveries(late)) == 0, "Public lift, private rewards");
                    late.setShiftKeyDown(true);
                    late.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    LossaSeals.tick(late);
                    late.setShiftKeyDown(false);
                    LossaSeals.tick(late);
                    test.assertTrue(late.getDeltaMovement().y == 0, "Sneaking failed to leave the current");
                }
            }
        } finally {
            level.getEntitiesOfClass(LossaGuardian.class, area).forEach(LossaGuardian::discard);
            level.setBlockAndUpdate(site.cache, original);
            if (forced) level.setChunkForced(cx, cz, false);
        }
    }

    private static LossaGuardian restore(GameTestHelper test, ServerLevel level, LossaTrials site, CompoundTag saved) {
        var boss = site.type().create(level);
        boss.load(saved);
        test.assertTrue(level.addFreshEntity(boss), "Failed to restore " + site);
        return boss;
    }

    private static void reloadCache(GameTestHelper test, ServerLevel level, LossaTrials site) {
        var state = level.getBlockState(site.cache);
        var restored = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), NbtUtils.writeBlockState(state));
        test.assertTrue(restored == state, "Cache state lost on reload " + site);
        LossaTrials.CACHE.get().tick(restored, level, site.cache, level.random);
        test.assertTrue(level.getBlockState(site.cache) == state, "Stale tick changed reward " + site);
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

    private static void checkTideLanes(GameTestHelper test, ServerLevel level, LossaGuardian boss) {
        var tide = ((LossaGuardCombat)boss.behavior).tide;
        int initial = boss.sluice();
        int checked = 0;
        do {
            boss.begin(LossaGuardian.Move.TIDECALL);
            var gate = tide.gate();
            var core = tide.coreCenter(1);
            var shelter = tide.flow().scale(3);
            var cover = tide.origin(1).add(shelter);
            test.assertTrue(level.isWaterAt(BlockPos.containing(gate)) && level.isWaterAt(BlockPos.containing(core))
                    && level.isWaterAt(BlockPos.containing(cover)) && tide.sheltered(shelter),
                    "Dry sluice, core or shelter at " + gate);
            var flow = level.clip(new ClipContext(gate, tide.shield(1),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
            var strike = level.clip(new ClipContext(cover, core,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
            test.assertTrue(flow.getType() == HitResult.Type.MISS && strike.getType() == HitResult.Type.MISS,
                    "Blocked current or dorsal core at " + gate);
            boss.begin(LossaGuardian.Move.SWIM);
            checked++;
        } while (boss.sluice() != initial && checked < 3);
        test.assertTrue(checked == 3 && boss.sluice() == initial, "Expected three distinct sluice directions");
    }

    private static void verifyAscent(GameTestHelper test, ServerLevel level, LossaTrials site) {
        var pos = site.cache;
        var original = level.getBlockState(pos);
        try {
            level.setBlockAndUpdate(pos, original.setValue(RainCache.STAGE, 2).setValue(LossaCache.ACTIVE, false));
            var swimmer = diver(level, pos);
            swimmer.baseTick();
            swimmer.baseTick();
            interact(level, pos, swimmer);
            int steps = 0;
            while (steps < 240 && swimmer.getEyeY() < Lossa.SEA) {
                LossaSeals.tick(swimmer);
                swimmer.move(net.minecraft.world.entity.MoverType.SELF, swimmer.getDeltaMovement());
                swimmer.setDeltaMovement(swimmer.getDeltaMovement().scale(.8).add(0, -.02, 0));
                swimmer.baseTick();
                steps++;
            }
            test.assertTrue(swimmer.getEyeY() >= Lossa.SEA && swimmer.getInventory().isEmpty(),
                    "Blocked ascent " + site + " at " + swimmer.position());
            System.out.println("ASCENT " + site + " steps=" + steps);
        } finally {
            level.setBlockAndUpdate(pos, original);
        }
    }

    private static FakePlayer diver(ServerLevel level, BlockPos pos) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "LossaSurvey"));
        player.setPos(pos.above().getCenter());
        return player;
    }

    private static void lockedFinale(GameTestHelper test, ServerLevel level) {
        var site = LossaTrials.MARLIN;
        var state = level.getBlockState(site.cache);
        var player = diver(level, site.cache);
        player.setItemInHand(InteractionHand.MAIN_HAND, Pyrion.TOTEM.get().getDefaultInstance());
        interact(level, site.cache, player);
        test.assertTrue(!LossaSeals.visit(level).duetReady() && !site.occupied(level)
                && state == level.getBlockState(site.cache) && player.isHolding(Pyrion.TOTEM.get()),
                "Starting the locked finale changed the arena or consumed the totem");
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
