package dev.kansamu.pyrion;

import java.util.List;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.resources.ResourceKey;
import com.mojang.serialization.Lifecycle;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class GroveFrameGameTest {
    // tree_test is an empty 19x16x19 air box. Helper coordinates are relative to the structure block one cell below
    // the box, so every frame here stays at least one cell away from the helper origin and inside the box.
    private static final BlockPos EAST_SILL = new BlockPos(2, 2, 2);
    private static final BlockPos WEST_SILL = new BlockPos(3, 2, 7);
    private static final BlockPos SOUTH_SILL = new BlockPos(4, 2, 11);
    private static final BlockPos NORTH_SILL = new BlockPos(2, 2, 16);

    @GameTest(template = "tree_test")
    public static void fourFacingDirectionsMatch(GameTestHelper test) {
        build(test, EAST_SILL, Direction.EAST);
        build(test, WEST_SILL, Direction.WEST);
        build(test, SOUTH_SILL, Direction.SOUTH);
        build(test, NORTH_SILL, Direction.NORTH);
        // The frame is geometry only, so any log axis still counts.
        test.setBlock(cell(WEST_SILL, Direction.WEST, -1, 2),
                WorkshopTrees.REDHEART.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        test.setBlock(cell(WEST_SILL, Direction.WEST, 2, 3),
                WorkshopTrees.REDHEART.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        test.setBlock(cell(WEST_SILL, Direction.WEST, 0, 4),
                WorkshopTrees.JADEVEIN.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        expect(test, EAST_SILL, true, "east facing gate");
        expect(test, WEST_SILL, true, "west facing gate with turned logs");
        expect(test, SOUTH_SILL, true, "south facing gate");
        expect(test, NORTH_SILL, true, "north facing gate");
        expect(test, new BlockPos(15, 2, 15), false, "empty plot");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void openingMustStayClear(GameTestHelper test) {
        build(test, EAST_SILL, Direction.EAST);
        expect(test, EAST_SILL, true, "intact gate");
        test.setBlock(cell(EAST_SILL, Direction.EAST, 0, 2), Blocks.WATER);
        expect(test, EAST_SILL, false, "water inside the opening");
        test.setBlock(cell(EAST_SILL, Direction.EAST, 0, 2), Blocks.AIR);
        test.setBlock(cell(EAST_SILL, Direction.EAST, 1, 3),
                Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        expect(test, EAST_SILL, false, "waterlogged stair inside the opening");
        test.setBlock(cell(EAST_SILL, Direction.EAST, 1, 3), Blocks.AIR);
        test.setBlock(cell(EAST_SILL, Direction.EAST, 0, 1), Blocks.COBBLESTONE);
        expect(test, EAST_SILL, false, "solid block inside the opening");
        test.setBlock(cell(EAST_SILL, Direction.EAST, 0, 1), Blocks.AIR);
        expect(test, EAST_SILL, true, "opening cleared again");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void wrongLintelRejected(GameTestHelper test) {
        build(test, WEST_SILL, Direction.WEST);
        expect(test, WEST_SILL, true, "intact gate");
        test.setBlock(cell(WEST_SILL, Direction.WEST, 0, 4), WorkshopTrees.REDHEART.log.get());
        expect(test, WEST_SILL, false, "redheart log as lintel");
        test.setBlock(cell(WEST_SILL, Direction.WEST, 0, 4), WorkshopTrees.JADEVEIN.planks.get());
        expect(test, WEST_SILL, false, "jadevein planks as lintel");
        test.setBlock(cell(WEST_SILL, Direction.WEST, 0, 4), WorkshopTrees.JADEVEIN.log.get());
        expect(test, WEST_SILL, true, "jadevein lintel restored");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void missingPostRejected(GameTestHelper test) {
        build(test, SOUTH_SILL, Direction.SOUTH);
        expect(test, SOUTH_SILL, true, "intact gate");
        test.setBlock(cell(SOUTH_SILL, Direction.SOUTH, -1, 2), Blocks.AIR);
        expect(test, SOUTH_SILL, false, "first post missing");
        test.setBlock(cell(SOUTH_SILL, Direction.SOUTH, -1, 2), WorkshopTrees.REDHEART.log.get());
        test.setBlock(cell(SOUTH_SILL, Direction.SOUTH, 2, 3), Blocks.AIR);
        expect(test, SOUTH_SILL, false, "second post missing");
        test.setBlock(cell(SOUTH_SILL, Direction.SOUTH, 2, 3), WorkshopTrees.REDHEART.log.get());
        expect(test, SOUTH_SILL, true, "posts restored");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void wrongSillBoardRejected(GameTestHelper test) {
        build(test, NORTH_SILL, Direction.NORTH);
        expect(test, NORTH_SILL, true, "intact gate");
        test.setBlock(cell(NORTH_SILL, Direction.NORTH, 1, 0), WorkshopTrees.REDHEART.planks.get());
        expect(test, NORTH_SILL, false, "redheart planks as sill board");
        test.setBlock(cell(NORTH_SILL, Direction.NORTH, 1, 0), Blocks.STONE);
        expect(test, NORTH_SILL, false, "stone as sill board");
        test.setBlock(cell(NORTH_SILL, Direction.NORTH, 1, 0), Blocks.AIR);
        expect(test, NORTH_SILL, false, "sill board missing");
        test.setBlock(cell(NORTH_SILL, Direction.NORTH, 1, 0), WorkshopTrees.JADEVEIN.planks.get());
        expect(test, NORTH_SILL, true, "jadevein sill board restored");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void sillCellAndFloorIgnored(GameTestHelper test) {
        build(test, EAST_SILL, Direction.EAST);
        test.setBlock(cell(EAST_SILL, Direction.EAST, 0, 0), Blocks.STONE);
        test.setBlock(cell(EAST_SILL, Direction.EAST, -1, 0), Blocks.DIRT);
        test.setBlock(cell(EAST_SILL, Direction.EAST, 2, 0), WorkshopTrees.REDHEART.log.get());
        expect(test, EAST_SILL, true, "only the sill board decides the floor row");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void shiftedAnchorRejected(GameTestHelper test) {
        build(test, EAST_SILL, Direction.EAST);
        expect(test, EAST_SILL, true, "intact gate");
        expect(test, EAST_SILL.offset(1, 0, 0), false, "sill one cell sideways");
        expect(test, EAST_SILL.offset(0, 0, 1), false, "sill one cell in front");
        expect(test, EAST_SILL.above(1), false, "sill one cell up");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void rebuildRestoresMatch(GameTestHelper test) {
        build(test, SOUTH_SILL, Direction.SOUTH);
        expect(test, SOUTH_SILL, true, "intact gate");
        for (int i = -1; i <= 2; i++) {
            test.setBlock(cell(SOUTH_SILL, Direction.SOUTH, i, 4), Blocks.AIR);
        }
        expect(test, SOUTH_SILL, false, "lintel removed");
        build(test, SOUTH_SILL, Direction.SOUTH);
        expect(test, SOUTH_SILL, true, "lintel rebuilt");
        clear(test, SOUTH_SILL, Direction.SOUTH);
        expect(test, SOUTH_SILL, false, "gate dismantled");
        build(test, SOUTH_SILL, Direction.SOUTH);
        expect(test, SOUTH_SILL, true, "gate rebuilt");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void thresholdRecipe(GameTestHelper test) {
        var crystal = new ItemStack(Pyrion.CRYSTAL.get());
        var diamond = new ItemStack(Items.DIAMOND);
        var result = craft(test, diamond, crystal);
        test.assertTrue(result.is(Pyrion.GROVE_SILL.get().asItem()) && result.getCount() == 1, "One diamond plus four crystals");
        test.assertTrue(!craft(test, ItemStack.EMPTY, crystal).is(Pyrion.GROVE_SILL.get().asItem()), "Missing diamond");
        test.assertTrue(!craft(test, diamond, ItemStack.EMPTY).is(Pyrion.GROVE_SILL.get().asItem()), "Missing one crystal");
        test.succeed();
    }

    private static ItemStack craft(GameTestHelper test, ItemStack center, ItemStack top) {
        ItemStack crystal = new ItemStack(Pyrion.CRYSTAL.get());
        ItemStack blank = ItemStack.EMPTY;
        var input = CraftingInput.of(3, 3, List.of(blank, top, blank, crystal, center, crystal.copy(), blank, crystal.copy(), blank));
        var level = test.getLevel();
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    @GameTest(template = "tree_test")
    public static void gateReturnAndDestination(GameTestHelper test) {
        var level = test.getLevel();
        // The GameTest server bakes its own flat preset. Exercise the datapack
        // codec and preset merge using the actual packaged dimension resource.
        RegistryAccess access = level.registryAccess();
        var stemKey = ResourceKey.create(Registries.LEVEL_STEM, GroveTravel.WOODS.location());
        var resource = Pyrion.id("dimension/" + stemKey.location().getPath() + ".json");
        try (var reader = level.getServer().getResourceManager().openAsReader(resource)) {
            var ops = RegistryOps.create(JsonOps.INSTANCE, access);
            var stem = LevelStem.CODEC.parse(ops, JsonParser.parseReader(reader)).getOrThrow();
            var registry = new MappedRegistry<LevelStem>(Registries.LEVEL_STEM, Lifecycle.stable());
            registry.register(stemKey, stem, RegistrationInfo.BUILT_IN);
            var preset = access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL);
            var loaded = preset.createWorldDimensions().bake(registry.freeze());
            test.assertTrue(loaded.dimensions().get(stemKey) == stem, "Normal world must include the woods");
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Missing dimension resource", ex);
        }
        var pos = test.absolutePos(EAST_SILL);
        build(test, EAST_SILL, Direction.EAST);
        test.setBlock(EAST_SILL, Pyrion.GROVE_SILL.get());
        test.assertTrue(pos.above().equals(GroveTravel.returnSpot(level, pos)), "Return to exact threshold");
        test.setBlock(EAST_SILL.above(2), Blocks.STONE);
        test.assertTrue(GroveTravel.returnSpot(level, pos) == null, "Blocked headroom");
        test.setBlock(EAST_SILL.above(2), Blocks.AIR);
        test.setBlock(EAST_SILL, Blocks.STONE);
        test.assertTrue(GroveTravel.returnSpot(level, pos) == null, "Dismantled threshold");
        test.setBlock(EAST_SILL, Blocks.MAGMA_BLOCK);
        test.assertTrue(!GroveTravel.safe(level, pos.above()), "Unsafe floor");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void forestGatePlacement(GameTestHelper test) {
        var world = test.getLevel();
        var anchor = new BlockPos(7, 2, 7);
        var base = anchor.north(3);
        clear(test, base, Direction.EAST);
        for (int i = -1; i <= 2; i++) test.setBlock(base.east(i).below(), Blocks.DIRT);
        test.setBlock(base.east(2).above(4), Blocks.STONE);
        test.assertTrue(!GroveFrame.tryBuild(world, test.absolutePos(base), Direction.EAST)
                && world.isEmptyBlock(test.absolutePos(base)), "A blocked corner must cancel the entire placement");
        test.setBlock(base.east(2).above(4), Blocks.AIR);
        var landing = new GroveLanding();
        test.assertTrue(landing.establish(world, test.absolutePos(anchor))
                && test.absolutePos(base).equals(landing.exit()) && GroveFrame.matches(world, landing.exit()),
                "Use the same gate design at the forest entrance");
        test.assertTrue(world.getBlockState(landing.exit().above(4)).getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)
                == Direction.Axis.X, "Lintel grain should run across the opening");
        test.assertTrue(landing.exit().equals(GroveFrame.threshold(world, landing.exit().east())),
                "The joined threshold should work from its plank half");
        test.setBlock(base, Blocks.AIR);
        test.assertTrue(GroveFrame.threshold(world, landing.exit().east()) == null,
                "An ordinary plank must not become a portal");
        test.assertTrue(landing.establish(world, test.absolutePos(anchor)) && world.isEmptyBlock(landing.exit()),
                "Later arrivals must not duplicate a removed threshold");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void separateReturnGates(GameTestHelper test) {
        var world = test.getLevel();
        var a = new BlockPos(4, 2, 4);
        var b = new BlockPos(10, 2, 10);
        build(test, a, Direction.NORTH);
        build(test, b, Direction.SOUTH);
        test.setBlock(a, Pyrion.GROVE_SILL.get());
        test.setBlock(b, Pyrion.GROVE_SILL.get());
        var first = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL).getPersistentData();
        var second = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL).getPersistentData();
        var left = test.absolutePos(a);
        var right = test.absolutePos(b);
        GroveTravel.rememberOrigin(first, left);
        GroveTravel.rememberOrigin(second, right);
        test.assertTrue(left.above().equals(GroveTravel.returnSpot(world, GroveTravel.origin(first, world)))
                && right.above().equals(GroveTravel.returnSpot(world, GroveTravel.origin(second, world))),
                "Independent return thresholds");
        test.setBlock(a.above(), net.minecraft.world.level.block.Blocks.STONE);
        test.assertTrue(GroveTravel.returnSpot(world, GroveTravel.origin(first, world)) == null
                && right.above().equals(GroveTravel.returnSpot(world, GroveTravel.origin(second, world))),
                "One blocked threshold must not change the other player's destination");
        test.succeed();
    }

    private static BlockPos cell(BlockPos sill, Direction facing, int i, int y) {
        return sill.relative(facing, i).above(y);
    }

    private static void clear(GameTestHelper test, BlockPos sill, Direction facing) {
        for (int i = -1; i <= 2; i++) {
            for (int y = 0; y <= 4; y++) {
                test.setBlock(cell(sill, facing, i, y), Blocks.AIR);
            }
        }
    }

    private static void build(GameTestHelper test, BlockPos sill, Direction facing) {
        clear(test, sill, facing);
        for (int i = -1; i <= 2; i++) {
            for (int y = 1; y <= 3; y++) {
                if (i == -1 || i == 2) {
                    test.setBlock(cell(sill, facing, i, y), WorkshopTrees.REDHEART.log.get());
                }
            }
            test.setBlock(cell(sill, facing, i, 4), WorkshopTrees.JADEVEIN.log.get());
        }
        test.setBlock(cell(sill, facing, 1, 0), WorkshopTrees.JADEVEIN.planks.get());
    }

    private static void expect(GameTestHelper test, BlockPos sill, boolean expected, String what) {
        boolean actual = GroveFrame.matches(test.getLevel(), test.absolutePos(sill));
        test.assertTrue(actual == expected, what + ": expected " + expected + " but was " + actual);
    }
}
