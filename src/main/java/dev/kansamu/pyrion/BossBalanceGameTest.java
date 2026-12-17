package dev.kansamu.pyrion;

import dev.kansamu.boss.Encounter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.BossBalance.Hit.*;
import static dev.kansamu.pyrion.WardenMove.*;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class BossBalanceGameTest {
    private static Player raise(GameTestHelper test, ItemStack shield, int ticks) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(test.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)).getCenter());
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        shield.use(test.getLevel(), player, InteractionHand.OFF_HAND);
        for (int i = 0; i < ticks; i++) player.tick();
        player.setYHeadRot(0);
        test.assertTrue(player.getTicksUsingItem() == ticks, "Shield was not raised");
        return player;
    }

    @GameTest(template = "kiln_test")
    public static void actualShieldDamageWindow(GameTestHelper test) {
        var attacker = test.makeMockPlayer(GameType.SURVIVAL);
        var source = test.getLevel().damageSources().playerAttack(attacker);
        var fight = WardenMove.create();
        var cue = CROSS.combo.beats().getFirst().cue();
        long now = test.getLevel().getGameTime();
        for (int ticks : new int[]{0, 4, 5, 12}) {
            var shield = new ItemStack(PyrionShield.STEEL.get());
            var player = raise(test, shield, ticks);
            attacker.setPos(player.position().add(0, 0, 2));
            var balance = new BossBalance(fight, strength -> {});
            fight.restore(1);
            fight.cast(CROSS, now - cue.impact(), 0);
            test.assertTrue(balance.contact(player, cue), "No contact");
            float before = player.getHealth();
            boolean landed = PyrionShield.strike(player, source, 6, NORMAL, balance);
            test.assertTrue(!landed && before == player.getHealth(), "Unprotected raise tick " + ticks);
            test.assertTrue(balance.points(now) == (ticks < 5 ? 1 : 0)
                    && shield.getDamageValue() == (ticks < 5 ? 0 : 7), "Parry boundary " + ticks);
        }
        var rear = raise(test, new ItemStack(PyrionShield.STEEL.get()), 0);
        attacker.setPos(rear.position().add(0, 0, -2));
        test.assertTrue(rear.hurt(source, 6), "Shield blocked a back hit");
        for (var item : List.of(Items.SHIELD, PyrionShield.STEEL.get(), PyrionShield.DRIVEN.get())) {
            var defender = raise(test, new ItemStack(item), 6);
            attacker.setPos(defender.position().add(0, 0, 2));
            var balance = new BossBalance(fight, strength -> {});
            test.assertTrue(PyrionShield.strike(defender, source, 6, UNBLOCKABLE, balance), "Blocked a slam");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void poweredParryAndEmptyFallback(GameTestHelper test) {
        var attacker = test.makeMockPlayer(GameType.SURVIVAL);
        var shield = GearModule.with(new ItemStack(PyrionShield.DRIVEN.get()), new ItemStack(Pyrion.METERING_VALVE.get()));
        var tank = new FluidTank(20);
        tank.fill(new FluidStack(Pyrion.SOURCE.get(), 20), IFluidHandler.FluidAction.EXECUTE);
        GearCharge.refill(shield, tank);
        var player = raise(test, shield, 0);
        attacker.setPos(player.position().add(0, 0, 2));
        long now = test.getLevel().getGameTime();
        var fight = StagMove.create();
        var move = StagMove.ECHO;
        var stamp = move.cues(move.impact).getFirst();
        var balance = new BossBalance(fight, strength -> {});
        fight.cast(move, now - move.impact, 0);
        test.assertTrue(!player.hurt(test.getLevel().damageSources().mobProjectile(attacker, attacker), 6)
                && GearCharge.stored(shield) == 20, "Ranged hit spent recoil fuel");
        var source = test.getLevel().damageSources().playerAttack(attacker);
        test.assertTrue(balance.contact(player, stamp) && !PyrionShield.strike(player, source, 6, NORMAL, balance)
                && balance.points(now) == 2 && GearCharge.stored(shield) == 0, "Powered parry failed");
        balance.reset();
        fight.restore(1);
        fight.cast(move, now - move.impact, 0);
        test.assertTrue(balance.contact(player, stamp) && !PyrionShield.strike(player, source, 6, NORMAL, balance)
                && balance.points(now) == 1 && shield.getDamageValue() == 0, "Empty shield lost parry");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void parriesBelongToTheBeat(GameTestHelper test) {
        var first = test.makeMockPlayer(GameType.SURVIVAL);
        var second = test.makeMockPlayer(GameType.SURVIVAL);
        second.setUUID(UUID.randomUUID());
        var fight = WardenMove.create();
        var responses = new ArrayList<Integer>();
        long now = test.getLevel().getGameTime();
        var balance = new BossBalance(fight, strength -> {
            responses.add(strength);
            if (strength == BossBalance.LIMIT)
                test.assertTrue(fight.interrupt(fight.frame(), now, EXPOSED), "Missed the interrupt");
        });
        var opener = RUSH.combo.beats().getFirst().cue();
        var backhand = RUSH.combo.beats().get(1).cue();
        fight.cast(RUSH, now - backhand.impact(), 0);
        test.assertTrue(balance.contact(first, opener), "First contact");
        balance.parry(first, NORMAL, false);
        balance.parry(first, HEAVY, true);
        test.assertTrue(!balance.contact(first, opener) && balance.contact(second, opener), "Contact ownership");
        balance.parry(second, NORMAL, true);
        test.assertTrue(balance.points(now + 99) == 2 && balance.points(now + 100) == 1
                && balance.points(now + 140) == 0, "Driven bonus or decay");
        var cast = fight.frame();
        test.assertTrue(balance.contact(first, backhand), "Second cut lost");
        balance.parry(first, NORMAL, false);
        test.assertTrue(responses.equals(List.of(1, 2, 3)) && balance.points(now) == 0
                && fight.frame().move() == EXPOSED && !fight.interrupt(cast, now, FLASH), "Combo survived the break");
        fight.advance(now + 41, 1);
        test.assertTrue(fight.frame().move() == EXPOSED, "Window closed early");
        fight.advance(now + 42, 1);
        test.assertTrue(fight.frame().move() == IDLE, "Window failed to close");

        var cross = CROSS.combo.beats();
        test.assertTrue(BossBalance.hit(CROSS, cross.getFirst()) == NORMAL
                && BossBalance.hit(CROSS, cross.getLast()) == HEAVY
                && BossBalance.hit(VAULT, VAULT.combo.beats().getFirst()) == UNBLOCKABLE, "Forge hit types");
        test.assertTrue(CROSS.gather(cross.getFirst(), 5) == 0
                && CROSS.gather(cross.getLast(), cross.getLast().cue().impact()-7) == 1, "Heavy wind-up");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void shieldAndRootCountersAreIndependent(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var fight = StagMove.create();
        long now = test.getLevel().getGameTime();
        var balance = new BossBalance(fight, strength -> {
            if (strength == BossBalance.LIMIT)
                test.assertTrue(fight.interrupt(fight.frame(), now, StagMove.STAGGER), "Heavy parry failed");
        });
        var echo = StagMove.ECHO;
        var stamp = echo.cues(echo.impact).getFirst();
        var rebound = echo.cues(StagMove.REBOUND).getFirst();
        test.assertTrue(BossBalance.hit(echo, stamp) == NORMAL && BossBalance.hit(echo, rebound) == HEAVY
                && BossBalance.hit(StagMove.BOUND, StagMove.BOUND.cues(39).getFirst()) == UNBLOCKABLE, "Stag hit types");
        fight.cast(echo, now - rebound.impact(), 0);
        test.assertTrue(balance.contact(player, rebound), "Missing rebound");
        balance.parry(player, HEAVY, false);
        test.assertTrue(fight.frame().move() == StagMove.STAGGER && balance.points(now) == 0, "Heavy did not break");
        fight.advance(now + 55, 1);
        test.assertTrue(fight.frame().move() == StagMove.IDLE, "Stag window failed to close");
        fight.restore(1);
        fight.cast(echo, now - stamp.impact(), 0);
        test.assertTrue(balance.contact(player, stamp), "Missing stamp");
        balance.parry(player, NORMAL, true);
        test.assertTrue(balance.points(now) == 2 && fight.pressure() == 0, "Parry broke roots");
        fight.advance(now, .3);
        balance.reset();
        test.assertTrue(fight.counter(StagMove.ROOT_BIND, now, 1) == Encounter.Counter.WEAKENED
                && fight.pressure() == 1 && balance.points(now) == 0, "Phase retained parry progress");
        test.succeed();
    }
}
