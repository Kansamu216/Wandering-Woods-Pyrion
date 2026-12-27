package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.entity.ForgeGolemEntity;
import dev.kansamu.pyrion.forge.entity.LossaEelEntity;
import dev.kansamu.pyrion.forge.entity.LossaGuardianEntity;
import dev.kansamu.pyrion.forge.entity.LossaMarlinEntity;
import dev.kansamu.pyrion.forge.entity.TrenchjawEntity;
import dev.kansamu.pyrion.forge.entity.WoodlandFaunaEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Direct Forge 1.20.1 entity registrations.
 *
 * The first port was intentionally kept free of a second DeferredRegister
 * lifecycle so this class can be added without changing the existing mod
 * bootstrap. Forge's mod-bus RegisterEvent is the authoritative registration
 * point for this vertical slice.
 */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PyrionForgeEntityRegistries {
    public static EntityType<WoodlandFaunaEntity> WOODLAND_FAUNA;
    public static EntityType<CrownStagEntity> CROWN_STAG;
    public static EntityType<ForgeGolemEntity> FORGE_GOLEM;
    public static EntityType<LossaEelEntity> LOSSA_EEL;
    public static EntityType<LossaMarlinEntity> LOSSA_MARLIN;
    public static EntityType<LossaGuardianEntity> LOSSA_GUARDIAN;
    public static EntityType<TrenchjawEntity> TRENCHJAW;

    private PyrionForgeEntityRegistries() {
    }

    @SubscribeEvent
    public static void registerEntities(RegisterEvent event) {
        if (!event.getRegistryKey().equals(Registries.ENTITY_TYPE)) {
            return;
        }
        event.register(Registries.ENTITY_TYPE, helper -> {
            WOODLAND_FAUNA = EntityType.Builder
                    .of(WoodlandFaunaEntity::new, MobCategory.CREATURE)
                    .sized(0.85F, 1.15F)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build(PyrionIds.MOD_ID + ":woodland_fauna");
            helper.register(id("woodland_fauna"), WOODLAND_FAUNA);
            CROWN_STAG = EntityType.Builder
                    .of(CrownStagEntity::new, MobCategory.MONSTER)
                    .sized(1.9F, 2.75F)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build(PyrionIds.MOD_ID + ":crown_stag");
            helper.register(id("crown_stag"), CROWN_STAG);
            FORGE_GOLEM = EntityType.Builder
                    .of(ForgeGolemEntity::new, MobCategory.MONSTER)
                    .sized(2.25F, 4.15F)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .build(PyrionIds.MOD_ID + ":forge_golem");
            helper.register(id("forge_golem"), FORGE_GOLEM);
            LOSSA_EEL = EntityType.Builder
                    .of(LossaEelEntity::new, MobCategory.MONSTER)
                    .sized(1.45F, 1.2F)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .build(PyrionIds.MOD_ID + ":lossa_eel");
            helper.register(id("lossa_eel"), LOSSA_EEL);
            LOSSA_MARLIN = EntityType.Builder
                    .of(LossaMarlinEntity::new, MobCategory.MONSTER)
                    .sized(1.25F, 1.15F)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .build(PyrionIds.MOD_ID + ":lossa_marlin");
            helper.register(id("lossa_marlin"), LOSSA_MARLIN);
            LOSSA_GUARDIAN = EntityType.Builder
                    .of(LossaGuardianEntity::new, MobCategory.MONSTER)
                    .sized(1.65F, 2.35F)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .build(PyrionIds.MOD_ID + ":lossa_guardian");
            helper.register(id("lossa_guardian"), LOSSA_GUARDIAN);
            TRENCHJAW = EntityType.Builder
                    .of(TrenchjawEntity::new, MobCategory.MONSTER)
                    .sized(0.72F, 0.56F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build(PyrionIds.MOD_ID + ":trenchjaw");
            helper.register(id("trenchjaw"), TRENCHJAW);
        });
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(WOODLAND_FAUNA, WoodlandFaunaEntity.attributes());
        event.put(CROWN_STAG, CrownStagEntity.attributes());
        event.put(FORGE_GOLEM, ForgeGolemEntity.attributes());
        event.put(LOSSA_EEL, LossaEelEntity.attributes());
        event.put(LOSSA_MARLIN, LossaMarlinEntity.attributes());
        event.put(LOSSA_GUARDIAN, LossaGuardianEntity.attributes());
        event.put(TRENCHJAW, TrenchjawEntity.attributes());
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(PyrionIds.MOD_ID, path);
    }
}
