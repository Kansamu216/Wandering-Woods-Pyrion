package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RainCacheGameTest {
    private static final BlockPos CENTER = new BlockPos(15, 3, 15);
    private static final long SITE_SEED = 918273645L;

    @GameTest(template = "root_walk_test")
    public static void contractStates(GameTestHelper test) {
        floor(test);
        var level = test.getLevel();
        var block = RainCache.get();
        test.assertTrue(block.getStateDefinition().getPossibleStates().size() == 24,
                "stage x facing x rich must be 24 states");
        var defaultState = block.defaultBlockState();
        test.assertTrue(defaultState.getValue(RainCache.FACING) == Direction.NORTH,
                "The model front must default to north");
        test.assertTrue(defaultState.getValue(RainCache.STAGE) == 0 && defaultState.getValue(RainCache.RICH),
                "The default state is the sealed puzzle");
        test.setBlock(CENTER, RainCache.state(Direction.NORTH, 1, false));
        var pos = test.absolutePos(CENTER);
        var state = level.getBlockState(pos);
        var bounds = state.getShape(level, pos).bounds();
        test.assertTrue(Math.abs(bounds.getXsize() - 14.0 / 16.0) < 1.0E-6
                        && Math.abs(bounds.getZsize() - 12.0 / 16.0) < 1.0E-6
                        && Math.abs(bounds.getYsize() - 12.0 / 16.0) < 1.0E-6,
                "The cache must be 14 x 12 x 12 pixels");
        test.assertTrue(!state.canOcclude(), "The cache must not occlude");
        test.assertTrue(!state.hasBlockEntity(), "There is deliberately no block entity");
        test.assertTrue(state.getPistonPushReaction() == PushReaction.BLOCK, "Pistons cannot move it");
        test.assertTrue(state.getBlock().asItem() == Items.AIR, "The cache has no item form");
        test.assertTrue(state.getDestroySpeed(level, pos) > 0.0F, "The cache is normally breakable");
        test.assertTrue(Block.getDrops(state, level, pos, null).isEmpty(), "Breaking drops nothing");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void sealedCacheNeedsResin(GameTestHelper test) {
        floor(test);
        var level = test.getLevel();
        var pos = test.absolutePos(CENTER);
        var hit = hit(pos);
        test.setBlock(CENTER, RainCache.state(Direction.NORTH, 0, true));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);

        var result = level.getBlockState(pos).useWithoutItem(level, player, hit);
        test.assertTrue(result.consumesAction(), "An empty hand must receive the sealed hint");
        test.assertTrue(level.getBlockState(pos).getValue(RainCache.STAGE) == 0, "The seal stays shut");
        test.assertTrue(player.getMainHandItem().isEmpty(), "The hint consumes nothing");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Pyrion.RING_RESIN.get(), 2));
        var itemResult = level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player,
                InteractionHand.MAIN_HAND, hit);
        test.assertTrue(itemResult.consumesAction(), "Holding ringing resin must unlock the seal");
        test.assertTrue(level.getBlockState(pos).getValue(RainCache.STAGE) == 1, "Stage 0 becomes stage 1");
        test.assertTrue(level.getBlockState(pos).getValue(RainCache.RICH), "The puzzle flag survives unlocking");
        test.assertTrue(player.getMainHandItem().getCount() == 1, "Exactly one resin is consumed");

        var creativeCell = CENTER.offset(0, 0, -3);
        var creativePos = test.absolutePos(creativeCell);
        test.setBlock(creativeCell, RainCache.state(Direction.NORTH, 0, true));
        var creative = test.makeMockPlayer(GameType.CREATIVE);
        creative.setPos(creativePos.getX() + 2.5, creativePos.getY(), creativePos.getZ() + 0.5);
        creative.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Pyrion.RING_RESIN.get(), 1));
        var creativeResult = level.getBlockState(creativePos).useItemOn(creative.getMainHandItem(), level,
                creative, InteractionHand.MAIN_HAND, hit(creativePos));
        test.assertTrue(creativeResult.consumesAction(), "Creative players can still unlock");
        test.assertTrue(level.getBlockState(creativePos).getValue(RainCache.STAGE) == 1, "Creative unlock works");
        test.assertTrue(creative.getMainHandItem().getCount() == 1, "Creative mode consumes no resin");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void puzzleAndNormalLootAreIndependent(GameTestHelper test) {
        floor(test);
        var level = test.getLevel();
        var richCell = CENTER.offset(-3, 0, 0);
        var normalCell = CENTER.offset(3, 0, 0);
        var richPos = test.absolutePos(richCell);
        var normalPos = test.absolutePos(normalCell);
        test.setBlock(richCell, RainCache.state(Direction.NORTH, 1, true));
        test.setBlock(normalCell, RainCache.state(Direction.NORTH, 1, false));
        var rich = test.makeMockPlayer(GameType.SURVIVAL);
        var normal = test.makeMockPlayer(GameType.SURVIVAL);
        rich.setPos(richPos.getX() + 2.5, richPos.getY(), richPos.getZ() + 0.5);
        normal.setPos(normalPos.getX() + 2.5, normalPos.getY(), normalPos.getZ() + 0.5);

        open(test, richPos, rich);
        open(test, normalPos, normal);

        int richCrystals = count(rich, Pyrion.CRYSTAL.get());
        int normalCrystals = count(normal, Pyrion.CRYSTAL.get());
        test.assertTrue(richCrystals >= 2 && richCrystals <= 3,
                "Puzzle cache gives 2-3 crystals, got " + richCrystals);
        test.assertTrue(normalCrystals >= 1 && normalCrystals <= 2,
                "Normal cache gives 1-2 crystals, got " + normalCrystals);
        test.assertTrue(count(rich, Pyrion.RAW_RING.get()) == 1,
                "Puzzle cache gives exactly one raw ringing iron");
        test.assertTrue(count(normal, Pyrion.RAW_RING.get()) == 0,
                "Normal cache never gives raw ringing iron");
        test.assertTrue(countSupply(rich) >= 1, "Puzzle cache gives one supply roll");
        test.assertTrue(countSupply(normal) >= 1, "Normal cache gives one supply roll");
        test.assertTrue(level.getBlockState(richPos).getValue(RainCache.STAGE) == 2
                && level.getBlockState(richPos).getValue(RainCache.RICH), "Puzzle cache opens into rich stage 2");
        test.assertTrue(level.getBlockState(normalPos).getValue(RainCache.STAGE) == 2
                && !level.getBlockState(normalPos).getValue(RainCache.RICH), "Normal cache opens into normal stage 2");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void onlyOnceAndOpenedState(GameTestHelper test) {
        floor(test);
        var level = test.getLevel();
        var pos = test.absolutePos(CENTER);
        test.setBlock(CENTER, RainCache.state(Direction.NORTH, 1, true));
        var first = test.makeMockPlayer(GameType.SURVIVAL);
        var second = test.makeMockPlayer(GameType.SURVIVAL);
        first.setPos(pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
        second.setPos(pos.getX() - 2.5, pos.getY(), pos.getZ() + 0.5);

        open(test, pos, first);
        int crystals = count(first, Pyrion.CRYSTAL.get());
        int raw = count(first, Pyrion.RAW_RING.get());
        int supply = countSupply(first);
        var opened = level.getBlockState(pos);
        test.assertTrue(opened.getValue(RainCache.STAGE) == 2 && opened.getValue(RainCache.RICH),
                "Opening flips the state to stage 2 and keeps rich");

        open(test, pos, second);
        test.assertTrue(count(second, Pyrion.CRYSTAL.get()) == 0, "A second player gets no duplicate crystals");
        test.assertTrue(count(second, Pyrion.RAW_RING.get()) == 0, "A second player gets no duplicate raw iron");
        test.assertTrue(countSupply(second) == 0, "A second player gets no duplicate supply");
        test.assertTrue(count(first, Pyrion.CRYSTAL.get()) == crystals
                && count(first, Pyrion.RAW_RING.get()) == raw
                && countSupply(first) == supply, "The first player's loot does not grow");
        test.assertTrue(level.getBlockState(pos).getValue(RainCache.STAGE) == 2, "Re-reading keeps stage 2");
        test.assertTrue(Block.getDrops(level.getBlockState(pos), level, pos, null).isEmpty(),
                "The opened cache still drops nothing");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void fullInventoryDropsAtFeetAndStaysOpened(GameTestHelper test) {
        floor(test);
        var level = test.getLevel();
        var pos = test.absolutePos(CENTER);
        test.setBlock(CENTER, RainCache.state(Direction.NORTH, 1, true));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
        for (int slot = 1; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().items.set(slot, new ItemStack(Items.STONE, 64));
        }

        open(test, pos, player);
        int dropped = droppedLoot(test, player);
        test.assertTrue(dropped > 0, "Overflow loot must fall at the player's feet");
        assertOverflowAtFeet(test, player);
        test.assertTrue(level.getBlockState(pos).getValue(RainCache.STAGE) == 2, "The cache opens even when full");
        open(test, pos, player);
        test.assertTrue(droppedLoot(test, player) == dropped, "An opened cache never drops a second time");
        test.assertTrue(level.getBlockState(pos).getValue(RainCache.STAGE) == 2, "Re-reading keeps stage 2");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void partialStackMergesOneAndDropsTheRichRemainder(GameTestHelper test) {
        floor(test);
        var level = test.getLevel();
        var pos = test.absolutePos(CENTER);
        test.setBlock(CENTER, RainCache.state(Direction.NORTH, 1, true));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().items.set(slot, new ItemStack(Items.STONE, 64));
        }
        player.getInventory().items.set(1, new ItemStack(Pyrion.CRYSTAL.get(), 63));

        // All 36 slots are occupied, so the empty-hand gate cannot be used; call the real payout
        // path directly while keeping the cache's one-shot state machine in the test.
        test.assertTrue(RainCache.open(level, pos, player), "The rich cache must open once");
        test.assertTrue(level.getBlockState(pos).getValue(RainCache.STAGE) == 2
                        && level.getBlockState(pos).getValue(RainCache.RICH),
                "The opened rich cache keeps its state");
        test.assertTrue(count(player, Pyrion.CRYSTAL.get()) == 64,
                "Only one crystal fits into the 63/64 stack");
        int dropped = droppedItem(test, player, Pyrion.CRYSTAL.get());
        test.assertTrue(dropped >= 1 && dropped <= 2,
                "The remaining 1-2 rich crystals must drop at the player's feet, got " + dropped);
        assertOverflowAtFeet(test, player);

        test.assertTrue(!RainCache.open(level, pos, player), "A second open must be refused");
        test.assertTrue(count(player, Pyrion.CRYSTAL.get()) == 64,
                "A second open must not add crystals");
        test.assertTrue(droppedItem(test, player, Pyrion.CRYSTAL.get()) == dropped,
                "A second open must not drop a second payout");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void creativePartialMergeDropsOnlyMissingItems(GameTestHelper test) {
        floor(test);
        var player = test.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().instabuild = true;
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(CENTER)));
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            inventory.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        var crystal = Pyrion.CRYSTAL.get();
        inventory.setItem(1, new ItemStack(crystal, 63));
        test.assertTrue(RainCache.give(player, new ItemStack(crystal, 3))
                        && count(player, crystal) == 64 && droppedItem(test, player, crystal) == 2,
                "One crystal must merge and exactly two must remain at the opener's feet");
        assertOverflowAtFeet(test, player);
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 200)
    public static void rootWalkPlacesCacheOffThePaths(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(CENTER);
        for (var ground : BlockPos.betweenClosed(center.offset(-13, -1, -13), center.offset(13, -1, 13))) {
            level.setBlock(ground, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        test.assertTrue(RootWalk.build(level, center, RandomSource.create(31), true),
                "The arch fork must fit flat ground");

        int found = 0;
        for (var pos : BlockPos.betweenClosed(center.offset(-13, 0, -13), center.offset(13, 5, 13))) {
            if (level.getBlockState(pos).is(RainCache.get())) found++;
        }
        test.assertTrue(found == 1, "The arch fork must place exactly one cache, got " + found);
        var cache = findCache(level, center);
        test.assertTrue(cache != null, "The cache must be present");
        var state = level.getBlockState(cache);
        test.assertTrue(state.getValue(RainCache.STAGE) == 0 && state.getValue(RainCache.RICH),
                "The complete white arch prefers the sealed puzzle");
        test.assertTrue(state.getValue(RainCache.FACING).getAxis().isHorizontal(),
                "The cache faces horizontally");

        int lx = cache.getX() - center.getX();
        int lz = cache.getZ() - center.getZ();
        int side = lx < 0 ? -1 : 1;
        int reach = 0;
        for (int candidate : new int[]{8, 9}) {
            if (level.getBlockState(center.offset(side * (candidate + 1), 0, 1)).is(Pyrion.SPUR_POST.get())) {
                reach = candidate;
            }
        }
        test.assertTrue(reach != 0, "The single-band spur must exist");
        test.assertTrue(!RainCache.onRoute(lx, lz, side, reach),
                "The cache must stay off the main and side paths");
        var ground = level.getBlockState(cache.below());
        test.assertTrue(ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT) || ground.is(Blocks.PODZOL),
                "The cache must sit on open soil, not a path");
        var front = cache.relative(state.getValue(RainCache.FACING));
        test.assertTrue(TrailGrade.clear(level, front), "The front must look onto the branch");

        level.removeBlock(cache, false);
        test.assertTrue(TrailGrade.clear(level, cache) && TrailGrade.clear(level, cache.above()),
                "The cache needs two clear blocks");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 200)
    public static void placeNearAvoidsPathsAndObstacles(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(CENTER);
        for (var ground : BlockPos.betweenClosed(center.offset(-13, -1, -13), center.offset(13, -1, 13))) {
            level.setBlock(ground, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        for (int z = -13; z <= 13; z++) {
            for (int x = 0; x <= 1; x++) {
                level.setBlock(center.offset(x, -1, z), Blocks.COARSE_DIRT.defaultBlockState(), 2);
            }
        }
        for (int z = -10; z <= 9; z++) {
            int here = RootWalk.bend(z, 8);
            int next = RootWalk.bend(z + 1, 8);
            for (int x = Math.min(here, next); x <= Math.max(here, next); x++) {
                level.setBlock(center.offset(x, -1, z), Blocks.ROOTED_DIRT.defaultBlockState(), 2);
            }
        }
        var plum = center.offset(6, 0, -6);
        test.assertTrue(RainCache.placeNear(level, center, 1, 8, true, plum),
                "A cache must fit beside the spur");
        var first = findCache(level, center);
        test.assertTrue(first != null, "The first placement must exist");
        test.assertTrue(!RainCache.onRoute(first.getX() - center.getX(), first.getZ() - center.getZ(), 1, 8),
                "The first placement must avoid both paths");
        test.assertTrue(level.getBlockState(first.below()).is(Blocks.GRASS_BLOCK),
                "The first placement sits on soil");

        level.removeBlock(first, false);
        level.setBlock(first, Blocks.WATER.defaultBlockState(), 2);
        test.assertTrue(RainCache.placeNear(level, center, 1, 8, true, plum),
                "A fallback cache must fit");
        var second = findCache(level, center);
        test.assertTrue(second != null, "The fallback placement must exist");
        test.assertTrue(!second.equals(first), "Water must push the cache to another candidate");
        test.assertTrue(level.getBlockState(second).is(RainCache.get()), "The fallback is still a cache");

        level.removeBlock(second, false);
        level.setBlock(second, Blocks.CHEST.defaultBlockState(), 2);
        test.assertTrue(RainCache.placeNear(level, center, 1, 8, true, plum),
                "A third cache must fit");
        var third = findCache(level, center);
        test.assertTrue(third != null, "The third placement must exist");
        test.assertTrue(!third.equals(first) && !third.equals(second),
                "Water and a container must both be avoided");
        test.assertTrue(level.getBlockState(third).is(RainCache.get()), "The third placement is a cache");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void siteGateUsesSeedAndCoordinates(GameTestHelper test) {
        int hits = 0;
        boolean deterministic = true;
        for (int x = 0; x < 64; x++) {
            for (int z = 0; z < 64; z++) {
                var pos = new BlockPos(x, 0, z);
                boolean first = RainCache.normalSite(SITE_SEED, pos);
                deterministic &= first == RainCache.normalSite(SITE_SEED, pos);
                if (first) hits++;
            }
        }
        test.assertTrue(deterministic, "The site gate is deterministic for a seed and position");
        test.assertTrue(hits > 1200 && hits < 1500, "About one third of ordinary forks, got " + hits);
        boolean moved = false;
        for (int x = 0; x < 16 && !moved; x++) {
            for (int z = 0; z < 16 && !moved; z++) {
                var pos = new BlockPos(x, 0, z);
                if (RainCache.normalSite(SITE_SEED, pos) != RainCache.normalSite(SITE_SEED + 1, pos)) moved = true;
            }
        }
        test.assertTrue(moved, "A neighbouring seed moves the sites");
        test.succeed();
    }

    private static void floor(GameTestHelper test) {
        for (int x = 7; x <= 23; x++) {
            for (int z = 7; z <= 23; z++) {
                test.setBlock(new BlockPos(x, CENTER.getY() - 1, z), Blocks.STONE);
            }
        }
    }

    private static BlockPos findCache(ServerLevel level, BlockPos center) {
        for (var pos : BlockPos.betweenClosed(center.offset(-13, 0, -13), center.offset(13, 5, 13))) {
            if (level.getBlockState(pos).is(RainCache.get())) return pos.immutable();
        }
        return null;
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
    }

    private static void open(GameTestHelper test, BlockPos pos, Player player) {
        var level = test.getLevel();
        var result = level.getBlockState(pos).useWithoutItem(level, player, hit(pos));
        test.assertTrue(result.consumesAction(), "An empty hand must open the cache");
    }

    private static int count(Player player, Item item) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    private static int countSupply(Player player) {
        int count = 0;
        for (Item supply : supplies()) count += count(player, supply);
        return count;
    }

    private static List<Item> supplies() {
        return List.of(Items.COPPER_INGOT, Items.BREAD, Items.APPLE, Items.COOKED_BEEF,
                WorkshopTrees.HONEYPLUM.sapling.get().asItem());
    }

    @GameTest(template = "root_walk_test")
    public static void mapStackNeedsRoomBeforeCopying(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            inventory.items.set(slot, new ItemStack(Items.STONE, 64));
        }
        var hand = InteractionHand.MAIN_HAND;
        var blank = new ItemStack(Items.MAP, 3);
        var chart = new ItemStack(Items.FILLED_MAP);
        chart.set(net.minecraft.core.component.DataComponents.MAP_ID, new net.minecraft.world.level.saveddata.maps.MapId(937));
        player.setItemInHand(hand, blank);
        test.assertTrue(!RainCache.copyChart(player, hand, chart.copy()) && blank.getCount() == 3,
                "Full pack consumed a blank");
        inventory.items.set(12, ItemStack.EMPTY);
        test.assertTrue(RainCache.copyChart(player, hand, chart.copy()) && blank.getCount() == 2
                && ItemStack.matches(inventory.getItem(12), chart), "Copy was not delivered");
        test.assertTrue(RainCache.copyChart(player, hand, chart.copy()) && blank.getCount() == 1
                && inventory.getItem(12).getCount() == 2, "Could not merge matching maps");
        inventory.items.set(12, new ItemStack(Items.STONE, 64));
        test.assertTrue(RainCache.copyChart(player, hand, chart.copy())
                && ItemStack.matches(player.getMainHandItem(), chart), "Final blank should convert in hand");
        test.succeed();
    }

    private static void assertOverflowAtFeet(GameTestHelper test, Player player) {
        for (var loot : test.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(6))) {
            test.assertTrue(loot.getOwner() == player && player.getUUID().equals(loot.getTarget()) && loot.hasPickUpDelay(),
                    "Cache overflow lost its opener or pickup delay");
            test.assertTrue(loot.position().equals(player.position()) && loot.getDeltaMovement().lengthSqr() == 0,
                    "Cache overflow must start at rest at the opener's feet");
        }
    }

    private static int droppedLoot(GameTestHelper test, Player player) {
        int count = 0;
        for (ItemEntity entity : test.getLevel().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(6.0))) {
            count += entity.getItem().getCount();
        }
        return count;
    }

    private static int droppedItem(GameTestHelper test, Player player, Item item) {
        int count = 0;
        for (ItemEntity entity : test.getLevel().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(6.0))) {
            if (entity.getItem().is(item)) count += entity.getItem().getCount();
        }
        return count;
    }
}
