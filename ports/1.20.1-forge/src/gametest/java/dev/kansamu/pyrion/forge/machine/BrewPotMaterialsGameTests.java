package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.BREW_POT;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.PYRION_CRYSTAL;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.SEALED_VIAL;
import static dev.kansamu.pyrion.forge.machine.BrewPotBlockEntity.*;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BrewPotMaterialsGameTests {
    private static final String BATCH = "pyrion_brew_pot_materials";
    private static final BlockPos POT = new BlockPos(1, 1, 1);
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static void use(GameTestHelper test, Player player, Item item) {
        var pos = test.absolutePos(POT);
        player.setItemInHand(HAND, new ItemStack(item));
        BREW_POT.use(test.getLevel().getBlockState(pos), test.getLevel(), pos, player, HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        test.assertTrue(item == Items.WATER_BUCKET ? player.getMainHandItem().is(Items.BUCKET)
                : player.getMainHandItem().isEmpty(), "Pot did not accept " + item);
    }

    private static BrewPotBlockEntity place(GameTestHelper test, Player player) {
        test.setBlock(POT.below(), Blocks.MAGMA_BLOCK);
        test.setBlock(POT, BREW_POT);
        use(test, player, Items.WATER_BUCKET);
        var pot = (BrewPotBlockEntity) test.getBlockEntity(POT);
        test.assertTrue(pot.waterAmount() == 1000, "Wrong bucket fill");
        return pot;
    }

    private static void tick(GameTestHelper test, BrewPotBlockEntity pot, int ticks) {
        for (int i = 0; i < ticks; i++) {
            BrewPotBlockEntity.serverTick(test.getLevel(), pot.getBlockPos(), pot.getBlockState(), pot);
        }
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void materialBatchesReachSurvivalInventory(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var pot = place(test, player);
        var menu = new WorkshopMachineMenu(0, player.getInventory(), pot);
        use(test, player, PYRION_CRYSTAL.get());
        use(test, player, Items.CLAY_BALL);
        use(test, player, JADEVEIN_PLANKS.get().asItem());
        collect(test, player, pot, menu, AMBER_GLUE.get(), 1);
        use(test, player, Items.STRING);
        use(test, player, PYRION_CRYSTAL.get());
        use(test, player, REDHEART_PLANKS.get().asItem());
        collect(test, player, pot, menu, TOUGH_THREAD.get(), 2);
        use(test, player, Items.AMETHYST_SHARD);
        use(test, player, Items.REDSTONE);
        use(test, player, PYRION_CRYSTAL.get());
        collect(test, player, pot, menu, CHIME_SAND.get(), 3);
        test.succeed();
    }

    private static void collect(GameTestHelper test, Player player, BrewPotBlockEntity pot,
                                WorkshopMachineMenu menu, Item expected, int batches) {
        tick(test, pot, 80);
        test.assertTrue(pot.completedBatches() == batches && pot.waterAmount() == 1000 - 250 * batches
                && pot.getItem(SOURCE).isEmpty() && pot.getItem(CATALYST).isEmpty()
                && !pot.liftAccessory(player), "Wrong single portion cost for " + expected);
        var moved = menu.quickMoveStack(player, OUTPUT);
        test.assertTrue(moved.is(expected) && moved.getCount() == 2 && pot.getItem(OUTPUT).isEmpty()
                && player.getInventory().countItem(expected) == 2, "Could not collect two " + expected);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void materialBatchChecksEntireYieldBeforeSpending(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var pot = place(test, player);
        var plank = REDHEART_PLANKS.get().asItem();
        for (int i = 0; i < 3; i++) {
            use(test, player, plank);
            use(test, player, Items.STRING);
            if (i < 2) use(test, player, PYRION_CRYSTAL.get());
        }
        pot.inventory().setStackInSlot(OUTPUT, new ItemStack(TOUGH_THREAD.get(), 61));
        tick(test, pot, 80);
        test.assertTrue(pot.progress() == 0 && pot.completedBatches() == 0 && pot.waterAmount() == 1000
                && pot.getItem(SOURCE).getCount() == 3 && pot.getItem(CATALYST).getCount() == 3
                && pot.getItem(OUTPUT).getCount() == 61, "Three free spaces cannot hold four thread");
        pot.inventory().extractItem(OUTPUT, 1, false);
        tick(test, pot, 79);
        pot.load(pot.saveWithoutMetadata());
        test.assertTrue(pot.progress() == 79 && pot.waterAmount() == 1000
                && pot.getItem(OUTPUT).getCount() == 60, "Premature settlement or lost progress");
        tick(test, pot, 81);
        test.assertTrue(pot.completedBatches() == 1 && pot.waterAmount() == 500
                && pot.getItem(SOURCE).is(plank) && pot.getItem(SOURCE).getCount() == 1
                && pot.getItem(CATALYST).is(Items.STRING) && pot.getItem(CATALYST).getCount() == 1
                && pot.getItem(OUTPUT).is(TOUGH_THREAD.get()) && pot.getItem(OUTPUT).getCount() == 64
                && !pot.liftAccessory(player), "Two portions must use two pairs and leave one");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void materialMismatchAndMissingSuppliesPreserveInputs(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var pot = place(test, player);
        var plank = JADEVEIN_PLANKS.get().asItem();
        use(test, player, plank);
        player.setItemInHand(HAND, new ItemStack(Items.STRING, 2));
        test.assertTrue(!pot.insertFromPlayer(player) && player.getMainHandItem().is(Items.STRING)
                && player.getMainHandItem().getCount() == 2 && pot.getItem(CATALYST).isEmpty(),
                "Mismatched thread receiver was taken");
        use(test, player, Items.CLAY_BALL);
        tick(test, pot, 80);
        test.assertTrue(pot.progress() == 0 && pot.waterAmount() == 1000 && pot.getItem(OUTPUT).isEmpty(),
                "Brewed without a crystal");
        use(test, player, PYRION_CRYSTAL.get());
        tick(test, pot, 79);
        test.setBlock(POT.below(), Blocks.STONE);
        tick(test, pot, 80);
        test.assertTrue(pot.progress() == 0 && pot.completedBatches() == 0 && pot.waterAmount() == 1000
                && pot.getItem(SOURCE).is(plank) && pot.getItem(CATALYST).is(Items.CLAY_BALL)
                && pot.getItem(OUTPUT).isEmpty() && pot.liftAccessory(player)
                && player.getMainHandItem().is(PYRION_CRYSTAL.get()) && player.getMainHandItem().getCount() == 1,
                "Interrupted brew lost ingredients");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void materialWaterLimitsSpendAndLeavesRecoverableSurplus(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var pot = place(test, player);
        var tank = pot.getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(IllegalStateException::new);
        test.assertTrue(tank.drain(750, IFluidHandler.FluidAction.EXECUTE).getAmount() == 750,
                "Could not prepare one portion of water");
        use(test, player, PYRION_CRYSTAL.get());
        use(test, player, Items.REDSTONE);
        use(test, player, PYRION_CRYSTAL.get());
        use(test, player, Items.REDSTONE);
        use(test, player, Items.AMETHYST_SHARD);
        use(test, player, Items.AMETHYST_SHARD);
        tick(test, pot, 160);
        var shard = pot.inventory().extractItem(SOURCE, 64, false);
        var dust = pot.inventory().extractItem(CATALYST, 64, false);
        test.assertTrue(pot.waterAmount() == 0 && pot.completedBatches() == 1
                && pot.getItem(OUTPUT).is(CHIME_SAND.get()) && pot.getItem(OUTPUT).getCount() == 2
                && shard.is(Items.AMETHYST_SHARD) && shard.getCount() == 1
                && dust.is(Items.REDSTONE) && dust.getCount() == 1
                && pot.liftAccessory(player) && player.getMainHandItem().is(PYRION_CRYSTAL.get())
                && player.getMainHandItem().getCount() == 1, "One dose must leave one complete set of inputs");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void materialSamplesReturnOnlySpentVials(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var pot = place(test, player);
        use(test, player, ESSENCE_BOND.get());
        use(test, player, JADEVEIN_PLANKS.get().asItem());
        use(test, player, PYRION_CRYSTAL.get());
        tick(test, pot, 80);
        var glue = pot.inventory().extractItem(OUTPUT, 64, false);
        var vial = pot.inventory().extractItem(SOURCE, 64, false);
        test.assertTrue(glue.is(AMBER_GLUE.get()) && glue.getCount() == 2
                && vial.is(SEALED_VIAL.get()) && vial.getCount() == 1, "Missing glue or bond vial");
        for (int i = 0; i < 3; i++) {
            use(test, player, ESSENCE_CRYSTAL.get());
            use(test, player, ESSENCE_CONDUCT.get());
            use(test, player, PYRION_CRYSTAL.get());
        }
        tick(test, pot, 80);
        test.assertTrue(pot.getItem(OUTPUT).is(CHIME_SAND.get()) && pot.getItem(OUTPUT).getCount() == 6
                && pot.getItem(SOURCE).is(SEALED_VIAL.get()) && pot.getItem(SOURCE).getCount() == 6
                && pot.getItem(CATALYST).isEmpty() && pot.waterAmount() == 0
                && pot.completedBatches() == 2 && !pot.liftAccessory(player), "Wrong three-portion sand balance");
        test.succeed();
    }
}
