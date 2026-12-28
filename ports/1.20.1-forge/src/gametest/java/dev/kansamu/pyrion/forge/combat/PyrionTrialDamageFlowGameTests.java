package dev.kansamu.pyrion.forge.combat;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import static dev.kansamu.pyrion.forge.PyrionForgeEntityRegistries.*;
import static dev.kansamu.pyrion.forge.combat.BossCombatController.Move.*;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionTrialDamageFlowGameTests {
    private static final String BATCH = "pyrion_trial_damage_flow";

    private static PyrionBossEntity spawn(GameTestHelper t, EntityType<? extends PyrionBossEntity> type, Player p) {
        var center = t.absolutePos(new BlockPos(2, 2, 2));
        var b = type.create(t.getLevel());
        b.setPos(center.getCenter());
        b.setArena(center, 12, center.getY() - 4, center.getY() + 12);
        b.setPersistenceRequired();
        p.setPos(b.position().add(0, 0, 2));
        b.setTarget(p);
        t.assertTrue(t.getLevel().addFreshEntity(b), "Spawn failed");
        return b;
    }

    private static void hit(PyrionBossEntity b, Player p, float damage) {
        b.invulnerableTime = 0;
        b.hurt(b.damageSources().playerAttack(p), damage);
    }

    private static void hp(GameTestHelper t, PyrionBossEntity b, float expected) {
        t.assertTrue(Math.abs(b.getHealth() - expected) < .01F, "Expected " + expected + " got " + b.getHealth());
    }

    private static void finish(GameTestHelper t, PyrionBossEntity b, Player p, String item) {
        hit(b, p, 1200);
        t.assertTrue(b.isDeadOrDying(), "Survived at " + b.getHealth());
        var drops = t.getLevel().getEntitiesOfClass(ItemEntity.class, b.getBoundingBox().inflate(3),
                e -> ("pyrion:" + item).equals(String.valueOf(ForgeRegistries.ITEMS.getKey(e.getItem().getItem()))));
        t.assertFalse(drops.isEmpty(), "Missing drop " + item);
        t.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void trialStagRenewFruit(GameTestHelper t) {
        var p = t.makeMockPlayer();
        var b = spawn(t, CROWN_STAG, p);
        var c = b.combatController();
        hit(b, p, 1200);
        hp(t, b, 192);
        c.tick();
        hit(b, p, 1200);
        hp(t, b, 192);
        c.forceMoveForTest(IDLE);
        hit(b, p, 1200);
        hp(t, b, 128);
        c.tick();
        hit(b, p, 1200);
        hp(t, b, 128);
        var fruit = new Snowball(t.getLevel(), p);
        fruit.setItem(new ItemStack(PyrionForgeExtendedRegistries.RESONANT_FRUIT.get()));
        b.hurt(b.damageSources().thrown(fruit, p), 0);
        t.assertTrue(c.isExposed() && b.getHealth() < 50 && b.invulnerableTime == 0, "Fruit failed");
        finish(t, b, p, "shed_crown");
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void trialGolemRearVent(GameTestHelper t) {
        var p = t.makeMockPlayer();
        var b = spawn(t, FORGE_GOLEM, p);
        var c = b.combatController();
        for (float floor : new float[]{.66F, .33F, .20F}) {
            c.forceMoveForTest(IDLE);
            hit(b, p, 1200);
            hp(t, b, b.getMaxHealth() * floor);
            c.tick();
        }
        c.forceMoveForTest(GOLEM_GUARD);
        b.setYRot(0);
        hit(b, p, 12);
        hp(t, b, 111);
        p.setPos(b.position().add(0, 0, -2));
        hit(b, p, 4);
        t.assertTrue(c.isExposed() && b.isAlive() && b.getHealth() < 30, "Rear vent failed");
        finish(t, b, p, "precision_transmission");
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void trialEelTwoGrounds(GameTestHelper t) {
        var p = t.makeMockPlayer();
        var b = spawn(t, LOSSA_EEL, p);
        var c = b.combatController();
        for (float floor : new float[]{440, 176}) {
            c.forceMoveForTest(IDLE);
            hit(b, p, 1200);
            hp(t, b, floor);
            c.tick();
            t.assertTrue(c.move() == EEL_CHARGE, "Charge retry missing");
            hit(b, p, 1);
            hp(t, b, floor);
            hit(b, p, 6);
            t.assertTrue(c.isExposed() && b.getHealth() < floor, "Ground failed");
        }
        finish(t, b, p, "sun_sponge");
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void trialGuardSealedCore(GameTestHelper t) {
        var p = t.makeMockPlayer();
        var b = spawn(t, LOSSA_GUARDIAN, p);
        var c = b.combatController();
        hit(b, p, 1200);
        hp(t, b, 400);
        c.tick();
        hit(b, p, 1200);
        hp(t, b, 400);
        for (int i = 0; i < 82; i++) c.tick();
        b.setYRot(0);
        hit(b, p, 12);
        t.assertTrue(c.isExposed() && b.getHealth() < 220, "Core did not open " + c.move() + " " + c.moveAge());
        finish(t, b, p, "tide_pearl");
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void trialDuetAlternatingWards(GameTestHelper t) {
        var p = t.makeMockPlayer();
        var a = spawn(t, LOSSA_MARLIN, p);
        var b = spawn(t, LOSSA_MARLIN, p);
        LossaDuoEncounter.tick(a);
        hp(t, a, 840);
        for (float floor : new float[]{630, 294}) {
            hit(a, p, 1200);
            hit(a, p, 1200);
            hit(a, p, 1200);
            hp(t, a, floor);
            hp(t, b, floor);
            hit(b, p, 10);
            hp(t, a, floor - 168);
            hp(t, b, floor - 168);
        }
        hit(a, p, 1200);
        t.assertTrue(a.duoComplete() && b.duoComplete() && b.isDeadOrDying()
                && p.getInventory().countItem(PyrionForgeRegistries.TWIN_CREST.get()) == 1, "Linked kill failed");
        t.assertTrue(a.isDeadOrDying() && t.getLevel().getEntitiesOfClass(ItemEntity.class,
                a.getBoundingBox().inflate(3), e -> "pyrion:moon_fan".equals(
                String.valueOf(ForgeRegistries.ITEMS.getKey(e.getItem().getItem())))).size() == 2, "Missing duet loot");
        t.succeed();
    }
}
