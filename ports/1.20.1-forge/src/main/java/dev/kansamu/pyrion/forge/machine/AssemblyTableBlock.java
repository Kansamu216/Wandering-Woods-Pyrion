package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

public final class AssemblyTableBlock extends WorkshopFrame {
    public AssemblyTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(PyrionForgeFluidRegistries.PYRION_BUCKET.get())) {
            return super.use(state, level, pos, player, hand, hit);
        }
        // Consume the interaction even when a full bucket cannot fit.
        if (!level.isClientSide && !player.isSpectator()
                && level.getBlockEntity(pos) instanceof AssemblyTableBlockEntity table) {
            var tank = table.fluidHandler();
            var bucket = new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), FluidType.BUCKET_VOLUME);
            if (tank.fill(bucket, FluidAction.SIMULATE) == bucket.getAmount()) {
                tank.fill(bucket, FluidAction.EXECUTE);
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BUCKET)));
                    player.getInventory().setChanged();
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected net.minecraft.world.level.block.entity.BlockEntityType<? extends WorkshopMachine> machineType() {
        return PyrionForgeMachineRegistries.ASSEMBLY_TABLE_BLOCK_ENTITY;
    }

    @Override
    protected WorkshopMachine createMachine(BlockPos pos, BlockState state) {
        return new AssemblyTableBlockEntity(pos, state);
    }
}
