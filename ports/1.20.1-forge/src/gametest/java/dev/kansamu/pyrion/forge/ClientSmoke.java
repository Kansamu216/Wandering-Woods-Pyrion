package dev.kansamu.pyrion.forge;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Opt-in only. Never shipped and never opens a save. */
@Mod.EventBusSubscriber(modid = "pyrion", value = Dist.CLIENT)
public final class ClientSmoke {
    private static int ticks;
    private ClientSmoke() {}

    @SubscribeEvent
    public static void check(TickEvent.ClientTickEvent event) {
        if (!Boolean.getBoolean("pyrion.smokeClient") || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 2400) throw new IllegalStateException("Client startup timed out at " + mc.screen);
        if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
        var missing = mc.getModelManager().getMissingModel();
        var items = ForgeRegistries.ITEMS.getEntries().stream()
                .filter(entry -> entry.getKey().location().getNamespace().equals("pyrion")).toList();
        var failures = items.stream().filter(entry -> {
                    var model = mc.getItemRenderer().getItemModelShaper().getItemModel(entry.getValue());
                    return model == null || model == missing;
                })
                .map(entry -> entry.getKey().location()).toList();
        if (items.isEmpty() || !failures.isEmpty()) throw new IllegalStateException("Missing item models " + failures);
        LogUtils.getLogger().info("Pyrion client smoke passed with {} item models", items.size());
        mc.stop();
    }
}
