package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class LossaMarlinEntity extends PyrionBossEntity {
    public LossaMarlinEntity(EntityType<? extends LossaMarlinEntity> type, Level level) {
        super(type, level, "Tide Marlin");
        xpReward = 75;
        setNoGravity(true);
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(650.0D, 19.0D, 0.28D)
                .add(Attributes.ARMOR, 8.0D)
                .build();
    }

    @Override
    protected BossCombatController.Kind combatKind() {
        return BossCombatController.Kind.MARLIN;
    }
}
