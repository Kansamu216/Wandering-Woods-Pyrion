package dev.kansamu.pyrion;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RegionalSupplyGameTest {
    private static final int OUT = ForgingTable.OUTPUT;

    private static ForgingTable forge(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(5, 2, 5));
        var frame = Pyrion.FORGING_TABLE.get();
        level.setBlockAndUpdate(pos, frame.defaultBlockState());
        frame.setPlacedBy(level, pos, frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.crank(level, pos.west(2));
        return (ForgingTable) level.getBlockEntity(pos);
    }

    private static void run(ForgingTable table, int ticks) {
        for (int i = 0; i < ticks; i++) {
            ForgingTable.tick(table.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }

    private static List<ItemStack> inputs(Infusion region, int bottles) {
        return List.of(new ItemStack(region.plate.get()), new ItemStack(region.essence().vial.get()),
                new ItemStack(Pyrion.GLOW_AMBER.get()), new ItemStack(Pyrion.VIAL.get(), bottles));
    }

    private static void insert(GameTestHelper test, ForgingTable table, int slot, ItemStack stack) {
        test.assertTrue(table.automation.insertItem(slot, stack, false).isEmpty(), "Rejected " + stack + " in " + slot);
    }

    private static void paused(GameTestHelper test, ForgingTable table, int fluid, String reason) {
        var before = java.util.stream.IntStream.rangeClosed(0, OUT).mapToObj(table.automation::getStackInSlot).toList();
        int work = table.progress;
        run(table, 120);
        test.assertTrue(table.progress == work && table.data.get(0) == fluid, "Work or fluid changed " + reason);
        for (int i = 0; i <= OUT; i++) {
            test.assertTrue(ItemStack.matches(before.get(i), table.inventory.getItem(i)), "Changed slot " + i + " " + reason);
        }
    }

    private static void checkBatch(GameTestHelper test, Infusion region, int count) {
        var level = test.getLevel();
        var table = forge(test);
        var stacks = inputs(region, count - 1);
        var result = new ItemStack(region.vial.get(), count);
        var recipes = ForgingPlan.plans(level).stream().filter(r -> r.value().result().is(region.vial.get())).toList();
        test.assertTrue(recipes.size() == 1, "Expected one forging route for " + region);
        var holder = recipes.getFirst();
        var plan = holder.value();
        test.assertTrue(holder.id().equals(Pyrion.id("forging/horizon_" + region.name().toLowerCase(Locale.ROOT) + "_batch"))
                && plan.operation == ForgingPlan.Operation.INLAY && plan.inputs.size() == 4 && plan.cost == 250 && plan.ticks == 120
                && ItemStack.matches(plan.result(), result), "Incorrect recipe for " + region);
        for (int i = 0; i < OUT; i++) {
            test.assertTrue(ItemStack.matches(plan.ingredient(i), stacks.get(i)), "Wrong input " + i + " for " + region);
            insert(test, table, i, stacks.get(i).copy());
        }
        var input = new ForgingPlan.Input(table.inventory);
        var selected = ForgingPlan.find(level, table.inventory);
        test.assertTrue(plan.matches(input, level) && selected != null && selected.id().equals(holder.id())
                && ItemStack.matches(plan.assemble(input, level.registryAccess()), result), "Wrong selection " + region);
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 249), FluidAction.EXECUTE);
        paused(test, table, 249, region + " underfilled");
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
        for (int slot = 0; slot < OUT; slot++) {
            var removed = table.inventory.removeItem(slot, 1);
            test.assertFalse(plan.matches(input, level), "Accepted missing unit in slot " + slot + " for " + region);
            paused(test, table, 250, region + " short slot " + slot);
            if (slot == 1) {
                var other = region == Infusion.ECHO ? Infusion.TIDE : Infusion.ECHO;
                var wrong = new ItemStack(other.essence().vial.get());
                test.assertTrue(ItemStack.matches(table.automation.insertItem(1, wrong.copy(), false), wrong)
                        && table.inventory.getItem(1).isEmpty(), "Accepted foreign extract " + region);
                table.inventory.setItem(1, wrong);
                test.assertFalse(plan.matches(input, level), "Matched foreign extract " + region);
                paused(test, table, 250, region + " wrong sample");
                table.inventory.removeItem(1, 1);
            }
            insert(test, table, slot, removed);
        }

        int limit = result.getMaxStackSize();
        table.inventory.setItem(OUT, result.copyWithCount(limit));
        paused(test, table, 250, region + " full output");
        table.automation.extractItem(OUT, limit, false);
        run(table, 30);
        int work = table.progress;
        test.assertTrue(work > 0 && work < 120 && table.data.get(0) == 250, "No partial batch " + region);
        table.inventory.setItem(OUT, result.copyWithCount(limit - count + 1));
        var registries = level.registryAccess();
        var saved = table.saveWithoutMetadata(registries);
        table.loadWithComponents(saved, registries);
        paused(test, table, 250, region + " one space short");
        // Rebind only this machine. Other GameTests share the world's recipe manager.
        var same = new ForgingPlan(plan.inputs, plan.cost, plan.ticks, plan.result(), plan.upgrade, plan.operation);
        table.process(new RecipeHolder<>(holder.id(), same));
        test.assertTrue(table.progress == work, "Equivalent reload lost work " + region);
        var changed = new ForgingPlan(plan.inputs, plan.cost, plan.ticks, result.copyWithCount(count + 1),
                plan.upgrade, plan.operation);
        table.process(new RecipeHolder<>(holder.id(), changed));
        test.assertTrue(table.progress == 0 && table.data.get(0) == 250, "Changed yield inherited work " + region);
        table.loadWithComponents(saved, registries);
        test.assertTrue(ItemStack.matches(table.automation.extractItem(OUT, 1, false), result.copyWithCount(1)),
                "Lost stored output " + region);
        run(table, 1);
        test.assertTrue(table.progress > work && table.data.get(0) == 250, "Failed to resume " + region);
        // The crank accelerates lifts, but the final falling stroke advances one work tick at a time.
        for (int i = 0; i < 120 && table.progress < 119; i++) run(table, 1);
        test.assertTrue(table.progress == 119 && table.data.get(0) == 250
                && ItemStack.matches(table.inventory.getItem(OUT), result.copyWithCount(limit - count)),
                "Paid before the final blow " + region);
        for (int i = 0; i < OUT; i++) {
            test.assertTrue(ItemStack.matches(table.inventory.getItem(i), stacks.get(i)), "Early debit " + region);
        }
        run(table, 1);
        table.loadWithComponents(table.saveWithoutMetadata(registries), registries);
        run(table, 1);
        test.assertTrue(ItemStack.matches(table.automation.extractItem(OUT, 64, false), result.copyWithCount(limit))
                && table.inventory.isEmpty() && table.data.get(0) == 0 && table.progress == 0
                && table.saveWithoutMetadata(registries).getLong("Batch") == 1, "Wrong payout or extra vial " + region);
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void echoBatchPaymentAndReload(GameTestHelper test) {
        checkBatch(test, Infusion.ECHO, 4);
    }

    @GameTest(template = "root_walk_test")
    public static void tideBatchPaymentAndReload(GameTestHelper test) {
        checkBatch(test, Infusion.TIDE, 5);
    }

    private static BlockHitResult hit(BlockPos pos, int x, int z) {
        return new BlockHitResult(pos.getCenter().add(x / 16.0 - .5, .5, z / 16.0 - .5), Direction.UP, pos, false);
    }

    private static void place(GameTestHelper test, Player player, BlockPos pos, int x, int z, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var level = test.getLevel();
        level.getBlockState(pos).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit(pos, x, z));
        test.assertTrue(player.getMainHandItem().isEmpty(), "Research table did not take " + x + ", " + z);
    }

    private static void twoBatches(GameTestHelper test, Infusion region, int count) {
        var level = test.getLevel();
        var table = forge(test);
        var stacks = inputs(region, count - 1);
        for (int i = 0; i < OUT; i++) insert(test, table, i, stacks.get(i).copy());
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 500), FluidAction.EXECUTE);
        run(table, 120);
        var first = table.automation.extractItem(OUT, 64, false);
        var drink = new ItemStack(region.vial.get(), count);
        test.assertTrue(ItemStack.matches(first, drink) && table.inventory.isEmpty() && table.data.get(0) == 250,
                "First batch returned an extra sample bottle or charged incorrectly " + region);

        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos, Pyrion.RESEARCH_TABLE.get().defaultBlockState());
        var desk = (ResearchTable.Top) level.getBlockEntity(pos);
        place(test, player, pos, 4, 4, new ItemStack(Pyrion.STEEL_PLATE.get()));
        place(test, player, pos, 12, 4, new ItemStack(Pyrion.CRUCIBLE.get()));
        place(test, player, pos, 12, 12, first.split(1));
        level.getBlockState(pos).useWithoutItem(level, player, hit(pos, 4, 4));
        test.assertTrue(desk.pieces.getFirst().session != null, "Could not start transfer " + region);
        test.runAfterDelay(62, () -> {
            test.assertTrue(desk.pieces.size() == 3 && ItemStack.matches(desk.pieces.getFirst().sample, stacks.getFirst())
                    && ItemStack.matches(desk.pieces.get(1).sample, new ItemStack(Pyrion.CRUCIBLE.get()))
                    && ItemStack.matches(desk.pieces.getLast().sample, new ItemStack(Pyrion.VIAL.get())),
                    "Transfer must preserve the crucible and return one empty vial " + region);
            DriveGameTest.crank(level, table.getBlockPos().west(2));
            insert(test, table, 0, desk.remove(desk.pieces.getFirst()));
            insert(test, table, 2, stacks.get(2).copy());
            insert(test, table, 3, desk.remove(desk.pieces.getLast()));
            // Supply one spare in addition to the returned vial. Only the exact recipe count may be spent.
            insert(test, table, 3, stacks.get(3).copy());
            paused(test, table, 250, region + " second batch without fresh sample");
            insert(test, table, 1, stacks.get(1).copy());
            run(table, 120);
            test.assertTrue(ItemStack.matches(table.inventory.removeItem(3, 64), new ItemStack(Pyrion.VIAL.get())),
                    "Lost spare vial or returned a second sample bottle " + region);

            var other = test.makeMockPlayer(GameType.SURVIVAL);
            var a = new ForgingMenu(1, player.getInventory(), table.inventory, table.data);
            var b = new ForgingMenu(2, other.getInventory(), table.inventory, table.data);
            a.clicked(OUT, 0, ClickType.QUICK_MOVE, player);
            b.clicked(OUT, 0, ClickType.QUICK_MOVE, other);
            int received = player.getInventory().countItem(region.vial.get());
            test.assertTrue(received == count && first.getCount() + received == 2 * count - 1
                    && other.getInventory().countItem(region.vial.get()) == 0
                    && player.getInventory().countItem(Pyrion.VIAL.get()) == 0 && desk.pieces.size() == 1
                    && table.inventory.isEmpty() && table.data.get(0) == 0
                    && table.saveWithoutMetadata(level.registryAccess()).getLong("Batch") == 2,
                    "Incorrect two-batch balance or duplicate pickup " + region);
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 100)
    public static void echoTransferAndSharedPickup(GameTestHelper test) {
        twoBatches(test, Infusion.ECHO, 4);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 100)
    public static void tideTransferAndSharedPickup(GameTestHelper test) {
        twoBatches(test, Infusion.TIDE, 5);
    }
}
