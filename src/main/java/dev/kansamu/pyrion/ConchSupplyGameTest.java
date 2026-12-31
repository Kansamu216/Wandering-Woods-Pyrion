package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ConchSupplyGameTest {
    private static final class Diver extends FakePlayer {
        boolean rejectBreath;

        Diver(GameTestHelper test, int x) {
            super(test.getLevel(), new GameProfile(UUID.randomUUID(), "ConchDiver" + x));
            setPos(test.absolutePos(new BlockPos(x, 2, 2)).getBottomCenter());
        }

        @Override public boolean isInWaterOrBubble() { return true; }

        @Override public boolean canBeAffected(MobEffectInstance effect) {
            return !(rejectBreath && effect.is(MobEffects.WATER_BREATHING)) && super.canBeAffected(effect);
        }

        void call() {
            Pyrion.TIDE_CONCH.get().use(level(), this, InteractionHand.MAIN_HAND);
        }
    }

    private static Diver caller(GameTestHelper test, Item offering) {
        var player = new Diver(test, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Pyrion.TIDE_CONCH.get()));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(offering, 3));
        player.setShiftKeyDown(true);
        return player;
    }

    private static void checkEffect(GameTestHelper test, Diver player, Holder<MobEffect> type, int ticks) {
        var effect = player.getEffect(type);
        test.assertTrue(effect != null && effect.getAmplifier() == 0 && effect.getDuration() == ticks,
                "Unexpected conch effect or duration for " + type);
    }

    @GameTest(template = "kiln_test")
    public static void conchRenewsShortHasteOnlyOnce(GameTestHelper test) {
        var player = caller(test, Pyrion.SLUICE_PIN.get());
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 899));
        player.call();
        checkEffect(test, player, MobEffects.DIG_SPEED, 900);
        checkEffect(test, player, MobEffects.DOLPHINS_GRACE, 240);
        test.assertTrue(player.getOffhandItem().getCount() == 2 && player.getCooldowns().isOnCooldown(Pyrion.TIDE_CONCH.get()),
                "Refreshing haste should spend one pin and start cooldown");
        player.call();
        player.getCooldowns().removeCooldown(Pyrion.TIDE_CONCH.get());
        player.call();
        test.assertTrue(player.getOffhandItem().getCount() == 2, "Repeated calls spent another pin at full duration");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void conchPreservesStrongerAndLongerEffects(GameTestHelper test) {
        var player = caller(test, Pyrion.STORM_BARB.get());
        for (int ticks : new int[]{80, 900, 901, MobEffectInstance.INFINITE_DURATION}) {
            int amplifier = ticks == 80 ? 1 : 0;
            player.removeEffect(MobEffects.NIGHT_VISION);
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, ticks, amplifier, true, true));
            player.getCooldowns().removeCooldown(Pyrion.TIDE_CONCH.get());
            player.call();
            var vision = player.getEffect(MobEffects.NIGHT_VISION);
            test.assertTrue(vision != null && vision.getDuration() == ticks && vision.getAmplifier() == amplifier
                    && vision.isAmbient() && vision.isVisible() && vision.showIcon() && player.getOffhandItem().getCount() == 3,
                    "Call altered existing night vision or spent a barb at duration " + ticks);
            checkEffect(test, player, MobEffects.DOLPHINS_GRACE, 240);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void conchKeepsRejectedOffering(GameTestHelper test) {
        var player = caller(test, Pyrion.TWIN_CREST.get());
        player.rejectBreath = true;
        player.call();
        checkEffect(test, player, MobEffects.DOLPHINS_GRACE, 240);
        test.assertTrue(!player.hasEffect(MobEffects.WATER_BREATHING) && player.getOffhandItem().getCount() == 3,
                "Rejected water breathing spent a crest or bypassed rejection");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void conchRespectsSneakingAndCreativeMaterials(GameTestHelper test) {
        var player = caller(test, Pyrion.STORM_BARB.get());
        player.setShiftKeyDown(false);
        player.call();
        checkEffect(test, player, MobEffects.DOLPHINS_GRACE, 240);
        test.assertTrue(!player.hasEffect(MobEffects.NIGHT_VISION) && player.getOffhandItem().getCount() == 3,
                "Ordinary call used the offhand offering");
        player.getCooldowns().removeCooldown(Pyrion.TIDE_CONCH.get());
        player.setShiftKeyDown(true);
        player.getAbilities().instabuild = true;
        player.call();
        checkEffect(test, player, MobEffects.NIGHT_VISION, 900);
        test.assertTrue(player.getOffhandItem().getCount() == 3, "Creative call spent a barb");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void conchChargesOnceForAnyBenefitingDiver(GameTestHelper test) {
        var level = test.getLevel();
        var player = caller(test, Pyrion.TWIN_CREST.get());
        var other = new Diver(test, 2);
        try {
            level.addNewPlayer(other);
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 1200));
            other.rejectBreath = true;
            player.call();
            checkEffect(test, other, MobEffects.DOLPHINS_GRACE, 240);
            test.assertTrue(player.getOffhandItem().getCount() == 3 && !other.hasEffect(MobEffects.WATER_BREATHING),
                    "Longer protection and a rejected teammate spent a crest");

            other.rejectBreath = false;
            player.getCooldowns().removeCooldown(Pyrion.TIDE_CONCH.get());
            player.call();
            checkEffect(test, player, MobEffects.WATER_BREATHING, 1200);
            checkEffect(test, other, MobEffects.WATER_BREATHING, 900);
            test.assertTrue(player.getOffhandItem().getCount() == 2, "Teammate alone should cost one crest");

            player.removeEffect(MobEffects.WATER_BREATHING);
            other.removeEffect(MobEffects.WATER_BREATHING);
            player.getCooldowns().removeCooldown(Pyrion.TIDE_CONCH.get());
            player.call();
            checkEffect(test, player, MobEffects.WATER_BREATHING, 900);
            checkEffect(test, other, MobEffects.WATER_BREATHING, 900);
            test.assertTrue(player.getOffhandItem().getCount() == 1, "Two divers should share one crest");
        } finally {
            level.removePlayerImmediately(other, Entity.RemovalReason.DISCARDED);
        }
        test.succeed();
    }
}
