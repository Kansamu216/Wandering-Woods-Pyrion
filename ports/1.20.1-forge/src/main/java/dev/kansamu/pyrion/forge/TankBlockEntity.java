package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;

public final class TankBlockEntity extends BlockEntity {
    private static final String FLUID_ID_TAG = "FluidId";
    private static final String FLUID_AMOUNT_TAG = "FluidAmount";
    private static final String FLUID_STACK_TAG = "FluidStack";
    private static final String STORED_ITEM_TAG = "StoredItem";

    private final PyrionForgeCapabilities.TankFluidHandler fluidTank =
            PyrionForgeCapabilities.createTankHandler(this::onFluidContentsChanged);
    private LazyOptional<IFluidHandler> fluidHandler = LazyOptional.of(() -> fluidTank);
    private ItemStack storedItem = ItemStack.EMPTY;

    public TankBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeRegistries.TANK_BLOCK_ENTITY.get(), pos, state);
    }

    public String fluidId() {
        FluidStack fluid = fluidTank.getFluid();
        if (fluid.isEmpty()) {
            return "";
        }
        ResourceLocation key = ForgeRegistries.FLUIDS.getKey(fluid.getFluid());
        return key == null ? "" : key.toString();
    }

    public int fluidAmount() {
        return fluidTank.getFluidAmount();
    }

    public ItemStack storedItem() {
        return storedItem.copy();
    }

    public int fluidCapacity() {
        return fluidTank.getCapacity();
    }

    public void setFluid(String fluidId, int amount) {
        if (fluidId == null || amount <= 0) {
            fluidTank.setStoredFluid(FluidStack.EMPTY);
        } else {
            Fluid fluid = ForgeRegistries.FLUIDS.getValue(ResourceLocation.tryParse(fluidId));
            if (!PyrionForgeCapabilities.isAcceptedFluid(fluid)) {
                fluidTank.setStoredFluid(FluidStack.EMPTY);
            } else {
                fluidTank.setStoredFluid(new FluidStack(
                        fluid,
                        Math.min(fluidTank.getCapacity(), amount)));
            }
        }
        markChangedAndSync();
    }

    public void setStoredItem(ItemStack stack) {
        this.storedItem = stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
        markChangedAndSync();
    }

    public void toggleWater() {
        if (fluidTank.getFluidAmount() > 0) {
            setFluid("", 0);
        } else {
            setFluid("minecraft:water", 1000);
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return fluidHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString(FLUID_ID_TAG, fluidId());
        tag.putInt(FLUID_AMOUNT_TAG, fluidAmount());
        CompoundTag fluidStackTag = new CompoundTag();
        fluidTank.writeToNBT(fluidStackTag);
        tag.put(FLUID_STACK_TAG, fluidStackTag);
        if (!storedItem.isEmpty()) {
            tag.put(STORED_ITEM_TAG, storedItem.save(new CompoundTag()));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(FLUID_STACK_TAG)) {
            fluidTank.setStoredFluid(
                    FluidStack.loadFluidStackFromNBT(tag.getCompound(FLUID_STACK_TAG)));
        } else {
            String savedFluidId = tag.getString(FLUID_ID_TAG);
            int savedAmount = Math.max(0, tag.getInt(FLUID_AMOUNT_TAG));
            setFluid(savedFluidId, savedAmount);
        }
        storedItem = tag.contains(STORED_ITEM_TAG)
                ? ItemStack.of(tag.getCompound(STORED_ITEM_TAG))
                : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidHandler.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        fluidHandler = LazyOptional.of(() -> fluidTank);
    }

    private void onFluidContentsChanged() {
        markChangedAndSync();
    }

    private void markChangedAndSync() {
        setChanged();
        Level level = getLevel();
        if (level != null) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
    }
}
