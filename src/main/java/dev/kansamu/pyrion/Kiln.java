package dev.kansamu.pyrion;

import net.minecraft.core.*;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.joml.Vector3f;

final class Kiln extends BlockEntity implements net.minecraft.world.Container {
    static final int BATCH = 250;
    static final int DURATION = 100;
    private ItemStack crystals = ItemStack.EMPTY;
    private ItemStack fuel = ItemStack.EMPTY;
    private int progress;
    private long animationStart;

    float animationPhase(float partialTick) {
        return Math.clamp((level.getGameTime() - animationStart + partialTick) / DURATION, 0f, 1f);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("CycleStart", level.getGameTime() - progress);
        return tag;
    }

    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    private int heat;
    private boolean activated;
    private String status = "inactive";
    private final FluidTank buffer = new FluidTank(BATCH) {
        @Override protected void onContentsChanged() { setChanged(); }
    };
    final IFluidHandler output = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return tank == 0 ? buffer.getFluid().copy() : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? BATCH : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
        @Override public int fill(FluidStack stack, FluidAction action) { return 0; }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return isRemoved() ? FluidStack.EMPTY : buffer.drain(stack, action); }
        @Override public FluidStack drain(int amount, FluidAction action) { return isRemoved() ? FluidStack.EMPTY : buffer.drain(amount, action); }
    };

    Kiln(BlockPos pos, BlockState state) { super(Pyrion.KILN_BE.get(), pos, state); }
    static int burnTime(ItemStack stack) { return stack.getBurnTime(RecipeType.SMELTING); }
    private Direction front() { return getBlockState().getValue(KilnBlock.FACING); }
    private BlockPos outlet() { return worldPosition.relative(KilnBlock.partnerDirection(getBlockState())); }


    boolean hasOutputFace(BlockPos part, Direction side) {
        if (isRemoved() || level == null || !ready()) return false;
        if (!level.getBlockState(outlet()).is(Pyrion.HOOD.get())) {
            return part.equals(outlet()) && (side == null || side == front());
        }
        if (getBlockState().getValue(KilnBlock.WIDE)) {
            Direction across = KilnBlock.partnerDirection(getBlockState());
            if (part.equals(worldPosition)) return side == null || side == front() || side == across.getOpposite();
            return part.equals(outlet()) && (side == null || side == front() || side == across);
        }
        if (part.equals(worldPosition)) {
            return side == null || side == front().getClockWise() || side == front().getCounterClockWise();
        }
        return part.equals(outlet()) && (side == null || side.getAxis().isHorizontal() && side != front().getOpposite());
    }

    private record Receiver(BlockPos from, Direction side, IFluidHandler handler) {}

    private java.util.List<Receiver> receivers() {
        var result = new java.util.ArrayList<Receiver>();
        for (BlockPos part : java.util.List.of(outlet(), worldPosition)) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (!hasOutputFace(part, side)) continue;
                BlockPos receiver = part.relative(side);
                if (!level.isLoaded(receiver)) continue;
                IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, receiver, side.getOpposite());
                if (handler != null && handler != output) result.add(new Receiver(part, side, handler));
            }
        }
        return result;
    }

    private boolean ready() {
        if (!level.isLoaded(outlet())) return false;
        var part = level.getBlockState(outlet());
        if (part.is(Pyrion.HOOD.get())) return part.getValue(OutletBlock.FACING) == front() && part.getValue(KilnBlock.WIDE).equals(getBlockState().getValue(KilnBlock.WIDE));
        return activated && structureIssue() == null;
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == 0 ? stack.is(Pyrion.CRYSTAL.get()) : slot == 1 && burnTime(stack) > 0;
    }

    @Override public ItemStack getItem(int slot) { return slot == 0 ? crystals : fuel; }
    @Override public void setItem(int slot, ItemStack stack) {
        if (slot == 0) crystals = stack;
        else fuel = stack;
        setChanged();
    }

    @Override public int getContainerSize() { return 2; }
    @Override public boolean isEmpty() { return crystals.isEmpty() && fuel.isEmpty(); }
    @Override public ItemStack removeItem(int slot, int count) {
        ItemStack stack = getItem(slot).split(count);
        if (!stack.isEmpty()) setChanged();
        return stack;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = getItem(slot);
        setItem(slot, ItemStack.EMPTY);
        return stack;
    }
    @Override public void clearContent() {
        setItem(0, ItemStack.EMPTY);
        setItem(1, ItemStack.EMPTY);
    }
    @Override public boolean stillValid(Player player) {
        return !isRemoved() && net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    int menuValue(int index) {
        return switch (index) {
            case 0 -> progress;
            case 1 -> switch (status) {
                case "running" -> 1;
                case "crystal" -> 2;
                case "fuel" -> 3;
                case "blocked" -> 4;
                default -> 0;
            };
            default -> buffer.getFluidAmount();
        };
    }

    private String structureIssue() {
        BlockPos mouth = outlet();
        if (!level.isLoaded(mouth)) return "outlet";
        BlockState state = level.getBlockState(mouth);
        if (!state.is(Pyrion.OUTLET.get()) || state.getValue(OutletBlock.FACING) != front()) return "outlet";
        BlockState chimney = level.getBlockState(worldPosition.above());
        if (!chimney.is(Pyrion.CHIMNEY.get()) && !chimney.is(Blocks.BRICKS)) return "chimney";
        BlockState base = level.getBlockState(worldPosition.below());
        if (!base.is(Pyrion.BASE.get()) && !base.is(Blocks.BRICKS)) return "base";
        return null;
    }

    void activate(Player player) {
        String issue = structureIssue();
        if (issue != null) {
            player.displayClientMessage(Component.translatable("kiln.pyrion.structure." + issue), true);
            return;
        }
        activated = true;
        level.invalidateCapabilities(outlet());
        setChanged();
        player.displayClientMessage(Component.translatable("kiln.pyrion.activated"), true);
    }

    Component status() { return Component.translatable("kiln.pyrion." + status, crystals.getCount(), fuel.getCount(), progress, buffer.getFluidAmount()); }

    void insert(Player player, ItemStack stack) {
        boolean crystal = stack.is(Pyrion.CRYSTAL.get());
        ItemStack current = crystal ? crystals : fuel;
        int count = Math.min(stack.getCount(), stack.getMaxStackSize() - current.getCount());
        if (count > 0 && (current.isEmpty() || ItemStack.isSameItemSameComponents(current, stack))) {
            ItemStack combined = stack.copyWithCount(current.getCount() + count);
            if (crystal) crystals = combined;
            else fuel = combined;
            if (!player.hasInfiniteMaterials()) stack.shrink(count);
            setChanged();
        }
        player.displayClientMessage(status(), true);
    }

    void removeContents() {
        if (level instanceof ServerLevel) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), crystals);
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), fuel);
            level.invalidateCapabilities(outlet());
        }
    }

    static void tick(Level level, BlockPos pos, BlockState state, Kiln kiln) {
        boolean lit = kiln.process();
        if (state.getValue(KilnBlock.LIT) != lit || (lit && kiln.progress == 0)) {
            level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        if (state.getValue(KilnBlock.LIT) != lit) level.setBlock(pos, state.setValue(KilnBlock.LIT, lit), 3);
        if (state.getValue(KilnBlock.WIDE) && kiln.ready()) {
            BlockPos other = kiln.outlet();
            BlockState part = level.getBlockState(other);
            if (part.getValue(KilnBlock.LIT) != lit) level.setBlock(other, part.setValue(KilnBlock.LIT, lit), 3);
        }
    }

    private boolean process() {
        if (!ready()) { status = "inactive"; return false; }
        var receivers = receivers();
        if (receivers.isEmpty()) { status = "disconnected"; return false; }

        for (Receiver target : receivers) {
            if (buffer.isEmpty()) break;
            int accepted = target.handler().fill(buffer.getFluid().copy(), IFluidHandler.FluidAction.EXECUTE);
            if (accepted <= 0) continue;
            buffer.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
            if (level instanceof ServerLevel server) {
                var direction = target.side();
                var center = net.minecraft.world.phys.Vec3.atCenterOf(target.from())
                        .add(direction.getStepX() * 0.52, 0, direction.getStepZ() * 0.52);
                server.sendParticles(new DustParticleOptions(new Vector3f(0.20f, 0.82f, 0.92f), 0.9f),
                        center.x, center.y, center.z, 6, 0.06, 0.11, 0.06, 0);
            }
        }
        if (!buffer.isEmpty()) { status = "blocked"; return false; }
        if (!crystals.is(Pyrion.CRYSTAL.get())) { status = "crystal"; return false; }
        FluidStack batch = new FluidStack(Pyrion.SOURCE.get(), BATCH);
        if (receivers.stream().noneMatch(receiver -> receiver.handler().fill(batch.copy(), IFluidHandler.FluidAction.SIMULATE) >= BATCH)) {
            status = "blocked";
            return false;
        }
        if (heat <= 0) {
            heat = burnTime(fuel);
            if (heat <= 0) { status = "fuel"; return false; }
            ItemStack remainder = fuel.getCraftingRemainingItem();
            fuel.shrink(1);
            if (!remainder.isEmpty()) {
                if (fuel.isEmpty()) fuel = remainder;
                else Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), remainder);
            }
        }
        heat--;
        if (++progress >= DURATION) {
            buffer.fill(batch, IFluidHandler.FluidAction.EXECUTE);
            crystals.shrink(1);
            progress = 0;
        }
        status = "running";
        setChanged();
        return true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Crystals", crystals.saveOptional(registries));
        tag.put("Fuel", fuel.saveOptional(registries));
        tag.put("Buffer", buffer.writeToNBT(registries, new CompoundTag()));
        tag.putInt("Progress", progress);
        tag.putInt("Heat", heat);
        tag.putBoolean("Activated", activated);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains("CycleStart")) {
            animationStart = tag.getLong("CycleStart");
            return;
        }
        super.loadAdditional(tag, registries);
        crystals = ItemStack.parseOptional(registries, tag.getCompound("Crystals"));
        fuel = ItemStack.parseOptional(registries, tag.getCompound("Fuel"));
        buffer.readFromNBT(registries, tag.getCompound("Buffer"));
        progress = tag.getInt("Progress");
        heat = tag.getInt("Heat");
        activated = tag.getBoolean("Activated");
    }
}