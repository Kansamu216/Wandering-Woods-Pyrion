package dev.kansamu.pyrion.forge.research;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;

/** Manual Forge registration for the research table's position-only menu. */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ResearchTableMenuRegistry {
    public static MenuType<ResearchTableMenu> RESEARCH_TABLE_MENU;

    private ResearchTableMenuRegistry() {
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (!event.getRegistryKey().equals(ForgeRegistries.Keys.MENU_TYPES)) {
            return;
        }
        RESEARCH_TABLE_MENU = IForgeMenuType.create(ResearchTableMenu::new);
        event.register(ForgeRegistries.Keys.MENU_TYPES, helper ->
                helper.register(ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "research_table"),
                        RESEARCH_TABLE_MENU));
    }
}
