package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

@EventBusSubscriber(modid=Pyrion.ID,value=Dist.CLIENT)
public final class DuetVisit {
    private static boolean active() { return System.getProperty("pyrion.renderLab","").startsWith("duet"); }
    static final String NAME="Lossa-Combat-"+java.util.UUID.randomUUID().toString().substring(0,6);
    static final KeyMapping start=new KeyMapping("沉城试玩 · 开战 / 重新挑战",75,"key.categories.gameplay");
    static boolean created,sent;
    static volatile boolean ready;
    static long next;
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){if(active()) e.register(start);}
    @SubscribeEvent public static void client(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(!active() || mc.getOverlay()!=null) return;
        if(!created && mc.screen instanceof TitleScreen) {
            created=true;
            mc.getWindow().setTitle("Pyrion  |  沉城双灵  |  PIXEL 新版试玩  |  K 开战");
            var settings=new LevelSettings(NAME,GameType.SPECTATOR,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
            System.out.println("COMBAT_WORLD "+NAME);
            mc.createWorldOpenFlows().createFreshLevel(NAME,settings,new WorldOptions(20261221L,true,false),
                    WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        boolean key=false;
        while(start.consumeClick()) key=true;
        var server=mc.getSingleplayerServer();
        if(server==null || mc.level==null || mc.player==null || mc.screen!=null ||
                !server.getWorldData().getLevelName().equals(NAME) || mc.player.tickCount<10) return;
        boolean launch=key && ready;
        if(sent && !launch) return;
        sent=true;
        var id=mc.player.getUUID();
        server.execute(()->{
            var w=server.getLevel(GroveTravel.WOODS);
            var p=server.getPlayerList().getPlayer(id);
            if(w==null || p==null || !p.isAlive() || w.getGameTime()<next) return;
            var site=LossaTrials.MARLIN;
            var c=site.center;
            server.overworld().setDayTime(6000);
            w.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true,server);
            p.teleportTo(w,c.getX()+.5,c.getY()-6.4,c.getZ()+11.5,180,1);
            p.setGameMode(GameType.SURVIVAL);
            p.setNoGravity(!launch);
            p.getAbilities().invulnerable=!launch;
            p.onUpdateAbilities();
            p.stopUsingItem();
            p.setHealth(p.getMaxHealth());
            p.getFoodData().setFoodLevel(20);
            p.setAirSupply(p.getMaxAirSupply());
            p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,-1,0,false,false,false));
            p.removeEffect(MobEffects.NIGHT_VISION);
            p.getInventory().selected=0;
            p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(SteelGear.SWORD.get()));
            p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(PyrionShield.STEEL.get()));
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(SteelGear.HELMET.get()));
            p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(SteelGear.CHEST.get()));
            p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(SteelGear.LEGS.get()));
            p.setItemSlot(EquipmentSlot.FEET,new ItemStack(SteelGear.BOOTS.get()));
            p.getInventory().setItem(1,new ItemStack(Items.COOKED_BEEF,24));
            p.getInventory().setItem(2,new ItemStack(Items.GOLDEN_APPLE,3));
            if(!launch) {
                ready=true;
                p.sendSystemMessage(Component.literal("§b沉城双灵  PIXEL  §fK 开战 / 重试    右键格挡"));
                System.out.println("COMBAT_READY "+p.position()+" "+site.cache+" "+w.getBlockState(site.cache));
                return;
            }
            next=w.getGameTime()+40;
            for (int i=0;i<2;i++) if(w.getEntity(site.guardianId(i)) instanceof LossaGuardian boss) boss.discard();
            var block=w.getBlockState(site.cache);
            if(block.is(LossaTrials.CACHE.get())) w.setBlockAndUpdate(site.cache,
                    block.setValue(LossaCache.ACTIVE,false).setValue(RainCache.STAGE,0));
            boolean ok=site.start(w);
            System.out.println("COMBAT_START "+ok+" invulnerable="+p.getAbilities().invulnerable);
            if(!ok) p.displayClientMessage(Component.literal("场地加载中，请稍候按 K 重试"),true);
        });
    }
}
