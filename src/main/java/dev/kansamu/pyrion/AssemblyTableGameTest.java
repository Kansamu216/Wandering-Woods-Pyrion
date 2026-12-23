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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class AssemblyTableGameTest {
    @GameTest(template = "root_walk_test")
    public static void assembleFromFrontPanel(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 4, 8));
        var frame = Pyrion.ASSEMBLY_TABLE.get();
        var state = frame.defaultBlockState();
        level.setBlockAndUpdate(root, state);
        frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (AssemblyTable) level.getBlockEntity(root);
        level.setBlockAndUpdate(root.south(2), Pyrion.TANK.get().defaultBlockState());
        var tank = (Tank) level.getBlockEntity(root.south(2));
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 2200), FluidAction.EXECUTE);
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 200), FluidAction.EXECUTE);
        tick(table, 1);
        test.assertTrue(tank.stored().getAmount() == 2200, "Idle table drained its neighbor");

        // FakePlayer normally discards menu requests. Use the provider installed by the block.
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AssemblyTest")) {
            @Override public OptionalInt openMenu(MenuProvider provider) {
                containerMenu = provider.createMenu(1, getInventory(), this);
                return OptionalInt.of(1);
            }
        };
        player.setPos(root.north(2).getBottomCenter());
        var panel = root.above();
        var hit = new BlockHitResult(panel.getCenter(), Direction.NORTH, panel, false);
        level.getBlockState(panel).useWithoutItem(level, player, hit);
        test.assertTrue(player.containerMenu instanceof AssemblyMenu, "Front panel did not open the assembly menu");
        var menu = (AssemblyMenu) player.containerMenu;
        loadChestplate(menu, player);
        test.assertTrue(menu.state() == 1 && !menu.clickMenuButton(player, 0), "Started without enough fluid");
        // The rear port polls once per ten world ticks, independently of when the test starts.
        test.runAfterDelay(11, () -> assemble(test, table, tank, player, menu));
    }

    private static void assemble(GameTestHelper test, AssemblyTable table, Tank tank, Player player, AssemblyMenu menu) {
        var level = test.getLevel();
        var root = table.getBlockPos();
        var product = SteelGear.DRIVEN_CHEST.get();
        test.assertTrue(menu.state() == 2 && menu.reading(0) == 1000 && menu.reading(1) == 1000
                && tank.stored().getAmount() == 1400, "Expected exactly 800 mB from the rear tank");
        test.assertTrue(table.liquidFraction() == .25f, "Measuring vial did not reflect the rear fill");
        menu.clicked(11, 0, ClickType.PICKUP, player);
        menu.clicked(11, 0, ClickType.QUICK_MOVE, player);
        test.assertTrue(menu.quickMoveStack(player, 11).isEmpty() && menu.getSlot(11).getItem().is(product)
                && !menu.getSlot(10).hasItem() && !menu.canTakeItemForPickAll(new ItemStack(product), menu.getSlot(11))
                && menu.getCarried().isEmpty() && player.getInventory().countItem(product) == 0, "Preview was collectible");

        test.assertTrue(menu.clickMenuButton(player, 0) && !menu.clickMenuButton(player, 0), "Expected one start");
        test.assertTrue(table.display().is(SteelGear.CHEST.get()) && table.fitting().is(product), "Missing staged chestplate");
        menu.clicked(0, 0, ClickType.PICKUP, player);
        menu.clicked(5, 0, ClickType.QUICK_MOVE, player);
        test.assertTrue(menu.getSlot(0).hasItem() && menu.getSlot(5).hasItem() && menu.getCarried().isEmpty(),
                "Started job released equipment or core");
        var crank = root.west(2);
        DriveGameTest.crank(level, crank);
        tick(table, 8);
        int work = menu.reading(2);
        level.removeBlock(crank, false);
        tick(table, 4);
        test.assertTrue(work == 8 * EquipmentAssembly.WORK / 240 && menu.reading(2) == work && menu.state() == 3 && menu.reading(0) == 1000
                        && table.fitting().is(product),
                "Lost progress or spent fluid during power interruption");
        DriveGameTest.crank(level, crank);
        tick(table, 231);
        test.assertTrue(!menu.getSlot(10).hasItem() && menu.reading(2) == 239 * EquipmentAssembly.WORK / 240, "Expected one more powered tick");
        tick(table, 1);
        test.assertTrue(menu.state() == 5 && menu.reading(0) == 0 && tank.stored().getAmount() == 1400,
                "Resumed assembly did not settle once");
        test.assertTrue(table.liquidFraction() == 0, "Measuring vial stayed full after assembly");
        test.assertTrue(table.display().is(product) && table.fitting().isEmpty(), "Stale assembly after release");
        menu.clicked(10, 0, ClickType.QUICK_MOVE, player);
        menu.clicked(10, 0, ClickType.QUICK_MOVE, player);
        test.assertTrue(player.getInventory().countItem(product) == 1 && !menu.getSlot(10).hasItem(),
                "Shift-click lost or duplicated the chestplate");

        loadChestplate(menu, player);
        tick(table, 1);
        test.assertTrue(menu.getSlot(11).getItem().is(product), "Missing preview before dismantling");
        var frame = Pyrion.ASSEMBLY_TABLE.get();
        level.destroyBlock(frame.location(root, Direction.NORTH, frame.count() - 1), true);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(3));
        test.assertTrue(level.isEmptyBlock(root) && drops.stream().anyMatch(e -> e.getItem().is(SteelGear.CHEST.get()))
                && drops.stream().noneMatch(e -> e.getItem().is(product)), "Dismantling lost the input or dropped a preview");
        test.succeed();
    }

    private static void loadChestplate(AssemblyMenu menu, Player player) {
        insert(menu, player, 0, SteelGear.CHEST.get());
        insert(menu, player, 2, Pyrion.FOCUS.get());
        insert(menu, player, 4, Pyrion.STEEL_PLATE.get());
        insert(menu, player, 5, Pyrion.GOLEM_CORE.get());
        insert(menu, player, 6, Pyrion.STEEL_PLATE.get());
    }

    private static void insert(AssemblyMenu menu, Player player, int slot, Item item) {
        player.getInventory().setItem(9, new ItemStack(item));
        menu.clicked(AssemblyMenu.RETURN + 1, 0, ClickType.PICKUP, player);
        menu.clicked(slot, 0, ClickType.PICKUP, player);
    }

    private static void tick(AssemblyTable table, int ticks) {
        for (int i = 0; i < ticks; i++) {
            AssemblyTable.tick(table.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }
}
