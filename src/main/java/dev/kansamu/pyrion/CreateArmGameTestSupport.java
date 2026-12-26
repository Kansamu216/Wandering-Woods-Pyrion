package dev.kansamu.pyrion;

import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Optional arm integration checks, excluded from the release JAR. */
final class CreateArmGameTestSupport {
    static void verifyBrewing(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(6, 2, 6));
        var block = Pyrion.MECHANICAL_POT.get();
        var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.EAST);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var pot = (Apothecary.Contents) level.getBlockEntity(root);
        pot.water = Apothecary.WATER;
        pot.pyrion = Apothecary.DOSE;
        var drive = root.north(2);
        level.setBlockAndUpdate(drive, Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.NORTH));
        var crank = (DriveUnit) level.getBlockEntity(drive);
        for (int tick = 1; tick < 105; tick += 5) test.runAfterDelay(tick, () -> crank.turn(false));

        var top = root.north().above();
        var tray = root.south();
        var feed = ArmInteractionPoint.create(level, top, level.getBlockState(top));
        var receiver = ArmInteractionPoint.create(level, tray.above(), level.getBlockState(tray.above()));
        var take = ArmInteractionPoint.create(level, tray, level.getBlockState(tray));
        test.assertTrue(feed instanceof CreateFurnaceArms.BrewPoint && receiver instanceof CreateFurnaceArms.BrewPoint
                && take instanceof CreateFurnaceArms.BrewPoint && feed.getMode() == ArmInteractionPoint.Mode.DEPOSIT
                && receiver.getMode() == ArmInteractionPoint.Mode.DEPOSIT && take.getMode() == ArmInteractionPoint.Mode.TAKE,
                "Mechanical arm could not select all three brewing stations");
        var plank = new ItemStack(WorkshopTrees.JADEVEIN.planks.get());
        var bond = new ItemStack(Alchemy.Essence.BOND.vial.get());
        test.assertTrue(!feed.insert(null, new ItemStack(Pyrion.VIAL.get()), true).isEmpty()
                && !receiver.insert(null, new ItemStack(Items.GLOW_BERRIES), true).isEmpty()
                && !take.insert(null, bond, false).isEmpty(), "Arm crossed the source, receiver and product ports");
        test.assertTrue(feed.insert(null, plank, true).isEmpty() && receiver.insert(null, bond, true).isEmpty()
                && pot.items.get(Apothecary.SOURCE).isEmpty() && pot.items.get(Apothecary.RECEIVER).isEmpty(),
                "Arm simulation inserted brewing ingredients");
        test.assertTrue(receiver.insert(null, bond, false).isEmpty() && feed.insert(null, plank, false).isEmpty()
                && take.extract(null, 0, 1, false).isEmpty(), "Arm rejected ingredients or extracted a pending receiver");
        test.runAfterDelay(12, () -> {
            test.assertTrue("glue".equals(pot.pendingResearch()) && pot.progress == 0
                    && pot.water == Apothecary.WATER && pot.pyrion == Apothecary.DOSE, "Arm bypassed research");
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            WorkshopKnowledge.learn(player, "glue");
            state.useWithoutItem(level, player, new BlockHitResult(root.getCenter(), Direction.UP, root, false));
        });
        test.runAfterDelay(111, () -> {
            var glue = WorkshopMaterials.GLUE.get();
            test.assertTrue(take.extract(null, 0, 1, true).getCount() == 1 && pot.items.getFirst().getCount() == 2
                    && feed.extract(null, 0, 2, false).isEmpty() && receiver.extract(null, 0, 2, false).isEmpty(),
                    "Arm moved the product while simulating or feeding");
            test.assertTrue(take.extract(null, 0, 1, false).is(glue) && take.extract(null, 0, 1, false).is(glue)
                    && take.extract(null, 0, 1, false).is(Pyrion.VIAL.get()) && take.extract(null, 0, 1, false).isEmpty()
                    && pot.water == 0 && pot.pyrion == 0, "Arm lost or duplicated product, bottle or fluid");
            level.removeBlock(root, false);
            test.assertTrue(!feed.insert(null, plank, false).isEmpty() && !receiver.insert(null, bond, false).isEmpty()
                    && take.extract(null, 0, 1, false).isEmpty(), "Stale arm points still transferred items");
            test.succeed();
        });
    }

    static void verify(net.minecraft.gametest.framework.GameTestHelper test, BlockPos root) {
        var level = test.getLevel();
        var top = root.above(2);
        var input = ArmInteractionPointType.getPrimaryType(level, top, level.getBlockState(top));
        var output = ArmInteractionPointType.getPrimaryType(level, root, level.getBlockState(root));
        test.assertTrue(input instanceof CreateFurnaceArms.PortType && output instanceof CreateFurnaceArms.PortType, "Unregistered furnace points");
        var feed = input.createPoint(level, top, level.getBlockState(top));
        var take = output.createPoint(level, root, level.getBlockState(root));
        var iron = new ItemStack(net.minecraft.world.item.Items.IRON_INGOT);
        test.assertTrue(feed.getMode() == ArmInteractionPoint.Mode.DEPOSIT && take.getMode() == ArmInteractionPoint.Mode.TAKE
                && feed.insert(null, iron, true).isEmpty() && take.extract(null, 2, 1, true).is(SteelGear.INGOT.get())
                && !take.insert(null, iron, false).isEmpty() && feed.extract(null, 2, 1, false).isEmpty(), "Create arm routing");
    }

    static void verifyAnvil(net.minecraft.gametest.framework.GameTestHelper test, BlockPos root, Direction left) {
        var level = test.getLevel();
        for (boolean feed : new boolean[]{true, false}) {
            var pos = (feed ? root.relative(left) : root).above();
            var state = level.getBlockState(pos);
            var type = ArmInteractionPointType.getPrimaryType(level, pos, state);
            var expected = feed ? ArmInteractionPoint.Mode.DEPOSIT : ArmInteractionPoint.Mode.TAKE;
            test.assertTrue(type instanceof CreateFurnaceArms.ForgePort && type.createPoint(level, pos, state).getMode() == expected,
                    "Incorrect Create arm mode on anvil " + pos);
            var point = (CreateFurnaceArms.FurnacePoint) type.createPoint(level, pos, state);
            var front = level.getBlockState(root).getValue(WorkshopFrame.FACING);
            var target = WorkshopMotion.impact(root, front).relative(front, .1);
            test.assertTrue(point.getInteractionPositionVector().distanceToSqr(target) < 1e-10
                    && point.getInteractionDirection() == (feed ? Direction.DOWN : front.getOpposite()),
                    "Arm missed the working face at " + pos + " facing " + front);
        }
    }

    static void verifyTransfers(net.minecraft.gametest.framework.GameTestHelper test, BlockPos root) {
        var level = test.getLevel();
        var top = root.above(2);
        var input = ArmInteractionPointType.getPrimaryType(level, top, level.getBlockState(top));
        var output = ArmInteractionPointType.getPrimaryType(level, root, level.getBlockState(root));
        test.assertTrue(input instanceof CreateFurnaceArms.PortType && output instanceof CreateFurnaceArms.PortType, "Missing furnace transfer points");
        var feed = input.createPoint(level, top, level.getBlockState(top));
        var take = output.createPoint(level, root, level.getBlockState(root));
        boolean kiln = level.getBlockState(root).is(Pyrion.CORE.get());
        var front = level.getBlockState(root).getValue(SteelFurnaceBlock.FACING);
        var origin = Vec3.atBottomCenterOf(root);
        var hatch = kiln ? origin.relative(front.getCounterClockWise(), .125)
                .relative(front.getOpposite(), .125).add(0, 2.46875, 0)
                : origin.relative(front.getOpposite(), .5).add(0, 3, 0);
        test.assertTrue(((CreateFurnaceArms.FurnacePoint) feed).getInteractionPositionVector().distanceToSqr(hatch) < 1e-10,
                "Arm missed furnace hatch facing " + front);
        if (!kiln) {
            var tray = origin.relative(front, .375).add(0, .8046875, 0);
            test.assertTrue(((CreateFurnaceArms.FurnacePoint) take).getInteractionPositionVector().distanceToSqr(tray) < 1e-10,
                    "Arm missed steel tray facing " + front);
        }
        var ingredient = new ItemStack(kiln ? Pyrion.CRYSTAL.get() : net.minecraft.world.item.Items.IRON_INGOT);
        var coal = new ItemStack(net.minecraft.world.item.Items.COAL);
        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, top, Direction.UP);
        test.assertTrue(items != null && feed.insert(null, ingredient, true).isEmpty() && items.getStackInSlot(0).isEmpty(), "Arm simulation mutated input");
        test.assertTrue(feed.insert(null, coal, false).isEmpty() && feed.insert(null, ingredient, false).isEmpty()
                && items.getStackInSlot(0).getCount() == 1 && items.getStackInSlot(1).is(net.minecraft.world.item.Items.COAL), "Mixed feed failed");
        test.assertTrue(take.extract(null, 1, 1, false).isEmpty(), "Arm took fuel");
        if (kiln) {
            ((Kiln) level.getBlockEntity(root)).setItem(1, new ItemStack(net.minecraft.world.item.Items.BUCKET));
        } else {
            ((SteelFurnace) level.getBlockEntity(root)).inventory.setItem(2, new ItemStack(SteelGear.INGOT.get()));
        }
        if (!kiln) {
            var furnace = (SteelFurnace) level.getBlockEntity(root);
            furnace.inventory.setItem(2, new ItemStack(SteelGear.INGOT.get(), 2));
            var armPos = root.relative(front, 3);
            var point = (CreateFurnaceArms.FurnacePoint) take;
            var upper = point.getTargetAngles(armPos, false);
            var high = point.getInteractionPositionVector();
            test.assertTrue(point.extract(null, 2, 1, true).is(SteelGear.INGOT.get())
                    && furnace.trayLayers() == 2 && point.getTargetAngles(armPos, false) == upper,
                    "Simulated pickup moved the arm");
            test.assertTrue(point.extract(null, 2, 1, false).is(SteelGear.INGOT.get())
                    && furnace.trayLayers() == 1 && point.getTargetAngles(armPos, false) != upper
                    && high.distanceToSqr(point.getInteractionPositionVector().add(0, 1.75 / 16, 0)) < 1e-10,
                    "Arm did not follow the top ingot facing " + front);
        }
        int slot = kiln ? 1 : 2;
        var expected = kiln ? net.minecraft.world.item.Items.BUCKET : SteelGear.INGOT.get();
        test.assertTrue(take.extract(null, slot, 1, true).is(expected) && take.extract(null, slot, 1, false).is(expected)
                && take.extract(null, slot, 1, false).isEmpty(), "Arm must collect once");
    }

}
