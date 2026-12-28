package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraft.resources.ResourceLocation;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeKineticGameTests {
    private PyrionForgeKineticGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_kinetics")
    public static void handCrankTransmitsThroughGearboxToSailHub(GameTestHelper test) {
        BlockPos relativeOrigin = BlockPos.ZERO;
        BlockPos origin = test.absolutePos(relativeOrigin);
        placeLine(test, relativeOrigin);
        KineticBlockEntity crank = kinetic(test, origin);
        crank.crank();

        KineticBlockEntity shaft = kinetic(test, origin.east());
        KineticBlockEntity gearbox = kinetic(test, origin.east(2));
        KineticBlockEntity outputShaft = kinetic(test, origin.east(3));
        KineticBlockEntity hub = kinetic(test, origin.east(4));
        test.assertTrue(crank.speed() == 32, "hand crank did not reach +32 RPM");
        test.assertTrue(shaft.speed() == 32, "drive shaft did not receive crank motion");
        test.assertTrue(gearbox.speed() == 32, "gearbox did not preserve 1:1 crank motion");
        test.assertTrue(outputShaft.speed() == 32, "output shaft lost gearbox direction");
        test.assertTrue(hub.speed() == 32, "sail hub lost output shaft direction");
        test.assertTrue(hub.completedBatches() > 0 || hub.work() > 0,
                "sail hub did not consume transmitted work");
        crank.crank(true);
        test.assertTrue(crank.speed() == -32 && shaft.speed() == -32 && gearbox.speed() == -32
                        && outputShaft.speed() == -32 && hub.speed() == -32,
                "reverse crank motion did not reach the entire line at -32 RPM");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_kinetics")
    public static void waterWheelStopsWhenWaterIsRemoved(GameTestHelper test) {
        // Leave all eight rim cells clear of the template floor.
        BlockPos relativeWheelPos = new BlockPos(0, 3, 0);
        BlockPos wheelPos = test.absolutePos(relativeWheelPos);
        test.assertTrue(PyrionForgeMachineRegistries.WATER_WHEEL != null, "water wheel block is absent");
        test.assertTrue(BuiltInRegistries.BLOCK.get(new ResourceLocation(PyrionIds.MOD_ID, "water_wheel"))
                        == PyrionForgeMachineRegistries.WATER_WHEEL,
                "water wheel is missing from the runtime block registry");
        test.setBlock(relativeWheelPos, PyrionForgeMachineRegistries.KILN);
        test.assertTrue(test.getLevel().getBlockState(wheelPos).getBlock() == PyrionForgeMachineRegistries.KILN,
                "GameTest position could not retain the known-good kiln block");
        put(test, relativeWheelPos, PyrionForgeMachineRegistries.WATER_WHEEL);
        test.assertTrue(test.getLevel().getBlockState(wheelPos).getBlock() == PyrionForgeMachineRegistries.WATER_WHEEL,
                "water wheel placement did not persist");
        put(test, relativeWheelPos.east(), PyrionForgeMachineRegistries.DRIVE_SHAFT);
        put(test, relativeWheelPos.east(2), PyrionForgeMachineRegistries.SAIL_HUB.defaultBlockState()
                .setValue(SailHub.FRONT, Direction.EAST));
        KineticBlockEntity wheel = kinetic(test, wheelPos);
        KineticBlockEntity shaft = kinetic(test, wheelPos.east());
        KineticBlockEntity hub = kinetic(test, wheelPos.east(2));
        BlockPos stream = relativeWheelPos.south();
        put(test, stream, Blocks.WATER);
        test.assertTrue(!wheel.powered() && wheel.speed() == 0 && shaft.speed() == 0
                        && hub.speed() == 0 && hub.work() == 0, "still water drove the line");
        put(test, stream, Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock());
        // powered() rescans after a same-tick fluid change.
        test.assertTrue(wheel.powered() && wheel.speed() == 32 && shaft.speed() == 32
                        && hub.speed() == 32 && hub.work() > 0,
                "water wheel did not power its connected line");
        int work = hub.work();
        put(test, stream, Blocks.AIR);
        test.assertTrue(test.getLevel().getFluidState(wheelPos.south()).isEmpty(), "water was not removed");
        test.runAfterDelay(2, () -> {
            test.assertTrue(wheel.speed() == 0 && shaft.speed() == 0 && hub.speed() == 0,
                    "kinetic line kept running after water was removed");
            test.assertTrue(hub.work() == work, "sail hub kept working after water was removed");
            test.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pyrion_kinetics")
    public static void kineticStateSurvivesNbtRoundTrip(GameTestHelper test) {
        BlockPos relativePos = BlockPos.ZERO;
        BlockPos pos = test.absolutePos(relativePos);
        put(test, relativePos, PyrionForgeMachineRegistries.SAIL_HUB);
        KineticBlockEntity hub = kinetic(test, pos);
        hub.crank();
        tickNetwork(test, pos, 2);
        CompoundTag saved = hub.saveWithoutMetadata();
        KineticBlockEntity restored = new KineticBlockEntity(pos, hub.getBlockState());
        restored.load(saved);
        test.assertTrue(restored.speed() == hub.speed(), "kinetic speed was not persisted");
        test.assertTrue(restored.angle() == hub.angle(), "kinetic angle was not persisted");
        test.assertTrue(restored.work() == hub.work(), "kinetic work was not persisted");
        test.succeed();
    }

    private static void placeLine(GameTestHelper test, BlockPos origin) {
        put(test, origin, PyrionForgeMachineRegistries.HAND_CRANK);
        put(test, origin.east(), PyrionForgeMachineRegistries.DRIVE_SHAFT);
        put(test, origin.east(2), PyrionForgeMachineRegistries.GEARBOX);
        put(test, origin.east(3), PyrionForgeMachineRegistries.DRIVE_SHAFT);
        put(test, origin.east(4), PyrionForgeMachineRegistries.SAIL_HUB.defaultBlockState()
                .setValue(SailHub.FRONT, Direction.EAST));
    }

    private static void put(GameTestHelper test, BlockPos relativePos, Block block) {
        put(test, relativePos, block.defaultBlockState());
    }

    private static void put(GameTestHelper test, BlockPos relativePos, BlockState state) {
        test.setBlock(relativePos, state);
        BlockPos absolutePos = test.absolutePos(relativePos);
        if (test.getLevel().getBlockState(absolutePos) != state) {
            throw new AssertionError("kinetic block was replaced: requestedState=" + state
                    + " actualState=" + test.getLevel().getBlockState(absolutePos));
        }
    }

    private static KineticBlockEntity kinetic(GameTestHelper test, BlockPos pos) {
        if (test.getLevel().getBlockEntity(pos) instanceof KineticBlockEntity kinetic) {
            return kinetic;
        }
        throw new AssertionError("missing kinetic block entity at " + pos
                + " block=" + test.getLevel().getBlockState(pos).getBlock().getClass().getName()
                + " registeredType=" + PyrionForgeMachineRegistries.KINETIC_BLOCK_ENTITY);
    }

    private static void tickNetwork(GameTestHelper test, BlockPos origin, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            if (test.getLevel().getBlockEntity(origin) instanceof KineticBlockEntity kinetic) {
                KineticBlockEntity.serverTick(
                        test.getLevel(), origin, test.getLevel().getBlockState(origin), kinetic);
            }
        }
    }
}
