package dev.kansamu.pyrion.forge;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Opt-in only. JEI validation creates a fresh world in the isolated build directory. */
@Mod.EventBusSubscriber(modid = "pyrion", value = Dist.CLIENT)
public final class ClientSmoke {
    private static int ticks;
    private static boolean loading;
    private ClientSmoke() {}

    @SubscribeEvent
    public static void check(TickEvent.ClientTickEvent event) {
        if (!Boolean.getBoolean("pyrion.smokeClient") || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 2400) throw new IllegalStateException("Client startup timed out at " + mc.screen);
        if (loading) {
            if (mc.level != null && mc.player != null && mc.getOverlay() == null &&
                    dev.kansamu.pyrion.forge.machine.ForgeWorkshopJei.readyForSmokeTest()) {
                LogUtils.getLogger().info("Pyrion JEI smoke passed with six populated categories");
                mc.stop();
            }
            return;
        }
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
        if (Boolean.getBoolean("pyrion.smokeJei")) {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("jei")) throw new IllegalStateException("Missing JEI");
            loading = true;
            var settings = new net.minecraft.world.level.LevelSettings("Pyrion smoke",
                    net.minecraft.world.level.GameType.SURVIVAL, false, net.minecraft.world.Difficulty.NORMAL,
                    false, new net.minecraft.world.level.GameRules(), net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("jei-" + java.util.UUID.randomUUID(), settings,
                    new net.minecraft.world.level.levelgen.WorldOptions(12345L, false, false),
                    net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions);
            return;
        }
        mc.stop();
    }
}
