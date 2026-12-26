package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Stationary damage and supply check. Advance the attacker's clock, leaving boss AI to the timed tests. */
final class BossCombatSurvey {
    private final GameTestHelper test;
    private final Player player;
    private int swings;
    private int ticks;

    private BossCombatSurvey(GameTestHelper test, ServerLevel level) {
        this.test = test;
        player = new Player(level, CrownStone.SITE, 0, new GameProfile(UUID.randomUUID(), "IronSurvey")) {
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isCreative() { return false; }
        };
        player.setNoGravity(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
    }

    private void swing(LivingEntity target) {
        var feet = target.position().add(2.4, 0, 0);
        player.setPos(feet);
        do {
            player.tick();
            ticks++;
            if (target.invulnerableTime > 0) target.invulnerableTime--;
            test.assertTrue(player.isAlive() && ticks < 2400, "Survival attack stalled at " + target.getType());
        } while (player.getAttackStrengthScale(.5f) < 1);
        test.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == 6
                && MinecraftCombat.inReach(target, player) && player.hasLineOfSight(target),
                "Iron sword or reach failed at " + target.getType());
        player.attack(target);
        swings++;
    }

    static void forest(GameTestHelper test, ServerLevel level) {
        var stag = WoodlandFauna.STAG.get().create(level);
        var golem = WoodlandFauna.GOLEM.get().create(level);
        stag.setPos(CrownStone.SITE.north(7).getBottomCenter());
        golem.setPos(CrownStone.FLOOR_CENTER.getBottomCenter());
        var hunter = new BossCombatSurvey(test, level);
        float evolution = (float)(stag.getMaxHealth() * StagMove.EVOLVE_AT);
        while (stag.getHealth() > evolution) hunter.swing(stag);
        stag.customServerAiStep();
        test.assertTrue(stag.getHealth() == evolution && stag.move() == StagMove.EVOLVE, "Iron sword missed stag gate");
        int stagHits = hunter.swings;
        float unseal = golem.getMaxHealth() * 2 / 3;
        while (golem.getHealth() > unseal) hunter.swing(golem);
        golem.customServerAiStep();
        test.assertTrue(golem.getHealth() == unseal && golem.move() == WardenMove.UNSEAL, "Iron sword missed forge gate");
        System.out.println("IRON first_phase stag=" + stagHits + " golem=" + (hunter.swings - stagHits));
    }

    static void defeat(GameTestHelper test, ServerLevel level, LossaGuardian boss) {
        var diver = new BossCombatSurvey(test, level);
        var player = diver.player;
        var hand = InteractionHand.OFF_HAND;
        player.setItemInHand(hand, new ItemStack(Infusion.TIDE.vial.get(), 2));
        var partner = LossaTrials.companion(level, boss);
        var target = boss;
        int doses = 0;
        int switches = 0;
        while (target.isAlive()) {
            if (!player.hasEffect(MobEffects.WATER_BREATHING)) {
                test.assertTrue(player.getItemInHand(hand).is(Infusion.TIDE.vial.get())
                        && player.getItemInHand(hand).use(level, player, hand).getResult().consumesAction()
                        && player.hasEffect(MobEffects.WATER_BREATHING)
                        && player.getEffect(MobEffects.WATER_BREATHING).getDuration() == 900, "Tide vial failed");
                doses++;
            }
            float hp = target.getHealth(), ward = target.ward();
            diver.swing(target);
            test.assertTrue(target.getHealth() < hp || target.ward() != ward, "Iron hit stalled at " + boss.site);
            if (target.marked() >= 0) {
                test.assertTrue(partner != null && switches < 2, "Ward did not break on switch");
                target = target == boss ? partner : boss;
                switches++;
            }
            if (boss.kind() == LossaGuardian.Kind.GUARD && !boss.breached() && boss.damageLimit() == 0) {
                boss.engage(level, player);
                test.assertTrue(boss.move() == LossaGuardian.Move.RUPTURE, "Missing guard fracture");
                LossaGuardGameTest.breakSluice(test, boss, player);
                boss.begin(LossaGuardian.Move.SWIM);
            }
        }
        test.assertTrue(switches == (boss.duo() ? 2 : 0) && boss.isDeadOrDying()
                && player.getMainHandItem().getDamageValue() > 0, "Missing sword kill " + boss.site);
        System.out.println("IRON " + boss.site + " hits=" + diver.swings + " ticks=" + diver.ticks + " vials=" + doses);
    }
}
