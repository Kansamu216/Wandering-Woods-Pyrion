package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.TankBlockEntity;
import dev.kansamu.pyrion.forge.equipment.ForgeEquipmentState;
import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.FRUIT_HUSK;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.PYRION_PIPE;
import static dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries.PYRION_BUCKET;
import static dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.*;
import static dev.kansamu.pyrion.forge.machine.AssemblyTableBlockEntity.materialSlot;
import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.*;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SteelToDrivenGameTests {
    @GameTest(template = "empty", batch = "pyrion_steel_to_driven")
    public static void furnaceSteelFeedsDriveCoreSwordAndReinforcement(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockSurvivalPlayer();
        var root = test.absolutePos(new BlockPos(2, 2, 1));
        var state = PYRION_BLAST_FURNACE.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        PYRION_BLAST_FURNACE.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        level.setBlockAndUpdate(root.west(2), HAND_CRANK.defaultBlockState());
        var crank = (KineticBlockEntity) level.getBlockEntity(root.west(2));
        crank.crank();
        var furnace = new Station(test, player, root);
        bucket(test, player, root);
        furnace.feed(INPUT, new ItemStack(Items.IRON_INGOT, 7));
        furnace.feed(AUXILIARY, new ItemStack(Items.COAL, 7));
        // Seven smelts plus one refining batch use exactly one bucket.
        var steel = furnace.finish(7, 120, 125, PYRION_STEEL_INGOT, 1);
        furnace.feed(INPUT, steel.split(1));
        furnace.feed(AUXILIARY, new ItemStack(STREAK_FLUX.get()));
        var red = furnace.finish(1, 120, 125, STREAK_STEEL_INGOT.get(), 1);
        test.assertTrue(furnace.machine.fluidAmount() == 0, "Steel furnace retained fuel after eight batches");
        level.removeBlock(root.west(2), false);
        level.removeBlock(root, false);

        var grips = craft(test, player, "redheart_grip", REDHEART_GRIP.get(), 2,
                new ItemStack(REDHEART_PLANKS.get()), new ItemStack(TOUGH_THREAD.get()),
                new ItemStack(REDHEART_PLANKS.get()));
        var sword = craft(test, player, "pyrion_steel_sword", PYRION_STEEL_SWORD, 1,
                steel.split(1), steel.split(1), grips.split(1));
        sword.setDamageValue(37);

        level.setBlockAndUpdate(root, FORGING_TABLE.defaultBlockState());
        var forge = new Station(test, player, root);
        forge.feed(INPUT, steel);
        var plates = forge.finish(2, 80, 0, PYRION_STEEL_PLATE.get(), 2);
        forge.feed(INPUT, new ItemStack(PYRION_CRYSTAL.get(), 2));
        forge.feed(AUXILIARY, new ItemStack(CHIME_SAND.get(), 2));
        forge.tick();
        test.assertTrue(forge.machine.progress() == 0 && forge.machine.fluidAmount() == 0
                && forge.machine.getItem(OUTPUT).isEmpty(), "Dry inlay started");
        bucket(test, player, root);
        var focuses = forge.finish(2, 100, 250, PYRION_FOCUS.get(), 1);
        forge.feed(INPUT, plates);
        forge.feed(AUXILIARY, focuses);
        forge.feed(ForgingTableBlockEntity.THIRD, new ItemStack(RING_IRON_INGOT.get(), 2));
        forge.feed(ForgingTableBlockEntity.FOURTH, new ItemStack(RING_RESIN.get()));
        forge.tick();
        test.assertTrue(forge.machine.progress() == 0 && forge.machine.getItem(INPUT).getCount() == 4
                && forge.machine.fluidAmount() == 500 && forge.machine.getItem(OUTPUT).isEmpty(),
                "Drive core started with only half a bucket");
        bucket(test, player, root);
        var core = forge.finish(1, 240, 1000, PYRION_DRIVE_CORE.get(), 1);
        test.assertTrue(forge.machine.fluidAmount() == 500, "Drive core should use one bucket");
        forge.feed(INPUT, new ItemStack(FRUIT_HUSK.get()));
        forge.feed(AUXILIARY, new ItemStack(CHIME_SAND.get()));
        forge.feed(ForgingTableBlockEntity.THIRD, new ItemStack(RING_IRON_INGOT.get()));
        var springs = forge.finish(1, 90, 250, RING_SPRING.get(), 2);

        level.setBlockAndUpdate(root, ASSEMBLY_TABLE.defaultBlockState());
        var assembly = new Station(test, player, root);
        assembly.feed(INPUT, sword);
        assembly.feed(materialSlot(0), core);
        assembly.feed(materialSlot(1), new ItemStack(GLOW_AMBER_ITEM.get()));
        assembly.feed(materialSlot(2), new ItemStack(RING_RESIN.get()));
        // The assembly table receives liquid from a pipe, with the sink below the pipe.
        level.setBlockAndUpdate(root.above(), PYRION_PIPE.get().defaultBlockState());
        level.setBlockAndUpdate(root.above(2), TANK.get().defaultBlockState());
        bucket(test, player, root.above(2));
        var pipe = (PyrionPipeBlockEntity) level.getBlockEntity(root.above());
        var tank = (TankBlockEntity) level.getBlockEntity(root.above(2));
        for (int i = 0; i < 8; i++) {
            PyrionPipeBlockEntity.serverTick(level, pipe.getBlockPos(), pipe.getBlockState(), pipe);
        }
        test.assertTrue(tank.fluidAmount() == 0 && pipe.fluidAmount() == 0 && assembly.machine.fluidAmount() == 1000,
                "Tank and pipe did not deliver one bucket to the assembly table");
        var driven = assembly.finish(1, 160, 750, DRIVEN_SWORD, 1);
        test.assertTrue(driven.getDamageValue() == 37 && !ForgeEquipmentState.read(driven).reinforced()
                && ForgeEquipmentState.read(driven).charge().amount() == 0, "Fitting lost wear or granted an upgrade");
        assembly.feed(INPUT, driven);
        assembly.feed(materialSlot(0), red);
        var upgraded = assembly.finish(1, 160, 0, DRIVEN_SWORD, 1);
        var reinforced = ForgeEquipmentState.read(upgraded);
        test.assertTrue(reinforced.reinforced() && reinforced.charge().capacity() == 1500
                && upgraded.getMaxDamage() == 2400 && upgraded.getDamageValue() == 37, "Wrong streak steel upgrade");

        // Spend the remaining quarter bucket on a partial repair of the same sword.
        upgraded.setDamageValue(2000);
        assembly.feed(INPUT, upgraded);
        assembly.feed(materialSlot(0), springs.split(1));
        var repaired = assembly.finish(1, 160, 250, DRIVEN_SWORD, 1);
        test.assertTrue(repaired.getDamageValue() == 800 && ForgeEquipmentState.read(repaired).equals(reinforced)
                && springs.getCount() == 1 && assembly.machine.fluidAmount() == 0,
                "Spring repair lost reinforcement or spent the wrong dose");
        level.removeBlock(root.above(2), false);
        level.removeBlock(root.above(), false);
        level.removeBlock(root, false);
        test.succeed();
    }

    private static void bucket(GameTestHelper test, Player player, BlockPos pos) {
        var level = test.getLevel();
        var state = level.getBlockState(pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PYRION_BUCKET.get()));
        state.getBlock().use(state, level, pos, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        test.assertTrue(player.getMainHandItem().is(Items.BUCKET), "Pyrion bucket rejected by " + state);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static ItemStack craft(GameTestHelper test, Player player, String path, Item item, int count,
                                   ItemStack top, ItemStack middle, ItemStack bottom) {
        var level = test.getLevel();
        var grid = new TransientCraftingContainer(new CraftingMenu(0, player.getInventory()), 3, 3);
        grid.setItem(0, top);
        grid.setItem(3, middle);
        grid.setItem(6, bottom);
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        test.assertTrue(recipe.isPresent() && recipe.get().getId().equals(
                ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, path)), "Wrong crafting recipe for " + path);
        var result = recipe.orElseThrow().assemble(grid, level.registryAccess());
        test.assertTrue(result.is(item) && result.getCount() == count, "Wrong crafting yield for " + path);
        return result;
    }

    private static final class Station {
        private final GameTestHelper test;
        private final Player player;
        private final WorkshopMachine machine;
        private final WorkshopMachineMenu menu;

        Station(GameTestHelper test, Player player, BlockPos pos) {
            this.test = test;
            this.player = player;
            machine = (WorkshopMachine) test.getLevel().getBlockEntity(pos);
            player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() - 0.5);
            menu = new WorkshopMachineMenu(1, player.getInventory(), machine);
            test.assertTrue(menu.stillValid(player), "Invalid menu for " + machine.kind());
        }

        void feed(int slot, ItemStack stack) {
            var expected = stack.copy();
            player.getInventory().setItem(9, stack);
            var moved = menu.quickMoveStack(player, machine.inventory().getSlots());
            test.assertTrue(!moved.isEmpty() && player.getInventory().getItem(9).isEmpty()
                    && ItemStack.matches(machine.getItem(slot), expected) && machine.getItem(OUTPUT).isEmpty(),
                    machine.kind() + " shift-click failed for " + expected + " at slot " + slot);
        }

        void tick() {
            var level = test.getLevel();
            var state = machine.getBlockState();
            if (machine instanceof SteelFurnaceBlockEntity furnace) {
                state.getTicker(level, PYRION_BLAST_FURNACE_BLOCK_ENTITY).tick(level, machine.getBlockPos(), state, furnace);
            } else {
                WorkshopMachine.serverTick(level, machine.getBlockPos(), state, machine);
            }
        }

        ItemStack finish(int batches, int ticks, int cost, Item product, int count) {
            int before = machine.completedBatches();
            int fluid = machine.fluidAmount();
            for (int batch = 0; batch < batches; batch++) {
                test.assertTrue(menu.getDuration() == ticks, "Wrong duration for " + product);
                for (int i = 1; i < ticks; i++) tick();
                test.assertTrue(menu.getProgress() == ticks - 1 && machine.completedBatches() == before + batch
                        && machine.fluidAmount() == fluid - cost * batch && machine.getItem(OUTPUT).getCount() == count * batch,
                        "Early or stalled batch " + batch + " for " + product);
                tick();
                test.assertTrue(machine.completedBatches() == before + batch + 1 && menu.getProgress() == 0
                        && machine.fluidAmount() == fluid - cost * (batch + 1)
                        && machine.getItem(OUTPUT).is(product) && machine.getItem(OUTPUT).getCount() == count * (batch + 1),
                        "Wrong settlement for " + product + " at batch " + batch);
            }
            menu.clicked(OUTPUT, 0, ClickType.PICKUP, player);
            var result = menu.getCarried();
            menu.setCarried(ItemStack.EMPTY);
            test.assertTrue(result.is(product) && result.getCount() == count * batches, "Menu failed to collect " + product);
            for (int slot = 0; slot < machine.inventory().getSlots(); slot++) {
                test.assertTrue(machine.getItem(slot).isEmpty(), "Leftover stack in slot " + slot + " after " + product);
            }
            return result;
        }
    }
}
