package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.entity.ForgeGolemEntity;
import dev.kansamu.pyrion.forge.entity.LossaEelEntity;
import dev.kansamu.pyrion.forge.entity.LossaGuardianEntity;
import dev.kansamu.pyrion.forge.entity.LossaMarlinEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Runtime parity checks for the real Forge boss encounter controller. */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeCombatParityGameTests {
    private PyrionForgeCombatParityGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_combat_parity")
    public static void registeredBossesUseDistinctMainlineProfiles(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        List<PyrionBossEntity> bosses = List.of(
                spawn(test, level, PyrionForgeEntityRegistries.CROWN_STAG.create(level), center, 0),
                spawn(test, level, PyrionForgeEntityRegistries.FORGE_GOLEM.create(level), center, 6),
                spawn(test, level, PyrionForgeEntityRegistries.LOSSA_EEL.create(level), center, 12),
                spawn(test, level, PyrionForgeEntityRegistries.LOSSA_MARLIN.create(level), center, 18),
                spawn(test, level, PyrionForgeEntityRegistries.LOSSA_GUARDIAN.create(level), center, 24));
        BossCombatController.Kind[] kinds = {
                BossCombatController.Kind.STAG,
                BossCombatController.Kind.GOLEM,
                BossCombatController.Kind.EEL,
                BossCombatController.Kind.MARLIN,
                BossCombatController.Kind.GUARDIAN
        };
        double[] health = {320, 555, 800, 650, 800};
        for (int i = 0; i < bosses.size(); i++) {
            test.assertTrue(bosses.get(i).combatController().kind() == kinds[i],
                    "boss profile was mapped to the wrong mainline encounter");
            test.assertTrue(Math.abs(bosses.get(i).getMaxHealth() - health[i]) < .01,
                    "boss health profile was reduced to the old placeholder value");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_combat_parity", timeoutTicks = 90)
    public static void stagUsesARealSinglePlayerBreakWindow(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        CrownStagEntity boss = spawn(test, level, PyrionForgeEntityRegistries.CROWN_STAG.create(level), center, 0);
        Player player = test.makeMockPlayer();
        player.setPos(center.getCenter().add(2, 0, 0));
        boss.setTarget(player);
        boss.combatController().forceMoveForTest(BossCombatController.Move.STAG_RENEW);
        AtomicInteger ticks = new AtomicInteger();
        test.onEachTick(() -> {
            int tick = ticks.getAndIncrement();
            if (tick == 4 || tick == 14 || tick == 24) {
                boss.hurt(level.damageSources().playerAttack(player), 8.0F);
            }
            if (tick == 8) {
                test.assertTrue(boss.combatController().mechanismProgress() >= 1,
                        "the first player counter was not recorded");
            }
            if (tick >= 30) {
                test.assertTrue(boss.combatController().isExposed(),
                        "one player could not complete the authored break sequence");
                test.assertTrue(boss.getHealth() > boss.getMaxHealth() * .35F,
                        "break window dealt damage by bypassing the phase rules");
                test.succeed();
            }
        });
    }

    @GameTest(template = "empty", batch = "pyrion_combat_parity", timeoutTicks = 100)
    public static void eelKeepsItsFullChargeBeforeShock(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        LossaEelEntity eel = spawn(test, level, PyrionForgeEntityRegistries.LOSSA_EEL.create(level), center, 0);
        Player player = test.makeMockPlayer();
        player.setPos(center.getCenter().add(4, 0, 0));
        eel.setTarget(player);
        eel.combatController().forceMoveForTest(BossCombatController.Move.EEL_CHARGE);
        AtomicInteger ticks = new AtomicInteger();
        test.onEachTick(() -> {
            int tick = ticks.getAndIncrement();
            if (tick == 30) {
                test.assertTrue(eel.combatController().move() == BossCombatController.Move.EEL_CHARGE,
                        "eel charge ended before its counter channel completed");
            }
            if (tick >= 66) {
                test.assertTrue(eel.combatController().move() == BossCombatController.Move.EEL_SHOCK
                                || eel.combatController().move() == BossCombatController.Move.EEL_RECOVER,
                        "eel charge never transitioned into its discharge sequence");
                test.succeed();
            }
        });
    }

    @GameTest(template = "empty", batch = "pyrion_combat_parity", timeoutTicks = 90)
    public static void stagDealsBaselineCombatDamage(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        CrownStagEntity boss = spawn(test, level, PyrionForgeEntityRegistries.CROWN_STAG.create(level), center, 0);
        Player player = test.makeMockPlayer();
        player.setPos(center.getCenter().add(2, 0, 0));
        boss.setTarget(player);
        AtomicInteger ticks = new AtomicInteger();
        test.onEachTick(() -> {
            if (ticks.getAndIncrement() >= 70) {
                test.assertTrue(player.getHealth() < player.getMaxHealth(),
                        "the authored stag attack windows never reached the player");
                test.succeed();
            }
        });
    }
    @GameTest(template = "empty", batch = "pyrion_combat_parity", timeoutTicks = 80)
    public static void bossCannotBeDamagedFromOutsideItsArena(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        PyrionBossEntity[] bosses = {
                spawn(test, level, PyrionForgeEntityRegistries.CROWN_STAG.create(level), center, 0),
                spawn(test, level, PyrionForgeEntityRegistries.FORGE_GOLEM.create(level), center, 6),
                spawn(test, level, PyrionForgeEntityRegistries.LOSSA_EEL.create(level), center, 12),
                spawn(test, level, PyrionForgeEntityRegistries.LOSSA_MARLIN.create(level), center, 18),
                spawn(test, level, PyrionForgeEntityRegistries.LOSSA_GUARDIAN.create(level), center, 24)
        };
        Player player = test.makeMockPlayer();
        player.setPos(center.getCenter().add(100, 0, 0));
        for (PyrionBossEntity boss : bosses) {
            float before = boss.getHealth();
            test.assertFalse(boss.hurt(level.damageSources().playerAttack(player), 20),
                    "an outside player damaged " + boss.getClass().getSimpleName());
            test.assertTrue(boss.getHealth() == before,
                    "outside damage changed " + boss.getClass().getSimpleName() + " health");
        }
        test.succeed();
    }

    private static <T extends PyrionBossEntity> T spawn(
            GameTestHelper test, ServerLevel level, T boss, BlockPos center, int xOffset) {
        test.assertTrue(boss != null, "boss entity could not be constructed");
        boss.setPos(center.getX() + xOffset + .5, center.getY() + 1, center.getZ() + .5);
        boss.setArena(center.offset(xOffset, 0, 0), 12, center.getY() - 4, center.getY() + 12);
        level.addFreshEntity(boss);
        return boss;
    }
}
