package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionSealAndSailStateGameTests {
    private static BlockState check(GameTestHelper test, Block block, int count) {
        test.assertTrue(block.getStateDefinition().getPossibleStates().size() == count,
                "Wrong state count for " + block);
        return block.defaultBlockState();
    }

    @GameTest(template = "empty", batch = "pyrion_seal_sail_states")
    public static void sealSailWorkshopVariants(GameTestHelper test) {
        var lit = BlockStateProperties.LIT;
        var facing = BlockStateProperties.HORIZONTAL_FACING;
        for (var seal : List.of(PyrionForgeExtendedRegistries.FORGE_SEAL.get(),
                PyrionForgeExtendedRegistries.CROWN_STONE.get())) {
            var state = check(test, seal, 2);
            test.assertTrue(!state.getValue(lit) && state.getLightEmission() == 8
                    && state.setValue(lit, true).getLightEmission() == 15, "Seal light " + seal);
        }
        var cache = check(test, PyrionForgeContentCoverageRegistries.LOSSA_CACHE.get(), 48);
        test.assertTrue(cache.getValue(facing) == Direction.NORTH && !cache.getValue(lit)
                && cache.getValue(WorkshopStateBlocks.LossaCache.RICH)
                && cache.getValue(WorkshopStateBlocks.LossaCache.STAGE) == 0, "Lossa defaults");
        for (var block : List.of(PyrionForgeMachineRegistries.KILN_CORE,
                PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE)) {
            var state = check(test, block, 144);
            var cell = WorkshopStateBlocks.Furnace.CELL;
            test.assertTrue(state.getValue(cell) == 1 && !state.getValue(lit)
                    && state.getValue(facing) == Direction.NORTH
                    && state.setValue(cell, 17).setValue(lit, true).getValue(cell) == 17, "Furnace " + block);
        }
        var pot = check(test, PyrionForgeContentCoverageRegistries.MECHANICAL_BREW_POT.get(), 96);
        test.assertTrue(pot.getValue(WorkshopStateBlocks.MechanicalBrewPot.CELL) == 1
                && pot.getValue(facing) == Direction.NORTH && !pot.getValue(lit), "Brew pot defaults");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_seal_sail_states")
    public static void sealSailMultipartConnections(GameTestHelper test) {
        var origin = BlockPos.ZERO;
        var spar = check(test, PyrionForgeExtendedRegistries.SAIL_SPAR.get(), 65);
        var duct = check(test, PyrionForgeExtendedRegistries.MIST_DUCT.get(), 65);
        test.assertTrue(spar.getValue(SailLink.LINKS) == 64 && duct.getValue(SailLink.LINKS) == 64,
                "Unfitted links");
        for (var block : List.of(PyrionForgeMachineRegistries.SAIL_HUB,
                PyrionForgeExtendedRegistries.PRECISION_SAIL_HUB.get())) {
            var hub = check(test, block, 12).setValue(SailHub.FRONT, Direction.UP);
            test.assertTrue(!hub.getValue(SailHub.TOP)
                    && PyrionForgeMachineRegistries.KINETIC_BLOCK_ENTITY.isValid(hub), "Hub " + block);
            var fitted = SailLink.fit(spar, origin, p -> p.equals(origin.below()) ? hub : null);
            var pipe = SailLink.fit(duct, origin, p -> p.equals(origin.east()) ? hub : null);
            test.assertTrue(fitted.getValue(SailLink.LINKS) == 1 && pipe.getValue(SailLink.LINKS) == 32,
                    "Vertical bearing links " + block);
        }
        var cloth = check(test, PyrionForgeExtendedRegistries.SAIL_CANVAS.get(), 192)
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        var joined = SailCloth.joined(cloth, origin,
                p -> p.equals(origin.west()) ? cloth : p.equals(origin.south()) ? spar : null);
        test.assertTrue(joined.getValue(SailCloth.JOIN) == 1 && joined.getValue(SailCloth.MOUNT) == 2,
                "Canvas seam and front mounting");
        test.succeed();
    }
}
