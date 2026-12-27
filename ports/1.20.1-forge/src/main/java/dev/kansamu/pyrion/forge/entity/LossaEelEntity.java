package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class LossaEelEntity extends PyrionBossEntity {
    public LossaEelEntity(EntityType<? extends LossaEelEntity> type, Level level) {
        super(type, level, "Deep Trench Eel");
        xpReward = 75;
        setNoGravity(true);
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(800.0D, 17.0D, 0.28D)
                .add(Attributes.ARMOR, 9.0D)
                .build();
    }

    @Override
    protected BossCombatController.Kind combatKind() {
        return BossCombatController.Kind.EEL;
    }
}
