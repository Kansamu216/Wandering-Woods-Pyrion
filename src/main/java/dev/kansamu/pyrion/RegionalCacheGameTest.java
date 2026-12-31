package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RegionalCacheGameTest {
    private static final BlockPos CENTER = new BlockPos(15, 3, 15);

    @GameTest(template = "root_walk_test")
    public static void staleClicksCannotPayEitherPlayerTwice(GameTestHelper test) {
        for (boolean rich : new boolean[]{false, true}) {
            var local = rich ? CENTER.east(4) : CENTER;
            var pos = test.absolutePos(local);
            test.setBlock(local, RainCache.state(Direction.NORTH, 1, rich));
            var paid = claimOnce(test, pos, ForestFlora.HONEY_CAP.block.get().asItem());
            int crystals = paid.getOrDefault(Pyrion.CRYSTAL.get(), 0);
            test.assertTrue(crystals >= (rich ? 2 : 1) && crystals <= (rich ? 3 : 2)
                            && paid.getOrDefault(Pyrion.RAW_RING.get(), 0) == (rich ? 1 : 0),
                    "Wrong grove payout for rich=" + rich + " " + paid);
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void outpostFirstClaimsFollowExactSites(GameTestHelper test) {
        outpost(test, HorizonOutposts.Cache.ORCHARD, new BlockPos(-748, 231, 136), "elan_loft",
                HorizonMaterials.CLOUD_BLOOM.get().asItem(), Pyrion.DRIFTFRUIT.get().asItem());
        outpost(test, HorizonOutposts.Cache.ICE, new BlockPos(-1220, 63, 1609), "sova_cleft",
                HorizonMaterials.FROSTBERRY.get().asItem(), Pyrion.FROST_RESIN.get());
        outpost(test, HorizonOutposts.Cache.FLUE, new BlockPos(-831, 68, 1974), "canyon_kiln",
                HorizonMaterials.ASH_ROSETTE.get().asItem(), RegionalCraft.HEART.get());
        test.succeed();
    }

    private static void outpost(GameTestHelper test, HorizonOutposts.Cache site, BlockPos pos,
                                String name, Item crop, Item supply) {
        var cache = RainCache.get();
        test.assertTrue(site.pos.equals(pos) && cache.lootAt(pos, false).location().equals(Pyrion.id("chests/" + name))
                        && cache.lootAt(pos, true).location().equals(Pyrion.id("chests/knot_cache"))
                        && cache.lootAt(pos.above(), false).location().equals(Pyrion.id("chests/rain_cache")),
                "Incorrect outpost routing at " + pos);
        var paid = fixedClaim(test, pos, crop, () -> site.place(test.getLevel()), true);
        test.assertTrue(paid.equals(Map.of(crop, 1, supply, 1, Items.BONE_MEAL, 3)),
                "Wrong first payout for " + name + " " + paid);
    }

    // The production selector uses absolute coordinates. Restore the fixture even on assertion failure.
    private static Map<Item, Integer> fixedClaim(GameTestHelper test, BlockPos pos, Item crop,
                                                  Runnable place, boolean outpost) {
        var level = test.getLevel();
        var original = level.getBlockState(pos);
        var floor = level.getBlockState(pos.below());
        test.assertTrue(!original.hasBlockEntity() && !(original.getBlock() instanceof RainCache)
                        && (!outpost || !floor.hasBlockEntity() && !(floor.getBlock() instanceof RainCache)),
                "Occupied test site " + pos);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        try {
            if (outpost) level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), flags);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
            place.run();
            var ready = level.getBlockState(pos);
            test.assertTrue(ready.is(outpost ? RainCache.get() : LossaTrials.CACHE.get())
                            && !ready.getValue(RainCache.RICH) && ready.getValue(RainCache.STAGE) == 1,
                    "Expected an unsealed exploration cache at " + pos);
            var paid = claimOnce(test, pos, crop);
            place.run();
            test.assertTrue(level.getBlockState(pos) == ready.setValue(RainCache.STAGE, 2),
                    "Repeated placement reset the claim at " + pos);
            return paid;
        } finally {
            if (outpost) level.setBlock(pos.below(), floor, flags);
            level.setBlock(pos, original, flags);
        }
    }

    private static Map<Item, Integer> claimOnce(GameTestHelper test, BlockPos pos, Item crop) {
        var level = test.getLevel();
        var ready = level.getBlockState(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), ready.getValue(RainCache.FACING), pos, false);
        var first = test.makeMockPlayer(GameType.SURVIVAL);
        var second = test.makeMockPlayer(GameType.SURVIVAL);
        first.setPos(pos.getX() + .5, pos.getY(), pos.getZ() - 1);
        second.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 2);
        var bounds = first.getBoundingBox().inflate(6);
        var existing = level.getEntitiesOfClass(ItemEntity.class, bounds);
        ready.useWithoutItem(level, first, hit);
        var paid = counts(first.getInventory().items);
        noRelics(test, paid);
        for (Item ingredient : new Item[]{ForestFlora.HONEY_CAP.block.get().asItem(),
                HorizonMaterials.TIDE_VEIL.get().asItem(), HorizonMaterials.CLOUD_BLOOM.get().asItem(),
                HorizonMaterials.FROSTBERRY.get().asItem(), HorizonMaterials.ASH_ROSETTE.get().asItem()}) {
            test.assertTrue(paid.getOrDefault(ingredient, 0) == (ingredient == crop ? 1 : 0),
                    "Expected only one regional ingredient " + crop + " at " + pos + ", got " + paid);
        }
        var spent = ready.setValue(RainCache.STAGE, 2);
        test.assertTrue(level.getBlockState(pos) == spent, "First claim did not consume " + pos);
        ready.useWithoutItem(level, second, hit);
        test.assertTrue(!RainCache.open(level, pos, first) && !RainCache.open(level, pos, second)
                        && level.getBlockState(pos) == spent, "Repeated claim at " + pos);
        test.assertTrue(second.getInventory().isEmpty() && counts(first.getInventory().items).equals(paid),
                "Replay changed a player's inventory at " + pos);
        test.assertTrue(existing.containsAll(level.getEntitiesOfClass(ItemEntity.class, bounds)),
                "Unexpected loose payout at " + pos);
        return paid;
    }

    @GameTest(template = "root_walk_test")
    public static void salvageFirstClaimsStaySpent(GameTestHelper test) {
        for (var site : LossaSalvage.values()) {
            fixedClaim(test, site.pos, HorizonMaterials.TIDE_VEIL.get().asItem(),
                    () -> site.place(test.getLevel()), false);
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void unknownLossaSiteCannotClaimOrConsume(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(CENTER);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        for (boolean rich : new boolean[]{false, true}) {
            test.setBlock(CENTER, LossaTrials.CACHE.get().defaultBlockState()
                    .setValue(RainCache.RICH, rich).setValue(RainCache.STAGE, 1));
            var ready = level.getBlockState(pos);
            test.assertTrue(!RainCache.open(level, pos, player) && level.getBlockState(pos) == ready
                            && player.getInventory().isEmpty(),
                    "Unmapped Lossa cache fell back to another table or lost its claim");
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void salvageDoesNotUseTrialRewards(GameTestHelper test) {
        var bath = roll(test, LossaSalvage.BATH.pos, false, "lossa_bath");
        test.assertTrue(bath.getOrDefault(Pyrion.TIDE_PEARL.get(), 0) == 1
                        && (bath.getOrDefault(Items.GLASS_BOTTLE, 0) == 2
                        || bath.getOrDefault(HorizonMaterials.SUN_SPONGE.get().asItem(), 0) == 2),
                "Wrong bath supplies " + bath);
        var hold = roll(test, LossaSalvage.HOLD.pos, false, "lossa_hold");
        int wood = hold.getOrDefault(HorizonTrees.Species.BRINEWOOD.planks.get().asItem(), 0);
        test.assertTrue(wood >= 3 && wood <= 5 && (hold.getOrDefault(Items.COOKED_COD, 0) == 2
                        || hold.getOrDefault(Items.COOKED_SALMON, 0) == 2),
                "Wrong hold supplies " + hold);
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void trialChestsExcludePersonalAndExplorationRewards(GameTestHelper test) {
        var pearl = Pyrion.TIDE_PEARL.get();
        var sponge = HorizonMaterials.SUN_SPONGE.get().asItem();
        var guard = roll(test, LossaTrials.GUARD.cache, true, "lossa_guard");
        test.assertTrue(guard.equals(Map.of(pearl, 2, HorizonMaterials.PEARL_LAMP.get().asItem(), 4,
                HorizonMaterials.LOSSA_TILE.get().asItem(), 12)), "Wrong guard chest " + guard);
        var eel = roll(test, LossaTrials.EEL.cache, true, "rift_eel");
        test.assertTrue(eel.equals(Map.of(pearl, 4, sponge, 3, HorizonMaterials.REEF_WOOD.get().asItem(), 8)),
                "Wrong eel chest " + eel);
        var duo = roll(test, LossaTrials.MARLIN.cache, true, "sunfin_marlin");
        test.assertTrue(duo.equals(Map.of(pearl, 3, sponge, 1, HorizonMaterials.MOON_FAN.get().asItem(), 2)),
                "Wrong duo chest " + duo);
        test.succeed();
    }

    // Resolve real site coordinates without placing blocks outside the test structure.
    private static Map<Item, Integer> roll(GameTestHelper test, BlockPos pos, boolean rich, String name) {
        var cache = LossaTrials.CACHE.get();
        var key = cache.lootAt(pos, rich);
        test.assertTrue(key != null && key.location().equals(Pyrion.id("chests/" + name))
                        && cache.lootAt(pos, !rich) == null, "Incorrect site routing for " + name);
        var level = test.getLevel();
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.THIS_ENTITY, test.makeMockPlayer(GameType.SURVIVAL))
                .create(LootContextParamSets.CHEST);
        var table = level.getServer().reloadableRegistries().getLootTable(key);
        var drops = counts(table.getRandomItems(params, RandomSource.create(42)));
        noRelics(test, drops);
        return drops;
    }

    private static void noRelics(GameTestHelper test, Map<Item, Integer> drops) {
        for (var trial : LossaTrials.SITES) {
            test.assertTrue(!drops.containsKey(LossaSeals.relic(trial)), "Personal relic in chest " + trial);
        }
    }

    private static Map<Item, Integer> counts(Iterable<ItemStack> stacks) {
        var items = new HashMap<Item, Integer>();
        for (var stack : stacks) {
            if (!stack.isEmpty()) items.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return items;
    }
}
