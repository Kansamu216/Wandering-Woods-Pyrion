package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;

/** Uses only mined iron and harvested resin for the two woodland ingredients. */
final class ExpeditionSurvey {
    // Four strokes per batch. At 32 RPM the lift advances two units per tick and each fall takes five ticks.
    static final int PLATE_TICKS = 52, FOCUS_TICKS = 60, CORE_TICKS = 132, UPGRADE_TICKS = 92;

    static void crank(GameTestHelper test, BlockPos machine, int tick) {
        if (tick % 4 != 0) return;
        var level = test.getLevel();
        var pos = machine.west(2);
        ((DriveUnit) level.getBlockEntity(pos)).turn(false);
        if (tick == 0) {
            var line = MechanicalDrive.scan(level, pos);
            test.assertTrue(line.running() && Math.abs(line.rpm()) == 32, "Expected a working 32 RPM crank");
        }
    }

    private static ItemStack mine(GameTestHelper test, ServerLevel world, BlockPos origin, BlockPos pos) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var state = world.getBlockState(pos);
        test.assertTrue(state.is(Pyrion.RING_ORE.get()), "Vein missing at " + pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_PICKAXE));
        test.assertTrue(!player.hasCorrectToolForDrops(state), "Wood pick passes stone gate");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_PICKAXE));
        test.assertTrue(player.hasCorrectToolForDrops(state), "Stone pick cannot harvest " + pos);
        for (var cell : RootPitLayout.ROUTE) {
            var feet = origin.offset(cell[0], cell[1], cell[2]);
            if (feet.distSqr(pos) > 36) continue;
            player.setPos(feet.getX() + .5, feet.getY(), feet.getZ() + .5);
            var eye = player.getEyePosition();
            var hit = world.clip(new ClipContext(eye, pos.getCenter(), ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.BLOCK || !pos.equals(hit.getBlockPos())
                    || eye.distanceTo(hit.getLocation()) > player.blockInteractionRange()) continue;
            var loot = Block.getDrops(state, world, pos, null, player, player.getMainHandItem());
            test.assertTrue(loot.size() == 1 && loot.getFirst().is(Pyrion.RAW_RING.get())
                    && loot.getFirst().getCount() == 1, "Incorrect stone pick drop " + loot);
            test.assertTrue(world.destroyBlock(pos, false, player), "Cannot clear vein " + pos);
            System.out.println("EXPEDITION mined=" + pos + " range=" + eye.distanceTo(hit.getLocation()));
            return loot.getFirst();
        }
        throw new AssertionError("No sightline from the pit route to " + pos);
    }

    private static ItemStack cook(GameTestHelper test, Block block, ItemStack raw, int ticks) {
        var pos = new BlockPos(1, 2, 1);
        test.setBlock(pos, block);
        var furnace = (AbstractFurnaceBlockEntity) test.getBlockEntity(pos);
        furnace.setItem(0, raw);
        furnace.setItem(1, new ItemStack(Items.COAL));
        for (int i = 0; i < ticks; i++) {
            AbstractFurnaceBlockEntity.serverTick(test.getLevel(), furnace.getBlockPos(), furnace.getBlockState(), furnace);
        }
        var iron = furnace.removeItem(2, 64);
        test.assertTrue(iron.is(Pyrion.RING_INGOT.get()) && iron.getCount() == 1 && furnace.getItem(0).isEmpty(),
                "Failed to cook mined iron in " + block);
        return iron;
    }

    static ItemStack press(GameTestHelper test, ForgingTable table, IItemHandler feed,
                                    int ticks, int remaining, ItemStack... inputs) {
        for (int i = 0; i < inputs.length; i++) {
            test.assertTrue(feed.insertItem(i, inputs[i], false).isEmpty(), "Rejected " + inputs[i]);
        }
        for (int i = 0; i < ticks; i++) {
            crank(test, table.getBlockPos(), i);
            if (i == ticks - 1) test.assertTrue(!table.inventory.getItem(0).isEmpty(), "Press finished early");
            ForgingTable.tick(test.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
        var output = test.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                table.getBlockPos().above(), Direction.NORTH);
        test.assertTrue(output != null, "Missing forge output");
        var result = output.extractItem(ForgingTable.OUTPUT, 64, false);
        test.assertTrue(!result.isEmpty() && table.inventory.isEmpty() && table.data.get(0) == remaining,
                "Wrong press settlement " + result + " liquid=" + table.data.get(0));
        return result;
    }

    static void verify(GameTestHelper test, ServerLevel woods, BlockPos origin, ItemStack fig, ItemStack pit) {
        test.assertTrue(fig.is(Pyrion.RING_RESIN.get()) && fig.getCount() == 1
                && pit.is(Pyrion.RING_RESIN.get()) && pit.getCount() == 1, "Missing harvested resin");
        var vein = RootPitLayout.CLUSTERS[0];
        var lower = origin.offset(vein[0], vein[1], vein[2]);
        var upperDrop = mine(test, woods, origin, lower.above());
        var lowerDrop = mine(test, woods, origin, lower);
        var iron = cook(test, Blocks.FURNACE, upperDrop, 200);
        var second = cook(test, Blocks.BLAST_FURNACE, lowerDrop, 100);
        iron.grow(second.split(1).getCount());
        var level = test.getLevel();
        var local = new BlockPos(4, 2, 4);
        var pos = test.absolutePos(local);
        var frame = Pyrion.FORGING_TABLE.get();
        test.setBlock(local, frame);
        frame.setPlacedBy(level, pos, frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.crank(level, pos.west(2));
        var table = (ForgingTable) test.getBlockEntity(local);
        var fluid = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.south(), Direction.SOUTH);
        var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east().above(), Direction.UP);
        test.assertTrue(feed != null && fluid != null && fluid.fill(new FluidStack(Pyrion.SOURCE.get(), 2000),
                FluidAction.EXECUTE) == 2000, "Missing forge ports");
        var plates = press(test, table, feed, 2 * PLATE_TICKS, 2000, new ItemStack(SteelGear.INGOT.get(), 4));
        var foci = press(test, table, feed, 2 * FOCUS_TICKS, 1500, new ItemStack(Pyrion.CRYSTAL.get(), 2),
                new ItemStack(WorkshopMaterials.SAND.get(), 2));
        var core = press(test, table, feed, CORE_TICKS, 500, plates, foci, iron, fig);
        test.assertTrue(core.is(Pyrion.DRIVE_CORE.get()) && core.getCount() == 1, "Missing drive core");
        var upgrade = press(test, table, feed, UPGRADE_TICKS, 0, new ItemStack(Pyrion.HUB.get()), core,
                new ItemStack(Items.DIAMOND), pit);
        test.assertTrue(upgrade.is(Pyrion.PRECISION_HUB.get().asItem()) && upgrade.getCount() == 1,
                "Wrong upgrade " + upgrade);
        test.setBlock(local, Blocks.AIR);
        level.removeBlock(pos.west(2), false);
        int ticks = 2 * PLATE_TICKS + 2 * FOCUS_TICKS + CORE_TICKS + UPGRADE_TICKS;
        System.out.println("EXPEDITION upgraded=1 bearing=precision mined=2 resin=2 fluid=2000 workshopTicks=" + ticks);
    }
}
