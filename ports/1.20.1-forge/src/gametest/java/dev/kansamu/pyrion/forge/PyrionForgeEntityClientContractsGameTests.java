package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.entity.PyrionForgeEntityClientContracts;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeEntityClientContractsGameTests {
    private PyrionForgeEntityClientContractsGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_entities")
    public static void everyRegisteredEntityHasClientFallbackContract(GameTestHelper test) {
        List<EntityType<?>> registered = List.of(
                PyrionForgeEntityRegistries.WOODLAND_FAUNA,
                PyrionForgeEntityRegistries.CROWN_STAG,
                PyrionForgeEntityRegistries.FORGE_GOLEM,
                PyrionForgeEntityRegistries.LOSSA_EEL,
                PyrionForgeEntityRegistries.LOSSA_MARLIN,
                PyrionForgeEntityRegistries.LOSSA_GUARDIAN,
                PyrionForgeEntityRegistries.TRENCHJAW);

        test.assertTrue(PyrionForgeEntityClientContracts.bindings().size() == registered.size(),
                "entity client contract count drifted from Forge entity registration");
        PyrionForgeEntityClientContracts.validate(registered);
        PyrionForgeEntityClientContracts.validateBossBindings(registered);
        for (PyrionForgeEntityClientContracts.Binding binding : PyrionForgeEntityClientContracts.bindings()) {
            test.assertTrue(binding.renderer() != null && !binding.renderer().isBlank(),
                    "entity client contract has no renderer key for " + binding.entityId());
            test.assertTrue(binding.modelRoute() != null && !binding.modelRoute().isBlank(),
                    "entity client contract has no model route for " + binding.entityId());
            test.assertTrue(binding.texture().startsWith("textures/entity/"),
                    "entity client contract has an invalid texture path for " + binding.entityId());
            test.assertTrue(binding.fallback().startsWith("minecraft:textures/entity/"),
                    "entity client contract has no vanilla fallback for " + binding.entityId());
            test.assertTrue(binding.animationState() != null && !binding.animationState().isBlank(),
                    "entity client contract has no animation state route for " + binding.entityId());
        }
        test.succeed();
    }
}
