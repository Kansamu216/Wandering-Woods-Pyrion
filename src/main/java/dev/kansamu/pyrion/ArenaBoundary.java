package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The same five volumes are used for spawning, old saves and outside projectiles. */
@EventBusSubscriber(modid = Pyrion.ID)
public final class ArenaBoundary {
    private ArenaBoundary() {}

    static boolean contains(BlockPos pos) {
        if (CrownStone.inside(pos) || CrownStone.inForge(pos)) return true;
        for (var site : LossaTrials.SITES) if (site.containsArena(pos)) return true;
        return false;
    }

    static boolean protectedPlayer(Entity entity) {
        return entity instanceof Player && entity.level().dimension() == GroveTravel.WOODS
                && contains(entity.blockPosition());
    }

    static boolean outsider(Entity entity) {
        return entity instanceof Mob && entity instanceof Enemy && !(entity instanceof CrownStag)
                && !(entity instanceof ForgeGolem) && !(entity instanceof LossaGuardian)
                && !(entity instanceof TamableAnimal pet && pet.isTame());
    }

    @SubscribeEvent
    public static void spawn(FinalizeSpawnEvent event) {
        if (event.getLevel().getLevel().dimension() != GroveTravel.WOODS || !outsider(event.getEntity())
                || !contains(event.getEntity().blockPosition())) return;
        switch (event.getSpawnType()) {
            case NATURAL, CHUNK_GENERATION, PATROL, EVENT, REINFORCEMENT, JOCKEY, STRUCTURE, SPAWNER ->
                    event.setSpawnCancelled(true);
            default -> { }
        }
    }

    @SubscribeEvent
    public static void incoming(LivingIncomingDamageEvent event) {
        if (protectedPlayer(event.getEntity()) && outsider(event.getSource().getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)
                || level.dimension()!=GroveTravel.WOODS || !outsider(mob)) return;
        if (protectedPlayer(mob.getTarget())) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
        if (!contains(mob.blockPosition()) || !mob.isAlive() || mob.isPassenger() || mob.isVehicle()) return;
        // Give a loaded mob a safe exit without loading neighbouring chunks or destroying saved entities.
        if (mob.tickCount != 0 && mob.tickCount % 10 != 0) return;
        var origin = mob.blockPosition();
        for (int r=2; r<=36; r+=2) for (int i=0; i<16; i++) {
            double a=i*Math.PI/8;
            var column=origin.offset((int)Math.round(Math.sin(a)*r),0,(int)Math.round(Math.cos(a)*r));
            if (contains(column) || !level.hasChunkAt(column)) continue;
            for (int dy=0;dy<=16;dy++) {
                var to=column.above((dy%2==0 ? 1 : -1)*((dy+1)/2));
                if (contains(to) || (mob.isInWater() ? !level.isWaterAt(to) :
                        !level.getBlockState(to.below()).entityCanStandOn(level,to.below(),mob)
                                || !level.getFluidState(to).isEmpty())) continue;
                var dest=Vec3.atBottomCenterOf(to);
                if (!level.noCollision(mob,mob.getBoundingBox().move(dest.subtract(mob.position())))) continue;
                mob.getNavigation().stop();
                mob.setDeltaMovement(Vec3.ZERO);
                mob.teleportTo(dest.x,dest.y,dest.z);
                mob.resetFallDistance();
                return;
            }
        }
    }
}
