package dev.kansamu.pyrion;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.Util;

final class JournalTrails {
    private static final String ROOT = "textures/gui/trails/";

    private static String name(String key,ItemStack item){
        return switch(key) {
            case "field/wood","field/iron","field/husk","field/amber","field/crown","field/air","field/module","field/resin","field/light" -> key.substring(6);
            case "field/golem" -> item.is(Items.ANVIL)?"seal":"golem";
            case "trail_trees","trail_stone","trail_ruins","trail_beyond","trail_elan","trail_sova","trail_canyon","trail_lossa","understory","cache" -> key;
            default -> null;
        };
    }
    private static boolean motion(String name){
        return switch(name){
            case "wood","iron","husk","crown","module","resin","light","understory" -> true;
            default -> false;
        };
    }
    static boolean mark(GuiGraphics g,String key,ItemStack item,int x,int y){
        String id=name(key,item);
        if(id==null)return false;
        RenderSystem.enableBlend();
        g.blit(Pyrion.id(ROOT+id+"_mark.png"),x,y,0,0,16,16,16,16);
        RenderSystem.disableBlend();
        return true;
    }
    static boolean plate(GuiGraphics g, Font font, String key, ItemStack item, int cx, int cy, int width, int height) {
        String id = name(key, item);
        if (id == null) return false;
        boolean map = id.equals("trail_beyond");
        int h = map ? 64 : 56;
        int frame = motion(id) && JournalMotion.enabled() ? (int) (Util.getMillis() / 250 % 4) : 0;
        String sprite = frame == 0 ? id : id + "_" + frame;
        float scale = Math.min(1f, Math.min(width / 120f, height / (2f * h)));
        g.pose().pushPose();
        g.pose().translate(cx - 60 * scale, cy - h * scale, 0);
        g.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        g.blit(Pyrion.id(ROOT + sprite + ".png"), 0, 0, 120, 2 * h, 0f, 0f, 60, h, 60, h);
        RenderSystem.disableBlend();
        if (map) {
            String language = Minecraft.getInstance().getLanguageManager().getSelected();
            label(g, font, Component.translatable("guide.pyrion.node.trail_elan"), 19, 46, 38);
            label(g, font, JournalArt.Caption.VEYRA.text(language), 106, 36, 28);
            label(g, font, Component.translatable("guide.pyrion.node.trail_sova"), 16, 90, 32);
            label(g, font, Component.translatable("manual.pyrion.trail_canyon"), 62, 112, 38);
            label(g, font, JournalArt.Caption.BAY.text(language), 99, 112, 36);
        }
        g.pose().popPose();
        return true;
    }

    private static void label(GuiGraphics g, Font font, Component text, int x, int y, int width) {
        JournalButton.label(g, font, text, x - width / 2, y, width, 0xff633724);
    }
}
