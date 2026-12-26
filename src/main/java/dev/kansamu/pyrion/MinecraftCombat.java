package dev.kansamu.pyrion;

import dev.kansamu.boss.CombatDirector;
import dev.kansamu.boss.CombatWindows;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/** Server adapter. Observe actual movement and equipment, never client inputs. */
final class MinecraftCombat {
    private final CombatDirector director = new CombatDirector();
    final CombatWindows windows = new CombatWindows();
    private BossCombat.Duel duel = new BossCombat.Duel();

    static boolean restoring(Player player) {
        if (!player.isUsingItem() || player.getHealth() >= player.getMaxHealth()) return false;
        var item = player.getUseItem();
        if (item.has(DataComponents.FOOD)) return true;
        var potion = item.get(DataComponents.POTION_CONTENTS);
        if (potion == null) return false;
        for (var effect : potion.getAllEffects()) {
            if (effect.is(MobEffects.HEAL) || effect.is(MobEffects.REGENERATION)) return true;
        }
        return false;
    }

    void reset() {
        director.reset();
        windows.reset();
        duel = new BossCombat.Duel();
    }

    static boolean inReach(LivingEntity boss, Player player) {
        double reach = player.entityInteractionRange();
        return boss.getBoundingBox().distanceToSqr(player.getEyePosition()) <= reach*reach;
    }

    boolean observe(LivingEntity boss, Player player, long tick) {
        if (!boss.hasLineOfSight(player)) {
            director.forget();
            return false;
        }
        director.observe(tick,player.getUUID(),boss.getX(),boss.getZ(),player.getX(),player.getY(),player.getZ(),
                player.isBlocking(),restoring(player),inReach(boss,player),player.isInWaterOrBubble());
        return true;
    }

    CombatDirector.Intent commit(long now, int duration) {
        return director.commit(now,duration).intent();
    }

    Vec3 predict(Vec3 target, long now, double ticks, double limit) {
        var lead = director.lead(now,ticks,limit);
        return target.add(lead.x(),lead.y(),lead.z());
    }

    void parry(Player player) {
        var event = NeoForge.EVENT_BUS.post(new BossCombat.Guard(player, duel));
        if (event.spacing() > 0) windows.contact(player.getUUID(), player.level().getGameTime(), event.spacing(), 0);
    }

    BossCombat.Melee melee(Player player) {
        return NeoForge.EVENT_BUS.post(new BossCombat.Melee(player, duel));
    }
}
