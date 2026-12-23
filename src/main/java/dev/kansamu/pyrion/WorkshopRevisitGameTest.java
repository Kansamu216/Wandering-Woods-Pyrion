package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopRevisitGameTest {
    private record Press(ForgingTable table, IItemHandler feed, IItemHandler tray, IFluidHandler inlet) {
        void supply(GameTestHelper test, int amount, ItemStack... inputs) {
            for (var stack : inputs) {
                test.assertTrue(ItemHandlerHelper.insertItemStacked(feed, stack, false).isEmpty(),
                        "Rejected automatic delivery of " + stack);
            }
            var fluid = new FluidStack(Pyrion.SOURCE.get(), amount);
            test.assertTrue(inlet.fill(fluid, IFluidHandler.FluidAction.EXECUTE) == amount, "Rear inlet refused fuel");
        }

        void run(int ticks) {
            for (int i = 0; i < ticks; i++) {
                ForgingTable.tick(table.getLevel(), table.getBlockPos(), table.getBlockState(), table);
            }
        }

        ItemStack collect() {
            return tray.extractItem(ForgingTable.OUTPUT, 64, false);
        }
    }

    private static Press press(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var frame = Pyrion.FORGING_TABLE.get();
        level.setBlockAndUpdate(pos, frame.defaultBlockState());
        frame.setPlacedBy(level, pos, frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.crank(level, pos.west(2));
        var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.UP);
        var tray = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.NORTH);
        var inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.south(), Direction.SOUTH);
        test.assertTrue(feed != null && tray != null && inlet != null, "Missing workshop port");
        return new Press((ForgingTable) level.getBlockEntity(pos), feed, tray, inlet);
    }

    @GameTest(template = "kiln_test")
    public static void sealRelicsForgeAReusableConch(GameTestHelper test) {
        var press = press(test);
        press.supply(test, 749, new ItemStack(Pyrion.TIDE_PEARL.get()), new ItemStack(Pyrion.TWIN_CREST.get()),
                new ItemStack(Pyrion.SLUICE_PIN.get()), new ItemStack(Pyrion.STORM_BARB.get()));
        press.run(220);
        test.assertTrue(press.collect().isEmpty(), "Missing fuel was ignored");
        press.supply(test, 1);
        press.run(240);
        test.assertTrue(press.collect().is(Pyrion.TIDE_CONCH.get()) && press.table.inventory.isEmpty()
                && press.table.data.get(0) == 0, "Relics did not forge one conch for 750 mB");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void spareTransmissionServicesReinforcedGear(GameTestHelper test) {
        var press = press(test);
        press.supply(test, 749, new ItemStack(RegionalCraft.STEEL.get(), 2), new ItemStack(Pyrion.RING_INGOT.get(), 4),
                new ItemStack(WorkshopMaterials.SAND.get(), 4), new ItemStack(Pyrion.PRECISION_TRANSMISSION.get(), 2));
        press.run(200);
        test.assertTrue(press.collect().isEmpty() && press.feed.getStackInSlot(0).getCount() == 2
                && press.table.data.get(1) == 0, "Short batch advanced or spent a transmission");
        press.supply(test, 751);
        press.run(180);
        test.assertTrue(press.feed.getStackInSlot(0).getCount() == 1 && press.table.data.get(0) == 750
                && press.tray.getStackInSlot(4).getCount() == 8, "First batch overcharged or duplicated");
        press.run(200);
        var springs = press.collect();
        test.assertTrue(springs.is(Pyrion.REED_SPRING.get()) && springs.getCount() == 16
                && press.table.inventory.isEmpty() && press.table.data.get(0) == 0, "Continuous batch did not settle");

        var level = test.getLevel();
        var job = new EquipmentAssembly();
        job.fill(1000, false);
        var gear = AssemblyGameTest.assemble(test, job, 1000, new ItemStack(SteelGear.CHEST.get()),
                new ItemStack(Pyrion.GOLEM_CORE.get()), new ItemStack(Pyrion.STEEL_PLATE.get(), 2),
                new ItemStack(Pyrion.FOCUS.get()));
        test.assertTrue(gear.is(SteelGear.DRIVEN_CHEST.get()) && job.item(1).isEmpty(), "Missing first core payment");
        gear.setDamageValue(gear.getMaxDamage() - 1);
        job.setInput(0, gear);
        job.setInput(5, springs);
        test.assertTrue(job.preview(level).result().isEmpty(), "Spring bypassed Redvein reinforcement");
        job.setInput(5, new ItemStack(RegionalCraft.STEEL.get()));
        test.assertTrue(job.start(level), "Reinforcement refused");
        for (int i = 0; i < 80; i++) job.tick(level, 64, false);
        var fitted = GearModule.with(job.removeItem(EquipmentAssembly.OUTPUT, 1), new ItemStack(InlayCore.AMPLIFY.get()));
        var fuel = new FluidTank(173);
        fuel.setFluid(new FluidStack(Pyrion.SOURCE.get(), 173));
        GearCharge.refill(fitted, fuel);
        job.setInput(0, fitted);
        job.setInput(5, springs);
        job.fill(249, false);
        var preview = job.preview(level);
        test.assertTrue(preview.missing() == 1 && !job.start(level)
                && EquipmentAssembly.operation(fitted, preview.result()) == EquipmentAssembly.Operation.ASSEMBLE,
                "Repair confused with a core swap or started short of fuel");
        job.fill(251, false);
        test.assertTrue(job.start(level), "Repair refused");
        job.tick(level, 64, false);
        job.load(job.save(level.registryAccess()), level.registryAccess());
        for (int i = 1; i < 80; i++) job.tick(level, 64, false);
        var repaired = job.removeItem(EquipmentAssembly.OUTPUT, 1);
        var expected = fitted.copy();
        expected.setDamageValue(fitted.getDamageValue() - fitted.getMaxDamage() / 2);
        test.assertTrue(ItemStack.matches(repaired, expected) && job.item(5).getCount() == 15
                && job.item(EquipmentAssembly.RETURN).isEmpty() && job.stored() == 250, "Reload lost gear data or payment");
        job.setInput(0, repaired);
        test.assertTrue(job.start(level), "Could not replace a second spring");
        for (int i = 0; i < 80; i++) job.tick(level, 64, false);
        var restored = job.removeItem(EquipmentAssembly.OUTPUT, 1);
        job.setInput(0, restored);
        test.assertTrue(restored.is(SteelGear.DRIVEN_CHEST.get()) && !restored.isDamaged()
                && job.preview(level).result().isEmpty() && job.item(5).getCount() == 14 && job.stored() == 0,
                "Full gear still accepts maintenance");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void spareCrownsSupplyNightVisionAndRematches(GameTestHelper test) {
        var press = press(test);
        press.supply(test, 250, new ItemStack(Pyrion.SHED_CROWN.get()), new ItemStack(Pyrion.GLOW_AMBER.get()),
                new ItemStack(Pyrion.STRANDED_FRUIT.get(), 2));
        press.run(120);
        var fruit = press.collect();
        test.assertTrue(fruit.is(Pyrion.GLOWFRUIT.get()) && fruit.getCount() == 8 && press.table.inventory.isEmpty()
                && press.table.data.get(0) == 0, "Crown ration batch did not settle");
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(test.absolutePos(new BlockPos(2, 2, 1)).getBottomCenter());
        fruit.finishUsingItem(test.getLevel(), player);
        test.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION) && fruit.getCount() == 7, "Ration gave no night vision");

        press.supply(test, 500, new ItemStack(Pyrion.RING_RESIN.get(), 2), new ItemStack(net.minecraft.world.item.Items.COPPER_INGOT, 2),
                fruit.split(4), new ItemStack(Pyrion.SHED_CROWN.get(), 2));
        press.run(250);
        var ammo = press.collect();
        test.assertTrue(ammo.is(Pyrion.RESONANT_FRUIT.get()) && ammo.getCount() == 12
                && press.feed.getStackInSlot(0).getCount() == 1 && press.table.data.get(0) == 250,
                "Second batch overflowed the 16-fruit stack or lost payment");
        press.run(120);
        test.assertTrue(ItemStack.matches(ammo, press.collect()) && press.table.inventory.isEmpty()
                && press.table.data.get(0) == 0, "Blocked batch failed to resume exactly once");
        player.setItemInHand(InteractionHand.MAIN_HAND, ammo);
        ammo.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        var shots = test.getLevel().getEntitiesOfClass(Snowball.class, player.getBoundingBox().inflate(2));
        test.assertTrue(ammo.getCount() == 11 && shots.stream().anyMatch(ball -> ball.getItem().is(Pyrion.RESONANT_FRUIT.get())),
                "Thrown fruit lost the stag interruption item");
        test.succeed();
    }
}
