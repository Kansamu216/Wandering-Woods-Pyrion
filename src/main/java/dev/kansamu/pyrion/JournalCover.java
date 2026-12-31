package dev.kansamu.pyrion;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.systems.RenderSystem;

final class JournalCover {
    private static final int INK=0xff542d23, BARK=0xff77371f, HIDE=0xff9f4827, STRAP=0xffbb6235;
    private static final int LEAF=0xffffe8b6, SEAM=0xffc58c53, THREAD=0xffffd78d;
    private static void spine(GuiGraphics g,int x,int y,int h){
        g.fill(x+3,y+3,x+17,y+h-4,HIDE);
        g.fill(x+4,y+3,x+6,y+h-4,STRAP);
        g.fill(x+16,y+3,x+17,y+h-4,BARK);
        for(int k=0;k<4;k++){
            int t=y+21+(h-44)*k/3;
            for(int d:new int[]{-2,2}){
                g.fill(x+9,t+d-1,x+13,t+d+2,BARK);
                g.fill(x+1,t+d,x+12,t+d+2,INK);
                g.fill(x+1,t+d,x+11,t+d+1,THREAD);
            }
        }
        for(int i=y+10;i<y+h-9;i+=6)g.fill(x+19,i,x+20,i+3,SEAM);
    }
    static void draw(GuiGraphics g,Font font,Component title,int x,int y,int width,int h,int w){
        if(w<1)return;
        g.pose().pushPose();
        g.pose().translate(x,y,420);
        g.pose().scale((float)w/width,1,1);
        int end=width,mid=width/2+6;
        JournalStyle.cut(g,0,0,end,h,4,INK);
        JournalStyle.cut(g,1,1,end-2,h-2,3,HIDE);
        JournalStyle.cut(g,3,3,end-6,h-6,2,0xffeca65e);
        g.fill(15,5,end-4,h-4,0xffbd753d);
        g.fill(16,5,end-5,h-5,0xffffd68f);
        g.fill(16,6,end-6,h-7,SEAM);
        g.fill(16,6,end-7,h-8,0xffffefca);
        g.fill(16,5,end-8,h-9,SEAM);
        g.fill(15,4,end-9,h-10,LEAF);
        g.fill(16,4,end-9,5,0xfffff5ce);
        JournalPaper.fibres(g,21,7,end-11,h-12,false);
        spine(g,0,0,h);
        g.fill(25,10,26,h-16,0xffe9b589);
        // Straw-coloured title paper, printed with the same type and plate as the journal.
        int ty=h/5-5;
        float s = Math.min(2f, (end - 55f) / Math.max(1, font.width(title)));
        if (s > 1 && s < 2) s = 1;
        g.pose().pushPose();g.pose().translate(mid-font.width(title)*s/2,ty,0);
        g.pose().scale(s,s,1);g.drawString(font,title,0,0,INK,false);g.pose().popPose();
        int line=ty+Math.round(9*s)+6,half=Math.min((end-55)/2,51);
        g.fill(mid-half,line,mid+half,line+1,SEAM);
        int a=Math.min(end-51,142),ah=a*57/84;
        int ay=h*51/100-ah/2;
        RenderSystem.enableBlend();
        g.blit(Pyrion.id("textures/gui/folio_notes.png"),mid-a/2,ay,a,ah,396f,365f,84,57,640,432);
        int feet=h*79/100;
        g.fill(mid-half,feet,mid-12,feet+1,SEAM);
        g.fill(mid+12,feet,mid+half,feet+1,SEAM);
        g.blit(Pyrion.id("textures/item/pyrion_crystal.png"),mid-10,feet-10,20,20,0f,0f,16,16,16,16);
        // Narrow split cloth bookmark.
        int rx=end-34;
        g.fill(rx,h-9,rx+11,h+5,0xff722b21);
        g.fill(rx+1,h-9,rx+10,h+5,0xffb3442c);
        g.fill(rx+2,h-9,rx+3,h+5,0xffed8d4b);
        for(int i=0;i<5;i++){
            g.fill(rx,h+5+i,rx+5-i,h+6+i,0xffa13c26);
            g.fill(rx+6+i,h+5+i,rx+11,h+6+i,0xffa13c26);
        }
        g.pose().popPose();
    }
}
