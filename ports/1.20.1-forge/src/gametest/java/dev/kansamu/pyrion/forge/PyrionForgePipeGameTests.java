package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.PyrionPipeBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgePipeGameTests {
    private PyrionForgePipeGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_pipe")
    public static void pipeTransfersAcceptedFluidFromTank(GameTestHelper test) {
        BlockPos relativeTankPos = new BlockPos(2, 2, 2);
        BlockPos relativePipePos = relativeTankPos.east();
        BlockPos tankPos = test.absolutePos(relativeTankPos);
        BlockPos pipePos = test.absolutePos(relativePipePos);
        test.setBlock(relativeTankPos, PyrionForgeRegistries.TANK.get());
        test.setBlock(relativePipePos, PyrionForgeExtendedRegistries.PYRION_PIPE.get());
        BlockEntity tank = test.getLevel().getBlockEntity(tankPos);
        BlockEntity pipe = test.getLevel().getBlockEntity(pipePos);
        test.assertTrue(tank instanceof TankBlockEntity, "tank block entity was not created");
        test.assertTrue(pipe instanceof PyrionPipeBlockEntity, "pipe block entity was not created");
        ((TankBlockEntity) tank).setFluid("minecraft:water", 1000);
        PyrionPipeBlockEntity.serverTick(
                test.getLevel(), pipePos, test.getBlockState(pipePos), (PyrionPipeBlockEntity) pipe);
        test.assertTrue(((PyrionPipeBlockEntity) pipe).fluidAmount() > 0,
                "pipe did not pull accepted fluid from the tank");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_pipe")
    public static void pipePreservesFluidAcrossNbt(GameTestHelper test) {
        BlockPos relativePipePos = new BlockPos(2, 2, 2);
        BlockPos pipePos = test.absolutePos(relativePipePos);
        test.setBlock(relativePipePos, PyrionForgeExtendedRegistries.PYRION_PIPE.get());
        BlockEntity blockEntity = test.getLevel().getBlockEntity(pipePos);
        test.assertTrue(blockEntity instanceof PyrionPipeBlockEntity,
                "pipe block entity was not created");
        PyrionPipeBlockEntity pipe = (PyrionPipeBlockEntity) blockEntity;
        pipe.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER)
                .ifPresent(handler -> handler.fill(
                        new net.minecraftforge.fluids.FluidStack(
                                net.minecraft.world.level.material.Fluids.WATER, 500),
                        net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE));
        net.minecraft.nbt.CompoundTag tag = pipe.saveWithoutMetadata();
        PyrionPipeBlockEntity restored = new PyrionPipeBlockEntity(pipePos, pipe.getBlockState());
        restored.load(tag);
        test.assertTrue(restored.fluidAmount() == 500,
                "pipe fluid did not survive NBT round trip");
        test.succeed();
    }
}
