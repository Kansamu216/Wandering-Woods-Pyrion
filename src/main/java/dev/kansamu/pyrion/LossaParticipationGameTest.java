package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaParticipationGameTest {
    private static Player diver(GameTestHelper test, BlockPos center) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        test.getLevel().setBlockAndUpdate(center, Blocks.WATER.defaultBlockState());
        player.setPos(center.getBottomCenter());
        player.baseTick();
        return player;
    }

    private static LossaGuardian eel(GameTestHelper test, BlockPos center) {
        var boss = LossaTrials.EEL.type().create(test.getLevel());
        boss.anchor(center);
        boss.setPos(center.getCenter().add(1, 0, 0));
        ((LossaEel)boss.behavior).updateSpine();
        return boss;
    }

    @GameTest(template = "kiln_test")
    public static void onlyEffectiveHitsCount(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var boss = eel(test, center);
        var thrower = diver(test, center);
        var attacker = diver(test, center);
        var snow = world.damageSources().thrown(new Snowball(world, thrower), thrower);
        float hp = boss.getHealth();
        test.assertTrue(boss.participant(thrower), "Thrower outside arena");
        test.assertFalse(boss.hurt(snow, 0) || ((LossaEel)boss.behavior).links[2].hurt(snow, 0)
                || boss.contributed(thrower) || boss.invulnerableTime > 0, "Snowball counted or blocked a real hit");
        boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 4));
        test.assertTrue(boss.hurt(world.damageSources().playerAttack(thrower), 6)
                && boss.getHealth() == hp && !boss.contributed(thrower), "Fully resisted hit earned credit");
        boss.removeEffect(MobEffects.DAMAGE_RESISTANCE);
        boss.invulnerableTime = 0;
        test.assertTrue(boss.hurt(world.damageSources().playerAttack(attacker), 6)
                && boss.getHealth() < hp && boss.contributed(attacker) && !boss.contributed(thrower),
                "Damage credit missing or shared");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void groundingAtHealthFloorCounts(GameTestHelper test) {
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var boss = eel(test, center);
        var eel = (LossaEel)boss.behavior;
        var player = diver(test, center);
        boss.setHealth(boss.getMaxHealth() * .55f);
        boss.begin(Move.CHARGE);
        boss.behavior.engage(test.getLevel(), player, 0, Vec3.ZERO);
        boss.electrodes(1 << 2);
        var hit = test.getLevel().damageSources().playerAttack(player);
        test.assertFalse(eel.links[2].hurt(hit, 0) || eel.grounded || boss.contributed(player),
                "Empty hit grounded a circuit");
        test.assertTrue(boss.damageLimit() == 0 && eel.links[2].hurt(hit, 6)
                && eel.grounded && boss.contributed(player), "Grounding at the health floor lost credit");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void wardDamageAloneCounts(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var player = diver(test, center);
        var first = LossaTrials.MARLIN.type().create(world);
        var second = LossaTrials.MARLIN.type().create(world);
        try {
            for (var boss : java.util.List.of(first, second)) {
                int slot = boss == first ? 0 : 1;
                boss.setUUID(LossaTrials.MARLIN.guardianId(slot));
                boss.anchor(center);
                boss.configureDuo(true);
                boss.setPos(center.getCenter().add(slot == 0 ? -7 : 7, 0, 0));
                boss.setHealth(boss.getMaxHealth() * .75f);
                test.assertTrue(world.addFreshEntity(boss), "Missing dancer");
            }
            first.absorbTide(1);
            float ward = first.ward();
            float hp = first.getHealth();
            var hit = world.damageSources().playerAttack(player);
            test.assertFalse(first.hurt(hit, 0) || first.ward() != ward || first.contributed(player),
                    "Empty hit earned ward credit");
            first.hurt(hit, 12);
            test.assertTrue(ward > 0 && first.ward() < ward && first.getHealth() == hp
                    && first.contributed(player), "Ward-only damage lost credit");
        } finally {
            first.discard();
            second.discard();
        }
        test.succeed();
    }
}
