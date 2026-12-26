package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** South elevation for the +X tracking shot. Only the sails enter z=39 above the floor. */
final class AnimationLine {
    private AnimationLine() {}

    private static BlockPos at(int x) { return new BlockPos(x, -59, 38); }
    private static final BlockPos ANVIL = at(-29), DESK = at(-27), POT = at(-25), RACK = at(-23),
            MIXER = at(-20), KILN = at(-15), FURNACE = at(-10), PRESS = at(-5), ASSEMBLY = at(1),
            WHEEL = at(6).above(), HUB = at(15).above(3), STILL = at(20), TANK = at(22),
            PRECISION = at(27).above(3), OVERFLOW = at(-13).north(2);
    private static final List<BlockPos> POWERED = List.of(MIXER, FURNACE, PRESS, ASSEMBLY);
    private static final List<BlockPos> HUBS = List.of(HUB, PRECISION);
    private static final GameProfile OPERATOR = new GameProfile(
            UUID.fromString("392ee773-a368-43cc-970a-f4b32c878732"), "AnimationLine");

    private static void put(ServerLevel level, BlockPos pos, BlockState state) {
        if (!level.isEmptyBlock(pos) || !level.setBlockAndUpdate(pos, state))
            throw new IllegalStateException("AnimationLine placement " + pos + " " + state);
    }

    private static void front(ServerLevel level, BlockPos pos, Block block) {
        var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.SOUTH);
        put(level, pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }

    private static void drive(ServerLevel level, BlockPos pos, DriveBlock block, Direction facing) {
        put(level, pos, block.defaultBlockState().setValue(DriveBlock.FACING, facing));
    }

    static void build(ServerLevel level) {
        for (int x = -30; x <= 30; x++) for (int z = 36; z <= 39; z++) {
            Block tile = z < 39 ? Blocks.DEEPSLATE_BRICKS
                    : x % 5 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.WAXED_CUT_COPPER;
            level.setBlock(new BlockPos(x, -60, z), tile.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlockAndUpdate(POT.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        put(level, ANVIL, Pyrion.ANVIL.get().defaultBlockState());
        put(level, DESK, Pyrion.RESEARCH_TABLE.get().defaultBlockState());
        var top = (ResearchTable.Top) level.getBlockEntity(DESK);
        top.pieces.add(new ResearchPiece(top, 8, 8, Direction.SOUTH, new ItemStack(Pyrion.CRYSTAL.get())));
        top.setChanged();
        front(level, POT, Pyrion.BREW_POT.get());
        front(level, RACK, Pyrion.VIAL_RACK.get());
        var rack = (Apothecary.Contents) level.getBlockEntity(RACK);
        for (int i = 0; i < rack.items.size(); i++)
            rack.items.set(i, new ItemStack(i % 2 == 0 ? Pyrion.GLOW_VIAL.get() : Pyrion.VIAL.get()));
        rack.changed();

        front(level, MIXER, Pyrion.MECHANICAL_POT.get());
        front(level, KILN, Pyrion.CORE.get());
        front(level, FURNACE, Pyrion.STEEL_FURNACE.get());
        front(level, PRESS, Pyrion.FORGING_TABLE.get());
        front(level, ASSEMBLY, Pyrion.ASSEMBLY_TABLE.get());
        for (var root : POWERED) {
            // A transverse shaft exposes the side bearing and stub at each east socket.
            drive(level, root.east(2), Pyrion.SHAFT.get(), Direction.SOUTH);
            drive(level, root.east(2).north(), Pyrion.CRANK.get(), Direction.NORTH);
        }
        // Kiln east outlet to the furnace's rear west inlet. Prime only the first two doses.
        put(level, OVERFLOW, Pyrion.TANK.get().defaultBlockState());
        for (var pos : List.of(KILN.east(2), KILN.east(2).north(), FURNACE.west(2).north()))
            put(level, pos, Pyrion.PIPE.get().defaultBlockState());
        ((SteelFurnace) level.getBlockEntity(FURNACE)).inlet().fill(fluid(Kiln.BATCH), FluidAction.EXECUTE);

        // Like WorkshopScene, back-drive the dry wheel. Keep its entire 3x3 sweep open.
        var box = Pyrion.GEARBOX.get();
        drive(level, WHEEL, Pyrion.WHEEL.get(), Direction.SOUTH);
        drive(level, WHEEL.north(), box, Direction.SOUTH);
        drive(level, WHEEL.north().east(), Pyrion.SHAFT.get(), Direction.EAST);
        drive(level, WHEEL.north().east(2), box, Direction.SOUTH);
        drive(level, at(8).north(), box, Direction.SOUTH);
        drive(level, at(8), box, Direction.SOUTH);
        drive(level, at(9), Pyrion.SHAFT.get(), Direction.EAST);
        drive(level, at(10), box, Direction.SOUTH);
        drive(level, at(10).north(), box, Direction.SOUTH);
        drive(level, at(11).north(), box, Direction.SOUTH);
        drive(level, at(11), Pyrion.CRANK.get(), Direction.SOUTH);

        var still = Pyrion.STILL.get().defaultBlockState().setValue(SailHub.FRONT, Direction.SOUTH)
                .setValue(CondenserBlock.CELL, 1);
        put(level, STILL, still);
        Pyrion.STILL.get().setPlacedBy(level, STILL, still, null, ItemStack.EMPTY);
        put(level, TANK, Pyrion.TANK.get().defaultBlockState());
        put(level, STILL.east(), Pyrion.PIPE.get().defaultBlockState());
        // Visible initial level. Subsequent increases come only from condensed mist.
        ((Tank) level.getBlockEntity(TANK)).port().fill(fluid(3200), FluidAction.EXECUTE);
        var player = FakePlayerFactory.get(level, OPERATOR);
        for (var hub : HUBS) {
            for (int i = 1; i <= 3; i++)
                put(level, hub.below(i), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            var block = hub.equals(HUB) ? Pyrion.HUB.get() : Pyrion.PRECISION_HUB.get();
            put(level, hub, block.defaultBlockState().setValue(SailHub.FRONT, Direction.SOUTH));
            drive(level, hub.north(), Pyrion.SHAFT.get(), Direction.SOUTH);
            drive(level, hub.north(2), Pyrion.CRANK.get(), Direction.NORTH);
            var plan = SailAssembly.example(Direction.SOUTH);
            plan.parts().forEach((offset, state) -> put(level, hub.offset(offset), state));
            var rotor = (SailRotor) level.getBlockEntity(hub);
            var result = rotor.toggle(player);
            if (rotor.assembly == null || rotor.assembly.sails() != plan.sails())
                throw new IllegalStateException("AnimationLine " + hub + " " + result.getString());
        }
        // Enter both upper cells of the 2x2x3 condenser from above.
        for (int x = 16; x <= 26; x++) put(level, at(x).above(3), Pyrion.MIST.get().defaultBlockState());
        age = manualInk = mixedInk = steel = plates = fitted = 0;
        tick(level);
    }

    private static int age, manualInk, mixedInk, steel, plates, fitted;

    private static FluidStack fluid(int mb) { return new FluidStack(Pyrion.SOURCE.get(), mb); }

    private static void replenish(Container items, int slot, Item item) {
        if (items.getItem(slot).isEmpty()) items.setItem(slot, new ItemStack(item, 32));
    }

    private static void turn(ServerLevel level, BlockPos pos, boolean reverse) {
        if (level.getBlockEntity(pos) instanceof DriveUnit handle) handle.turn(reverse);
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
    }

    // A test operator supplies interactions without spawning an actor in the camera path.
    private static void benches(ServerLevel level, FakePlayer player) {
        if (age % 12 == 1 && level.getBlockEntity(ANVIL) instanceof BenchAnvil.Work work) {
            var state = work.getBlockState();
            var block = Pyrion.ANVIL.get();
            if (work.workable()) {
                work.strike();
            } else {
                if (!work.piece().isEmpty()) {
                    block.useWithoutItem(state, level, ANVIL, player, hit(ANVIL));
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                }
                block.useItemOn(new ItemStack(Items.COPPER_INGOT), state, level, ANVIL,
                        player, InteractionHand.MAIN_HAND, hit(ANVIL));
            }
        }
        // Repeat the renderer's writing cue on a real specimen, without awarding research.
        if (age % 80 == 1 && level.getBlockEntity(DESK) instanceof ResearchTable.Top top && !top.pieces.isEmpty())
            top.pieces.getFirst().animate(ResearchPlan.Motion.TREE, 80, level.getGameTime());
    }

    private static void brew(ServerLevel level, BlockPos pos, FakePlayer player) {
        if (!(level.getBlockEntity(pos) instanceof Apothecary.Contents pot)) return;
        if (pot.ready()) {
            var result = pot.take(Apothecary.RECEIVER);
            if (!result.is(AlchemyMaterials.INK.get())) throw new IllegalStateException("Unexpected brew " + result);
            if (pot.mechanical()) mixedInk += result.getCount();
            else manualInk += result.getCount();
            pot.changed();
        }
        if (pot.hasIngredients()) return;
        var state = pot.getBlockState();
        pot.inlet(WorkshopFace.WATER_IN).fill(new FluidStack(Fluids.WATER, Apothecary.WATER), FluidAction.EXECUTE);
        if (pot.mechanical()) {
            pot.inlet(WorkshopFace.FLUID_IN).fill(fluid(Apothecary.DOSE), FluidAction.EXECUTE);
        } else {
            Apothecary.place(new ItemStack(Pyrion.CRYSTAL.get()), state, level, pos,
                    player, InteractionHand.MAIN_HAND, hit(pos));
        }
        Apothecary.place(new ItemStack(Items.INK_SAC), state, level, pos, player, InteractionHand.MAIN_HAND, hit(pos));
        if (!pot.mechanical()) Apothecary.lift(state, level, pos, player, hit(pos));
    }

    private static void assemble(AssemblyTable table) {
        var inv = table.inventory;
        var output = inv.getItem(EquipmentAssembly.OUTPUT);
        if (!output.isEmpty()) {
            if (!InlayCore.AMPLIFY.active(output)) throw new IllegalStateException("Unfitted chestplate " + output);
            inv.removeItem(EquipmentAssembly.OUTPUT, 1);
            fitted++;
        }
        if (!inv.getItem(0).isEmpty()) return;
        table.inlet.fill(fluid(100), FluidAction.EXECUTE);
        inv.setItem(0, new ItemStack(SteelGear.DRIVEN_CHEST.get()));
        inv.setItem(3, new ItemStack(InlayCore.AMPLIFY.get()));
        table.start(EquipmentAssembly.Operation.INSTALL);
    }

    static void tick(ServerLevel level) {
        if (!loaded(level)) return;
        age++;
        if (age % 4 == 1) {
            for (var root : POWERED) turn(level, root.east(2).north(), false);
            turn(level, at(11), false);
            for (var hub : HUBS) turn(level, hub.north(2), hub.equals(PRECISION));
        }
        var player = FakePlayerFactory.get(level, OPERATOR);
        benches(level, player);
        brew(level, POT, player);
        brew(level, MIXER, player);
        if (level.getBlockEntity(KILN) instanceof Kiln kiln) {
            replenish(kiln, 0, Pyrion.CRYSTAL.get());
            replenish(kiln, 1, Items.COAL);
        }
        if (level.getBlockEntity(FURNACE) instanceof SteelFurnace furnace) {
            var inv = furnace.inventory;
            replenish(inv, SteelFurnace.IRON, Items.IRON_INGOT);
            replenish(inv, SteelFurnace.COAL, Items.COAL);
            // Leave a finished ingot in the visible tray between batches.
            if (inv.getItem(SteelFurnace.OUTPUT).getCount() > 1)
                steel += inv.removeItem(SteelFurnace.OUTPUT, 1).getCount();
        }
        if (level.getBlockEntity(PRESS) instanceof ForgingTable press) {
            var inv = press.inventory;
            replenish(inv, 0, SteelGear.INGOT.get());
            if (inv.getItem(ForgingTable.OUTPUT).getCount() > 2)
                plates += inv.removeItem(ForgingTable.OUTPUT, 2).getCount();
        }
        if (level.getBlockEntity(ASSEMBLY) instanceof AssemblyTable table) assemble(table);
        for (var pos : List.of(OVERFLOW, TANK)) {
            if (level.getBlockEntity(pos) instanceof Tank tank && tank.stored().getAmount() >= 6000)
                tank.port().drain(3000, FluidAction.EXECUTE);
        }
        if (age % 100 == 0)
            System.out.println("[ANIMATION] tick=" + age + " collected ink=" + manualInk + "/" + mixedInk
                    + " steel=" + steel + " plates=" + plates + " fitted=" + fitted);
    }

    private static boolean loaded(Level level) {
        // All occupied Z coordinates are in chunk row 2.
        return level != null && level.hasChunkAt(ANVIL) && level.hasChunkAt(PRESS)
                && level.hasChunkAt(ASSEMBLY) && level.hasChunkAt(PRECISION);
    }

    private static String phase(WorkshopMachine machine) {
        return (machine.working() ? "run@" : "idle@") + Math.round(machine.animationPhase(0) * 1000);
    }

    private static String sail(SailRotor rotor) {
        return rotor.assembly.sails() + "x" + rotor.step + "@" + Math.round(rotor.angle)
                + "/duct=" + rotor.mistPath.size() + "/collect=" + rotor.collecting;
    }

    /** Independent client snapshot. Phases are in thousandths, angles in degrees. */
    static String audit(Level level) {
        if (!loaded(level)
                || !(level.getBlockEntity(ANVIL) instanceof BenchAnvil.Work anvil)
                || !(level.getBlockEntity(DESK) instanceof ResearchTable.Top desk) || desk.pieces.isEmpty()
                || !(level.getBlockEntity(POT) instanceof Apothecary.Contents pot)
                || !(level.getBlockEntity(RACK) instanceof Apothecary.Contents rack)
                || !(level.getBlockEntity(MIXER) instanceof Apothecary.Contents mixer)
                || !(level.getBlockEntity(KILN) instanceof Kiln kiln)
                || !(level.getBlockEntity(FURNACE) instanceof SteelFurnace furnace)
                || !(level.getBlockEntity(PRESS) instanceof ForgingTable press)
                || !(level.getBlockEntity(ASSEMBLY) instanceof AssemblyTable table)
                || !(level.getBlockEntity(HUB) instanceof SailRotor hub) || hub.assembly == null
                || !(level.getBlockEntity(PRECISION) instanceof SailRotor precision) || precision.assembly == null
                || !(level.getBlockEntity(STILL) instanceof SailRotor still)
                || !(level.getBlockEntity(TANK) instanceof Tank tank)
                || !(level.getBlockEntity(WHEEL) instanceof DriveRotor wheel)) return null;

        long now = level.getGameTime();
        int moving = 0;
        for (var pos : List.of(WHEEL, WHEEL.north(), WHEEL.north().east(), WHEEL.north().east(2),
                at(8).north(), at(8), at(9), at(10), at(10).north(), at(11).north(), at(11))) {
            if (spinning(level, pos, now)) moving++;
        }
        for (var root : POWERED) {
            if (spinning(level, root.east(2), now)) moving++;
            if (spinning(level, root.east(2).north(), now)) moving++;
        }
        for (var root : HUBS) {
            if (spinning(level, root.north(), now)) moving++;
            if (spinning(level, root.north(2), now)) moving++;
        }
        long remaining = pot.due == 0 ? 0 : pot.due - now;
        return "animationTick=" + now + " copper=" + anvil.fraction()
                + " writing=" + Math.round(1000 * desk.pieces.getFirst().phase(ResearchPlan.Motion.TREE, 0))
                + " steep=" + pot.progress + "/" + remaining
                + " vials=" + rack.items.stream().filter(stack -> !stack.isEmpty()).count()
                + " mixer=" + phase(mixer) + " kiln=" + phase(kiln) + " steel=" + phase(furnace)
                + " forge=" + phase(press) + " assembly=" + phase(table)
                + " drives=" + moving + "/23 wheelRPM=" + wheel.rotation().motion.rpm(now)
                + " hub=" + sail(hub) + " precision=" + sail(precision)
                + " filter=" + still.collecting + "@" + Math.round(still.filterAngle)
                + " drops=" + still.dropTicks + " tankMB=" + tank.stored().getAmount();
    }

    private static boolean spinning(Level level, BlockPos pos, long now) {
        return level.getBlockEntity(pos) instanceof DriveRotor rotor
                && Math.abs(rotor.rotation().motion.rpm(now)) == MechanicalDrive.RPM;
    }
}
