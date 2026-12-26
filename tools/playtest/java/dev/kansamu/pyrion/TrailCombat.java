package dev.kansamu.pyrion;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;

/** Input via configured bindings. Read only feedback set by the server's S2C packets. */
final class TrailCombat {
    static final boolean ACTIVE = Boolean.getBoolean("pyrion.expectCombat");
    private static KeyMapping evade;
    private static int lastRoll, lastSwim, lastCounter, lastKey=-100;
    private static volatile int evaded, through;
    static int rolls, swims, guards, counters;
    private static int feedback(String field) {
        try {
            var f = Class.forName("dev.kansamu.pyrioncombat.CombatStepClient").getDeclaredField(field);
            f.setAccessible(true);
            return f.getInt(null);
        } catch(ReflectiveOperationException e) { throw new IllegalStateException("Unsupported combat probe", e); }
    }
    static void verify(Minecraft mc) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            net.neoforged.bus.api.EventPriority.LOWEST, (BossCombat.Incoming e) -> {
                if(e.wasEvaded()) {
                    evaded++;
                    if(!e.blockable) through++;
                    System.out.println("TRAIL EVADE blockable="+e.blockable+" hp="+e.player.getHealth()+" trial="+TrailClient.index);
                }
            });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            (net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) -> {
                if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer && TrailClient.stage==8)
                    System.out.println("TRAIL DAMAGE "+e.getSource().getMsgId()+" by="+(e.getSource().getEntity()==null?"-":e.getSource().getEntity().getType())+" amount="+e.getNewDamage());
            });
        var mod = ModList.get().getModContainerById("pyrion_combat");
        if (mod.isPresent()!=ACTIVE) throw new IllegalStateException("Unexpected combat load state");
        if (!ACTIVE) return;
        for(var key:mc.options.keyMappings)
            if(key.getName().equals("key.pyrion_combat.evade")) evade=key;
        if(evade==null || evade.isUnbound() || feedback("enabled")==0) throw new IllegalStateException("Combat handshake missing");
        System.out.println("TRAIL COMBAT "+mod.get().getModInfo().getVersion()+" flags="+feedback("enabled")+" key="+evade.getKey());
    }
    static void sample() {
        if(!ACTIVE) return;
        int roll=feedback("rollStart"), swim=feedback("waterStart"), counter=feedback("counterEnd");
        if(roll>0 && roll!=lastRoll) rolls++;
        if(swim>0 && swim!=lastSwim) swims++;
        if(counter>0 && counter!=lastCounter && feedback("counterDuration")>0) {
            guards++;
            System.out.println("TRAIL COUNTER window="+feedback("counterDuration"));
        }
        if(lastCounter>Minecraft.getInstance().player.tickCount && counter>0 && feedback("counterDuration")==0) {
            counters++;
            System.out.println("TRAIL COUNTER landed");
        }
        lastRoll=roll; lastSwim=swim; lastCounter=counter;
    }
    static void dodge(int tick) {
        if(evade==null || tick-lastKey<13 || tick<feedback("ready")) return;
        lastKey=tick;
        KeyMapping.click(evade.getKey());
    }
    static String totals(){return " rolls="+rolls+" swims="+swims+" guards="+guards+" counters="+counters+" avoided="+evaded+" through="+through;}
}
