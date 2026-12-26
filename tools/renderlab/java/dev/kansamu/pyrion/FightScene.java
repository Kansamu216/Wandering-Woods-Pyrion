package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Generated arena, normal challenge spawn and AI. Script only the test player's inputs. */
final class FightScene {
    static void build(MinecraftServer server,ServerPlayer player) {
        var woods=server.getLevel(GroveTravel.WOODS);
        if (woods==null) throw new IllegalStateException("Missing Woods");
        var c=CrownStone.FLOOR_CENTER;
        for (int x=-32;x<=32;x+=16) for (int z=-32;z<=32;z+=16) woods.getChunkAt(c.offset(x,0,z));
        player.teleportTo(woods,c.getX()+.5,c.getY(),c.getZ()+10.5,180,0);
        player.setGameMode(GameType.SURVIVAL);
        // Extra HP keeps knockback, hit reaction and real damage active during the entire run.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(512);
        player.setHealth(512);
        player.setItemSlot(EquipmentSlot.MAINHAND,Items.IRON_SWORD.getDefaultInstance());
        player.setItemSlot(EquipmentSlot.CHEST,Items.IRON_CHESTPLATE.getDefaultInstance());
        var result=CrownStone.start(woods,CrownStone.FORGE,true);
        if (!result.equals("start")) throw new IllegalStateException("Forge challenge "+result+" "+woods.getBlockState(CrownStone.FORGE));
        var mob=woods.getEntitiesOfClass(ForgeGolem.class,CrownStone.FORGE_AREA).getFirst();
        if (mob.isNoAi()) throw new IllegalStateException("AI disabled");
        System.out.println("[LAB] Forge "+woods.dimension()+" "+woods.getDifficulty()+" survival AI "+mob.getUUID());
    }
    private static ForgeGolem find(Minecraft mc) {
        if (mc.level.dimension()!=GroveTravel.WOODS) return null;
        var mobs=mc.level.getEntitiesOfClass(ForgeGolem.class,CrownStone.FORGE_AREA);
        return mobs.size()==1 ? mobs.getFirst() : null;
    }
    static String audit(Minecraft mc) {
        var boss=find(mc);
        return boss==null?null:boss.move()+" hp="+boss.getHealth()+" player="+mc.player.getHealth();
    }
    static void drive(Minecraft mc) {
        var boss=find(mc);
        var p=mc.player;
        if (boss==null || !boss.isAlive() || !p.isAlive() || !CrownStone.inForge(p.blockPosition()))
            throw new IllegalStateException("Fight interrupted "+p.position()+" "+audit(mc));
        var delta=boss.position().subtract(p.position());
        double distance=delta.horizontalDistance();
        float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        p.setYRot(Mth.approachDegrees(p.getYRot(),yaw,18));
        p.setXRot(Mth.approachDegrees(p.getXRot(),(float)Math.toDegrees(Math.atan2(-delta.y-.28,distance+4)),6));
        int phase=boss.tickCount%154;
        boolean retreat=phase>=96 && phase<144 && p.distanceToSqr(Vec3.atCenterOf(CrownStone.FLOOR_CENTER))<144;
        mc.options.keyUp.setDown(!retreat && distance>3.1);
        mc.options.keyDown.setDown(distance<(retreat?9:2.6));
        mc.options.keyLeft.setDown(phase>55 && phase<85);
        if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity()==boss
                && p.getAttackStrengthScale(0)>=1 && p.tickCount%18==0 && boss.getHealth()>45) {
            mc.gameMode.attack(p,boss);
            p.swing(InteractionHand.MAIN_HAND);
        }
    }
}
