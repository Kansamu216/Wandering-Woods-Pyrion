package dev.kansamu.pyrion.forge.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class ForgeGolemEntity extends PyrionBossEntity {
    public ForgeGolemEntity(EntityType<? extends ForgeGolemEntity> type, Level level) {
        super(type, level, "Forge Golem");
        xpReward = 60;
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(240.0D, 12.0D, 0.25D)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 8.0D)
                .build();
    }

    @Override
    protected int specialInterval() {
        return 56;
    }

    @Override
    protected float specialRange() {
        return 4.0F;
    }

    @Override
    protected float specialDamage() {
        return 11.0F;
    }

    @Override
    protected void onSpecialAttack() {
        for (Player player : level().players()) {
            if (specialHits(player)) {
                player.hurt(damageSources().mobAttack(this), specialDamage());
                player.knockback(0.8D, getX() - player.getX(), getZ() - player.getZ());
            }
        }
    }
}
