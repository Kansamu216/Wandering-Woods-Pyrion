package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ForestCompanionGameTest {
    @GameTest(template = "root_walk_test")
    public static void doeLeavesBerriesAloneOutsideWoods(GameTestHelper test) {
        var doe = WoodlandFauna.DOE.get().create(test.getLevel());
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SWEET_BERRIES));
        test.assertTrue(!doe.interact(player, InteractionHand.MAIN_HAND).consumesAction()
                && player.getMainHandItem().getCount() == 1, "Doe took a berry outside the woods");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void gliderBrakesAndFoldsOnLanding(GameTestHelper test) {
        var branch = new BlockPos(8, 3, 8);
        test.setBlock(branch, WorkshopTrees.CLOUDCROWN.log.get());
        for (int i = 1; i <= 6; i++) test.setBlock(branch.above(i), Blocks.AIR);
        var glider = WoodlandFauna.GLIDER.get().create(test.getLevel());
        glider.removeAllGoals(goal -> goal instanceof RandomStrollGoal);
        glider.setPos(Vec3.atBottomCenterOf(test.absolutePos(branch.above(6))));
        var health = glider.getHealth();
        glider.setDeltaMovement(0, -1, 0);
        glider.tick();
        test.assertTrue(glider.spread() && glider.getDeltaMovement().y < 0 && glider.getDeltaMovement().y >= -.17,
                "Falling glider failed to spread and brake");
        for (int tick = 0; tick < 40 && !glider.onGround(); tick++) glider.tick();
        test.assertTrue(glider.onGround() && glider.blockPosition().equals(test.absolutePos(branch.above()))
                && !glider.spread() && glider.getHealth() == health, "Glider failed to land safely and fold");
        test.succeed();
    }
}
