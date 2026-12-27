package dev.kansamu.pyrion.forge.client.guide;

import dev.kansamu.pyrion.forge.client.PyrionWorkshopGuideScreen;
import dev.kansamu.pyrion.forge.guide.WorkshopGuideItem;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeJournalEvents {
    private ForgeJournalEvents() {}

    // Reuse the existing main-hand interaction without opening two screens or cancelling item use.
    @SubscribeEvent
    public static void replaceJournal(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof PyrionWorkshopGuideScreen) {
            event.setNewScreen(new ForgeJournalScreen());
        }
    }

    @SubscribeEvent
    public static void openOffHand(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide && event.getHand() == InteractionHand.OFF_HAND
                && event.getItemStack().getItem() instanceof WorkshopGuideItem) {
            Minecraft client = Minecraft.getInstance();
            if (client.screen == null) client.setScreen(new ForgeJournalScreen());
        }
    }
}
