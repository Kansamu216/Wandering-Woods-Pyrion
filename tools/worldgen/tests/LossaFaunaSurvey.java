package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaFaunaSurvey {
    @GameTest(template = "kiln_test")
    public static void shelfAndTrench(GameTestHelper test) {
        var cuttle = WoodlandFauna.VEIL_CUTTLE.get().create(test.getLevel());
        var hunter = WoodlandFauna.TRENCHJAW.get().create(test.getLevel());
        test.assertTrue(cuttle != null && !(cuttle instanceof Enemy), "Missing neutral cuttle");
        test.assertTrue(hunter != null && hunter.shouldDespawnInPeaceful(), "Persistent peaceful trenchjaw");
        BlockPos origin = new BlockPos(Lossa.X, 0, Lossa.Z);
        for (var pos : List.of(origin.offset(8, -23, 54), origin.offset(-8, -23, 70))) {
            test.assertTrue(LossaFauna.Trenchjaw.huntingGround(pos, Difficulty.NORMAL), "Lost trench ledge " + pos);
            test.assertFalse(LossaFauna.Trenchjaw.huntingGround(pos, Difficulty.PEACEFUL), "Peaceful hunt");
            test.assertFalse(LossaFauna.Trenchjaw.huntingGround(pos.atY(-11), Difficulty.HARD), "Shallow hunt");
        }
        for (var pos : List.of(origin.offset(10, 58, -91), origin.offset(-6, 45, -44),
                origin.offset(23, 35, -20), origin.offset(-29, -3, 22),
                origin.offset(5, -25, 19), origin.offset(-6, -25, 37), origin.offset(-8, -23, 86))) {
            test.assertFalse(LossaFauna.Trenchjaw.huntingGround(pos, Difficulty.HARD), "Unsafe route " + pos);
        }
        test.succeed();
    }
}
