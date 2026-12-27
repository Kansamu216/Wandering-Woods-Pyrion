package dev.kansamu.pyrion.forge.portal;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GrovePortalEvents {
    private GrovePortalEvents() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void activate(PlayerInteractEvent.RightClickBlock event) {
        if (event.getUseItem() == Event.Result.DENY
                || !event.getItemStack().is(PyrionForgeExtendedRegistries.PYRION_TOTEM.get())) return;
        var level = event.getLevel();
        boolean returning = level.dimension() == GroveTravel.WOODS;
        if (!returning && level.dimension() != Level.OVERWORLD) return;
        var sill = GroveFrame.threshold(level, event.getPos());
        if (sill == null && returning && level instanceof ServerLevel woods) {
            sill = GroveTravel.missingSill(woods, GroveLanding.get(woods).exit(), event.getPos(), event.getFace());
        }
        if (sill == null) return;
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer player) {
            if (returning) GroveTravel.home(player, sill);
            else GroveTravel.enter(player, sill);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) GroveArrival.tick(event.getServer());
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        GroveArrival.stop();
    }
}
