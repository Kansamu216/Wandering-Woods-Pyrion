package dev.kansamu.pyrion.forge.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class CrownStagEntity extends PyrionBossEntity {
    public CrownStagEntity(EntityType<? extends CrownStagEntity> type, Level level) {
        super(type, level, "Crown Stag");
        xpReward = 45;
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(160.0D, 9.0D, 0.30D).build();
    }

    @Override
    protected int specialInterval() {
        return 48;
    }

    @Override
    protected float specialRange() {
        return 5.0F;
    }

    @Override
    protected float specialDamage() {
        return 8.0F;
    }

    @Override
    protected void onSpecialAttack() {
        for (Player player : level().players()) {
            if (specialHits(player)) {
                player.hurt(damageSources().mobAttack(this), specialDamage());
                player.knockback(0.55D, getX() - player.getX(), getZ() - player.getZ());
            }
        }
    }
}
