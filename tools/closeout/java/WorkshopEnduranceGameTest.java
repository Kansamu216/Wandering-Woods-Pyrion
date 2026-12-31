package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

// Only included by -I tools/closeout/init.gradle. All work runs on normal server ticks.
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopEnduranceGameTest {
    @GameTest(template = "root_walk_test", batch = "workshop_endurance", timeoutTicks = 22000)
    public static void fourRoundsTo128Plates(GameTestHelper test) {
        new Line(test).step();
    }

    private static final int OUT = ForgingTable.OUTPUT;

    private record Stock(int crystals, int fuel, int iron, int coal, int tray, int feed, int plates, int boxed,
                         int kilnMb, int tankMb, int steelMb, int pressMb, int melting, int smelting, int rolling) {
        int totalMb() { return kilnMb + tankMb + steelMb + pressMb; }
        int products() { return plates + boxed; }
        boolean midBatch() {
            // Before the first hammer release, so a shaft cut must stop both machines immediately.
            return smelting > 0 && smelting < 80 && rolling > 0 && rolling < 15;
        }
    }

    private static final class Line {
        private final GameTestHelper test;
        private final ServerLevel level;
        // Leave earlier runs intact when repeating in the same test world.
        private final BlockPos steelPos, bufferPos, kilnPos, pressPos, boxPos;
        private Kiln kiln;
        private Tank tank;
        private SteelFurnace steel;
        private ForgingTable press;
        private IItemHandler hatch, charge, tray, feed, product, chest;
        private IFluidHandler outlet, buffer, inlet, rear;
        private boolean forced, unblocked, restarted, reloaded;
        private int round, produced, consumed, delivered, pulled;
        private long started, heldSince, idleSince;
        private Stock last, stopped;

        Line(GameTestHelper test) {
            this.test = test;
            level = test.getLevel();
            int offset = 16 * (int) (level.getGameTime() & 4095);
            steelPos = new BlockPos(208005 + offset, 210, 208005);
            // All north-facing, in one remote chunk. Tank between west outlet and east inlet.
            bufferPos = steelPos.east(2).south();
            kilnPos = bufferPos.east(2);
            pressPos = steelPos.south(5);
            boxPos = pressPos.east(3);
        }

        void step() {
            try {
                if (round == 0) {
                    build();
                    audit("empty");
                    startRound();
                }
                check(test.getTick() - started < 5200, "Round stalled");
                if (forced) {
                    if (runTick()) {
                        release();
                        test.succeed();
                        return;
                    }
                } else {
                    tryReload();
                }
                test.runAfterDelay(1, this::step);
            } catch (RuntimeException | Error failure) {
                release();
                throw failure;
            }
        }

        private void force() {
            forced = level.setChunkForced(steelPos.getX() >> 4, steelPos.getZ() >> 4, true);
            check(forced, "Fixture chunk already forced");
        }

        private void release() {
            if (forced) level.setChunkForced(steelPos.getX() >> 4, steelPos.getZ() >> 4, false);
            forced = false;
        }

        private void build() {
            force();
            for (var cell : BlockPos.betweenClosed(steelPos.west(4).north(), kilnPos.offset(2, 3, 6))) {
                check(level.isEmptyBlock(cell), "Occupied fixture at " + cell);
            }
            place(kilnPos, Pyrion.CORE.get());
            place(steelPos, Pyrion.STEEL_FURNACE.get());
            place(pressPos, Pyrion.FORGING_TABLE.get());
            level.setBlockAndUpdate(bufferPos, Pyrion.TANK.get().defaultBlockState());
            level.setBlockAndUpdate(boxPos, Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(steelPos.west(3), Pyrion.CRANK.get().defaultBlockState());
            level.setBlockAndUpdate(pressPos.west(3), Pyrion.CRANK.get().defaultBlockState());
            connect();
            bind();
        }

        private void place(BlockPos pos, Block block) {
            var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
            level.setBlockAndUpdate(pos, state);
            block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        }

        private void connect() {
            level.setBlockAndUpdate(steelPos.west(2), Pyrion.SHAFT.get().defaultBlockState());
            level.setBlockAndUpdate(pressPos.west(2), Pyrion.SHAFT.get().defaultBlockState());
        }

        private void bind() {
            kiln = (Kiln) level.getBlockEntity(kilnPos);
            tank = (Tank) level.getBlockEntity(bufferPos);
            steel = (SteelFurnace) level.getBlockEntity(steelPos);
            press = (ForgingTable) level.getBlockEntity(pressPos);
            check(kiln != null && tank != null && steel != null && press != null && kiln.directSide() == null,
                    "Missing controller or kiln bypass");
            var items = Capabilities.ItemHandler.BLOCK;
            hatch = level.getCapability(items, kilnPos.above(2), Direction.UP);
            charge = level.getCapability(items, steelPos.above(2), Direction.UP);
            tray = level.getCapability(items, steelPos, Direction.NORTH);
            feed = level.getCapability(items, pressPos.east().above(), Direction.UP);
            product = level.getCapability(items, pressPos.above(), Direction.NORTH);
            chest = level.getCapability(items, boxPos, Direction.UP);
            check(hatch != null && charge != null && tray != null && feed != null && product != null && chest != null,
                    "Missing sided inventory");
            var fluids = Capabilities.FluidHandler.BLOCK;
            outlet = level.getCapability(fluids, kilnPos.west(), Direction.WEST);
            buffer = level.getCapability(fluids, bufferPos, Direction.WEST);
            inlet = level.getCapability(fluids, bufferPos.west(), Direction.EAST);
            rear = level.getCapability(fluids, pressPos.south(), Direction.SOUTH);
            check(outlet != null && buffer != null && inlet != null && rear != null && buffer.getTankCapacity(0) == 8000,
                    "Missing fluid port or unexpected tank group");
        }

        private void startRound() {
            round++;
            started = test.getTick();
            supply(hatch, 0, new ItemStack(Pyrion.CRYSTAL.get(), 16));
            supply(hatch, 1, new ItemStack(Items.COAL));
            supply(charge, SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, 32));
            supply(charge, SteelFurnace.COAL, new ItemStack(Items.COAL, 32));
            audit("charged");
        }

        private void supply(IItemHandler port, int slot, ItemStack stack) {
            check(port.getStackInSlot(slot).isEmpty() && port.insertItem(slot, stack.copy(), true).isEmpty()
                    && port.getStackInSlot(slot).isEmpty() && port.insertItem(slot, stack.copy(), false).isEmpty()
                    && ItemStack.matches(stack, port.getStackInSlot(slot)), "Bad charge " + stack);
        }

        // No stock outside inventories between calls. Only the actual extraction may be inserted.
        private void move(IItemHandler from, int src, IItemHandler to, int dst, int count) {
            var before = from.getStackInSlot(src).copy();
            var target = to.getStackInSlot(dst).copy();
            var preview = from.extractItem(src, count, true);
            check(before.getCount() == count && ItemStack.matches(before, preview)
                    && to.insertItem(dst, preview, true).isEmpty() && ItemStack.matches(before, from.getStackInSlot(src))
                    && ItemStack.matches(target, to.getStackInSlot(dst)), "Transfer simulation changed stock");
            var actual = from.extractItem(src, count, false);
            check(ItemStack.matches(before, actual) && from.getStackInSlot(src).isEmpty()
                    && to.insertItem(dst, actual, false).isEmpty()
                    && ItemStack.matches(before.copyWithCount(count + target.getCount()), to.getStackInSlot(dst)),
                    "Lost or duplicated transfer " + before);
        }

        private boolean runTick() {
            ((DriveUnit) level.getBlockEntity(steelPos.west(3))).turn(false);
            ((DriveUnit) level.getBlockEntity(pressPos.west(3))).turn(false);
            var s = audit(null);
            if (s.tray != 0) {
                move(tray, SteelFurnace.OUTPUT, feed, 0, 1);
                s = audit(null);
            }

            // The product face is extraction-only. Keep rounds 1 and 2 on the anvil and
            // challenge the real stack of 64 with the next two ingots, without seeding plates.
            if (round == 3 && !unblocked) {
                check(s.plates == 64 && s.boxed == 0 && s.rolling == 0, "Full tray changed");
                if (s.feed < 2) return false;
                check(s.feed == 2 && MechanicalDrive.input(press, 4).running(), "Invalid blockage setup");
                if (heldSince == 0) {
                    heldSince = test.getTick();
                    report("full");
                } else {
                    check(press.data.get(4) == 2, "Press did not report blocked output");
                    if (test.getTick() - heldSince >= 90) {
                        move(product, OUT, chest, 0, 64);
                        unblocked = true;
                        audit("unblocked");
                    }
                }
                return false;
            }

            if (round == 3 && !restarted) {
                if (stopped != null) {
                    check(stopped.equals(s) && steel.data.get(2) == 4 && press.data.get(4) == 5,
                            "Work or stock changed without shafts");
                    if (test.getTick() - heldSince >= 40) {
                        connect();
                        check(powered(), "Shaft reconnection failed");
                        report("reconnected");
                        restarted = true;
                    }
                    return false;
                }
                if (s.crystals == 0 && s.kilnMb == 0 && s.midBatch()) {
                    check(powered(), "Missing power before shaft cut");
                    stopped = s;
                    heldSince = test.getTick();
                    level.removeBlock(steelPos.west(2), false);
                    level.removeBlock(pressPos.west(2), false);
                    report("shafts-out");
                    return false;
                }
            }

            if (round == 4 && !reloaded && s.midBatch() && s.melting > 0 && s.melting < 65
                    && s.tankMb > 0 && s.steelMb == 125 && s.plates > 0) {
                check(powered(), "Missing power before unload");
                report("unforcing");
                release();
                return false;
            }

            if (s.products() != 32 * round) return false;
            check(s.totalMb() == 0 && s.melting == 0 && s.smelting == 0 && s.rolling == 0
                    && kiln.isEmpty() && steel.inventory.isEmpty() && s.feed == 0
                    && produced == 4000 * round && consumed == produced && delivered == produced && pulled == produced,
                    "Round did not drain");
            if (round == 3) check(unblocked && restarted, "Missed shaft or blockage trial");
            if (round == 4) check(reloaded, "Missed chunk cycle");
            if (round >= 3 && s.plates > 0) {
                move(product, OUT, chest, 1, 32);
                s = audit("collected");
            }
            if (round < 4) {
                report("round-end");
                startRound();
                return false;
            }
            if (idleSince == 0) idleSince = test.getTick();
            if (test.getTick() - idleSince < 140) return false;
            check(s.boxed == 128 && press.inventory.isEmpty() && produced == 16000 && consumed == 16000,
                    "Bad final stock");
            report("drained");
            return true;
        }

        private boolean powered() {
            return MechanicalDrive.input(steel, 4).running() && MechanicalDrive.input(press, 4).running();
        }

        private void tryReload() {
            // Unforcing is asynchronous. Do not look up anything in the chunk until all owners retire.
            if (level.isLoaded(steelPos) || !kiln.isRemoved() || !tank.isRemoved()
                    || !steel.isRemoved() || !press.isRemoved()) return;
            check(buffer.getTankCapacity(0) == 0 && feed.getStackInSlot(0).isEmpty()
                    && product.extractItem(OUT, 1, true).isEmpty() && !level.isLoaded(steelPos), "Stale port still active");
            // The final server tick can land after the release request. Compare against the
            // retired controllers, not a manually re-applied save tag or the request timestamp.
            int melting = kiln.menuValue(0), smelting = steel.data.get(0), rolling = press.data.get(1);
            check(melting >= last.melting && smelting >= last.smelting && rolling >= last.rolling,
                    "Work lost while unloading");
            report("retired work=" + melting + "/" + smelting + "/" + rolling);
            force();
            check(level.getBlockEntity(kilnPos) != kiln && level.getBlockEntity(bufferPos) != tank
                    && level.getBlockEntity(steelPos) != steel && level.getBlockEntity(pressPos) != press,
                    "Reused retired controller");
            bind();
            var before = last;
            var restored = audit("reloaded");
            check(restored.melting == melting && restored.smelting == smelting && restored.rolling == rolling
                    && restored.feed == before.feed && restored.plates == before.plates && restored.boxed == before.boxed
                    && restored.steelMb == before.steelMb && restored.tankMb == before.tankMb,
                    "Reload changed work, stock or fuel");
            reloaded = true;
        }

        private int count(Container owner, IItemHandler port, int slot, Item expected) {
            var stack = owner.getItem(slot);
            check((stack.isEmpty() || stack.is(expected) && stack.getCount() <= stack.getMaxStackSize())
                    && ItemStack.matches(stack, port.getStackInSlot(slot)), "Unexpected stack or port mismatch at slot " + slot);
            return stack.getCount();
        }

        private int liquid(IFluidHandler port, int stored) {
            var fluid = port.getFluidInTank(0);
            check((stored == 0 || Tank.isPyrion(fluid)) && fluid.getAmount() == stored,
                    "Fluid mismatch " + fluid + " vs " + stored);
            return stored;
        }

        private Stock audit(String event) {
            var box = (Container) level.getBlockEntity(boxPos);
            int boxed = 0;
            for (int i = 0; i < box.getContainerSize(); i++) boxed += count(box, chest, i, Pyrion.STEEL_PLATE.get());
            for (int i = 1; i < OUT; i++) check(press.inventory.getItem(i).isEmpty(), "Stray forge input");
            var s = new Stock(count(kiln, hatch, 0, Pyrion.CRYSTAL.get()), count(kiln, hatch, 1, Items.COAL),
                    count(steel.inventory, charge, SteelFurnace.IRON, Items.IRON_INGOT),
                    count(steel.inventory, charge, SteelFurnace.COAL, Items.COAL),
                    count(steel.inventory, tray, SteelFurnace.OUTPUT, SteelGear.INGOT.get()),
                    count(press.inventory, feed, 0, SteelGear.INGOT.get()),
                    count(press.inventory, product, OUT, Pyrion.STEEL_PLATE.get()), boxed,
                    liquid(outlet, kiln.menuValue(2)), liquid(buffer, tank.stored().getAmount()),
                    liquid(inlet, steel.data.get(1)), liquid(rear, press.data.get(0)),
                    kiln.menuValue(0), steel.data.get(0), press.data.get(1));

            // A tick either produces or empties the kiln buffer, and either funds or
            // settles a 120-tick smelt. Measure those edges separately from recipe counts.
            var prev = last;
            last = s;
            if (prev != null) {
                int melt = s.kilnMb - prev.kilnMb;
                int dose = s.steelMb - prev.steelMb;
                // Also catch a reset on the first recipe lookup after reloading or reconnecting.
                check((s.melting >= prev.melting || melt == 250)
                        && (s.smelting >= prev.smelting || dose == -125)
                        && (s.rolling >= prev.rolling || s.products() == prev.products() + 2),
                        "Work regressed without settlement");
                produced += Math.max(melt, 0);
                delivered += Math.max(-melt, 0);
                pulled += Math.max(dose, 0);
                consumed += Math.max(-dose, 0);
            }
            check(s.fuel == (s.crystals == 16 && s.melting == 0 ? 1 : 0), "Unexpected kiln fuel use");
            check(s.iron == s.coal && s.iron + s.tray + s.feed + s.products() == 32 * round
                    && s.products() % 2 == 0, "Iron, coal, ingot or plate imbalance");
            check(produced == (16 * round - s.crystals) * 250 && consumed == (32 * round - s.iron) * 125
                    && produced - consumed == s.totalMb() && delivered - pulled == s.tankMb && s.pressMb == 0,
                    "Liquid imbalance");
            check(level.getEntitiesOfClass(ItemEntity.class, new AABB(steelPos).inflate(7)).isEmpty(), "Dropped stock");
            if (event != null) report(event);
            else if (prev != null && s.kilnMb > prev.kilnMb) report("melt");
            else if (prev != null && s.steelMb < prev.steelMb) report("ingot");
            else if (prev != null && s.products() > prev.products()) report("pair");
            else if (prev != null && (s.kilnMb < prev.kilnMb || s.steelMb > prev.steelMb)) report("transfer");
            return s;
        }

        private String status() {
            return "pos=" + steelPos.toShortString() + " round=" + round + " tick=" + test.getTick() + " " + last
                    + " produced=" + produced + " delivered=" + delivered + " pulled=" + pulled + " consumed=" + consumed;
        }

        private void report(String event) {
            System.out.println("WORKSHOP_ENDURANCE " + event + " " + status());
        }

        private void check(boolean ok, String message) {
            if (!ok) test.fail(message + " " + status());
        }
    }
}
