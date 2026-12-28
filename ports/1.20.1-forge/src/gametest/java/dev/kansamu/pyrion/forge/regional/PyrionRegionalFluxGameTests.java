package dev.kansamu.pyrion.forge.regional;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlockEntity;
import dev.kansamu.pyrion.forge.research.ResearchTableRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionRegionalFluxGameTests {
    private static final String BATCH = "pyrion_regional_flux";

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, path);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void regionalFluxRequiresOrderedInputsAndWard(GameTestHelper test) {
        var powder = new ItemStack(STREAK_POWDER.get());
        var sulfur = new ItemStack(PyrionForgeRegistries.SULFUR_CRYSTAL.get());
        var sand = new ItemStack(Items.SAND);
        test.assertTrue(RegionalFluxRecipe.matches(powder, sulfur, sand), "missing flux recipe");
        test.assertTrue(!RegionalFluxRecipe.matches(sulfur, powder, sand)
                && !RegionalFluxRecipe.matches(powder, sulfur, ItemStack.EMPTY)
                && !RegionalFluxRecipe.matches(new ItemStack(STREAK_HEART.get()), sulfur, sand)
                && !RegionalFluxRecipe.matches(powder, sulfur, new ItemStack(Items.RED_SAND)), "invalid flux inputs");
        var player = test.makeMockPlayer();
        player.getAbilities().instabuild = false;
        var batch = new RegionalFluxBatch();
        for (var stack : new ItemStack[]{sand, powder, sulfur}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            test.assertTrue(batch.use(player, InteractionHand.MAIN_HAND) && stack.isEmpty(), "input not staged once");
        }
        batch.water = batch.pyrion = 250;
        test.assertTrue(!batch.advance(true), "ward bypassed");
        test.assertTrue(test.getLevel().getRecipeManager().byKey(id("research/study_cinder")).isPresent(),
                "missing Forge study for ward");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void regionalFluxPausesResumesAndSettlesOnce(GameTestHelper test) {
        var batch = new RegionalFluxBatch();
        batch.items.set(0, new ItemStack(STREAK_POWDER.get()));
        batch.items.set(1, new ItemStack(PyrionForgeRegistries.SULFUR_CRYSTAL.get()));
        batch.items.set(2, new ItemStack(Items.SAND));
        batch.approved = true;
        batch.water = 250;
        batch.pyrion = 249;
        test.assertTrue(!batch.advance(true), "underpaid pyrion");
        batch.pyrion = 250;
        batch.water = 249;
        test.assertTrue(!batch.advance(true), "underpaid water");
        batch.water = 500;
        for (int i = 0; i < 79; i++) test.assertTrue(batch.advance(true), "early stall");
        batch = RegionalFluxBatch.load(batch.save());
        test.assertTrue(!batch.advance(false) && batch.progress == 79 && batch.complete()
                && batch.pyrion == 250 && batch.water == 500, "interruption lost resources");
        test.assertTrue(batch.advance(true) && batch.pyrion == 0 && batch.water == 250
                && batch.items.subList(0, 3).stream().allMatch(ItemStack::isEmpty)
                && ItemStack.matches(batch.items.get(3), new ItemStack(STREAK_FLUX.get()))
                && !batch.advance(true), "incorrect single-batch settlement");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void regionalFluxCreateCrushingIsOptional(GameTestHelper test) {
        var recipe = test.getLevel().getRecipeManager().byKey(id("crushing/streak_heart"));
        test.assertTrue(recipe.isPresent() == ModList.get().isLoaded("create"), "wrong Create condition");
        recipe.ifPresent(value -> test.assertTrue(value.getIngredients().size() == 1
                && value.getIngredients().get(0).test(new ItemStack(STREAK_HEART.get()))
                && ItemStack.matches(value.getResultItem(test.getLevel().registryAccess()),
                        new ItemStack(STREAK_POWDER.get())), "wrong crushing input or yield"));
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void regionalFluxOrchidGemsFeedFiveAccessories(GameTestHelper test) {
        String[][] pairs = {{"jade", "jade_pendant"}, {"aquamarine", "tide_bracelet"},
                {"wind_eye", "feather_belt"}, {"ice_gem", "ice_pendant"}, {"garnet", "garnet_bracer"}};
        for (var pair : pairs) {
            var gem = new ItemStack(BuiltInRegistries.ITEM.get(id(pair[0])));
            var recipe = test.getLevel().getRecipeManager().byKey(id(pair[1])).orElseThrow();
            test.assertTrue(!gem.isEmpty() && recipe.getIngredients().stream().filter(i -> i.test(gem)).count() == 1
                    && ItemStack.matches(recipe.getResultItem(test.getLevel().registryAccess()),
                            new ItemStack(BuiltInRegistries.ITEM.get(id(pair[1])))), pair[1]);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 130)
    public static void regionalFluxPoweredPotConsumesOnePipeDose(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(pos, MECHANICAL_BREW_POT.get().defaultBlockState());
        level.setBlockAndUpdate(pos.west(), PyrionForgeMachineRegistries.HAND_CRANK.defaultBlockState());
        level.setBlockAndUpdate(pos.south(), PyrionForgeExtendedRegistries.PYRION_PIPE.get().defaultBlockState());
        var crank = (KineticBlockEntity) level.getBlockEntity(pos.west());
        var pipe = level.getBlockEntity(pos.south()).getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH)
                .orElseThrow(AssertionError::new);
        test.assertTrue(pipe.fill(new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 500),
                IFluidHandler.FluidAction.EXECUTE) == 500, "pipe fill");
        Player player = test.makeMockPlayer();
        player.getAbilities().instabuild = false;
        player.getAbilities().mayBuild = true;
        player.setPos(Vec3.atCenterOf(pos.north()));
        CompoundTag completed = new CompoundTag();
        completed.putBoolean("pyrion:research/study_cinder", true);
        CompoundTag research = new CompoundTag();
        research.put(ResearchTableRuntime.COMPLETED_TAG, completed);
        CompoundTag persisted = new CompoundTag();
        persisted.put(ResearchTableRuntime.ROOT_TAG, research);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        Runnable use = () -> test.assertTrue(MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, pos, hit)), "mechanical pot did not handle interaction");
        for (var item : new net.minecraft.world.item.Item[]{Items.WATER_BUCKET, STREAK_POWDER.get(),
                PyrionForgeRegistries.SULFUR_CRYSTAL.get(), Items.SAND}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            use.run();
        }
        test.assertTrue(player.getMainHandItem().isEmpty(), "last ingredient was not consumed");
        var crankHit = new BlockHitResult(Vec3.atCenterOf(pos.west()), Direction.NORTH, pos.west(), false);
        // Each use supplies ten ticks. Keep turning through the 80-tick brew.
        for (int tick = 0; tick <= 80; tick += 10) {
            int delay = tick;
            Runnable turn = () -> {
                var result = level.getBlockState(pos.west()).use(level, player, InteractionHand.MAIN_HAND, crankHit);
                test.assertTrue(result.consumesAction() && crank.powered() && crank.speed() != 0,
                        "empty-hand crank failed at tick " + delay);
            };
            if (delay == 0) turn.run();
            else test.runAfterDelay(delay, turn);
        }
        test.runAfterDelay(45, () -> test.assertTrue(pipe.getFluidInTank(0).getAmount() == 250,
                "pot did not draw exactly one pipe dose during brewing"));
        test.runAfterDelay(90, () -> {
            use.run();
            test.assertTrue(ItemStack.matches(player.getMainHandItem(), new ItemStack(STREAK_FLUX.get()))
                    && pipe.getFluidInTank(0).getAmount() == 250, "wrong flux result or pipe balance");
            test.succeed();
        });
    }
}
