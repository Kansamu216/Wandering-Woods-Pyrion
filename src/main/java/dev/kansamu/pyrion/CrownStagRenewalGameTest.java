package dev.kansamu.pyrion;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.StagMove.*;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CrownStagRenewalGameTest {
    private static CrownStag stag(GameTestHelper test) {
        var stag = new CrownStag(WoodlandFauna.STAG.get(), test.getLevel());
        stag.setPos(Vec3.atBottomCenterOf(CrownStone.SITE.north(8)));
        return stag;
    }

    private static boolean throwFruit(CrownStag stag, Player player) {
        var fruit = new Snowball(stag.level(), player);
        fruit.setItem(Pyrion.RESONANT_FRUIT.get().getDefaultInstance());
        return stag.hurt(stag.damageSources().thrown(fruit, player), 0);
    }

    @GameTest(template = "kiln_test")
    public static void crownRepeatedFailuresThenPartyBreak(GameTestHelper test) {
        var world = test.getLevel();
        var stag = stag(test);
        var first = test.makeMockPlayer(GameType.SURVIVAL);
        var second = test.makeMockPlayer(GameType.SURVIVAL);
        first.setPos(stag.position().add(0, 0, 2));
        second.setPos(stag.position().add(0, 0, -2));
        var strike = world.damageSources().playerAttack(first);
        long now = world.getGameTime();
        long start = now - 2L * (RENEW.duration() + REND.duration());
        test.assertTrue(stag.getMaxHealth() == 320 && stag.hurt(strike, 1000) && stag.getHealth() == 192
                && stag.damageLimit() == 0, "Burst skipped the 60% evolution gate");
        stag.advanceFight(world, start - EVOLVE.duration() - 1);
        stag.advanceFight(world, start - 1);
        test.assertTrue(stag.move() == IDLE, "Evolution skipped the second combat phase");
        stag.invulnerableTime = 0;
        test.assertTrue(stag.hurt(strike, 1000) && stag.getHealth() == 128 && stag.damageLimit() == 0,
                "Burst skipped the 40% renewal gate");
        stag.advanceFight(world, start);
        for (int attempt = 0; attempt < 2; attempt++) {
            long expiry = start + RENEW.duration();
            stag.advanceFight(world, expiry - 1);
            test.assertTrue(stag.move() == RENEW && !stag.hurt(strike, 500), "Short or breakable retry");
            stag.advanceFight(world, expiry);
            test.assertTrue(stag.move() == REND && Math.abs(stag.getHealth() - 204.8f) < .001f
                    && !throwFruit(stag, second), "Incorrect heal or late fruit accepted");
            stag.invulnerableTime = 0;
            test.assertTrue(stag.hurt(strike, 500) && stag.getHealth() == 128 && stag.damageLimit() == 0,
                    "Burst crossed the renewed floor");
            start = expiry + REND.duration();
            stag.advanceFight(world, start - 1);
            test.assertTrue(stag.move() == REND, "Burst cancelled the retaliation");
            stag.advanceFight(world, start);
            test.assertTrue(stag.move() == RENEW, "Missing retry after both impacts");
        }
        test.assertTrue(throwFruit(stag, second) && stag.move() == STAGGER && !throwFruit(stag, first),
                "The party must share one break");
        float wounded = stag.getHealth();
        test.assertTrue(wounded > 0 && wounded <= 40 && stag.hurt(strike, 6) && wounded - stag.getHealth() > 12,
                "Fruit blocked the immediate amplified follow-up");
        var saved = new CompoundTag();
        stag.addAdditionalSaveData(saved);
        var copy = stag(test);
        copy.readAdditionalSaveData(saved);
        copy.advanceFight(world, now + 1);
        test.assertTrue(copy.move() == IDLE && copy.getHealth() == stag.getHealth()
                && copy.damageLimit() == Float.MAX_VALUE, "Reload revoked a successful break");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void crownLegacyStompPrecedesRetry(GameTestHelper test) {
        var world = test.getLevel();
        var stag = stag(test);
        stag.setHealth(42);
        var legacy = new CompoundTag();
        stag.addAdditionalSaveData(legacy);
        legacy.remove("CrownFruitBreak");
        legacy.putInt("CrownPhase", 2);
        legacy.putInt("CrownStomp", 2);
        var copy = stag(test);
        copy.readAdditionalSaveData(legacy);
        long now = world.getGameTime();
        copy.advanceFight(world, now);
        copy.resumeStomp(now);
        test.assertTrue(copy.move() == REND && copy.elapsed(0) == RESET_HOOVES && copy.damageLimit() == 0,
                "Legacy save skipped the second warning or retired the floor");
        copy.advanceFight(world, now + REND.duration() - RESET_HOOVES);
        test.assertTrue(copy.move() == RENEW && copy.getHealth() == 42, "Legacy retry skipped or healed early");
        test.succeed();
    }
}
