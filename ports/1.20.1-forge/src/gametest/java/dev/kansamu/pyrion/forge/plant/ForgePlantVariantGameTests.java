package dev.kansamu.pyrion.forge.plant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

@GameTestHolder("pyrion")
@PrefixGameTestTemplate(false)
public final class ForgePlantVariantGameTests {
    private static final String BATCH = "pyrion_f1201_plant_variants";

    private static void variants(GameTestHelper test, Block block, int count, Property<?>... keys) {
        var definition = block.getStateDefinition();
        test.assertTrue(definition.getPossibleStates().size() == count, block + " variant count");
        test.assertTrue(definition.getProperties().size() == keys.length, block + " extra properties");
        for (var key : keys) {
            test.assertTrue(key.equals(definition.getProperty(key.getName())), block + " missing " + key);
        }
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void plantVariantPropertyDomains(GameTestHelper test) {
        for (var block : new Block[]{APRICOT_BRACKET.get(), BENT_REED.get(), CICADA_SHELL.get(),
                FIG_CICADA.get(), VIAL_RACK.get()}) {
            variants(test, block, 4, HORIZONTAL_FACING);
            test.assertTrue(block.defaultBlockState().rotate(Rotation.CLOCKWISE_90)
                    .getValue(HORIZONTAL_FACING) == Direction.EAST, block + " rotation");
        }
        for (var natural : new Block[]{SAP_KNOT.get(), FIG_CICADA.get(), RAIN_CACHE.get()}) {
            test.assertTrue(natural.asItem() instanceof net.minecraft.world.item.BlockItem item && item.getBlock() == natural, natural + " lost its legacy item form");
        }
        variants(test, CAVE_LAMP.get(), 6, FACING);
        variants(test, CHIME_STONE.get(), 2, LIT);
        variants(test, GLOW_THREAD.get(), 2, LIT);
        variants(test, CRYSTAL_ORCHID.get(), 12, OPEN, CrystalOrchid.SAMPLE);
        variants(test, DRIFTFRUIT.get(), 3, Driftfruit.STAGE);
        variants(test, HANGING_SHOOT.get(), 3, AGE_2);
        variants(test, LANTERN_BED.get(), 3, AGE_2);
        variants(test, HUSK_LAMP.get(), 2, OPEN);
        variants(test, ROOT_BLOOM.get(), 2, OPEN);
        variants(test, RAIN_CACHE.get(), 24, HORIZONTAL_FACING, RainCache.RICH, RainCache.STAGE);
        variants(test, SAP_KNOT.get(), 8, HORIZONTAL_FACING, BERRIES);
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void plantKnotHarvestRequiresLivingSupport(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        world.setBlockAndUpdate(pos.south(), BANNERFIG_LOG.get().defaultBlockState());
        var knot = SAP_KNOT.get().defaultBlockState();
        world.setBlockAndUpdate(pos, knot);
        test.assertTrue(SapKnot.harvest(world, pos) && !SapKnot.harvest(world, pos), "double resin harvest");
        var bare = world.getBlockState(pos);
        test.assertTrue(!bare.getValue(BERRIES) && bare.getLightEmission(world, pos) == 0, "bare knot");
        bare.tick(world, pos, world.random);
        test.assertTrue(world.getBlockState(pos) == knot && knot.getLightEmission(world, pos) == 6, "regrowth");
        world.removeBlock(pos.south(), false);
        test.assertTrue(world.isEmptyBlock(pos), "unsupported knot survived");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void plantOrchidOpensWithSample(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        world.setBlockAndUpdate(pos.below(), Blocks.SNOW_BLOCK.defaultBlockState());
        var bud = CRYSTAL_ORCHID.get().defaultBlockState().setValue(CrystalOrchid.SAMPLE, 5);
        world.setBlockAndUpdate(pos, bud);
        test.assertTrue(bud.canSurvive(world, pos) && !bud.getValue(OPEN), "snow bud");
        bud.tick(world, pos, world.random);
        var flower = world.getBlockState(pos);
        test.assertTrue(flower == bud.setValue(OPEN, true) && flower.getLightEmission(world, pos) == 6, "bloom");
        test.succeed();
    }
}
