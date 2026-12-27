package dev.kansamu.pyrion.forge.entity;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.List;

/**
 * Loader-neutral contract for the Forge entity client slice.
 *
 * The actual renderer instances remain client-only. This small contract gives
 * server-side GameTests a way to catch a registered entity that has no client
 * texture fallback declaration.
 */
public final class PyrionForgeEntityClientContracts {
    public record Binding(ResourceLocation entityId, String renderer, String modelRoute,
                          String texture, String fallback, String animationState) {
    }

    public static final String BOSS_ANIMATION_STATE =
            "move,move_age,phase,mechanism,shield,enraged,duo_down";

    private static final List<Binding> BINDINGS = List.of(
            binding("woodland_fauna", "fauna", "fauna", "woodland_fauna",
                    "minecraft:textures/entity/sheep/sheep.png", "vanilla"),
            binding("crown_stag", "land_boss", "land_boss", "bark_boar",
                    "minecraft:textures/entity/zombie/zombie.png", BOSS_ANIMATION_STATE),
            binding("forge_golem", "land_boss", "land_boss", "lossa_guard",
                    "minecraft:textures/entity/iron_golem/iron_golem.png", BOSS_ANIMATION_STATE),
            binding("lossa_eel", "aquatic_boss", "aquatic_boss", "rift_eel",
                    "minecraft:textures/entity/fish/cod.png", BOSS_ANIMATION_STATE),
            binding("lossa_marlin", "aquatic_boss", "aquatic_boss", "sunfin_marlin",
                    "minecraft:textures/entity/fish/cod.png", BOSS_ANIMATION_STATE),
            binding("lossa_guardian", "aquatic_boss", "aquatic_boss", "lossa_guard",
                    "minecraft:textures/entity/fish/cod.png", BOSS_ANIMATION_STATE),
            binding("trenchjaw", "trenchjaw_boss", "trenchjaw_boss", "trenchjaw",
                    "minecraft:textures/entity/fish/cod.png", "attack_state"));

    private PyrionForgeEntityClientContracts() {
    }

    public static List<Binding> bindings() {
        return BINDINGS;
    }

    public static void validate(List<EntityType<?>> registeredTypes) {
        if (registeredTypes.size() != BINDINGS.size()) {
            throw new IllegalStateException("Forge entity client contract count mismatch");
        }
        for (Binding binding : BINDINGS) {
            boolean found = registeredTypes.stream()
                    .map(type -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type))
                    .anyMatch(binding.entityId()::equals);
            if (!found) {
                throw new IllegalStateException("Missing Forge entity client contract: " + binding.entityId());
            }
        }
    }

    public static void validateBossBindings(List<EntityType<?>> registeredTypes) {
        List<Binding> bossBindings = bindings().stream()
                .filter(binding -> !binding.animationState().equals("vanilla"))
                .toList();
        if (bossBindings.size() != 6) {
            throw new IllegalStateException("Forge boss client contract count mismatch");
        }
        for (Binding binding : bossBindings) {
            boolean found = registeredTypes.stream()
                    .map(type -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type))
                    .anyMatch(binding.entityId()::equals);
            if (!found || binding.modelRoute().isBlank() || binding.animationState().isBlank()) {
                throw new IllegalStateException("Incomplete Forge boss client contract: " + binding.entityId());
            }
        }
    }

    private static Binding binding(String entity, String renderer, String modelRoute, String texture,
                                   String fallback, String animationState) {
        return new Binding(new ResourceLocation(PyrionIds.MOD_ID, entity), renderer,
                modelRoute, "textures/entity/" + texture + ".png", fallback, animationState);
    }
}
