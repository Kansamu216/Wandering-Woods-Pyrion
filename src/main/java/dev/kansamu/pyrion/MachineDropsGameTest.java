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
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class MachineDropsGameTest {
    private static final BlockPos BASE = new BlockPos(6, 3, 6);

    private static WorkshopMachine place(GameTestHelper test, ItemStack item) {
        var root = test.absolutePos(BASE);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(root.getX() + .5, root.getY(), root.getZ() - 2, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        test.setBlock(BASE.below(), Blocks.STONE);
        var hit = new BlockHitResult(root.getBottomCenter(), Direction.UP, root.below(), false);
        var result = item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        test.assertTrue(result.consumesAction() && item.isEmpty(), "Placement must consume one machine");
        return (WorkshopMachine) test.getLevel().getBlockEntity(root);
    }

    private static ItemStack dismantle(GameTestHelper test, BlockPos part, boolean byPlayer, ItemStack... cargo) {
        var level = test.getLevel();
        var root = test.absolutePos(BASE);
        var state = level.getBlockState(part);
        var entity = level.getBlockEntity(part);
        var preview = Block.getDrops(state, level, part, entity);
        test.assertTrue(preview.size() == 1 && preview.getFirst().is(state.getBlock().asItem()), "Missing machine loot");
        if (byPlayer) {
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MachineTest"));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            test.assertTrue(player.gameMode.destroyBlock(part), "Survival harvest failed");
        } else {
            test.assertTrue(level.destroyBlock(part, true), "Automated harvest failed");
        }
        test.assertTrue(level.isEmptyBlock(root) && level.isEmptyBlock(part)
                && Block.getDrops(state, level, part, entity).isEmpty(), "Removed part still produces loot");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(3));
        test.assertTrue(drops.size() == 1 + cargo.length, "Wrong number of drops for " + state + ": " + drops);
        for (var expected : cargo) {
            test.assertTrue(drops.stream().filter(e -> ItemStack.matches(e.getItem(), expected)).count() == 1,
                    "Lost or duplicated " + expected);
        }
        var machine = drops.stream().filter(e -> e.getItem().is(state.getBlock().asItem())).findFirst().orElseThrow();
        var item = machine.getItem().copy();
        test.assertTrue(item.getCount() == 1 && ItemStack.matches(preview.getFirst(), item), "Loot preview changed the yield");
        drops.forEach(ItemEntity::discard);
        return item;
    }

    private static void smelt(GameTestHelper test, SteelFurnace furnace) {
        var level = test.getLevel();
        var root = furnace.getBlockPos();
        DriveGameTest.crank(level, root.west(2));
        furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT));
        furnace.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL));
        for (int i = 0; i < SteelFurnace.TICKS; i++) SteelFurnace.tick(level, root, furnace.getBlockState(), furnace);
        test.assertTrue(ItemStack.matches(furnace.inventory.getItem(SteelFurnace.OUTPUT), new ItemStack(SteelGear.INGOT.get())),
                "Expected one steel ingot");
    }

    @GameTest(template = "root_walk_test")
    public static void secondIngotAfterDismantling(GameTestHelper test) {
        var root = test.absolutePos(BASE);
        var furnace = (SteelFurnace) place(test, new ItemStack(Pyrion.STEEL_FURNACE.get()));
        var dose = new FluidStack(Pyrion.SOURCE.get(), Kiln.BATCH);
        test.assertTrue(furnace.inlet().fill(dose, FluidAction.EXECUTE) == 250, "Initial crystal batch rejected");
        smelt(test, furnace);
        test.assertTrue(furnace.data.get(1) == 125, "Wrong first batch cost");
        var hood = SteelFurnaceBlock.location(root, Direction.NORTH, 17);
        var packed = dismantle(test, hood, true, new ItemStack(SteelGear.INGOT.get()));
        test.assertTrue(furnace.inlet().fill(dose, FluidAction.EXECUTE) == 0, "Detached inlet accepted fluid");
        var rebuilt = (SteelFurnace) place(test, packed);
        test.assertTrue(rebuilt.inventory.isEmpty() && rebuilt.data.get(1) == 125, "Hood lost fluid or copied the ingot");
        var port = SteelFurnaceBlock.location(root, Direction.NORTH, SteelFurnaceBlock.PORT);
        var level = test.getLevel();
        var oldPort = level.getBlockEntity(port);
        rebuilt = (SteelFurnace) place(test, dismantle(test, port, false));
        test.assertTrue(rebuilt.data.get(1) == 125, "Port lost the second dose");
        test.assertTrue(Block.getDrops(level.getBlockState(port), level, port, oldPort).isEmpty(),
                "Detached port returned the new furnace");
        rebuilt = (SteelFurnace) place(test, dismantle(test, root, true));
        test.assertTrue(rebuilt.data.get(1) == 125, "Controller lost the second dose");
        smelt(test, rebuilt);
        test.assertTrue(rebuilt.data.get(1) == 0, "Second ingot did not use the recovered dose");
        var empty = dismantle(test, root.west(), true, new ItemStack(SteelGear.INGOT.get()));
        test.assertTrue(!empty.has(DataComponents.BLOCK_ENTITY_DATA), "Empty furnace retained payload");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void blockedKilnKeepsRemainingPour(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(BASE);
        var kiln = (Kiln) place(test, new ItemStack(Pyrion.CORE.get()));
        level.setBlockAndUpdate(root.east(2), Pyrion.TANK.get().defaultBlockState());
        var receiver = ((Tank) level.getBlockEntity(root.east(2))).port();
        receiver.fill(new FluidStack(Pyrion.SOURCE.get(), Tank.UNIT - 73), FluidAction.EXECUTE);
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get(), 2));
        kiln.setItem(1, new ItemStack(Items.COAL, 2));
        for (int i = 0; i <= Kiln.DURATION; i++) Kiln.tick(level, root, kiln.getBlockState(), kiln);
        var heat = kiln.saveWithoutMetadata(level.registryAccess()).getInt("Heat");
        test.assertTrue(heat > 0 && kiln.menuValue(2) == 177 && receiver.getFluidInTank(0).getAmount() == Tank.UNIT,
                "Expected a partial pour and unspent heat");
        var packed = dismantle(test, root.east(), true, new ItemStack(Pyrion.CRYSTAL.get()), new ItemStack(Items.COAL));
        test.assertTrue(kiln.output.drain(250, FluidAction.EXECUTE).isEmpty(), "Old outlet duplicated the pour");
        var rebuilt = (Kiln) place(test, packed);
        test.assertTrue(rebuilt.isEmpty() && rebuilt.menuValue(2) == 177
                && rebuilt.saveWithoutMetadata(level.registryAccess()).getInt("Heat") == heat, "Wrong kiln contents");
        receiver.drain(177, FluidAction.EXECUTE);
        Kiln.tick(level, root, rebuilt.getBlockState(), rebuilt);
        test.assertTrue(rebuilt.menuValue(2) == 0 && receiver.getFluidInTank(0).getAmount() == Tank.UNIT,
                "Recovered pour did not reach its receiver");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void potKeepsBothLiquidsAndReturnsNoteOnce(GameTestHelper test) {
        var root = test.absolutePos(BASE);
        var pot = (Apothecary.Contents) place(test, new ItemStack(Pyrion.MECHANICAL_POT.get()));
        var note = ResearchNote.inscribe(new ItemStack(Pyrion.RESEARCH_NOTE.get()), "glue");
        pot.items.set(Apothecary.NOTE, note.copy());
        pot.items.set(Apothecary.SOURCE, new ItemStack(Items.CLAY_BALL));
        pot.inlet(WorkshopFace.WATER_IN).fill(new FluidStack(Fluids.WATER, 713), FluidAction.EXECUTE);
        pot.inlet(WorkshopFace.FLUID_IN).fill(new FluidStack(Pyrion.SOURCE.get(), 161), FluidAction.EXECUTE);
        var packed = dismantle(test, root.east(), true, note, new ItemStack(Items.CLAY_BALL));
        var rebuilt = (Apothecary.Contents) place(test, packed);
        test.assertTrue(rebuilt.items.stream().allMatch(ItemStack::isEmpty) && rebuilt.water == 713 && rebuilt.pyrion == 161,
                "Pot duplicated ingredients or lost liquid");
        var moved = (Apothecary.Contents) place(test, dismantle(test, root.south(), false));
        test.assertTrue(moved.water == 713 && moved.pyrion == 161, "Rear port changed the liquid balance");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void movingFurnaceKeepsItsCargo(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(BASE);
        var furnace = (SteelFurnace) place(test, new ItemStack(Pyrion.STEEL_FURNACE.get()));
        furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, 3));
        furnace.inlet().fill(new FluidStack(Pyrion.SOURCE.get(), 333), FluidAction.EXECUTE);
        var snapshot = furnace.saveWithoutMetadata(level.registryAccess());
        level.removeBlock(root, true);
        test.assertTrue(level.getBlockState(root.east()).is(Pyrion.STEEL_FURNACE.get())
                && Block.getDrops(level.getBlockState(root.east()), level, root.east(), null).isEmpty(),
                "A moving shell dismantled the frame or issued another machine");
        for (int i = 0; i < SteelFurnaceBlock.CELLS; i++) {
            if (i != SteelFurnaceBlock.CORE) level.removeBlock(SteelFurnaceBlock.location(root, Direction.NORTH, i), true);
        }
        test.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(3)).isEmpty(),
                "Moving a furnace spilled its cargo");
        var moved = (SteelFurnace) place(test, new ItemStack(Pyrion.STEEL_FURNACE.get()));
        moved.loadWithComponents(snapshot, level.registryAccess());
        var packed = dismantle(test, root, false, new ItemStack(Items.IRON_INGOT, 3));
        var rebuilt = (SteelFurnace) place(test, packed);
        test.assertTrue(rebuilt.inventory.isEmpty() && rebuilt.data.get(1) == 333, "Moved cargo settled twice");
        test.succeed();
    }
}
