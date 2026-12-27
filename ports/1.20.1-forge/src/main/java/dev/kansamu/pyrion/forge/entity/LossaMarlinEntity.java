package dev.kansamu.pyrion.forge.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class LossaMarlinEntity extends PyrionBossEntity {
    public LossaMarlinEntity(EntityType<? extends LossaMarlinEntity> type, Level level) {
        super(type, level, "Tide Marlin");
        xpReward = 55;
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(180.0D, 8.5D, 0.36D).build();
    }

    @Override
    protected int specialInterval() {
        return 42;
    }

    @Override
    protected float specialRange() {
        return 6.5F;
    }

    @Override
    protected float specialDamage() {
        return 9.0F;
    }

    @Override
    protected void onSpecialAttack() {
        Player target = getTarget() instanceof Player player && validCombatTarget(player) ? player : null;
        if (target == null || !specialHits(target)) {
            return;
        }
        target.hurt(damageSources().mobAttack(this), specialDamage());
        target.knockback(0.65D, getX() - target.getX(), getZ() - target.getZ());
    }
}
