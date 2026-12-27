package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.forge.combat.BossCombatController;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class ForgeGolemEntity extends PyrionBossEntity {
    public ForgeGolemEntity(EntityType<? extends ForgeGolemEntity> type, Level level) {
        super(type, level, "Forge Golem");
        xpReward = 90;
    }

    public static AttributeSupplier attributes() {
        return baseAttributes(555.0D, 18.0D, 0.32D)
                .add(Attributes.ARMOR, 7.0D)
                .add(Attributes.FOLLOW_RANGE, 46.0D)
                .build();
    }

    @Override
    protected BossCombatController.Kind combatKind() {
        return BossCombatController.Kind.GOLEM;
    }
}
