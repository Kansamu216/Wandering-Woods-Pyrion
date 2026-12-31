package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SharedMachineMenuGameTest {
    private static Player open(GameTestHelper test, BlockPos root, String name, boolean sneak) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), name)) {
            @Override public OptionalInt openMenu(MenuProvider provider) {
                containerMenu = provider.createMenu(1, getInventory(), this);
                return OptionalInt.of(1);
            }
        };
        player.setPos(root.north(2).getBottomCenter());
        player.setShiftKeyDown(sneak);
        var hit = new BlockHitResult(root.getCenter(), Direction.NORTH, root, false);
        level.getBlockState(root).useWithoutItem(level, player, hit);
        player.setShiftKeyDown(false);
        test.assertTrue(player.containerMenu.stillValid(player), "Invalid menu for " + name);
        return player;
    }

    @GameTest(template = "root_walk_test")
    public static void kilnRemainderCannotAcceptQuickMovedBuckets(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(5, 2, 5));
        var frame = Pyrion.CORE.get();
        var state = frame.defaultBlockState().setValue(KilnBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        level.setBlockAndUpdate(root.east(2), Pyrion.TANK.get().defaultBlockState());
        var kiln = (Kiln) level.getBlockEntity(root);
        var first = open(test, root, "KilnFirst", false);
        var second = open(test, root, "KilnSecond", false);
        var a = (KilnMenu) first.containerMenu;
        var b = (KilnMenu) second.containerMenu;
        first.getInventory().setItem(9, new ItemStack(Pyrion.CRYSTAL.get()));
        first.getInventory().setItem(10, new ItemStack(Items.LAVA_BUCKET));
        a.clicked(2, 0, ClickType.QUICK_MOVE, first);
        a.clicked(3, 0, ClickType.QUICK_MOVE, first);
        Kiln.tick(level, root, kiln.getBlockState(), kiln);
        var bucket = new ItemStack(Items.BUCKET);
        test.assertTrue(ItemStack.matches(kiln.getItem(1), bucket), "Missing ignition remainder");

        second.getInventory().setItem(9, bucket.copyWithCount(3));
        b.clicked(2, 0, ClickType.QUICK_MOVE, second);
        test.assertTrue(ItemStack.matches(kiln.getItem(1), bucket)
                && second.getInventory().countItem(Items.BUCKET) == 3, "Merged empty buckets into fuel");
        a.clicked(1, 0, ClickType.QUICK_MOVE, first);
        b.clicked(1, 0, ClickType.QUICK_MOVE, second);
        test.assertTrue(kiln.getItem(1).isEmpty() && first.getInventory().countItem(Items.BUCKET) == 1
                && second.getInventory().countItem(Items.BUCKET) == 3, "Shared fuel slot paid twice");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void simultaneousSwapPaysOnce(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 4, 8));
        var frame = Pyrion.ASSEMBLY_TABLE.get();
        var state = frame.defaultBlockState();
        level.setBlockAndUpdate(root, state);
        frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (AssemblyTable) level.getBlockEntity(root);
        var first = open(test, root, "SwapFirst", false);
        var second = open(test, root, "SwapSecond", false);
        var a = (AssemblyMenu) first.containerMenu;
        var b = (AssemblyMenu) second.containerMenu;
        var pick = new ItemStack(DrivenTools.PICKAXE.get());
        var oldCore = new ItemStack(InlayCore.AMPLIFY.get());
        var replacement = new ItemStack(InlayCore.SPREAD.get());
        table.inventory.setItem(0, GearModule.with(pick, oldCore));
        table.inventory.setItem(5, replacement.copy());
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 200), FluidAction.EXECUTE);
        int swap = EquipmentAssembly.Operation.SWAP.ordinal();
        test.assertTrue(a.clickMenuButton(first, swap) && !b.clickMenuButton(second, swap), "Double swap start");
        b.clicked(5, 0, ClickType.QUICK_MOVE, second);
        test.assertTrue(ItemStack.matches(table.inventory.getItem(5), replacement), "Locked core released");
        DriveGameTest.crank(level, root.west(2));
        for (int tick = 0; tick < 40; tick++) AssemblyTable.tick(level, root, table.getBlockState(), table);
        b.clicked(AssemblyMenu.OUTPUT, 0, ClickType.PICKUP, second);
        a.clicked(AssemblyMenu.OUTPUT, 0, ClickType.PICKUP, first);
        a.clicked(AssemblyMenu.RETURN, 0, ClickType.QUICK_MOVE, first);
        b.clicked(AssemblyMenu.RETURN, 0, ClickType.QUICK_MOVE, second);
        test.assertTrue(ItemStack.matches(b.getCarried(), GearModule.with(pick, replacement))
                && a.getCarried().isEmpty() && first.getInventory().countItem(oldCore.getItem()) == 1
                && second.getInventory().countItem(oldCore.getItem()) == 0 && table.inventory.isEmpty()
                && a.reading(0) == 100 && b.reading(0) == 100, "Swap mispaid product, core or fluid");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void sharedForgePickupAndDismantling(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(5, 2, 5));
        var frame = Pyrion.FORGING_TABLE.get();
        var state = frame.defaultBlockState();
        level.setBlockAndUpdate(root, state);
        frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(root);
        var first = open(test, root, "ForgeFirst", true);
        var second = open(test, root, "ForgeSecond", true);
        var a = (ForgingMenu) first.containerMenu;
        var b = (ForgingMenu) second.containerMenu;
        int output = ForgingTable.OUTPUT;
        var plate = Pyrion.STEEL_PLATE.get();

        // Two handlers in one server tick, with no broadcast to the second viewer between clicks.
        table.inventory.setItem(output, new ItemStack(plate, 2));
        a.clicked(output, 0, ClickType.QUICK_MOVE, first);
        b.clicked(output, 0, ClickType.QUICK_MOVE, second);
        test.assertTrue(first.getInventory().countItem(plate) == 2 && second.getInventory().countItem(plate) == 0
                && table.inventory.isEmpty(), "Shared output paid twice");

        table.inventory.setItem(output, new ItemStack(plate, 2));
        b.clicked(output, 1, ClickType.PICKUP, second);
        var shell = frame.location(root, Direction.NORTH, frame.count() - 1);
        level.destroyBlock(shell, true);
        test.assertTrue(level.isEmptyBlock(root) && !a.stillValid(first) && !b.stillValid(second),
                "Removed forge left a live menu");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(3)).stream()
                .map(ItemEntity::getItem).filter(s -> s.is(plate)).mapToInt(ItemStack::getCount).sum();
        test.assertTrue(drops == 1 && ItemStack.matches(b.getCarried(), new ItemStack(plate))
                && a.getCarried().isEmpty() && table.inventory.getItem(output).isEmpty()
                && table.automation.extractItem(output, 64, false).isEmpty(), "Cursor and drops lost or duplicated a plate");
        test.succeed();
    }
}
