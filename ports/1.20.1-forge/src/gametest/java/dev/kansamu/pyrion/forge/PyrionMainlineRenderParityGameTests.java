package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.client.entity.MainlineSkins;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionMainlineRenderParityGameTests {
    @GameTest(template = "empty", batch = "pyrion_render_parity")
    public static void mainlineRegisteredEntitySkins(GameTestHelper test) {
        var types = List.of(PyrionForgeEntityRegistries.WOODLAND_FAUNA, PyrionForgeEntityRegistries.CROWN_STAG,
                PyrionForgeEntityRegistries.FORGE_GOLEM, PyrionForgeEntityRegistries.LOSSA_EEL,
                PyrionForgeEntityRegistries.LOSSA_MARLIN, PyrionForgeEntityRegistries.LOSSA_GUARDIAN,
                PyrionForgeEntityRegistries.TRENCHJAW);
        var routes = MainlineSkins.values();
        test.assertTrue(types.size() == routes.length, "Renderer count changed");
        for (int i = 0; i < routes.length; i++)
            test.assertTrue(routes[i].id.equals(BuiltInRegistries.ENTITY_TYPE.getKey(types.get(i))),
                    "Wrong entity for " + routes[i]);
        skin(test, MainlineSkins.STAG, "silk_hare", 64, 64);
        skin(test, MainlineSkins.FAUNA, "woodland_fauna", 64, 64);
        skin(test, MainlineSkins.TRENCHJAW, "trenchjaw", 64, 32);
        skin(test, MainlineSkins.EEL, "rift_eel", 128, 128);
        skin(test, MainlineSkins.MARLIN, "sunfin_marlin", 128, 128);
        skin(test, MainlineSkins.GUARD, "lossa_guard", 128, 128);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_render_parity")
    public static void mainlineGolemForgeSprites(GameTestHelper test) {
        for (String key : List.of("basalt", "soot", "pewter", "copper", "ivory_slip", "steel_edge",
                "braid", "sage_wrap", "ironwood", "pyrion", "ember", "porcelain", "mill_stitch", "moss")) {
            var sprite = MainlineSkins.finish(key);
            test.assertTrue(sprite.toString().equals("pyrion:block/forge/" + key), "Wrong sprite " + sprite);
            png(test, new ResourceLocation(sprite.getNamespace(), "textures/" + sprite.getPath() + ".png"), 16, 16);
        }
        test.succeed();
    }

    private static void skin(GameTestHelper test, MainlineSkins route, String name, int width, int height) {
        String prefix = "pyrion:textures/entity/" + name;
        test.assertTrue(route.skin().toString().equals(prefix + ".png"), "Wrong skin for " + route);
        png(test, route.skin(), width, height);
        if (width == 128) {
            test.assertTrue(route.glow().toString().equals(prefix + "_glow.png"), "Wrong glow for " + route);
            png(test, route.glow(), width, height);
        }
    }

    private static void png(GameTestHelper test, ResourceLocation texture, int width, int height) {
        String path = "/assets/" + texture.getNamespace() + "/" + texture.getPath();
        try (var stream = PyrionMainlineRenderParityGameTests.class.getResourceAsStream(path)) {
            test.assertTrue(stream != null, "Missing " + path);
            var data = new DataInputStream(stream);
            test.assertTrue(data.readLong() == 0x89504E470D0A1A0AL && data.readInt() == 13
                    && data.readInt() == 0x49484452 && data.readInt() == width && data.readInt() == height,
                    "PNG dimensions do not match model UVs for " + path);
        } catch (IOException ex) {
            test.fail("Cannot read " + path + " " + ex.getMessage());
        }
    }
}