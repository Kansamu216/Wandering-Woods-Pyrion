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
    public record Binding(ResourceLocation entityId, String renderer, String texture, String fallback) {
    }

    private static final List<Binding> BINDINGS = List.of(
            binding("woodland_fauna", "fauna", "woodland_fauna", "minecraft:textures/entity/sheep/sheep.png"),
            binding("crown_stag", "boss", "bark_boar", "minecraft:textures/entity/zombie/zombie.png"),
            binding("forge_golem", "boss", "lossa_guard", "minecraft:textures/entity/iron_golem/iron_golem.png"),
            binding("lossa_eel", "aquatic", "rift_eel", "minecraft:textures/entity/fish/cod.png"),
            binding("lossa_marlin", "aquatic", "sunfin_marlin", "minecraft:textures/entity/fish/cod.png"),
            binding("lossa_guardian", "aquatic", "lossa_guard", "minecraft:textures/entity/fish/cod.png"),
            binding("trenchjaw", "trenchjaw", "trenchjaw", "minecraft:textures/entity/fish/cod.png"));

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

    private static Binding binding(String entity, String renderer, String texture, String fallback) {
        return new Binding(new ResourceLocation(PyrionIds.MOD_ID, entity), renderer,
                "textures/entity/" + texture + ".png", fallback);
    }
}
