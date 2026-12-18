package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A solitary ray gliding around its feeding ground. The centre survives chunk unloads. */
final class ReefRay extends WaterAnimal {
    private BlockPos home;
    private int direction = 1;
    private int turnDelay;

    ReefRay(EntityType<? extends ReefRay> type, Level level) { super(type, level); }

    @Override public void travel(Vec3 input) {
        if (!isInWater() || !isEffectiveAi()) {
            super.travel(input);
            return;
        }
        if (home == null) home = blockPosition().west(9);
        if (turnDelay > 0) turnDelay--;
        if ((horizontalCollision || verticalCollision) && turnDelay == 0) {
            direction *= -1;
            turnDelay = 75;
        }
        double dx = getX() - home.getX() - .5;
        double dz = getZ() - home.getZ() - .5;
        double angle = Math.atan2(dz / 12, dx / 9) + direction * .42;
        double h = home.getY() + 2.6 * Math.sin(2 * angle);
        Vec3 target = new Vec3(home.getX() + .5 + 9 * Math.cos(angle), h, home.getZ() + .5 + 12 * Math.sin(angle));
        Vec3 glide = target.subtract(position()).normalize().scale(.15);
        Vec3 motion = getDeltaMovement().lerp(glide, .11);
        float yaw = (float)(Math.atan2(-motion.x, motion.z) * Mth.RAD_TO_DEG);
        float pitch = (float)(-Math.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG);
        setXRot(Mth.approachDegrees(getXRot(), Mth.clamp(pitch, -24, 24), 2));
        setYRot(Mth.approachDegrees(getYRot(), yaw, 4));
        setYHeadRot(getYRot());
        setDeltaMovement(motion);
        move(net.minecraft.world.entity.MoverType.SELF, motion);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("FeedingGround", home.asLong());
        tag.putBoolean("Counterclockwise", direction < 0);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("FeedingGround")) home = BlockPos.of(tag.getLong("FeedingGround"));
        direction = tag.getBoolean("Counterclockwise") ? -1 : 1;
    }
}
