package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.combat.LossaDuoEncounter;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.forge.reward.BossRewardBridge;
import dev.kansamu.pyrion.forge.starter.SurvivalProgressionRuntime;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeBossKillRegressionGameTests {
    private static final String BATCH = "pyrion_boss_kill_regression";
    private static final String DUO = "lossa_duo_clear";

    private PyrionForgeBossKillRegressionGameTests() {}

    @GameTest(template = "empty", batch = BATCH)
    public static void soloBossPlayerHitsReachDeathAndDrops(GameTestHelper test) {
        solo(test, PyrionForgeEntityRegistries.CROWN_STAG, "crown_stag_clear",
                PyrionForgeExtendedRegistries.STAG_TROPHY.get().asItem());
        solo(test, PyrionForgeEntityRegistries.FORGE_GOLEM, "forge_golem_clear",
                PyrionForgeRegistries.GOLEM_CORE.get());
        solo(test, PyrionForgeEntityRegistries.LOSSA_EEL, "deep_trench_eel_clear",
                PyrionForgeRegistries.STORM_BARB.get());
        solo(test, PyrionForgeEntityRegistries.LOSSA_GUARDIAN, null, null);
        solo(test, PyrionForgeEntityRegistries.LOSSA_MARLIN, null, null);
        test.succeed();
    }

    private static void solo(GameTestHelper test, EntityType<? extends PyrionBossEntity> type,
                             String flag, Item reward) {
        Player player = attacker(test);
        var boss = spawn(test, type, 0);
        try {
            LossaDuoEncounter.tick(boss);
            fight(test, boss, player);
            test.assertTrue(boss.isDeadOrDying() && !boss.duoDown() && !boss.duoComplete(),
                    type + " did not die as a solo boss");
            if (flag != null) checkReward(test, player, flag, reward);
            checkNoCrest(test, player);
        } finally {
            boss.discard();
        }
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pairedMarlinsDieByPlayerHitAndGrantOneCrest(GameTestHelper test) {
        Player player = attacker(test);
        var first = spawn(test, PyrionForgeEntityRegistries.LOSSA_MARLIN, -1);
        var second = spawn(test, PyrionForgeEntityRegistries.LOSSA_MARLIN, 1);
        try {
            LossaDuoEncounter.tick(first);
            fight(test, first, player);
            test.assertTrue(first.isAlive() && first.duoDown() && first.getHealth() == 1
                    && second.combatController().enraged()
                    && first.duoDeadline() == test.getLevel().getGameTime() + 300
                    && second.duoDeadline() == first.duoDeadline(), "Missing shared marlin window");
            test.assertFalse(hit(first, player, 1000), "Locked marlin took another hit");
            checkNoCrest(test, player);
            fight(test, second, player);
            checkVictory(test, first, second, player);
        } finally {
            first.discard();
            second.discard();
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void missingMarlinCannotBeBypassedAndDoubleLockRecovers(GameTestHelper test) {
        Player player = attacker(test);
        var first = spawn(test, PyrionForgeEntityRegistries.LOSSA_MARLIN, -1);
        var second = PyrionForgeEntityRegistries.LOSSA_MARLIN.create(test.getLevel());
        test.assertTrue(second != null, "Could not create companion");
        try {
            first.setDuoPartner(second.getUUID());
            second.setDuoPartner(first.getUUID());
            LossaDuoEncounter.tick(first);
            test.assertFalse(hit(first, player, 1000), "Missing companion allowed solo damage");
            test.assertTrue(first.isAlive() && first.getHealth() == first.getMaxHealth()
                    && second.getUUID().equals(first.duoPartner()), "Lost pair during chunk load");
            var center = first.arenaCenter();
            second.setPos(center.getCenter().add(1, 0, 0));
            second.setArena(center, 12, center.getY() - 4, center.getY() + 12);
            test.assertTrue(test.getLevel().addFreshEntity(second), "Companion did not reload");
            for (var boss : java.util.List.of(first, second)) {
                boss.setHealth(1);
                boss.setDuoDown(true);
                boss.setDuoDeadline(test.getLevel().getGameTime() + 100);
            }
            LossaDuoEncounter.tick(first);
            test.assertTrue(!first.duoDown() && !second.duoDown()
                    && first.getHealth() == first.getMaxHealth() && second.getHealth() == second.getMaxHealth()
                    && hit(first, player, 20), "Old double lock left the encounter unplayable");
            checkNoCrest(test, player);
        } finally {
            first.discard();
            second.discard();
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void marlinDeadlineRejectsLateHitAndRolesCanReverse(GameTestHelper test) {
        Player player = attacker(test);
        var first = spawn(test, PyrionForgeEntityRegistries.LOSSA_MARLIN, -1);
        var second = spawn(test, PyrionForgeEntityRegistries.LOSSA_MARLIN, 1);
        try {
            first.setDuoPartner(second.getUUID());
            second.setDuoPartner(first.getUUID());
            fight(test, first, player);
            second.setHealth(10);
            second.combatController().tick();
            first.setDuoDeadline(test.getLevel().getGameTime());
            second.setDuoDeadline(first.duoDeadline());
            test.assertFalse(hit(second, player, 1000), "Deadline hit completed an expired round");
            test.assertTrue(!first.duoDown() && first.getHealth() == first.getMaxHealth()
                    && second.getHealth() == 10 && !second.combatController().enraged()
                    && first.duoDeadline() == 0 && second.duoDeadline() == 0, "Invalid timeout recovery");
            checkNoCrest(test, player);
            test.assertTrue(hit(second, player, 1000) && second.duoDown(), "Roles failed to reverse");
            first.setHealth(5);
            test.assertTrue(hit(first, player, 3) && first.getHealth() <= 4 && first.isAlive()
                    && !first.duoDown(), "A nonlethal hit locked both marlins");
            test.assertTrue(hit(first, player, 1000), "The survivor rejected the finishing hit");
            checkVictory(test, first, second, player);
        } finally {
            first.discard();
            second.discard();
        }
        test.succeed();
    }

    // Advance phase thresholds without running the unrelated navigation and attack AI.
    // Only hurt() reduces health. The loop bounds turn a stuck threshold into a failure.
    private static void fight(GameTestHelper test, PyrionBossEntity boss, Player player) {
        for (int i = 0; i < 64 && boss.isAlive() && !boss.duoDown(); i++) {
            float before = boss.getHealth();
            test.assertTrue(hit(boss, player, 1000) && boss.getHealth() < before,
                    boss.getType() + " stalled at " + before + " HP in phase " + boss.combatController().phase());
            if (boss.isAlive() && !boss.duoDown()) {
                boss.setTarget(null);
                boss.combatController().tick();
            }
        }
        test.assertTrue(!boss.isAlive() || boss.duoDown(), boss.getType() + " never reached its last hit");
    }

    private static boolean hit(PyrionBossEntity boss, Player player, float damage) {
        boss.invulnerableTime = 0;
        return boss.hurt(player.level().damageSources().playerAttack(player), damage);
    }

    private static void checkVictory(GameTestHelper test, PyrionBossEntity a, PyrionBossEntity b, Player player) {
        test.assertTrue(a.isDeadOrDying() && b.isDeadOrDying() && a.duoComplete() && b.duoComplete()
                && !a.duoDown() && !b.duoDown(), "Both marlins must die on linked victory");
        checkReward(test, player, DUO, PyrionForgeRegistries.TWIN_CREST.get());
    }

    private static void checkReward(GameTestHelper test, Player player, String flag, Item reward) {
        test.assertTrue(BossRewardBridge.hasCompleted(player, flag)
                && SurvivalProgressionRuntime.hasBoss(player, flag)
                && player.getInventory().countItem(reward) == 1, "Missing or duplicated reward for " + flag);
    }

    private static void checkNoCrest(GameTestHelper test, Player player) {
        test.assertTrue(!BossRewardBridge.hasCompleted(player, DUO)
                && player.getInventory().countItem(PyrionForgeRegistries.TWIN_CREST.get()) == 0,
                "Crest granted without a linked kill");
    }

    private static Player attacker(GameTestHelper test) {
        Player player = test.makeMockPlayer();
        player.setPos(test.absolutePos(new BlockPos(2, 2, 2)).getCenter().add(0, 0, 2));
        return player;
    }

    private static PyrionBossEntity spawn(GameTestHelper test, EntityType<? extends PyrionBossEntity> type, int dx) {
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        var boss = type.create(test.getLevel());
        test.assertTrue(boss != null, "Could not create " + type);
        boss.setPos(center.getCenter().add(dx, 0, 0));
        boss.setArena(center, 12, center.getY() - 4, center.getY() + 12);
        test.assertTrue(test.getLevel().addFreshEntity(boss), "Could not spawn " + type);
        return boss;
    }
}
