package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;

// Coordinates are in each 160 x 72 field drawing, before GUI scaling.
final class JournalGround {
    private static final int EDGE=0x136f4026, FOOT=0x24633b22;
    private static void row(GuiGraphics g,int y,int a,int b,int c,int d){
        if(b>a)g.fill(a,y,b,y+1,EDGE);
        if(c>b)g.fill(b,y,c,y+1,FOOT);
        if(d>c)g.fill(c,y,d,y+1,EDGE);
    }
    // A steep footprint only at the base of a round object. Keep the stepped corners clear.
    private static void foot(GuiGraphics g,int x,int y,int r){
        int a=x-r,b=x+r;
        row(g,y-1,a-3,a,b+1,b+3);
        row(g,y,a-4,a,b+2,b+5);
        row(g,y+1,a-2,a+2,b,b+4);
        g.fill(a+2,y+2,b+1,y+3,EDGE);
    }
    private static void sill(GuiGraphics g,int a,int b,int y){
        row(g,y,a,a+1,b,b+3);
        row(g,y+1,a+1,a+4,b-1,b+5);
        g.fill(a+5,y+2,b+2,y+3,EDGE);
    }
    // The same projection for the two blocks of ore, log and stack of planks.
    private static void block(GuiGraphics g,int x,int y,int left,int right){
        for(int k=-left;k<=right;k++){
            int u=x+2*k,v=y-Math.abs(k);
            g.fill(u,v,u+2,v+2,FOOT);
            g.fill(u,v+2,u+2,v+4,EDGE);
        }
    }
    private static void ore(GuiGraphics g){
        // Low edge of the split rock merges into the cluster, never double-printing the two.
        for(int i=0;i<10;i++){
            int a=7+i*2+(i>=9?1:0);
            row(g,36+i,a-1,a+1,a+5,a+6);
        }
        row(g,46,26,28,60,62);
        row(g,47,28,30,61,64);
        row(g,48,30,32,62,66);
        row(g,49,32,34,63,67);
        row(g,50,34,36,63,68);
        row(g,51,36,38,62,67);
        row(g,52,38,40,61,66);
        row(g,53,40,46,59,64);
        row(g,54,46,49,57,62);
        g.fill(50,55,59,56,EDGE);
    }
    static void panel(GuiGraphics g,int n,int x,int y,int w,int h){
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(w/160f,h/72f,1);
        switch(n){
            case 0 -> {sill(g,5,53,57);foot(g,109,45,6);foot(g,139,47,10);}
            case 1 -> foot(g,140,60,7);
            case 2 -> {
                for(int k=-8;k<=0;k++){
                    int u=26+2*k,v=55+k;
                    g.fill(u,v,u+2,v+2,FOOT);g.fill(u,v+2,u+2,v+3,EDGE);
                }
                for(int k=1;k<=15;k++){
                    int u=26+2*k,v=55-k;
                    g.fill(u,v,u+2,v+2,FOOT);g.fill(u,v+2,u+2,v+4,EDGE);
                }
                foot(g,78,46,8);foot(g,136,48,8);
            }
            case 3 -> {foot(g,23,51,4);foot(g,43,51,5);block(g,87,55,8,8);foot(g,132,51,8);}
            case 4 -> {foot(g,93,42,7);foot(g,138,52,5);}
            case 5 -> foot(g,126,52,9);
            case 6 -> {sill(g,10,50,48);foot(g,79,54,5);foot(g,124,47,12);}
            case 7 -> {foot(g,39,66,12);foot(g,135,43,7);}
            case 8 -> sill(g,92,148,64);
            case 9 -> {block(g,23,47,8,7);foot(g,77,56,16);foot(g,136,48,15);}
            case 10 -> {row(g,52,11,17,29,34);row(g,53,12,18,29,34);g.fill(16,54,32,55,EDGE);sill(g,69,109,47);foot(g,137,42,5);}
            case 11 -> {foot(g,21,55,13);foot(g,78,55,4);foot(g,124,55,4);}
            case 12 -> block(g,127,44,8,7);
            case 15 -> foot(g,124,66,10);
            case 16 -> {foot(g,36,61,16);foot(g,90,51,5);foot(g,136,55,8);}
            case 17 -> {foot(g,24,47,5);foot(g,77,41,7);}
            case 18 -> foot(g,133,51,15);
            case 19 -> {sill(g,72,104,49);foot(g,132,51,7);}
            case 20 -> {foot(g,35,67,10);foot(g,117,52,5);}
            case 21 -> {foot(g,34,57,17);foot(g,136,50,12);}
            case 22 -> ore(g);
            // Hanging fruit and shoreline silhouettes are observations in situ.
            default -> {}
        }
        g.pose().popPose();
    }
    static void loose(GuiGraphics g,String id,int x,int y){
        g.pose().pushPose();g.pose().translate(x,y,0);
        switch(id){
            case "amber","trail_ruins" -> block(g,24,47,10,10);
            case "cache" -> block(g,24,44,9,9);
            case "golem" -> foot(g,24,45,11);
            case "trail_trees" -> foot(g,24,45,15);
            case "trail_stone" -> foot(g,9,45,5);
            case "trail_elan" -> foot(g,14,42,8);
            case "trail_sova" -> foot(g,23,42,9);
            case "trail_canyon" -> foot(g,20,42,10);
            case "trail_lossa" -> foot(g,24,42,8);
            default -> {}
        }
        g.pose().popPose();
    }
    static void plate(GuiGraphics g,JournalArt.Plate plate,int x,int y,int size,float ink){
        if(ink<=0)return;
        int scale=size/32;
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(scale,scale,1);
        switch(plate){
            case TREE -> {row(g,31,4,7,25,29);row(g,32,5,9,24,29);g.fill(9,33,26,34,EDGE);}
            case WHEEL -> {row(g,31,7,11,21,26);row(g,32,9,12,22,25);g.fill(13,33,22,34,EDGE);}
            default -> {}
        }
        g.pose().popPose();
    }
}
