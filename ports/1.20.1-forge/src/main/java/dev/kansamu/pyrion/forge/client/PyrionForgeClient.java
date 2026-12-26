package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.TankScreen;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(
        modid = PyrionIds.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PyrionForgeClient {
    private PyrionForgeClient() {
    }

    @SubscribeEvent
    public static void registerMenuScreens(FMLClientSetupEvent event) {
        event.enqueueWork(() ->
                MenuScreens.register(PyrionForgeRegistries.TANK_MENU.get(), TankScreen::new));
    }
}
