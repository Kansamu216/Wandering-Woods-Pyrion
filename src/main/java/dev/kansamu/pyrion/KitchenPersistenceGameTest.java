package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class KitchenPersistenceGameTest {
    private static final String COOKERY = "kaleidoscope_cookery";
    private static final String BATCH = "pyrion:kitchen_batch";
    private static final String HELD = "pyrion:kitchen_remaining";

    @GameTest(template = "root_walk_test", timeoutTicks = 600)
    public static void riceSurvivesRunningColdAndUnpoweredReloads(GameTestHelper test) {
        checkRiceReloads(test, "elan", HorizonMaterials.CLOUD_BLOOM.get(), Items.EGG, 3);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 600)
    public static void driftfruitCongeeSurvivesReloads(GameTestHelper test) {
        checkRiceReloads(test, "elan_congee", Pyrion.DRIED_DRIFTFRUIT.get(), Items.PUMPKIN_SEEDS, 0);
    }

    private static void checkRiceReloads(GameTestHelper test, String key, ItemLike fruitOrFlower, ItemLike side,
                                         int next) {
        if (!Pyrion.withCreate() || !ModList.get().isLoaded(COOKERY)) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(6, 3, 6));
        var vent = HorizonMaterials.STEAM_VENT.get().defaultBlockState();
        level.setBlockAndUpdate(pos.below(), vent);
        level.setBlockAndUpdate(pos, block(COOKERY, "pot"));
        level.setBlockAndUpdate(pos.west(), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(pos.east(), Blocks.BARREL.defaultBlockState());
        var cog = pos.above(2).north();
        level.setBlockAndUpdate(pos.above(2), block("create", "mechanical_mixer"));
        level.setBlockAndUpdate(cog, block("create", "cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        Drive.power(level, cog.above());
        var input = barrel(level, pos.west());
        input.setItem(0, cookeryItem("oil"));
        input.setItem(1, new ItemStack(fruitOrFlower));
        input.setItem(2, new ItemStack(side));
        input.setItem(3, cookeryItem("cooked_rice"));
        input.setItem(4, new ItemStack(Items.BOWL));
        var dish = level.getRecipeManager().byKey(Pyrion.id(COOKERY + "/regional_" + key)).orElseThrow()
                .value().getResultItem(level.registryAccess()).copy();

        test.startSequence()
                .thenWaitUntil(() -> test.assertTrue(pot(level, pos).getInt("Status") == 1, "Rice did not start"))
                .thenExecute(() -> {
                    reload(test, pos);
                    var saved = pot(level, pos);
                    test.assertTrue(saved.getInt("StirFryCount") > 0 && saved.contains("Carrier")
                            && "elan".equals(saved.getCompound("NeoForgeData").getString(BATCH)), "Lost active recipe");
                    checkBowls(test, pos, 2);
                })
                .thenWaitUntil(() -> test.assertTrue(pot(level, pos).getInt("CurrentTick") == 1, "Missing last cook tick"))
                .thenExecute(() -> level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState()))
                .thenExecuteAfter(5, () -> {
                    reload(test, pos);
                    held(test, pos, 1, 1);
                    level.removeBlock(cog.above(), false);
                })
                .thenExecuteAfter(10, () -> level.setBlockAndUpdate(pos.below(), vent))
                .thenExecuteAfter(20, () -> {
                    reload(test, pos);
                    held(test, pos, 1, 1);
                })
                .thenExecuteAfter(15, () -> {
                    held(test, pos, 1, 1);
                    Drive.power(level, cog.above());
                })
                .thenWaitUntil(() -> test.assertTrue(pot(level, pos).getInt("Status") == 2, "Rice did not finish"))
                .thenExecute(() -> {
                    // Block serving between Cookery finishing and the next level Pre.
                    var output = barrel(level, pos.east());
                    for (int i = 0; i < output.getContainerSize(); i++) output.setItem(i, new ItemStack(Items.STONE, 64));
                    reload(test, pos);
                })
                .thenExecuteAfter(10, () -> {
                    reload(test, pos);
                    held(test, pos, 2, 800);
                    var output = barrel(level, pos.east());
                    test.assertTrue(output.countItem(Items.STONE) == 64 * output.getContainerSize(), "Overwrote output");
                    output.clearContent();
                })
                .thenWaitUntil(() -> test.assertTrue(!barrel(level, pos.east()).isEmpty(), "No serving after reload"))
                .thenExecute(() -> reload(test, pos))
                .thenExecuteAfter(30, () -> {
                    var saved = pot(level, pos);
                    var data = saved.getCompound("NeoForgeData");
                    test.assertTrue(saved.getInt("Status") == 0 && !data.contains(BATCH) && !data.contains(HELD)
                            && data.contains("pyrion:kitchen_next") && data.getInt("pyrion:kitchen_next") == next,
                            "Stale batch or lost rotation for " + key);
                    checkBowls(test, pos, 1);
                    var output = barrel(level, pos.east());
                    test.assertTrue(ItemStack.matches(output.getItem(0), dish) && output.countItem(dish.getItem()) == 1,
                            "Lost, duplicated or changed the regional serving");
                })
                .thenSucceed();
    }

    @GameTest(template = "kiln_test")
    public static void kitchenDoesNotLoadRemoteBarrel(GameTestHelper test) {
        if (Pyrion.withCreate() && ModList.get().isLoaded(COOKERY)) {
            var level = test.getLevel();
            var pos = new BlockPos(29000000, 80, 29000000);
            var source = level.getChunkSource();
            test.assertTrue(source.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                    && CreateKitchen.barrel(level, pos) == null
                    && source.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null, "Kitchen loaded a remote chunk");
        }
        test.succeed();
    }

    // Replace the actual ticking instances. Never replay a recipe or reuse a saved inventory reference.
    private static void reload(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var registry = level.registryAccess();
        for (var at : new BlockPos[] {pos.west(), pos, pos.east()}) {
            var old = level.getBlockEntity(at);
            var saved = old.saveWithFullMetadata(registry);
            var restored = BlockEntity.loadStatic(at, level.getBlockState(at), saved.copy(), registry);
            test.assertTrue(restored != null && restored != old, "Could not restore " + at);
            level.setBlockEntity(restored);
            test.assertTrue(level.getBlockEntity(at) == restored && saved.equals(restored.saveWithFullMetadata(registry)),
                    "Block entity changed across reload at " + at);
        }
    }

    private static void held(GameTestHelper test, BlockPos pos, int phase, int ticks) {
        var saved = pot(test.getLevel(), pos);
        var data = saved.getCompound("NeoForgeData");
        test.assertTrue(saved.getInt("Status") == phase && saved.getInt("CurrentTick") == ticks
                && data.getInt(HELD) == ticks && "elan".equals(data.getString(BATCH)), "Paused clock drifted");
        checkBowls(test, pos, 2);
        if (phase == 1) test.assertTrue(barrel(test.getLevel(), pos.east()).isEmpty(), "Served while paused");
    }

    private static void checkBowls(GameTestHelper test, BlockPos pos, int bowls) {
        var input = barrel(test.getLevel(), pos.west());
        test.assertTrue(input.countItem(Items.BOWL) == bowls, "Wrong rice refund or serving cost");
        for (int i = 0; i < input.getContainerSize(); i++) {
            var stack = input.getItem(i);
            test.assertTrue(stack.isEmpty() || stack.is(Items.BOWL), "Unpaid ingredient " + stack);
        }
    }

    private static CompoundTag pot(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos).saveWithoutMetadata(level.registryAccess());
    }

    private static Container barrel(ServerLevel level, BlockPos pos) {
        return (Container) level.getBlockEntity(pos);
    }

    private static BlockState block(String mod, String path) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(mod, path))
                .orElseThrow().defaultBlockState();
    }

    private static ItemStack cookeryItem(String path) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(COOKERY, path))
                .orElseThrow().getDefaultInstance();
    }

    private static final class Drive {
        static void power(ServerLevel level, BlockPos motor) {
            level.setBlockAndUpdate(motor, block("create", "creative_motor").setValue(BlockStateProperties.FACING, Direction.DOWN));
            ((com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) level.getBlockEntity(motor))
                    .generatedSpeed.setValue(64);
        }
    }
}
