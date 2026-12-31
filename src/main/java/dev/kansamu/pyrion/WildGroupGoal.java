package dev.kansamu.pyrion;

import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

/** A loose herd. A lower runtime ID can lead, so two stragglers never chase one another. */
final class WildGroupGoal extends Goal {
    private final PathfinderMob animal;
    private final double space;
    private PathfinderMob peer;
    private int delay;
    private int remaining;

    WildGroupGoal(PathfinderMob animal, double space) {
        this.animal = animal;
        this.space = space;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean free() {
        return animal.level().dimension() == GroveTravel.WOODS && !animal.isLeashed()
                && !animal.isPassenger() && !animal.isVehicle() && !animal.isInWater()
                && animal.getTarget() == null && !ArenaBoundary.contains(animal.blockPosition());
    }

    private boolean eligible(PathfinderMob other) {
        return other.getType() == animal.getType() && other.getId() < animal.getId() && other.isAlive()
                && !other.isLeashed() && !other.isPassenger() && !other.isVehicle() && !other.isInWater()
                && other.getTarget() == null
                && Math.abs(other.getY() - animal.getY()) < 3 && !ArenaBoundary.contains(other.blockPosition());
    }

    @Override public boolean canUse() {
        if (animal.tickCount < delay || !free()) return false;
        delay = animal.tickCount + 55 + animal.getRandom().nextInt(45);
        var nearby = animal.level().getEntitiesOfClass(PathfinderMob.class,
                animal.getBoundingBox().inflate(11, 3, 11));
        return choosePeer(nearby);
    }

    boolean choosePeer(java.util.List<PathfinderMob> nearby) {
        peer = nearby.stream().filter(this::eligible).min(Comparator.comparingDouble(a -> animal.distanceToSqr(a))).orElse(null);
        return peer != null && animal.distanceToSqr(peer) > (space + 2) * (space + 2)
                && animal.hasLineOfSight(peer);
    }

    @Override public void start() {
        remaining = adjustedTickDelay(60);
        animal.getNavigation().moveTo(peer, 1.05);
    }

    @Override public boolean canContinueToUse() {
        return --remaining > 0 && free() && peer != null && eligible(peer)
                && !animal.getNavigation().isDone() && animal.distanceToSqr(peer) > space * space;
    }

    @Override public void stop() {
        peer = null;
        animal.getNavigation().stop();
    }
}
