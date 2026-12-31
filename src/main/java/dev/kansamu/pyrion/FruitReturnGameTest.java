package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class FruitReturnGameTest {
    private static BlockHitResult hangFruit(GameTestHelper test, int stage) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(pos.above(), WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState());
        level.setBlockAndUpdate(pos, Pyrion.DRIFTFRUIT.get().defaultBlockState().setValue(Driftfruit.STAGE, stage));
        return new BlockHitResult(pos.getCenter(), Direction.DOWN, pos, false);
    }

    @GameTest(template = "root_walk_test")
    public static void lastCutKeepsFruitInFullPack(GameTestHelper test) {
        var level = test.getLevel();
        var hit = hangFruit(test, Driftfruit.FOLDED);
        var pos = hit.getBlockPos();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.below(2).getCenter());
        var pack = player.getInventory();
        for (int i = 0; i < pack.items.size(); i++) pack.setItem(i, new ItemStack(Items.STONE, 64));
        var shears = new ItemStack(Items.SHEARS);
        shears.setDamageValue(shears.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, shears);

        level.getBlockState(pos).useItemOn(shears, level, player, InteractionHand.MAIN_HAND, hit);
        var fruit = Pyrion.DRIFTFRUIT.get().asItem();
        test.assertTrue(shears.isEmpty() && player.getMainHandItem().is(fruit) && pack.countItem(fruit) == 1,
                "Last cut did not put the cluster in the broken shears' slot");
        test.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3),
                drop -> drop.getItem().is(fruit)).isEmpty(), "Last cut dropped fruit over the edge");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void fullPackCutStaysOnLedge(GameTestHelper test) {
        var level = test.getLevel();
        var hit = hangFruit(test, Driftfruit.OPEN);
        var pos = hit.getBlockPos();
        var ledge = pos.below(2);
        level.setBlockAndUpdate(ledge, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(ledge.south(), Blocks.AIR.defaultBlockState());
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        // Only the back of the player's footprint is still over the stone.
        player.setPos(ledge.getX() + .5, ledge.getY() + 1, ledge.getZ() + 1.2);
        var pack = player.getInventory();
        for (int i = 0; i < pack.items.size(); i++) pack.setItem(i, new ItemStack(Items.STONE, 64));
        var shears = new ItemStack(Items.SHEARS);
        player.setItemInHand(InteractionHand.MAIN_HAND, shears);

        level.getBlockState(pos).useItemOn(shears, level, player, InteractionHand.MAIN_HAND, hit);
        var fruit = Pyrion.DRIFTFRUIT.get().asItem();
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), d -> d.getItem().is(fruit));
        test.assertTrue(shears.getDamageValue() == 1 && level.getBlockState(pos).getValue(Driftfruit.STAGE) == Driftfruit.STEM
                        && pack.countItem(fruit) == 0 && drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
                "Full pack must leave one cluster and charge one cut");
        var drop = drops.getFirst();
        var start = drop.position();
        test.assertTrue(drop.getOwner() == player && player.getUUID().equals(drop.getTarget()) && drop.hasPickUpDelay(),
                "Fruit lost its harvester or pickup delay");
        test.assertTrue(drop.blockPosition().equals(ledge.above()) && start.y == player.getY()
                        && player.getBoundingBox().contains(start) && drop.getDeltaMovement().lengthSqr() == 0,
                "Fruit was thrown past the supported part of the player's feet");
        test.runAfterDelay(6, () -> {
            test.assertTrue(drop.isAlive() && drop.position().distanceToSqr(start) < 1.0E-8,
                    "Fruit moved off the ledge after landing");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test")
    public static void staleCutCannotClaimAnotherPlayersHarvest(GameTestHelper test) {
        var level = test.getLevel();
        var hit = hangFruit(test, Driftfruit.OPEN);
        var pos = hit.getBlockPos();
        var ripe = level.getBlockState(pos);
        var first = test.makeMockPlayer(GameType.SURVIVAL);
        var second = test.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        first.setItemInHand(hand, new ItemStack(Items.SHEARS));
        second.setItemInHand(hand, new ItemStack(Items.SHEARS));

        var cut = ripe.useItemOn(first.getMainHandItem(), level, first, hand, hit);
        var stale = ripe.useItemOn(second.getMainHandItem(), level, second, hand, hit);
        var fruit = Pyrion.DRIFTFRUIT.get().asItem();
        test.assertTrue(cut.consumesAction() && first.getMainHandItem().getDamageValue() == 1
                && first.getInventory().countItem(fruit) == 1, "First cut did not yield exactly one fruit");
        test.assertTrue(stale == ItemInteractionResult.FAIL && second.getMainHandItem().getDamageValue() == 0
                && second.getInventory().countItem(fruit) == 0, "Stale cut succeeded or charged the second player");
        test.assertTrue(level.getBlockState(pos) == ripe.setValue(Driftfruit.STAGE, Driftfruit.STEM),
                "Contested harvest lost the living stem");
        test.succeed();
    }
}
