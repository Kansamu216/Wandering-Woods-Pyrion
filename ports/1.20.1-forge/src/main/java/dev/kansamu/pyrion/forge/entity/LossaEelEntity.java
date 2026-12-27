package dev.kansamu.pyrion.forge.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class LossaEelEntity extends PyrionBossEntity {
    public LossaEelEntity(EntityType<? extends LossaEelEntity> type, Level level) {
        super(type, level, "Deep Trench Eel");
        xpReward = 55;
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(190.0D, 8.0D, 0.34D).build();
    }

    @Override
    protected int specialInterval() {
        return 38;
    }

    @Override
    protected float specialRange() {
        return 5.5F;
    }

    @Override
    protected float specialDamage() {
        return 7.0F;
    }

    @Override
    protected void onSpecialAttack() {
        for (Player player : level().players()) {
            if (specialHits(player)) {
                player.hurt(damageSources().mobAttack(this), specialDamage());
                player.setDeltaMovement(player.getDeltaMovement().add(0.0D, 0.35D, 0.0D));
            }
        }
    }
}
