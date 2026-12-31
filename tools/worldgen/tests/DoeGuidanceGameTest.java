package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class DoeGuidanceGameTest {
    @GameTest(template = "root_walk_test")
    public static void doeHandsOffAfterGuidance(GameTestHelper test) {
        var woods = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        test.assertTrue(woods != null, "Missing Wandering Woods dimension");
        var doe = WoodlandFauna.DOE.get().create(woods);
        var first = new FakePlayer(woods, new GameProfile(UUID.randomUUID(), "FirstFeeder"));
        var next = new FakePlayer(woods, new GameProfile(UUID.randomUUID(), "NextFeeder"));
        var hand = InteractionHand.MAIN_HAND;
        doe.setPos(CrownStone.SITE.above().getBottomCenter());
        first.setPos(doe.position().add(1, 0, 0));
        first.setItemInHand(hand, new ItemStack(Items.SWEET_BERRIES));
        test.assertTrue(!doe.interact(first, hand).consumesAction() && first.getMainHandItem().getCount() == 1,
                "Doe spent a berry directly over the stone without a horizontal bearing");

        doe.setPos(doe.position().add(12, 0, 0));
        first.setPos(doe.position().add(1, 0, 0));
        next.setPos(doe.position().add(2, 0, 0));
        next.setItemInHand(hand, new ItemStack(Items.SWEET_BERRIES, 2));
        try {
            woods.addNewPlayer(first);
            woods.addNewPlayer(next);
            doe.goalSelector.tick();
            test.assertTrue(tempted(doe) && doe.getLookControl().getWantedX() == first.getX(),
                    "Doe did not follow the nearest berry holder before feeding");
            test.assertTrue(doe.interact(first, hand).consumesAction() && first.getMainHandItem().isEmpty(),
                    "First feeding failed");
            test.assertTrue(!doe.interact(next, hand).consumesAction() && next.getMainHandItem().getCount() == 2,
                    "Second player took over on the same tick");
            next.setPos(doe.position().add(5, 0, 0));
            for (int tick = 1; tick <= 120; tick++) {
                if (tick % 2 == 1) doe.goalSelector.tick();
                doe.customServerAiStep();
                doe.getLookControl().tick();
                test.assertTrue(!tempted(doe) && doe.getNavigation().isDone(),
                        "Berry holder interrupted guidance on tick " + tick);
                if (tick >= 24) {
                    test.assertTrue(Vec3.directionFromRotation(0, doe.getYHeadRot()).x < -.999,
                            "Doe turned away from the stone on tick " + tick);
                }
                if (tick == 119) {
                    next.setPos(doe.position().add(2, 0, 0));
                    test.assertTrue(!doe.interact(next, hand).consumesAction() && next.getMainHandItem().getCount() == 2,
                            "Second player shortened the guidance cooldown");
                }
            }
            doe.goalSelector.tick();
            test.assertTrue(tempted(doe) && doe.getLookControl().getWantedX() == next.getX(),
                    "Doe failed to resume following the remaining berry holder");
            test.assertTrue(doe.interact(next, hand).consumesAction() && next.getMainHandItem().getCount() == 1,
                    "Second player could not start the next guidance with one berry");
        } finally {
            woods.removePlayerImmediately(next, Entity.RemovalReason.DISCARDED);
            woods.removePlayerImmediately(first, Entity.RemovalReason.DISCARDED);
        }
        test.succeed();
    }

    private static boolean tempted(ForestGrazer doe) {
        return doe.goalSelector.getAvailableGoals().stream()
                .anyMatch(goal -> goal.isRunning() && goal.getGoal() instanceof TemptGoal);
    }

    @GameTest(template = "root_walk_test")
    public static void doeTrailEndsAtStoneOrObstacle(GameTestHelper test) {
        var level = test.getLevel();
        var origin = new BlockPos(3, 4, 5);
        for (int x = 0; x <= 7; x++) {
            test.setBlock(origin.east(x), Blocks.AIR);
            test.setBlock(origin.east(x).above(), Blocks.AIR);
        }
        var start = test.absolutePos(origin).getCenter();
        var step = test.absolutePos(origin.east()).getCenter().subtract(start).scale(.52).add(0, .1, 0);
        test.assertTrue(ForestGrazer.guideSteps(level, start, step, 20) == 12, "Open trail was shortened");
        test.assertTrue(ForestGrazer.guideSteps(level, start, step, 2) == 3, "Trail overshot the stone");
        test.setBlock(origin.east(3), Blocks.STONE);
        test.assertTrue(ForestGrazer.guideSteps(level, start, step, 20) == 4, "Trail crossed solid terrain");
        test.succeed();
    }
}
