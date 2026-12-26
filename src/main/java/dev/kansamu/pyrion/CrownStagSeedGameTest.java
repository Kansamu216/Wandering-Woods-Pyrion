package dev.kansamu.pyrion;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.StagMove.*;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CrownStagSeedGameTest {
    private static Vec3 pod(int lane) {
        return new Vec3(seedX(lane),0,seedZ(lane));
    }

    @GameTest(template="kiln_test")
    public static void bloomTeachesOneStepAndOpensCounter(GameTestHelper test) {
        var world=test.getLevel();
        var player=test.makeMockPlayer(GameType.SURVIVAL);
        var stag=new CrownStag(WoodlandFauna.STAG.get(),world);
        var origin=Vec3.atBottomCenterOf(CrownStone.SITE.north(8));
        stag.setPos(origin);
        long now=world.getGameTime();
        stag.beginCast(BLOOM,player,now-SPROUT,1.2f);
        player.setPos(origin.add(pod(CENTRE).yRot(stag.aim())));
        player.setOnGround(true);
        stag.stepOnSeed(player,now-1);
        test.assertTrue(stag.move()==BLOOM,"Caught the pod in flight");
        player.setOnGround(false);
        stag.stepOnSeed(player,now);
        test.assertTrue(stag.move()==BLOOM,"An airborne pass broke the bloom");
        player.setOnGround(true);
        stag.stepOnSeed(player,now);
        test.assertTrue(stag.move()==STAGGER && stag.lastPod()==CENTRE && stag.damageLimit()>0,
                "A single planted step did not expose the stag");
        player.setPos(origin.add(0,0,2));
        float health=stag.getHealth();
        test.assertTrue(stag.hurt(world.damageSources().playerAttack(player),6)
                && health-stag.getHealth()>6,"Counter hit lost the stagger bonus");
        test.succeed();
    }

    @GameTest(template="kiln_test")
    public static void sowSharesDistinctPodsAtLockedOrigin(GameTestHelper test) {
        var world=test.getLevel();
        var first=test.makeMockPlayer(GameType.SURVIVAL);
        var second=test.makeMockPlayer(GameType.SURVIVAL);
        var stag=new CrownStag(WoodlandFauna.STAG.get(),world);
        var origin=Vec3.atBottomCenterOf(CrownStone.SITE.north(8));
        stag.setPos(origin);
        long start=world.getGameTime()-60;
        stag.beginCast(SOW,first,start,-.86f);
        stag.setPos(origin.add(2,0,0));
        first.setPos(origin.add(pod(1).yRot(stag.aim())));
        first.setOnGround(true);
        second.setPos(first.position());
        second.setOnGround(true);
        stag.stepOnSeed(first,start+24);
        stag.stepOnSeed(second,start+24);
        test.assertTrue(stag.move()==SOW && stag.harvest()==2 && stag.lastPod()==1,
                "A shared step counted twice or the pod moved with the stag");
        second.setPos(origin.add(pod(0).yRot(stag.aim())));
        stag.stepOnSeed(second,start+54);
        test.assertTrue(stag.move()==SOW && stag.harvest()==2,"Detonating pod still counted");
        second.setPos(origin.add(pod(2).yRot(stag.aim())));
        stag.stepOnSeed(second,start+60);
        test.assertTrue(stag.move()==STAGGER && stag.lastPod()==2 && stag.harvest()==0,
                "The second pod did not cancel the remaining blasts");
        test.succeed();
    }

    @GameTest(template="kiln_test")
    public static void crownWalkOutAndBack(GameTestHelper test) {
        test.assertFalse(choose(true,1,17).sows(),"Seeds thrown outside walking range");
        for (double range=1.5;range<=SEED_RANGE;range+=.5) {
            for (float turn:new float[]{-SEED_TURN,0,SEED_TURN}) {
                var start=new Vec3(0,0,range).yRot(turn);
                walk(test,BLOOM,start,8,CENTRE);
                walk(test,SOW,start,SPROUT+6,1);
                walk(test,SOW,start,SPROUT+6,2);
            }
        }
        test.succeed();
    }

    // Flat floor, 4 blocks/s. Allow four ticks to turn between the two pods.
    private static void walk(GameTestHelper test,StagMove move,Vec3 feet,int reaction,int flank) {
        int mask=0, resume=reaction;
        for (int tick=0;tick<move.duration();tick++) {
            if (tick>=resume) {
                var delta=pod(mask==0 ? CENTRE : flank).subtract(feet);
                feet=feet.add(delta.normalize().scale(Math.min(.2,delta.length())));
            }
            int lane=move.seedAt(tick,mask,feet.x,feet.z,0);
            if (lane>=0) {
                mask|=1<<lane;
                if (move==BLOOM || Integer.bitCount(mask)==2) {
                    int back=(int)Math.ceil((feet.length()-3)/.2);
                    test.assertTrue(back+15<STAGGER.duration(),"No time to return and swing");
                    return;
                }
                resume=tick+5;
            }
            for (var cue:move.cues(tick)) {
                if (move==SOW && (mask & (1<<cue.pulse()))!=0) continue;
                test.assertFalse(move.connects(cue,tick,feet.x,feet.z,0,0),
                        "Walking route hit by "+move+" at "+tick);
            }
        }
        test.fail("Missed the walking counter for "+move);
    }
}
