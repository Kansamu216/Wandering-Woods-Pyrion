package dev.kansamu.pyrion;

import dev.kansamu.boss.AttackExchange.Result;
import dev.kansamu.boss.CombatDirector.Intent;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class FootworkGameTest {
    public static boolean strike(net.minecraft.world.entity.player.Player player, boolean hazard) {
        return strike(player,hazard,false);
    }

    public static boolean strike(net.minecraft.world.entity.player.Player player, boolean hazard, boolean pulse) {
        var boss = LossaTrials.MARLIN.type().create(player.level());
        boss.setPos(player.position().add(0, 0, 2));
        return PyrionShield.strike(player, player.damageSources().mobAttack(boss), 6,
                hazard ? BossBalance.Hit.UNBLOCKABLE : BossBalance.Hit.NORMAL, new BossBalance(
                new dev.kansamu.boss.Encounter<>(Move.SWIM, java.util.List.of()), ignored -> {}), pulse);
    }

    @GameTest(template="kiln_test")
    public static void protectedArenaVolumes(GameTestHelper t) {
        t.assertTrue(ArenaBoundary.contains(CrownStone.SITE) && ArenaBoundary.contains(CrownStone.FORGE)
                && !ArenaBoundary.contains(CrownStone.SITE.below(55)), "Forest and forge must be separate");
        for (var site : LossaTrials.SITES) {
            t.assertTrue(ArenaBoundary.contains(site.cache) && ArenaBoundary.contains(site.center.east(site.radius))
                    && !ArenaBoundary.contains(site.center.east(site.radius+1))
                    && !ArenaBoundary.outsider(site.type().create(t.getLevel())), "Sea boundary "+site);
        }
        t.assertTrue(ArenaBoundary.outsider(WoodlandFauna.SPORECAP.get().create(t.getLevel()))
                && !ArenaBoundary.outsider(WoodlandFauna.GOLEM.get().create(t.getLevel()))
                && !ArenaBoundary.outsider(WoodlandFauna.STAG.get().create(t.getLevel()))
                && !ArenaBoundary.outsider(net.minecraft.world.entity.EntityType.WOLF.create(t.getLevel())),
                "Outsider exclusion");
        t.succeed();
    }

    @GameTest(template="kiln_test")
    public static void noPassiveDodge(GameTestHelper t) {
        var player = t.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(t.absolutePos(new BlockPos(2,2,2)).getCenter());
        t.assertTrue(strike(player, false), "Unexpected immunity without player action");
        t.succeed();
    }

    @GameTest(template="kiln_test")
    public static void bladeParryBranchesWithoutGhostStrike(GameTestHelper t) {
        checkBlade(t, player -> {}, false);
    }

    public static void checkBlade(GameTestHelper t, java.util.function.Consumer<net.minecraft.world.entity.player.Player> setup, boolean enhanced) {
        var world=t.getLevel();
        var center=t.absolutePos(new BlockPos(2,2,2));
        var boss=LossaTrials.MARLIN.type().create(world);
        boss.setUUID(LossaTrials.MARLIN.guardianId(0));
        boss.anchor(center);
        boss.configureDuo(true);
        boss.begin(Move.WATER_BLADES);
        var p=t.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(center.getCenter());
        setup.accept(p);
        p.setYHeadRot(0);
        var shield=new ItemStack(PyrionShield.STEEL.get());
        p.setItemInHand(InteractionHand.OFF_HAND,shield);
        shield.use(world,p,InteractionHand.OFF_HAND);
        var duet=((LossaMarlin)boss.behavior).duet;
        var id=p.getUUID();
        duet.exchange.begin(id,boss.move(),80);
        float hp=p.getHealth();
        boss.resolveContact(p,new LossaDuet.BladeDamage(boss,p.position().add(0,0,3)),
                LossaDuet.bladeCue(0),BossBalance.Hit.NORMAL);
        var result=duet.exchange.finish(id,boss.move(),80);
        t.assertTrue(result==Result.PARRIED && hp==p.getHealth() && shield.getDamageValue()==0
                && duet.combat.windows.protectedAt(id, world.getGameTime()) == enhanced,"Water blade guard or spacing");
        var next=LossaDuet.respond(Move.WATER_BLADES,boss.move(),Intent.INTERCEPT,result,false);
        t.assertTrue(next.blades()==2 && LossaStroke.drive(next,36,0)==0
                && LossaDuetCamera.sample(next,0,36.5f,4,22,1).pitch()==0,"Phantom third strike");
        t.assertTrue(LossaDuet.respond(Move.TAIL_SWEEP,Move.TAIL_SWEEP,Intent.CLOSE,Result.MISSED,false)==Move.SPIRAL
                && LossaDuet.respond(Move.TAIL_SWEEP,Move.TAIL_SWEEP,Intent.FLUSH,Result.PARRIED,false)==Move.TAIL_SWEEP,
                "Missed branch or punished parry");
        var left=LossaDuet.flank(Vec3.ZERO,new Vec3(0,0,4),1);
        var right=LossaDuet.flank(Vec3.ZERO,new Vec3(0,0,4),2);
        t.assertTrue(left.add(right).length()<.01 && left.distanceTo(right)>2.8,"Sides overlap");
        t.succeed();
    }
}
