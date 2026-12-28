package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.BrewPotBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.PYRION_CRYSTAL;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.SEALED_VIAL;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.TIDE_PEARL;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionDiveAlchemyGameTests {
    private static final String BATCH = "pyrion_dive_alchemy";
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;
    private static final BlockPos POT = new BlockPos(1, 1, 1);

    private static BrewPotBlockEntity place(GameTestHelper test, Player player) {
        test.setBlock(POT.below(), Blocks.MAGMA_BLOCK);
        test.setBlock(POT, PyrionForgeMachineRegistries.BREW_POT);
        var pot = (BrewPotBlockEntity) test.getBlockEntity(POT);
        player.setItemInHand(HAND, new ItemStack(Items.WATER_BUCKET));
        test.assertTrue(pot.fillWaterBucket(player), "Bucket rejected");
        return pot;
    }

    private static void feed(GameTestHelper test, BrewPotBlockEntity pot, Player player, Item... items) {
        for (var item : items) {
            player.setItemInHand(HAND, new ItemStack(item));
            test.assertTrue(pot.insertFromPlayer(player) && player.getMainHandItem().isEmpty(),
                    "Failed to insert " + item);
        }
    }

    private static void tick(GameTestHelper test, BrewPotBlockEntity pot, int ticks) {
        for (int i = 0; i < ticks; i++) {
            BrewPotBlockEntity.serverTick(test.getLevel(), pot.getBlockPos(), pot.getBlockState(), pot);
        }
    }

    private static ItemStack brew(GameTestHelper test, BrewPotBlockEntity pot, Item expected) {
        tick(test, pot, BrewPotBlockEntity.BREW_TIME);
        var stack = pot.inventory().extractItem(BrewPotBlockEntity.OUTPUT, 1, false);
        test.assertTrue(stack.is(expected), "Expected " + expected + ", got " + stack);
        return stack;
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void diveAlchemyTideAndGlowUse(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var pot = place(test, player);
        feed(test, pot, player, TIDE_PEARL.get(), SEALED_VIAL.get());
        tick(test, pot, 80);
        test.assertTrue(pot.progress() == 0 && pot.waterAmount() == 1000, "Brewed without a crystal");
        feed(test, pot, player, PYRION_CRYSTAL.get());
        test.setBlock(POT.below(), Blocks.STONE);
        tick(test, pot, 80);
        test.assertTrue(pot.completedBatches() == 0 && pot.waterAmount() == 1000, "Cold pot brewed");
        test.setBlock(POT.below(), Blocks.MAGMA_BLOCK);
        var tide = brew(test, pot, PyrionForgeEquipmentRegistries.TIDE_VIAL);
        player.setItemInHand(HAND, tide);
        tide.use(test.getLevel(), player, HAND);
        var effect = player.getEffect(MobEffects.WATER_BREATHING);
        test.assertTrue(effect != null && effect.getDuration() == 900 && player.getMainHandItem().is(SEALED_VIAL.get())
                && player.getCooldowns().isOnCooldown(PyrionForgeEquipmentRegistries.TIDE_VIAL), "Tide use failed");
        for (int i = 0; i < 30; i++) player.getCooldowns().tick();
        var spare = new ItemStack(PyrionForgeEquipmentRegistries.TIDE_VIAL);
        player.setItemInHand(HAND, spare);
        spare.use(test.getLevel(), player, HAND);
        test.assertTrue(spare.getCount() == 1, "Wasted a vial on an unchanged effect");
        feed(test, pot, player, PYRION_CRYSTAL.get(), Items.GLOW_BERRIES, SEALED_VIAL.get());
        var glow = brew(test, pot, PyrionForgeEquipmentRegistries.GLOW_VIAL);
        player.setItemInHand(HAND, glow);
        glow.use(test.getLevel(), player, HAND);
        var vision = player.getEffect(MobEffects.NIGHT_VISION);
        test.assertTrue(vision != null && vision.getDuration() == 1200 && pot.waterAmount() == 500,
                "Glow duration or water cost incorrect");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void diveAlchemyStillAndFusion(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var pot = place(test, player);
        feed(test, pot, player, ALEMBIC.get(), TIDE_PEARL.get(), SEALED_VIAL.get(), PYRION_CRYSTAL.get());
        tick(test, pot, 40);
        pot.load(pot.saveWithoutMetadata());
        test.assertTrue(pot.progress() == 40, "Partial batch lost on reload");
        tick(test, pot, 40);
        var tide = pot.inventory().extractItem(BrewPotBlockEntity.OUTPUT, 1, false);
        test.assertTrue(tide.is(ESSENCE_TIDE.get()), "Alembic did not extract tide");
        feed(test, pot, player, PyrionForgeExtendedRegistries.FRUIT_HUSK.get().asItem(),
                SEALED_VIAL.get(), PYRION_CRYSTAL.get());
        var floating = brew(test, pot, ESSENCE_FLOAT.get());
        test.assertTrue(pot.liftAccessory(player) && player.getMainHandItem().is(ALEMBIC.get()),
                "Alembic lost");
        feed(test, pot, player, floating.getItem(), tide.getItem(), PYRION_CRYSTAL.get());
        brew(test, pot, ESSENCE_BUBBLE.get());
        test.assertTrue(pot.getItem(BrewPotBlockEntity.SOURCE).is(SEALED_VIAL.get())
                && pot.getItem(BrewPotBlockEntity.CATALYST).isEmpty() && pot.waterAmount() == 250,
                "Fusion failed to conserve bottles or water");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void diveAlchemyBlockedOutputAndInputChange(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var pot = place(test, player);
        feed(test, pot, player, TIDE_PEARL.get(), SEALED_VIAL.get(), PYRION_CRYSTAL.get());
        pot.inventory().setStackInSlot(BrewPotBlockEntity.OUTPUT, new ItemStack(Items.STONE));
        tick(test, pot, 80);
        test.assertTrue(pot.waterAmount() == 1000 && pot.progress() == 0
                && pot.getItem(BrewPotBlockEntity.SOURCE).is(TIDE_PEARL.get())
                && pot.getItem(BrewPotBlockEntity.CATALYST).is(SEALED_VIAL.get())
                && pot.getItem(BrewPotBlockEntity.OUTPUT).is(Items.STONE), "Blocked pot spent inputs");
        pot.inventory().extractItem(BrewPotBlockEntity.OUTPUT, 1, false);
        tick(test, pot, 79);
        test.assertTrue(pot.progress() == 79, "Blocked pot lost its crystal");
        pot.inventory().setStackInSlot(BrewPotBlockEntity.SOURCE, new ItemStack(Items.GLOW_BERRIES));
        tick(test, pot, 1);
        test.assertTrue(pot.progress() == 1 && pot.getItem(BrewPotBlockEntity.OUTPUT).isEmpty(),
                "Changed recipe inherited the previous brew time");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void diveAlchemyBubblePickupRules(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockSurvivalPlayer();
        var pos = test.absolutePos(new BlockPos(0, 1, 1));
        player.setPos(Vec3.atBottomCenterOf(pos));
        var bubble = ESSENCE_BUBBLE.get();
        player.setItemInHand(HAND, new ItemStack(bubble));
        ForgeHooks.onItemRightClick(player, HAND);
        test.assertTrue(player.getMainHandItem().is(bubble), "Dry use consumed a sample");
        for (var water : BlockPos.betweenClosed(pos, pos.east(2).above())) {
            level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        }
        player.baseTick();
        player.baseTick();
        ForgeHooks.onItemRightClick(player, HAND);
        test.assertTrue(player.getMainHandItem().is(SEALED_VIAL.get()) && player.getCooldowns().isOnCooldown(bubble),
                "No underwater salvage window");
        var drop = new ItemEntity(level, pos.getX() + 2.5, pos.getY() + .5, pos.getZ() + .5,
                new ItemStack(TIDE_PEARL.get()));
        level.addFreshEntity(drop);
        drop.baseTick();
        drop.setDeltaMovement(Vec3.ZERO);
        player.tickCount = 10;
        Runnable pulse = () -> MinecraftForge.EVENT_BUS.post(
                new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        drop.setTarget(UUID.randomUUID());
        pulse.run();
        test.assertTrue(drop.getDeltaMovement().equals(Vec3.ZERO), "Moved another player's drop");
        drop.setTarget(player.getUUID());
        drop.setDefaultPickUpDelay();
        pulse.run();
        test.assertTrue(drop.getDeltaMovement().equals(Vec3.ZERO), "Ignored pickup delay");
        drop.setNoPickUpDelay();
        pulse.run();
        test.assertTrue(drop.getDeltaMovement().x < 0 && drop.isAlive(), "Expected motion before pickup");
        drop.setDeltaMovement(Vec3.ZERO);
        for (int i = 0; i < 300; i++) player.getCooldowns().tick();
        pulse.run();
        test.assertTrue(drop.getDeltaMovement().equals(Vec3.ZERO), "Expired bubble still moved drops");
        drop.discard();
        test.succeed();
    }
}
