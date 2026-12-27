package dev.kansamu.pyrion.forge.combat;

import dev.kansamu.pyrion.forge.entity.PyrionCombatEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side boundary guard for the first playable encounter slice.
 *
 * Bosses still use their own arena data for movement and target selection. This
 * event closes the other direction, preventing a boss from damaging a player
 * after that player has left the encounter volume.
 */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CombatArenaBoundary {
    private CombatArenaBoundary() {
    }

    @SubscribeEvent
    public static void incomingDamage(LivingHurtEvent event) {
        if (!(event.getSource().getEntity() instanceof PyrionCombatEntity attacker)) {
            return;
        }
        if (!attacker.canDamageFromArena(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
