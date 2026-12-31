package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopTreeGameTest {
    @GameTest(template = "kiln_test")
    public static void compassRechecksWhenOreIsMined(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var origin = new net.minecraft.world.level.ChunkPos(pos);
        level.setBlockAndUpdate(pos, Pyrion.ORE.get().defaultBlockState());
        var reading = PyrionCompass.readOre(level, origin);
        test.assertTrue(reading.current(level) && reading.fix().arrived(), "Needle missed local vein");
        var sample = reading.sample();
        var old = level.getBlockState(sample);
        try {
            level.setBlockAndUpdate(sample, Blocks.STONE.defaultBlockState());
            test.assertTrue(!reading.current(level), "Another miner left the held compass stale");
            level.setBlockAndUpdate(sample, Pyrion.RICH.get().defaultBlockState());
            test.assertTrue(reading.current(level), "Rich replacement isn't detected");
        } finally {
            level.setBlockAndUpdate(sample, old);
        }
        var miss = new PyrionCompass.Fix(level.dimension().location(), origin, origin, false, true);
        test.assertTrue(new PyrionCompass.Reading(miss, null, level.getGameTime() + 1).current(level)
                && !new PyrionCompass.Reading(miss, null, level.getGameTime()).current(level),
                "Empty ore reading must be rate-limited and eventually expire");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void orchardHarvest(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), net.minecraft.core.Direction.UP, pos, false);
        var flower = RegionalCraft.ORCHID.get();
        level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(pos, flower.defaultBlockState());
        for (var gem : RegionalCraft.Gem.values()) {
            var vial = new ItemStack(gem.sample.vial.get());
            player.setItemInHand(hand, vial);
            flower.useItemOn(vial, level.getBlockState(pos), level, pos, player, hand, hit);
            test.assertTrue(player.getItemInHand(hand).is(Pyrion.VIAL.get()), "Vial was not returned");
            var bud = level.getBlockState(pos);
            test.assertTrue(!bud.getValue(CrystalOrchid.OPEN), "Premature flower");
            flower.tick(bud, level, pos, level.random);
            flower.useWithoutItem(level.getBlockState(pos), level, pos, player, hit);
            test.assertTrue(player.getInventory().countItem(gem.item.get()) == 1
                    && level.getBlockState(pos) == flower.defaultBlockState(), "Orchid harvest " + gem);
        }
        level.setBlockAndUpdate(pos.above(), WorkshopTrees.JADEVEIN.log.get().defaultBlockState());
        var fruit = WorkshopTrees.TASSEL.get();
        level.setBlockAndUpdate(pos, fruit.defaultBlockState());
        fruit.useWithoutItem(level.getBlockState(pos), level, pos, player, hit);
        fruit.useWithoutItem(level.getBlockState(pos), level, pos, player, hit);
        test.assertTrue(player.getInventory().countItem(fruit.asItem()) == 1, "One fruit per crop");
        fruit.randomTick(level.getBlockState(pos), level, pos, level.random);
        fruit.randomTick(level.getBlockState(pos), level, pos, level.random);
        test.assertTrue(level.getBlockState(pos) == fruit.defaultBlockState(), "Fruit failed to ripen");
        level.setBlockAndUpdate(pos, Pyrion.ORE.get().defaultBlockState());
        var fix = PyrionCompass.findOre(level, new net.minecraft.world.level.ChunkPos(pos));
        test.assertTrue(fix.ore() && fix.rich() && fix.arrived(), "Missed ore in current chunk");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void carriedLantern(GameTestHelper test) {
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var lantern = new ItemStack(Pyrion.LANTERN.get());
        var belt = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).orElseThrow()
                .getStacksHandler("belt").orElseThrow().getStacks();
        test.assertTrue(belt.getSlots() >= 1 && belt.isItemValid(0, lantern), "Missing lantern belt slot");
        var miner = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        miner.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(WorkshopTrees.TASSEL.get()));
        test.assertTrue(PyrionLantern.carriedLight(miner) == 6, "Offhand fruit needs no equipment");
        miner.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
        test.assertTrue(PyrionLantern.carriedLight(miner) == 0, "Fruit left a light after stowing");
        belt.setStackInSlot(0, lantern);
        test.assertTrue(PyrionLantern.carriedLight(player) == 5, "Belt illumination");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(WorkshopTrees.TASSEL.get()));
        test.assertTrue(PyrionLantern.carriedLight(player) == 6, "Fruit should light the first tunnel");
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, lantern.copy());
        test.assertTrue(PyrionLantern.carriedLight(player) == 10, "Carried lights stacked");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
        test.assertTrue(PyrionLantern.carriedLight(player) == 5, "Belt did not take over after stowing");
        var state = Pyrion.LANTERN.get().defaultBlockState();
        test.assertTrue(state.getLightEmission(test.getLevel(), test.absolutePos(BlockPos.ZERO)) == 15, "Block illumination");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void smithingByHand(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var pos = test.absolutePos(new BlockPos(3, 2, 3));
        var anvil = Pyrion.ANVIL.get();
        var state = anvil.defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var work = (BenchAnvil.Work) level.getBlockEntity(pos);
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), net.minecraft.core.Direction.UP, pos, false);
        player.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        player.setXRot(90);
        var ingots = new ItemStack(Items.IRON_INGOT, 2);
        player.setItemInHand(hand, ingots);
        anvil.useItemOn(ingots, state, level, pos, player, hand, hit);
        test.assertTrue(ingots.getCount() == 1 && work.workable(), "Insert exactly one ingot");
        var hammer = new ItemStack(Pyrion.HAMMER.get());
        hammer.setDamageValue(253);
        player.setItemInHand(hand, hammer);
        var context = new net.minecraft.world.item.context.UseOnContext(player, hand, hit);
        var tool = hammer.getItem();
        tool.useOn(context);
        Runnable blow = () -> tool.onUseTick(level, player, hammer, tool.getUseDuration(hammer, player) - SmithingHammer.IMPACT);
        blow.run();
        blow.run();
        test.assertTrue(hammer.getDamageValue() == 254 && work.fraction() == 1f / 3, "Double-counted a strike");
        work.loadWithComponents(work.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        player.stopUsingItem();
        test.runAfterDelay(3, () -> {
            tool.useOn(context);
            blow.run();
            test.assertTrue(hammer.getDamageValue() == 255 && work.fraction() == 2f / 3, "Interrupted work lost");
        });
        test.runAfterDelay(15, () -> {
            blow.run();
            test.assertTrue(hammer.isEmpty() && work.piece().is(Pyrion.IRON_PLATE.get()), "Last hit did not finish plate");
            anvil.useWithoutItem(state, level, pos, player, hit);
            test.assertTrue(work.piece().isEmpty() && player.getMainHandItem().is(Pyrion.IRON_PLATE.get()), "Plate collection");
            test.succeed();
        });
    }

    @GameTest(template = "tree_test")
    public static void growRedheart(GameTestHelper test) {
        grow(test, WorkshopTrees.REDHEART);
    }

    @GameTest(template = "tree_test")
    public static void growJadevein(GameTestHelper test) {
        grow(test, WorkshopTrees.JADEVEIN);
    }

    @GameTest(template = "tree_test")
    public static void growSilverWillow(GameTestHelper test) {
        grow(test, WorkshopTrees.SILVERWILLOW);
    }

    @GameTest(template = "tree_test")
    public static void growInkplume(GameTestHelper test) {
        grow(test, WorkshopTrees.INKPLUME);
    }

    @GameTest(template = "tree_test")
    public static void tidewillowUnderwater(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 2, 8));
        var bud = Tidewillow.SPROUT.get();
        var random = RandomSource.create(47);
        level.setBlockAndUpdate(root.below(), Blocks.SAND.defaultBlockState());
        level.setBlockAndUpdate(root, bud.defaultBlockState());
        test.assertFalse(bud.isValidBonemealTarget(level, root, level.getBlockState(root)), "Dry growth");
        for (var p : BlockPos.betweenClosed(root.offset(-5,0,-5), root.offset(5,9,5))) {
            if (!p.equals(root)) level.setBlock(p, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlockAndUpdate(root.above(2), Blocks.GLASS.defaultBlockState());
        bud.performBonemeal(level, random, root, level.getBlockState(root));
        test.assertTrue(level.getBlockState(root).is(bud) && level.getBlockState(root.above(2)).is(Blocks.GLASS),
                "Blocked sapling overwrote the tank");
        level.setBlockAndUpdate(root.above(2), Blocks.WATER.defaultBlockState());
        bud.performBonemeal(level, random, root, level.getBlockState(root));
        test.assertTrue(level.getBlockState(root).is(Tidewillow.LOG.get()), "Underwater sapling did not grow");
        int buds = 0;
        for (var p : BlockPos.betweenClosed(root.offset(-5,0,-5), root.offset(5,9,5))) {
            var state = level.getBlockState(p);
            if (state.is(Tidewillow.LEAVES.get())) {
                test.assertTrue(state.getFluidState().isSource() && state.getValue(BlockStateProperties.DISTANCE) < 7,
                        "Detached or dry underwater crown");
            }
            if (state.is(bud)) {
                test.assertTrue(state.getValue(TideTassel.HANGING) && state.canSurvive(level, p), "Detached tassel");
                test.assertFalse(bud.isValidBonemealTarget(level, p, state), "Hanging propagule grew in the crown");
                test.assertTrue(Block.getDrops(state, level, p, null).stream().anyMatch(stack -> stack.is(bud.asItem())),
                        "Missing propagule drop");
                buds++;
            }
        }
        test.assertTrue(buds > 0, "No propagules");
        var boards = craft(test, 1, new ItemStack(Tidewillow.LOG.get()));
        test.assertTrue(boards.is(Tidewillow.PLANKS.get().asItem()) && boards.getCount() == 4, "Tidewillow boards");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void horizonWoods(GameTestHelper test) {
        var level = test.getLevel();
        var random = RandomSource.create(815);
        for (var tree : HorizonTrees.Species.values()) {
            int i = tree.ordinal();
            var pos = test.absolutePos(new BlockPos(5 + 8 * (i % 2), 2, 5 + 8 * (i / 2)));
            level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
            var sapling = tree.sapling.get();
            level.setBlockAndUpdate(pos, sapling.defaultBlockState());
            sapling.performBonemeal(level, random, pos, level.getBlockState(pos));
            sapling.performBonemeal(level, random, pos, level.getBlockState(pos));
            test.assertTrue(level.getBlockState(pos).is(tree.log.get()), "No trunk for " + tree.id);
            boolean leaves = BlockPos.betweenClosedStream(pos.offset(-3,1,-3),pos.offset(3,14,3))
                    .anyMatch(p -> level.getBlockState(p).is(tree.leaves.get()));
            test.assertTrue(leaves, "No crown for " + tree.id);
            var boards = craft(test, 1, new ItemStack(tree.log.get()));
            test.assertTrue(boards.is(tree.planks.get().asItem()) && boards.getCount() == 4, "Boards " + tree.id);
            var accent = switch (tree) {
                case WINDPLUM -> Pyrion.WIND_FLOSS.get();
                case SNOWCEDAR -> Pyrion.FROST_RESIN.get();
                case BRINEWOOD -> Pyrion.TIDE_PEARL.get();
                case EMBERTHORN -> HorizonMaterials.SULFUR.get();
            };
            var panel = craft(test, 2, boards, boards.copy(), new ItemStack(Pyrion.GLOW_AMBER.get()), new ItemStack(accent));
            test.assertTrue(panel.getCount() == 2 && panel.is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    Pyrion.id(tree.id + "_inlay"))), "Inlay " + tree.id);
        }
        test.succeed();
    }

    private static void grow(GameTestHelper test, WorkshopTrees tree) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(9, 2, 9));
        level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
        SaplingBlock sapling = tree.sapling.get();
        level.setBlockAndUpdate(pos, sapling.defaultBlockState());
        var random = RandomSource.create(815);
        sapling.performBonemeal(level, random, pos, level.getBlockState(pos));
        test.assertTrue(level.getBlockState(pos).getValue(BlockStateProperties.STAGE) == 1, "Sapling stage one");
        sapling.performBonemeal(level, random, pos, level.getBlockState(pos));
        test.assertTrue(level.getBlockState(pos).is(tree.log.get()), "Tree grower should produce its own trunk");
        if (tree == WorkshopTrees.REDHEART) {
            int fork = level.isEmptyBlock(pos.above(2)) ? 2 : 3;
            var start = pos.above(fork);
            test.assertTrue(level.isEmptyBlock(start), "Open wind eye above fork");
            boolean curved = false;
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                if (!level.getBlockState(start.relative(direction, 2)).is(tree.log.get())) continue;
                var opening = start.relative(direction).above();
                for (int z = -2; z <= 2; z++) {
                    test.assertTrue(level.isEmptyBlock(opening.relative(direction.getClockWise(), z)), "Blocked wind passage");
                }
                int join = fork + 3;
                while (join <= fork + 5 && !level.getBlockState(pos.above(join).relative(direction, join - fork - 1)).is(tree.log.get())) join++;
                test.assertTrue(join <= fork + 5, "Arch must close above the opening");
                curved = true;
            }
            test.assertTrue(curved, "Wind eye bends in the direction of the crown");
        } else if (tree == WorkshopTrees.JADEVEIN) {
            var lights = BlockPos.betweenClosedStream(pos.offset(-3, 1, -3), pos.offset(3, 11, 3))
                    .filter(p -> level.getBlockState(p).is(WorkshopTrees.TASSEL.get())).map(BlockPos::immutable).toList();
            test.assertTrue(lights.size() == 3, "Three amber tassels");
            var light = lights.getFirst();
            test.assertTrue(level.getBlockState(light.above()).is(tree.log.get()), "Supported tassel");
            level.removeBlock(light.above(), false);
            test.assertTrue(level.isEmptyBlock(light), "No floating tassel");
        }
        var leaf = BlockPos.betweenClosedStream(pos.offset(-3, 1, -3), pos.offset(3, 12, 3))
                .filter(p -> level.getBlockState(p).is(tree.leaves.get())).findFirst().orElseThrow().immutable();
        var state = level.getBlockState(leaf);
        var drops = Block.getDrops(state, level, leaf, null, null, new ItemStack(Items.SHEARS));
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(tree.leaves.get().asItem()), "Shears collect matching leaves");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void timberRecipes(GameTestHelper test) {
        for (var tree : List.of(WorkshopTrees.REDHEART, WorkshopTrees.JADEVEIN, WorkshopTrees.SILVERWILLOW, WorkshopTrees.INKPLUME)) {
            var planks = craft(test, 1, new ItemStack(tree.log.get()));
            test.assertTrue(planks.is(tree.planks.get().asItem()) && planks.getCount() == 4, "Log yields four matching planks");
        }
        var board = new ItemStack(WorkshopTrees.REDHEART.planks.get());
        var grips = craft(test, 1, board, new ItemStack(WorkshopMaterials.THREAD.get()), board.copy());
        test.assertTrue(grips.is(WorkshopTrees.GRIP.get()) && grips.getCount() == 2, "Wrapped grip recipe");
        test.assertTrue(craft(test, 1, board, board.copy()).is(Items.STICK), "Two planks still make sticks");
        var jade = new ItemStack(WorkshopTrees.JADEVEIN.planks.get());
        var glass = new ItemStack(Blocks.GLASS);
        var none = ItemStack.EMPTY;
        var stick = new ItemStack(Items.STICK);
        var iron = new ItemStack(Items.IRON_INGOT);
        var copper = new ItemStack(Items.COPPER_INGOT);
        var anvil = craft(test, 3, iron, iron, iron, none, new ItemStack(Blocks.OAK_LOG), none);
        var hammer = craft(test, 3, iron, stick, iron, none, stick, none);
        test.assertTrue(anvil.is(Pyrion.ANVIL.get().asItem()) && hammer.is(Pyrion.HAMMER.get())
                && hammer.getMaxDamage() == 256, "Starter tools");
        var frame = craft(test, 3, jade, none, jade, stick, none, stick, jade, none, jade);
        var sheet = new ItemStack(Pyrion.COPPER_PLATE.get());
        var band = craft(test, 3, sheet, none, sheet, none, sheet, none);
        test.assertTrue(frame.is(Pyrion.FRAME.get()) && frame.getCount() == 2 && band.is(Pyrion.COPPER_BAND.get())
                && band.getCount() == 2, "Paired components");
        var glue = new ItemStack(WorkshopMaterials.GLUE.get());
        var tank = craft(test, 3, frame, band, frame, glass, glue, glass, none, band, none);
        test.assertTrue(tank.is(Pyrion.TANK.get().asItem()) && tank.getCount() == 1, "Single tank");
        var pipes = craft(test, 3, copper, glue, copper);
        test.assertTrue(pipes.is(Pyrion.PIPE.get().asItem()) && pipes.getCount() == 6, "Six sealed pipes");
        var thread = new ItemStack(WorkshopMaterials.THREAD.get());
        var canvas = craft(test, 3, stick, new ItemStack(Items.WHITE_WOOL), stick, stick, thread, stick);
        var silk = craft(test, 3, stick, thread, stick, stick, new ItemStack(Pyrion.LOOM_SILK.get()), stick);
        test.assertTrue(canvas.is(Pyrion.CANVAS.get().asItem()) && canvas.getCount() == 4
                && silk.is(Pyrion.CANVAS.get().asItem()) && silk.getCount() == 6, "Stitched canvas yields");
        var clay = new ItemStack(Items.CLAY_BALL);
        var sand = new ItemStack(Blocks.SAND);
        var raw = craft(test, 2, clay, sand, sand, clay);
        test.assertTrue(raw.is(Pyrion.GREEN_BRICK.get()) && raw.getCount() == 4, "Four green bricks");
        var input = new net.minecraft.world.item.crafting.SingleRecipeInput(raw);
        var level = test.getLevel();
        var brick = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level)
                .orElseThrow().value().assemble(input, level.registryAccess());
        test.assertTrue(brick.is(Pyrion.FIREBRICK.get()) && brick.getCount() == 1, "One firebrick");
        var plate = new ItemStack(Pyrion.IRON_PLATE.get());
        test.assertTrue(craft(test, 3, brick, copper, brick, copper, new ItemStack(Blocks.FURNACE), copper,
                brick, copper, brick).is(Pyrion.CORE.get().asItem()), "Kiln");
        var crystal = new ItemStack(Pyrion.CRYSTAL.get());
        test.assertTrue(craft(test, 3, brick, iron, brick, crystal, new ItemStack(Blocks.BLAST_FURNACE),
                crystal, brick, iron, brick).is(Pyrion.STEEL_FURNACE.get().asItem()), "Steel furnace");
        var hub = craft(test, 3, none, board, none, board, copper, board, none, board, none);
        test.assertTrue(hub.is(Pyrion.WHEEL_HUB.get()) && craft(test, 3, board, band, board, plate, hub,
                plate, board, band, board).is(Pyrion.WHEEL.get().asItem()), "Windeye wheel");
        test.assertTrue(craft(test, 3, none, jade, none, glass, new ItemStack(WorkshopTrees.TASSEL.get()), glass, copper, jade, copper)
                .is(Pyrion.LANTERN.get().asItem()), "Early lantern");
        test.succeed();
    }

    private static ItemStack craft(GameTestHelper test, int width, ItemStack... materials) {
        var input = CraftingInput.of(width, materials.length / width, List.of(materials));
        var level = test.getLevel();
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow().value().assemble(input, level.registryAccess());
    }
}
