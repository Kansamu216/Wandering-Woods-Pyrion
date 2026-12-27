package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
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
        tickNetwork(test, origin, 4);

        KineticBlockEntity shaft = kinetic(test, origin.east());
        KineticBlockEntity gearbox = kinetic(test, origin.east(2));
        KineticBlockEntity outputShaft = kinetic(test, origin.east(3));
        KineticBlockEntity hub = kinetic(test, origin.east(4));
        test.assertTrue(crank.speed() > 0, "hand crank did not become powered");
        test.assertTrue(shaft.speed() > 0, "drive shaft did not receive crank motion");
        test.assertTrue(gearbox.speed() < 0, "gearbox did not reverse the transmitted motion");
        test.assertTrue(outputShaft.speed() < 0, "output shaft lost gearbox direction");
        test.assertTrue(hub.completedBatches() > 0 || hub.work() > 0,
                "sail hub did not consume transmitted work");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_kinetics")
    public static void waterWheelStopsWhenWaterIsRemoved(GameTestHelper test) {
        BlockPos relativeWheelPos = BlockPos.ZERO;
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
        put(test, relativeWheelPos.east(2), PyrionForgeMachineRegistries.SAIL_HUB);
        put(test, relativeWheelPos.north(), Blocks.WATER);
        tickNetwork(test, wheelPos, 3);
        KineticBlockEntity wheel = kinetic(test, wheelPos);
        KineticBlockEntity hub = kinetic(test, wheelPos.east(2));
        test.assertTrue(wheel.speed() > 0 && hub.work() > 0,
                "water wheel did not power its connected line");
        put(test, relativeWheelPos.north(), Blocks.AIR);
        tickNetwork(test, wheelPos, 2);
        test.assertTrue(wheel.speed() == 0 && hub.speed() == 0,
                "kinetic line kept running after water was removed");
        test.succeed();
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
        put(test, origin.east(4), PyrionForgeMachineRegistries.SAIL_HUB);
    }

    private static void put(GameTestHelper test, BlockPos relativePos, net.minecraft.world.level.block.Block block) {
        test.setBlock(relativePos, block);
        BlockPos absolutePos = test.absolutePos(relativePos);
        if (test.getLevel().getBlockState(absolutePos).getBlock() != block) {
            throw new AssertionError("kinetic block was replaced: requestedKey="
                    + BuiltInRegistries.BLOCK.getKey(block)
                    + " requestedStateId=" + net.minecraft.world.level.block.Block.getId(block.defaultBlockState())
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
