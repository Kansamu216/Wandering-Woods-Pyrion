package dev.kansamu.pyrion;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Each test batch reuses the same arenas after the preceding pair have cleaned up. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WaterControlsGameTest {
    @GameTest(template = "root_walk_test", batch = "water_circle", timeoutTicks = 9700)
    public static void guardCircle(GameTestHelper test) {
        DynamicFightSurvey.control(test, LossaTrials.GUARD, DynamicFightSurvey.Strategy.CIRCLE);
    }

    @GameTest(template = "root_walk_test", batch = "water_circle", timeoutTicks = 9700)
    public static void eelCircle(GameTestHelper test) {
        DynamicFightSurvey.control(test, LossaTrials.EEL, DynamicFightSurvey.Strategy.CIRCLE);
    }

    @GameTest(template = "root_walk_test", batch = "water_brace", timeoutTicks = 9700)
    public static void guardBrace(GameTestHelper test) {
        DynamicFightSurvey.control(test, LossaTrials.GUARD, DynamicFightSurvey.Strategy.BRACE);
    }

    @GameTest(template = "root_walk_test", batch = "water_miss", timeoutTicks = 9700)
    public static void guardMiss(GameTestHelper test) {
        DynamicFightSurvey.control(test, LossaTrials.GUARD, DynamicFightSurvey.Strategy.MISS);
    }

    @GameTest(template = "root_walk_test", batch = "water_miss", timeoutTicks = 9700)
    public static void eelMiss(GameTestHelper test) {
        DynamicFightSurvey.control(test, LossaTrials.EEL, DynamicFightSurvey.Strategy.MISS);
    }

    @GameTest(template = "root_walk_test", batch = "water_chase", timeoutTicks = 9700)
    public static void guardChase(GameTestHelper test) {
        DynamicFightSurvey.control(test, LossaTrials.GUARD, DynamicFightSurvey.Strategy.CHASE);
    }

    @GameTest(template = "root_walk_test", batch = "water_chase", timeoutTicks = 9700)
    public static void eelChase(GameTestHelper test) {
        DynamicFightSurvey.control(test, LossaTrials.EEL, DynamicFightSurvey.Strategy.CHASE);
    }
}
