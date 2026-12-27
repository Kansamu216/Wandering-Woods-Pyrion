package dev.kansamu.pyrion.forge.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class LossaGuardianEntity extends PyrionBossEntity {
    public LossaGuardianEntity(EntityType<? extends LossaGuardianEntity> type, Level level) {
        super(type, level, "Lossa Guardian");
        xpReward = 65;
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(280.0D, 13.0D, 0.22D)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 9.0D)
                .build();
    }

    @Override
    protected int specialInterval() {
        return 64;
    }

    @Override
    protected float specialRange() {
        return 7.0F;
    }

    @Override
    protected float specialDamage() {
        return 10.0F;
    }

    @Override
    protected void onSpecialAttack() {
        for (Player player : level().players()) {
            if (specialHits(player)) {
                player.hurt(damageSources().mobAttack(this), specialDamage());
                player.knockback(0.45D, getX() - player.getX(), getZ() - player.getZ());
            }
        }
    }
}
