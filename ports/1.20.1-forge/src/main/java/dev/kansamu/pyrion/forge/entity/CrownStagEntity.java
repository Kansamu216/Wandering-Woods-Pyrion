package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class CrownStagEntity extends PyrionBossEntity {
    public CrownStagEntity(EntityType<? extends CrownStagEntity> type, Level level) {
        super(type, level, "Crown Stag");
        xpReward = 45;
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(320.0D, 11.0D, 0.31D)
                .add(Attributes.ARMOR, 5.0D)
                .add(Attributes.FOLLOW_RANGE, 44.0D)
                .build();
    }

    @Override
    protected BossCombatController.Kind combatKind() {
        return BossCombatController.Kind.STAG;
    }
}
