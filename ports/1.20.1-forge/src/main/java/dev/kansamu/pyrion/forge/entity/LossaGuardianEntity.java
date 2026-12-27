package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class LossaGuardianEntity extends PyrionBossEntity {
    public LossaGuardianEntity(EntityType<? extends LossaGuardianEntity> type, Level level) {
        super(type, level, "Lossa Guardian");
        xpReward = 85;
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(800.0D, 15.0D, 0.28D)
                .add(Attributes.ARMOR, 10.0D)
                .build();
    }

    @Override
    protected BossCombatController.Kind combatKind() {
        return BossCombatController.Kind.GUARDIAN;
    }
}
