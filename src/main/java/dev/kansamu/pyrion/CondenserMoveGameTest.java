package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CondenserMoveGameTest {
    private static SailRotor place(GameTestHelper test, BlockPos root, ItemStack stack) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(root.getX() + .5, root.getY(), root.getZ() - 2, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(root.getBottomCenter(), Direction.UP, root.below(), false);
        var result = stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        test.assertTrue(result.consumesAction() && stack.isEmpty(), "Expected one condenser placement");
        return (SailRotor) test.getLevel().getBlockEntity(root);
    }

    private static ItemStack harvest(GameTestHelper test, SailRotor still, int cell, boolean survival) {
        var level = test.getLevel();
        var root = still.getBlockPos();
        var front = still.getBlockState().getValue(SailHub.FRONT);
        var pos = CondenserBlock.location(root, front, cell);
        var state = level.getBlockState(pos);
        var entity = level.getBlockEntity(pos);
        int before = still.output.getFluidAmount();
        var preview = Block.getDrops(state, level, pos, entity);
        test.assertTrue(preview.size() == 1 && still.output.getFluidAmount() == before, "Destructive loot preview");
        if (survival) {
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StillTest"));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            test.assertTrue(player.gameMode.destroyBlock(pos), "Survival break failed at cell " + cell);
        } else {
            test.assertTrue(level.destroyBlock(pos, true), "Automated break failed");
        }
        for (int i = 1; i <= 12; i++) {
            test.assertTrue(level.isEmptyBlock(CondenserBlock.location(root, front, i)), "Orphan cell " + i);
        }
        test.assertTrue(Block.getDrops(state, level, pos, entity).isEmpty()
                && still.output.drain(4000, FluidAction.EXECUTE).isEmpty(), "Detached condenser yielded twice");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(4));
        test.assertTrue(drops.size() == 1, "Expected one drop at cell " + cell);
        var stack = drops.getFirst().getItem().copy();
        drops.getFirst().discard();
        test.assertTrue(stack.is(Pyrion.STILL.get().asItem()) && stack.getCount() == 1
                && ItemStack.matches(stack, preview.getFirst()), "Incorrect condenser drop");
        return stack;
    }

    @GameTest(template = "root_walk_test")
    public static void condenserKeepsOneChargeAcrossFootAndShell(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(6, 3, 6));
        level.setBlockAndUpdate(root.below(), Blocks.STONE.defaultBlockState());
        var still = place(test, root, new ItemStack(Pyrion.STILL.get()));
        still.output.setFluid(new FluidStack(Pyrion.SOURCE.get(), 375));
        still.loadWithComponents(still.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        for (int cell : new int[] {1, 12, 4}) {
            var old = still;
            still = place(test, root, harvest(test, old, cell, cell != 4));
            test.assertTrue(still.output.getFluidAmount() == 375, "Lost charge at cell " + cell);
            test.assertTrue(Block.getDrops(level.getBlockState(root), level, root, old).isEmpty(),
                    "Old controller claimed the replacement");
        }
        test.assertTrue(still.output.drain(4000, FluidAction.EXECUTE).getAmount() == 375
                && still.output.drain(1, FluidAction.EXECUTE).isEmpty(), "Recovered charge was not unique");
        var empty = harvest(test, still, 6, true);
        test.assertTrue(!empty.has(DataComponents.BLOCK_ENTITY_DATA), "Empty condenser kept a payload");
        test.succeed();
    }
}
