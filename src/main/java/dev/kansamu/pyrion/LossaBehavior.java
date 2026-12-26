package dev.kansamu.pyrion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

abstract class LossaBehavior {
    abstract LossaGuardian.Move nextMove();
    LossaGuardian.Move nextMove(Player target) { return nextMove(); }
    abstract void engage(ServerLevel world, Player target, int age, Vec3 offset);
    abstract void afterMove(ServerLevel world, Vec3 previousCenter, boolean blocked);
    abstract void effects(int age);
}
