package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only interaction bridges for screens whose server path is item/block use. */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PyrionForgeClientInteractions {
    private PyrionForgeClientInteractions() {
    }

    @SubscribeEvent
    public static void openWorkshopGuide(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
                || !event.getItemStack().is(PyrionForgeExtendedRegistries.WORKSHOP_GUIDE.get())) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.screen == null) {
            client.setScreen(new PyrionWorkshopGuideScreen());
        }
    }

}
