package dev.kansamu.pyrion;

import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Only loaded when Create is present. Each selected cell has one stable job. */
final class CreateFurnaceArms {
    static void register(IEventBus bus) {
        var types = DeferredRegister.create(CreateBuiltInRegistries.ARM_INTERACTION_POINT_TYPE, Pyrion.ID);
        types.register("furnace_feed", () -> new PortType(FurnacePorts.HATCH));
        types.register("furnace_take", () -> new PortType(FurnacePorts.TRAY));
        types.register("forge_feed", () -> new ForgePort(true));
        types.register("forge_take", () -> new ForgePort(false));
        types.register("brew_feed", () -> new BrewPort(BrewStation.HOPPER));
        types.register("brew_receiver", () -> new BrewPort(BrewStation.SPOUT));
        types.register("brew_take", () -> new BrewPort(BrewStation.TRAY));
        types.register(bus);
    }

    private enum BrewStation { HOPPER, SPOUT, TRAY }

    private static final class BrewPort extends ArmInteractionPointType {
        private final BrewStation station;

        BrewPort(BrewStation station) { this.station = station; }

        @Override public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            if (!(state.getBlock() instanceof MechanicalBrewPot pot)) return false;
            int cell = state.getValue(pot.cellProperty());
            return switch (station) {
                case HOPPER -> cell == MechanicalBrewPot.HOPPER;
                case SPOUT -> cell == MechanicalBrewPot.WATER_CELL + pot.width * pot.depth;
                case TRAY -> cell == MechanicalBrewPot.WATER_CELL;
            };
        }

        @Override public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new BrewPoint(this, level, pos, state);
        }
    }

    static final class BrewPoint extends FurnacePoint {
        private final BrewStation station;

        BrewPoint(BrewPort type, Level level, BlockPos pos, BlockState state) {
            super(type, level, pos, state, type.station != BrewStation.TRAY);
            station = type.station;
        }

        // Create selects whole cells. Select the spout to place a receiver and
        // the tray below it to collect the product, even when one arm does both.
        private BlockPos portPos() {
            return station == BrewStation.SPOUT ? pos.below() : pos;
        }

        @Override protected Vec3 getInteractionPositionVector() {
            var center = Vec3.atBottomCenterOf(portPos());
            return center.add(0, station == BrewStation.HOPPER ? 1 : 9.1 / 16, 0);
        }

        @Override protected Direction getInteractionDirection() {
            return station == BrewStation.HOPPER ? Direction.DOWN : cachedState.getValue(WorkshopFrame.FACING).getOpposite();
        }

        @Override protected IItemHandler getHandler(ArmBlockEntity arm) {
            if (!level.isLoaded(pos) || !isValid()) return null;
            var port = portPos();
            if (station == BrewStation.SPOUT) {
                var pot = WorkshopFrame.machine(level, pos);
                if (pot == null || WorkshopFrame.machine(level, port) != pot) return null;
            }
            var side = switch (station) {
                case HOPPER -> Direction.UP;
                case SPOUT -> cachedState.getValue(WorkshopFrame.FACING);
                case TRAY -> Direction.DOWN;
            };
            return level.getCapability(Capabilities.ItemHandler.BLOCK, port, side);
        }

        @Override public ItemStack insert(ArmBlockEntity arm, ItemStack stack, boolean simulate) {
            if (station == BrewStation.TRAY) return stack;
            var handler = getHandler(arm);
            if (handler == null) return stack;
            int slot = station == BrewStation.HOPPER ? Apothecary.SOURCE : Apothecary.RECEIVER;
            return handler.insertItem(slot, stack, simulate);
        }
    }

    static final class ForgePort extends ArmInteractionPointType {
        private final boolean feed;
        ForgePort(boolean feed) { this.feed = feed; }

        @Override public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return state.is(Pyrion.FORGING_TABLE.get()) && WorkshopFace.anvil(state.getValue(WorkshopFrame.CELL), feed);
        }

        @Override public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new FurnacePoint(this, level, pos, state, feed);
        }
    }

    static final class PortType extends ArmInteractionPointType {
        private final int cell;
        PortType(int cell) { this.cell = cell; }

        @Override public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return (state.is(Pyrion.CORE.get()) || state.is(Pyrion.STEEL_FURNACE.get()))
                    && state.getValue(SteelFurnaceBlock.CELL) == cell;
        }

        @Override public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new FurnacePoint(this, level, pos, state, cell == FurnacePorts.HATCH);
        }
    }

    static class FurnacePoint extends ArmInteractionPoint {
        private final boolean feed;
        FurnacePoint(ArmInteractionPointType type, Level level, BlockPos pos, BlockState state, boolean feed) {
            super(type, level, pos, state);
            this.feed = feed;
            mode = feed ? Mode.DEPOSIT : Mode.TAKE;
        }

        @Override public void cycleMode() { /* Each point has a single transfer direction. */ }

        @Override public void updateCachedState() {
            var previous = cachedState;
            super.updateCachedState();
            if (previous != cachedState) cachedAngles = null;
        }

        private int aimedLayer;

        private int topLayer() {
            if (feed || !cachedState.is(Pyrion.STEEL_FURNACE.get()) || !level.isLoaded(pos)) return 0;
            return level.getBlockEntity(pos) instanceof SteelFurnace furnace && furnace.trayLayers() > 1 ? 1 : 0;
        }

        @Override public com.simibubi.create.content.kinetics.mechanicalArm.ArmAngleTarget getTargetAngles(
                BlockPos armPos, boolean ceiling) {
            updateCachedState();
            int layer = topLayer();
            if (layer != aimedLayer) {
                cachedAngles = null;
                aimedLayer = layer;
            }
            return super.getTargetAngles(armPos, ceiling);
        }

        @Override protected Vec3 getInteractionPositionVector() {
            var front = cachedState.getValue(SteelFurnaceBlock.FACING);
            var center = Vec3.atBottomCenterOf(pos);
            if (cachedState.is(Pyrion.FORGING_TABLE.get())) {
                var root = Pyrion.FORGING_TABLE.get().origin(pos, cachedState);
                return WorkshopMotion.impact(root, front).relative(front, .1);
            }
            // Local texels relative to the selected cell. Each cell is centred at x=24, z=8.
            boolean kiln = cachedState.is(Pyrion.CORE.get());
            if (!feed) {
                if (kiln) return center.relative(front, .48).add(0, .79, 0);
                // The steel tray spans z=0..4. Grip at the centre of the top billet.
                return center.relative(front, 6 / 16.0).add(0, (12.875 + 1.75 * topLayer()) / 16.0, 0);
            }
            if (kiln) {
                // Crystal centre (22, 10), just clear of the ivory lip at y=39.
                return center.relative(front.getCounterClockWise(), 2 / 16.0)
                        .relative(front.getOpposite(), 2 / 16.0).add(0, 7.5 / 16.0, 0);
            }
            return center.relative(front.getOpposite(), .5).add(0, 1, 0);
        }

        @Override protected Direction getInteractionDirection() {
            return feed ? Direction.DOWN : cachedState.getValue(SteelFurnaceBlock.FACING).getOpposite();
        }

        @Override public ItemStack insert(ArmBlockEntity arm, ItemStack stack, boolean simulate) {
            return feed ? super.insert(arm, stack, simulate) : stack;
        }

        @Override public ItemStack extract(ArmBlockEntity arm, int slot, int amount, boolean simulate) {
            return feed ? ItemStack.EMPTY : super.extract(arm, slot, amount, simulate);
        }

        // The top shell has no block entity. Resolve its sided capability on every transfer.
        @Override protected IItemHandler getHandler(ArmBlockEntity arm) {
            if (!level.isLoaded(pos) || !isValid()) return null;
            Direction side = feed ? Direction.UP : cachedState.getValue(SteelFurnaceBlock.FACING);
            return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        }
    }
}
