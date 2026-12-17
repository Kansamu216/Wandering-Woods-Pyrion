package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class DrivenToolsGameTest {
    private static FakePlayer createPlayer(GameTestHelper test) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "GearTest"));
        player.setPos(test.absolutePos(new BlockPos(2, 2, 1)).getBottomCenter());
        player.setOnGround(true);
        return player;
    }

    private static void charge(ItemStack stack, int amount) {
        var flask = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
        flask.fill(new FluidStack(Pyrion.SOURCE.get(), amount), FluidAction.EXECUTE);
        GearCharge.refill(stack, flask);
    }

    @GameTest(template = "kiln_test")
    public static void spearOnlyPulsesOnReadyHit(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var spear = new ItemStack(HuntingGear.DRIVEN_SPEAR.get());
        charge(spear, 40);
        player.setItemInHand(InteractionHand.MAIN_HAND, spear);
        player.setPos(test.absolutePos(new BlockPos(2, 2, 1)).getBottomCenter());
        for (int i = 0; i < 21; i++) player.tick();
        var target = test.spawn(EntityType.COW, new BlockPos(2, 2, 4));
        player.attack(target);
        var effect = target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        test.assertTrue(player.entityInteractionRange() == 4 && effect != null && effect.getAmplifier() == 1
                && effect.getDuration() == 40 && GearCharge.stored(spear) == 20, "Missing spear reach or pulse");
        var second = test.spawn(EntityType.COW, new BlockPos(3, 2, 3));
        player.attack(second);
        test.assertTrue(!second.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && GearCharge.stored(spear) == 20
                && spear.getDamageValue() == 2, "Rapid hit applied a second pulse");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void bowFullDrawCostsOnce(GameTestHelper test) {
        var level = test.getLevel();
        var player = createPlayer(test);
        var bow = GearModule.with(new ItemStack(HuntingGear.DRIVEN_BOW.get()), new ItemStack(InlayCore.AMPLIFY.get()));
        charge(bow, 25);
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, 3));
        for (int ticks : new int[]{0, 17, 18, 18}) {
            bow.use(level, player, InteractionHand.MAIN_HAND);
            bow.releaseUsing(level, player, bow.getUseDuration(player) - ticks);
            player.stopUsingItem();
            var arrows = level.getEntitiesOfClass(AbstractArrow.class, player.getBoundingBox().inflate(2), a -> a.getOwner() == player);
            test.assertTrue(arrows.size() == (ticks == 0 ? 0 : 1)
                    && GearCharge.stored(bow) == (ticks < 18 ? 25 : 0), "Draw timing or fuel " + ticks);
            if (arrows.isEmpty()) continue;
            var arrow = arrows.getFirst();
            test.assertTrue((arrow.getDeltaMovement().length() > 4) == (bow.getDamageValue() == 2),
                    "Unexpected bow boost on shot " + bow.getDamageValue());
            arrow.discard();
        }
        test.assertTrue(player.getOffhandItem().isEmpty() && bow.getDamageValue() == 3, "Ammo or durability mismatch");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void crossbowDebitsOnlyActualArrows(GameTestHelper test) {
        var level = test.getLevel();
        var player = createPlayer(test);
        var crossbow = new ItemStack(HuntingGear.DRIVEN_CROSSBOW.get());
        crossbow.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MULTISHOT), 1);
        charge(crossbow, 45);
        for (var ammo : java.util.List.of(Items.FIREWORK_ROCKET, Items.ARROW)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ammo));
            crossbow.use(level, player, InteractionHand.MAIN_HAND);
            crossbow.releaseUsing(level, player, 0);
            player.stopUsingItem();
            test.assertTrue(CrossbowItem.isCharged(crossbow) && GearCharge.stored(crossbow) == 45
                    && player.getOffhandItem().isEmpty(), "Loading consumed Pyrion or skipped ammo");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, crossbow);
            crossbow.use(level, player, InteractionHand.OFF_HAND);
            var shots = level.getEntitiesOfClass(Projectile.class,
                    player.getBoundingBox().inflate(2), shot -> shot.getOwner() == player);
            boolean arrows = ammo == Items.ARROW;
            test.assertTrue(!CrossbowItem.isCharged(crossbow) && shots.size() == 3
                    && GearCharge.stored(crossbow) == (arrows ? 0 : 45), "Wrong cost for multishot " + ammo);
            for (var shot : shots) {
                if (arrows) test.assertTrue(shot.isOnFire() && shot.getDeltaMovement().length() > 3.25,
                        "Arrow was not ignited or missed the speed bonus");
                shot.discard();
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void digAndRefill(GameTestHelper test) {
        var level = test.getLevel();
        var player = createPlayer(test);
        var tool = new ItemStack(DrivenTools.PICKAXE.get());
        var flask = new ItemStack(Pyrion.FIELD_FLASK.get());
        var boots = new ItemStack(SteelGear.DRIVEN_BOOTS.get());
        player.setItemSlot(EquipmentSlot.FEET, boots);
        player.setItemInHand(InteractionHand.OFF_HAND, tool);
        player.setItemInHand(InteractionHand.MAIN_HAND, flask);
        new FieldFlask.Reservoir(flask).fill(new FluidStack(Pyrion.SOURCE.get(), 9), FluidAction.EXECUTE);
        flask.use(level, player, InteractionHand.MAIN_HAND);
        test.assertTrue(FieldFlask.amount(flask) == 0 && GearCharge.stored(tool) == 9 && GearCharge.stored(boots) == 0,
                "Flask did not prioritise the other hand");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        var pos = test.absolutePos(new BlockPos(2, 2, 3));
        var stone = Blocks.STONE.defaultBlockState();
        level.setBlockAndUpdate(pos, stone);
        player.setShiftKeyDown(true);
        float normal = player.getDigSpeed(stone, pos);
        test.assertTrue(player.gameMode.destroyBlock(pos) && GearCharge.stored(tool) == 9, "Sneaking used fuel");
        player.setShiftKeyDown(false);
        level.setBlockAndUpdate(pos, stone);
        test.assertTrue(normal > 0 && player.getDigSpeed(stone, pos) == 2 * normal && GearCharge.stored(tool) == 9,
                "Wrong boosted speed or charge during preview");
        test.assertTrue(player.gameMode.destroyBlock(pos) && GearCharge.stored(tool) == 4
                && player.getDigSpeed(stone, pos) == normal, "Successful harvest should spend exactly 5 mB");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void miningCoresDebitOnlyBrokenBlocks(GameTestHelper test) {
        var level = test.getLevel();
        var player = createPlayer(test);
        player.setYRot(0);
        player.setXRot(0);
        var pos = test.absolutePos(new BlockPos(2, 2, 3));
        var ore = Blocks.IRON_ORE.defaultBlockState();
        for (var core : java.util.List.of(InlayCore.SPREAD, InlayCore.CHAIN)) {
            var pick = GearModule.with(new ItemStack(DrivenTools.PICKAXE.get()), new ItemStack(core.get()));
            player.setItemInHand(InteractionHand.MAIN_HAND, pick);
            charge(pick, 15);
            level.setBlockAndUpdate(pos, ore);
            level.setBlockAndUpdate(pos.above(), ore);
            level.setBlockAndUpdate(pos.east(), Blocks.BEDROCK.defaultBlockState());
            level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
            player.setShiftKeyDown(true);
            test.assertTrue(player.gameMode.destroyBlock(pos) && level.getBlockState(pos.above()).is(Blocks.IRON_ORE)
                    && GearCharge.stored(pick) == 15, "Sneaking activated " + core);
            player.setShiftKeyDown(false);
            level.setBlockAndUpdate(pos, ore);
            test.assertTrue(player.gameMode.destroyBlock(pos) && level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(pos.east()).is(Blocks.BEDROCK)
                    && level.getBlockState(pos.west()).isAir() == (core == InlayCore.SPREAD)
                    && GearCharge.stored(pick) == (core == InlayCore.SPREAD ? 0 : 5),
                    "Wrong harvest scope or charge for " + core);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void waveRespectsCover(GameTestHelper test) {
        var level = test.getLevel();
        var player = createPlayer(test);
        var sword = new ItemStack(DrivenTools.SWORD.get());
        var flask = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
        flask.fill(new FluidStack(Pyrion.SOURCE.get(), 85), FluidAction.EXECUTE);
        GearCharge.refill(sword, flask);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.setShiftKeyDown(true);
        player.setYRot(0);
        player.setXRot(0);
        var target = test.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 5));
        float health = target.getHealth();
        var wall = new BlockPos(2, 3, 3);
        test.setBlock(wall, Blocks.STONE);
        sword.use(level, player, InteractionHand.MAIN_HAND);
        sword.use(level, player, InteractionHand.MAIN_HAND);
        test.assertTrue(target.getHealth() == health && GearCharge.stored(sword) == 45 && sword.getDamageValue() == 1,
                "Wave passed through cover or ignored cooldown");
        test.setBlock(wall, Blocks.AIR);
        player.getCooldowns().removeCooldown(sword.getItem());
        sword.use(level, player, InteractionHand.MAIN_HAND);
        test.assertTrue(target.getHealth() < health && target.getLastDamageSource().is(DamageTypeTags.IS_PROJECTILE)
                && GearCharge.stored(sword) == 5, "Wave must count as ranged damage");
        player.getCooldowns().removeCooldown(sword.getItem());
        sword.use(level, player, InteractionHand.MAIN_HAND);
        test.assertTrue(GearCharge.stored(sword) == 5 && sword.getDamageValue() == 2, "Empty cast consumed durability");
        test.succeed();
    }
}
