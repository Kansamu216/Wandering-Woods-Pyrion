package dev.kansamu.pyrion;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.neoforged.bus.api.Event;

/** Client only, after equipment posing and before the outer skin follows the limbs. */
public final class PlayerPoseEvent extends Event {
    public final AbstractClientPlayer player;
    public final PlayerModel<?> model;
    public final float age;

    PlayerPoseEvent(AbstractClientPlayer player, PlayerModel<?> model, float age) {
        this.player = player;
        this.model = model;
        this.age = age;
    }
}
