package dev.kansamu.pyrion;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CloudcrownSurvey {
    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void wildBankHasNoWorkshop(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        int z0 = CreekTree.crossingZ(world.getSeed(), 5);
        int x0 = (int) Math.round(WoodlandAtlas.inletX(z0));
        var starts = world.getChunk(x0 >> 4, z0 >> 4).getAllStarts();
        test.assertTrue(starts.entrySet().stream().anyMatch(entry -> entry.getKey() instanceof CreekTree
                && entry.getValue().isValid()), "Missing natural creek crossing");
        var equipment = Set.of(Pyrion.CORE.get(), Pyrion.STEEL_FURNACE.get(), Pyrion.FORGING_TABLE.get(), Pyrion.TANK.get(),
                Pyrion.PRECISION_HUB.get(), Pyrion.PIPE.get(), Pyrion.GEARBOX.get(),
                Pyrion.WHEEL.get(), Pyrion.SHAFT.get(), Pyrion.CRANK.get(), Pyrion.HUB.get(), Pyrion.STILL.get(),
                Pyrion.MIST.get(), Pyrion.SPAR.get(), Pyrion.CANVAS.get());
        int clusters = 0, cups = 0, fruits = 0, husks = 0, reeds = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = x0 - 32; x <= x0 + 32; x++) {
            for (int z = z0 - 20; z <= z0 + 20; z++) {
                var chunk = world.getChunk(x >> 4, z >> 4);
                for (int y = world.getMinBuildHeight(); y < world.getMaxBuildHeight(); y++) {
                    var state = chunk.getBlockState(pos.set(x, y, z));
                    if (state.isAir()) continue;
                    if (equipment.contains(state.getBlock())) test.fail("Wild workshop part " + state + " at " + pos);
                    if (state.is(Pyrion.DRIFTFRUIT.get())) {
                        test.assertTrue(Driftfruit.host(chunk.getBlockState(pos.above())), "Detached wild cluster");
                        clusters++;
                    }
                    if (state.is(Pyrion.CUPLEAF.get())) cups++;
                    if (state.getBlock() instanceof ShoreFruit) {
                        test.assertTrue(ShoreFruit.openWater(chunk.getBlockState(pos.below()))
                                && Math.abs(x - WoodlandAtlas.inletX(z)) >= 2.5, "Stranded fruit outside margin " + pos);
                        if (state.is(Pyrion.FRUIT_HUSK.get())) husks++;
                        else fruits++;
                    }
                    if (state.is(Pyrion.BENT_REED.get())) {
                        test.assertTrue(state.canSurvive(world, pos), "Unsupported reed " + pos);
                        reeds++;
                    }
                    if (state.is(Pyrion.HUSK_LAMP.get())) test.fail("Precrafted lamp on the bank");
                }
            }
        }
        System.out.println("CROWN seed=" + world.getSeed() + " fruit=" + clusters + " cups=" + cups
                + " stranded=" + fruits + " husks=" + husks + " reeds=" + reeds + " equipment=0");
        if (world.getSeed() == 0) test.assertTrue(clusters > 0 && cups > 0 && fruits > 0 && husks > 0 && reeds > 0,
                "Missing fruiting bank");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void shoreToLamp(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(5, 4, 5));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        world.setBlockAndUpdate(pos.below(), Blocks.WATER.defaultBlockState());
        for (var block : java.util.List.of(Pyrion.STRANDED_FRUIT.get(), Pyrion.FRUIT_HUSK.get())) {
            var state = block.defaultBlockState();
            test.assertTrue(state.canSurvive(world, pos), "Shell should float");
            world.setBlockAndUpdate(pos, state);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            block.useWithoutItem(state, world, pos, player, hit);
            block.useWithoutItem(state, world, pos, player, hit);
            test.assertTrue(world.isEmptyBlock(pos) && world.getFluidState(pos.below()).isSource()
                    && player.getInventory().countItem(block.asItem()) == 1, "Pickup duplicated or removed water");
        }
        for (var fruit : java.util.List.of(Pyrion.STRANDED_FRUIT.get(), Pyrion.DRIFTFRUIT.get())) {
            var input = CraftingInput.of(1, 1, java.util.List.of(new ItemStack(fruit)));
            var husk = world.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, world).orElseThrow()
                    .value().assemble(input, world.registryAccess());
            test.assertTrue(husk.is(Pyrion.FRUIT_HUSK.get().asItem()) && husk.getCount() == 1, "Missing husk recipe");
            var pair = CraftingInput.of(2, 1, java.util.List.of(new ItemStack(Pyrion.RING_RESIN.get()), husk));
            var result = world.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, pair, world).orElseThrow()
                    .value().assemble(pair, world.registryAccess());
            test.assertTrue(result.is(Pyrion.HUSK_LAMP.get().asItem()) && result.getCount() == 1, "Missing resin lamp");
        }
        var lamp = Pyrion.HUSK_LAMP.get().defaultBlockState();
        test.assertTrue(!lamp.canSurvive(world, pos), "Lamp attached to air");
        world.setBlockAndUpdate(pos.above(), Blocks.OAK_PLANKS.defaultBlockState());
        test.assertTrue(lamp.canSurvive(world, pos), "Cannot hang a lamp under a roof");
        world.setBlockAndUpdate(pos, lamp);
        test.assertTrue(Block.getDrops(lamp, world, pos, null).getFirst().is(lamp.getBlock().asItem()), "Lost lamp drop");
        world.removeBlock(pos.above(), false);
        test.assertTrue(world.isEmptyBlock(pos), "Orphan hanging lamp");
        test.succeed();
    }

    // Allow the next light check (up to 39 + 99 ticks) if the roof's skylight update is still queued.
    @GameTest(template = "root_walk_test", timeoutTicks = 180)
    public static void lampOpensInDarkness(GameTestHelper test) {
        var level = test.getLevel();
        var lamp = test.absolutePos(new BlockPos(6, 4, 6));
        for (var cell : BlockPos.betweenClosed(lamp.offset(-1, -1, -1), lamp.offset(1, 1, 1))) {
            if (!cell.equals(lamp)) level.setBlockAndUpdate(cell.immutable(), Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(lamp, Pyrion.HUSK_LAMP.get().defaultBlockState());
        test.succeedWhen(() -> {
            test.assertTrue(level.getBrightness(net.minecraft.world.level.LightLayer.SKY, lamp) == 0,
                    "Cave should block skylight");
            test.assertTrue(level.getBlockState(lamp).getValue(HuskLamp.OPEN)
                    && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, lamp) == 14,
                    "Lamp failed to light the cave");
        });
    }

    @GameTest(template = "root_walk_test")
    public static void shearAndKeepHost(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(6, 4, 6));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var shears = new ItemStack(Items.SHEARS);
        var hand = InteractionHand.MAIN_HAND;
        var hit = new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false);
        player.setItemInHand(hand, shears);
        world.setBlockAndUpdate(pos.below(), Blocks.CLAY.defaultBlockState());
        world.setBlockAndUpdate(pos.south(), WorkshopTrees.BANNERFIG.log.get().defaultBlockState());
        for (var plant : java.util.List.of(Pyrion.BENT_REED.get(), Pyrion.APRICOT_BRACKET.get())) {
            var state = plant.defaultBlockState();
            test.assertTrue(state.canSurvive(world, pos), "Plant rejected natural support");
            world.setBlockAndUpdate(pos, state);
            test.assertTrue(Block.getDrops(state, world, pos, null).isEmpty()
                    && Block.getDrops(state, world, pos, null, player, shears).size() == 1, "Invalid shear loot");
            plant.useItemOn(shears, state, world, pos, player, hand, hit);
            plant.useItemOn(shears, state, world, pos, player, hand, hit);
            test.assertTrue(world.isEmptyBlock(pos) && player.getInventory().countItem(plant.asItem()) == 1,
                    "Repeated shearing");
        }
        test.assertTrue(shears.getDamageValue() == 2 && world.getBlockState(pos.south()).is(WorkshopTrees.BANNERFIG.log.get())
                && world.getBlockState(pos.below()).is(Blocks.CLAY), "Host or tool damage");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void harvestAndTradeOnce(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(4, 3, 4));
        var fruit = Pyrion.DRIFTFRUIT.get();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.DOWN, pos, false);
        var shears = new ItemStack(Items.SHEARS);
        player.setItemInHand(hand, shears);
        level.setBlockAndUpdate(pos.above(), WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState());
        level.setBlockAndUpdate(pos, fruit.defaultBlockState());
        for (int i = 0; i < 2; i++) fruit.useItemOn(shears, level.getBlockState(pos), level, pos, player, hand, hit);
        var stem = level.getBlockState(pos);
        test.assertTrue(stem.getValue(Driftfruit.STAGE) == Driftfruit.STEM && shears.getDamageValue() == 1
                && player.getInventory().countItem(fruit.asItem()) == 1, "Duplicate harvest or lost stem");
        var random = RandomSource.create(24);
        for (int i = 0; i < 32 && level.getBlockState(pos) == stem; i++) fruit.randomTick(stem, level, pos, random);
        test.assertTrue(level.getBlockState(pos) != stem, "Host did not regrow fruit");
        level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        fruit.useItemOn(shears, level.getBlockState(pos), level, pos, player, hand, hit);
        test.assertTrue(level.isEmptyBlock(pos) && player.getInventory().countItem(fruit.asItem()) == 2,
                "Workshop beam left a renewable stem");
        var crab = WoodlandFauna.CRAB.get().create(level);
        player.getInventory().selected = player.getInventory().findSlotMatchingItem(new ItemStack(fruit));
        crab.interact(player, hand);
        var loaded = WoodlandFauna.CRAB.get().create(level);
        loaded.load(crab.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        loaded.interact(player, hand);
        test.assertTrue(loaded.wearsFruit() && !loaded.wearsPot() && player.getInventory().countItem(fruit.asItem()) == 1
                && player.getInventory().countItem(Pyrion.CLAY_SHELL.get().asItem()) == 1, "Repeated trade after reload");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", skyAccess = true)
    public static void fruitRequiresPowerAndDoesNotStack(GameTestHelper test) {
        var level = test.getLevel();
        for (int tier = 0; tier < 2; tier++) {
            var frame = tier == 0 ? Pyrion.HUB.get() : Pyrion.PRECISION_HUB.get();
            var core = test.absolutePos(new BlockPos(5 + tier * 10, 3, 8));
            level.setBlockAndUpdate(core, frame.defaultBlockState());
            frame.setPlacedBy(level, core, frame.defaultBlockState(), null, ItemStack.EMPTY);
            var machine = (SailRotor) level.getBlockEntity(core);
            int base = PyrionConcentration.at(level, core);
            int boosted = base + (base + 2) / 4;
            var first = core.north(2).above();
            var second = core.west(2).above();
            level.setBlockAndUpdate(first.above(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(first, Pyrion.DRIFTFRUIT.get().defaultBlockState());
            machine.cycle(level);
            test.assertTrue(machine.step == 0 && !machine.collecting, "Fruit replaced power");
            machine.cycle(level);
            test.assertTrue(Driftfruit.rate(level, core, base) == boosted, "First cluster ineffective");
            level.setBlockAndUpdate(second.above(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(second, Pyrion.DRIFTFRUIT.get().defaultBlockState());
            machine.cycle(level);
            test.assertTrue(Driftfruit.rate(level, core, base) == boosted, "Stacked cluster bonuses");
            level.removeBlock(first, false);
            level.removeBlock(second, false);
            machine.cycle(level);
            test.assertTrue(Driftfruit.rate(level, core, base) == base, "Stale bonus after removing fruit");
        }
        test.succeed();
    }
}
