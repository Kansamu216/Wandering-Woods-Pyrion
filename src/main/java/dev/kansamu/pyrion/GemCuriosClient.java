package dev.kansamu.pyrion;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
final class GemCuriosClient {
    private static boolean held;

    @SubscribeEvent
    static void input(MovementInputUpdateEvent event) {
        boolean pressed = event.getInput().jumping;
        if (pressed && !held && GemCurios.canJump(event.getEntity())) {
            PacketDistributor.sendToServer(GemCurios.AirJump.REQUEST);
        }
        held = pressed;
    }
}
