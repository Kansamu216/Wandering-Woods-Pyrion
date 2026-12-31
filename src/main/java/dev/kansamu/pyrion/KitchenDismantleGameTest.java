package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class KitchenDismantleGameTest {
    private static final String MOD = "kaleidoscope_cookery";
    private static final String BATCH = "pyrion:kitchen_batch";
    private static final String HELD = "pyrion:kitchen_remaining";

    @GameTest(template = "root_walk_test", timeoutTicks = 400)
    public static void breakPaidRiceAfterReload(GameTestHelper test) {
        rice(test, false, false, false);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 400)
    public static void breakPaidRiceWithoutReturnedBowl(GameTestHelper test) {
        rice(test, false, true, false);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 400)
    public static void breakBlockedFinishedRice(GameTestHelper test) {
        rice(test, true, false, false);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 400)
    public static void breakFinishedRiceWithoutServingBowl(GameTestHelper test) {
        rice(test, true, true, false);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 400)
    public static void breakImmediatelyAfterExternalServing(GameTestHelper test) {
        rice(test, true, false, true);
    }

    private static void rice(GameTestHelper test, boolean finished, boolean missingBowl, boolean served) {
        if (!Pyrion.withCreate() || !ModList.get().isLoaded(MOD)) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(6, 3, 6));
        placePot(level, pos);
        var input = barrel(level, pos.south());
        var output = barrel(level, pos.north());
        Drive.start(level, pos);
        var oil = item("oil");
        oil.set(DataComponents.CUSTOM_NAME, Component.literal("Test oil"));
        var flower = new ItemStack(HorizonMaterials.CLOUD_BLOOM.get());
        var egg = new ItemStack(Items.EGG);
        var rice = item("cooked_rice");
        var supplies = List.of(oil, flower, egg, rice, new ItemStack(Items.BOWL));
        for (int i = 0; i < supplies.size(); i++) input.setItem(i, supplies.get(i).copy());
        var dish = level.getRecipeManager().byKey(Pyrion.id(MOD + "/regional_elan")).orElseThrow()
                .value().getResultItem(level.registryAccess()).copy();

        test.startSequence()
                .thenWaitUntil(() -> test.assertTrue(phase(level, pos) == (finished ? 2 : 1), "Wrong cooking phase"))
                .thenExecute(() -> {
                    test.assertTrue(input.countItem(Items.BOWL) == 2 && output.isEmpty(), "Wrong initial bowl balance");
                    for (int i = 0; i < 4; i++) test.assertTrue(input.getItem(i).isEmpty(), "Ingredient not paid");
                    for (int i = 0; i < output.getContainerSize(); i++) {
                        output.setItem(i, missingBowl && i == 0 ? input.removeItem(4, 2) : new ItemStack(Items.STONE, 64));
                    }
                    // A newly placed west barrel must not replace the recorded south intake.
                    barrel(level, pos.west()).setItem(0, new ItemStack(Items.BOWL, 3));
                    reload(test, pos);
                })
                .thenExecuteAfter(8, () -> {
                    var pot = level.getBlockEntity(pos);
                    test.assertTrue(pot.getPersistentData().contains(HELD) && phase(level, pos) == (finished ? 2 : 1),
                            "Blocked pot changed phase");
                    var preview = Block.getDrops(level.getBlockState(pos), level, pos, pot);
                    test.assertTrue(preview.size() == 1 && ItemStack.matches(preview.getFirst(), item("pot"))
                            && pot.getPersistentData().contains(BATCH)
                            && input.countItem(Items.BOWL) == (missingBowl ? 0 : 2), "Preview settled the batch");
                    if (served) take(test, pot, dish);
                    var intake = input;
                    if (missingBowl) {
                        test.assertTrue(input.isEmpty() && output.countItem(Items.BOWL) == 2, "Missing bowl fixture");
                        blocked(test, pos);
                        test.assertTrue(level.removeBlock(pos.south(), false)
                                && level.getBlockEntity(pos.south()) == null, "Input barrel still present");
                        reload(test, pos);
                        blocked(test, pos);
                        test.assertTrue(output.countItem(Items.BOWL) == 2, "Took bowls from output");
                        intake = barrel(level, pos.south());
                        intake.setItem(0, output.removeItem(0, 1));
                    }
                    var expected = new ArrayList<ItemStack>();
                    if (!finished) expected.addAll(List.of(oil, flower, egg));
                    if (!served) expected.add(finished ? dish : rice);
                    harvest(test, pos, expected);
                    test.assertTrue(intake.countItem(Items.BOWL) == (missingBowl ? 0 : served ? 2 : 1)
                            && ((Container) level.getBlockEntity(pos.west())).countItem(Items.BOWL) == 3
                            && output.countItem(Items.BOWL) == (missingBowl ? 1 : 0)
                            && output.countItem(Items.STONE) == (output.getContainerSize() - (missingBowl ? 1 : 0)) * 64,
                            "Wrong barrel charge or overwritten cargo");
                })
                .thenSucceed();
    }

    private static void take(GameTestHelper test, BlockEntity pot, ItemStack dish) {
        try {
            var bowl = new ItemStack(Items.BOWL);
            var serve = pot.getClass().getMethod("takeOutProductByDispenser", Level.class, ItemStack.class);
            var product = (ItemStack) serve.invoke(pot, test.getLevel(), bowl);
            test.assertTrue(bowl.isEmpty() && ItemStack.matches(product, dish), "External serving failed");
            var data = pot.getPersistentData();
            test.assertTrue(!data.contains(BATCH) && !data.contains(HELD) && !data.contains("pyrion:kitchen_oil")
                    && !data.contains("pyrion:kitchen_bowl_slot"), "Serving left refundable payment behind");
        } catch (ReflectiveOperationException failure) {
            test.fail(failure.toString());
        }
    }

    private static FakePlayer miner(ServerLevel level) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "KitchenTest"));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        return player;
    }

    private static void blocked(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var player = miner(level);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BOWL));
        var pot = level.getBlockEntity(pos);
        var before = pot.saveWithFullMetadata(level.registryAccess()).copy();
        for (int i = 0; i < 2; i++) {
            player.gameMode.destroyBlock(pos);
            test.assertTrue(level.getBlockEntity(pos) == pot && !pot.isRemoved()
                    && before.equals(pot.saveWithFullMetadata(level.registryAccess()))
                    && player.getOffhandItem().is(Items.BOWL)
                    && level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(.5)).isEmpty(),
                    "Blocked break changed the batch, spent a player bowl or leaked drops");
        }
    }

    private static void harvest(GameTestHelper test, BlockPos pos, List<ItemStack> cargo) {
        var level = test.getLevel();
        var player = miner(level);
        test.assertTrue(player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
                && player.gameMode.destroyBlock(pos) && level.isEmptyBlock(pos), "Survival harvest failed");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(.5));
        var expected = new ArrayList<>(cargo);
        expected.add(item("pot"));
        test.assertTrue(drops.size() == expected.size(), "Unexpected kitchen drops " + drops);
        for (var stack : expected) {
            test.assertTrue(drops.stream().filter(e -> ItemStack.matches(e.getItem(), stack)).count() == 1,
                    "Lost or duplicated " + stack);
        }
        drops.forEach(ItemEntity::discard);
    }

    // Recreate a legacy save at both one-tick boundaries, including the Cookery-only launch.
    @GameTest(template = "root_walk_test")
    public static void paidClockWithoutMixerLeavesManualPotAlone(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded(MOD)) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(6, 3, 6));
        var cap = BuiltInRegistries.ITEM.getOptional(Pyrion.id("honey_cap")).orElseThrow();
        var ingredients = List.of(new ItemStack(cap), new ItemStack(Items.BEEF), new ItemStack(Items.CARROT));
        for (var at : List.of(pos, pos.north(3), pos.south(3))) {
            placePot(level, at);
            var pot = level.getBlockEntity(at);
            var type = pot.getClass();
            var absorb = type.getMethod("absorbIngredient", Level.class, ItemStack.class);
            test.assertTrue((boolean) absorb.invoke(pot, level, item("oil")), "Oil rejected");
            for (var stack : ingredients) {
                test.assertTrue((boolean) absorb.invoke(pot, level, stack.copy()), "Rejected " + stack);
            }
            var stir = type.getMethod("stirFryByRedstone", Level.class);
            for (int i = 0; i < 10; i++) stir.invoke(pot, level);
            var saved = pot.saveWithoutMetadata(level.registryAccess());
            test.assertTrue(saved.getInt("Status") == 1 && saved.getInt("StirFryCount") == 0, "Bad cooking fixture");
            saved.putInt("CurrentTick", 1);
            pot.loadWithComponents(saved, level.registryAccess());
            if (at.equals(pos.north(3))) {
                type.getMethod("tick", Level.class).invoke(pot, level);
                saved = pot.saveWithoutMetadata(level.registryAccess());
                saved.putInt("CurrentTick", 1);
                pot.loadWithComponents(saved, level.registryAccess());
            }
            if (!at.equals(pos.south(3))) pot.getPersistentData().putString(BATCH, "grove");
            reload(test, at);
        }
        var input = barrel(level, pos.north(3).west());
        input.setItem(0, new ItemStack(Items.BOWL));
        test.runAfterDelay(12, () -> {
            test.assertTrue(phase(level, pos.south(3)) == 2, "Manual pot was frozen");
            for (var at : List.of(pos, pos.north(3))) {
                var pot = level.getBlockEntity(at);
                test.assertTrue(phase(level, at) == (at.equals(pos) ? 1 : 2)
                        && pot.getPersistentData().getInt(HELD) == 1
                        && pot.saveWithoutMetadata(level.registryAccess()).getInt("CurrentTick") == 1,
                        "Paid clock advanced without Create power");
            }
            harvest(test, pos, ingredients);
            var dish = level.getRecipeManager().byKey(Pyrion.id(MOD + "/regional_grove")).orElseThrow()
                    .value().getResultItem(level.registryAccess()).copy();
            harvest(test, pos.north(3), List.of(dish));
            test.assertTrue(input.isEmpty(), "Finished batch did not spend a bowl");
            harvest(test, pos.south(3), List.of());
            test.succeed();
        });
    }

    private static void reload(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var registry = level.registryAccess();
        var saved = level.getBlockEntity(pos).saveWithFullMetadata(registry);
        var restored = BlockEntity.loadStatic(pos, level.getBlockState(pos), saved.copy(), registry);
        test.assertTrue(restored != null, "Could not reload pot");
        level.setBlockEntity(restored);
    }

    private static int phase(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos).saveWithoutMetadata(level.registryAccess()).getInt("Status");
    }

    private static Container barrel(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        return (Container) level.getBlockEntity(pos);
    }

    private static void placePot(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos.below(), HorizonMaterials.STEAM_VENT.get().defaultBlockState());
        level.setBlockAndUpdate(pos, block(MOD, "pot").setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
    }

    private static ItemStack item(String path) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(MOD, path))
                .orElseThrow().getDefaultInstance();
    }

    private static BlockState block(String mod, String path) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(mod, path))
                .orElseThrow().defaultBlockState();
    }

    private static final class Drive {
        static void start(ServerLevel level, BlockPos pos) {
            var cog = pos.above(2).west();
            level.setBlockAndUpdate(pos.above(2), block("create", "mechanical_mixer"));
            level.setBlockAndUpdate(cog, block("create", "cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
            level.setBlockAndUpdate(cog.above(), block("create", "creative_motor")
                    .setValue(BlockStateProperties.FACING, Direction.DOWN));
            ((com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) level.getBlockEntity(cog.above()))
                    .generatedSpeed.setValue(64);
        }
    }
}
