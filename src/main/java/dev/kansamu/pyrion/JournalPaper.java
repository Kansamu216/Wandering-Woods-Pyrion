package dev.kansamu.pyrion;

import net.minecraft.client.gui.GuiGraphics;

/** A laid notebook. One unit is one GUI pixel, including the sewing thread. */
final class JournalPaper {
    private static final int RULE=0xffdfd4ab, FAINT=0xffecdbb0, BLANK=0xffe8dcb3;
    private static final int LEAF=0xffffedbf, STRAW=0xffefd09a, LIP=0xffd8a56e;
    private static final int[][] FIBRES={
        {32,16,4},{67,37,2},{11,62,6},{83,91,3},{41,134,3},{13,163,4},{71,183,2},
        {91,207,4},{48,228,6},{17,255,4},{114,9,3},{106,70,3},{133,44,5},{148,100,2},
        {112,140,5},{159,169,3},{131,187,4},{95,239,2},{166,249,3},{73,115,6},{28,83,3}
    };
    static void fibres(GuiGraphics g,int l,int t,int r,int b,boolean right){
        for(int[] f:FIBRES){
            int x=l+f[0]*(r-l-8)/170,y=t+f[1]*(b-t-4)/256,w=f[2];
            if(right){x=r-(x-l)-w;y=b-(y-t)-2;}
            g.fill(x,y,x+w,y+1,0x13bc7d45);
            if(w>3){
                g.fill(x+2,y+1,x+w+1,y+2,0x38fffbe5);
                g.fill(x-1,y+1,x+1,y+2,0x12bd864c);
            }
        }
    }
    // A flat sewn centre. Keep all holes outside the page and recipe hit boxes.
    private static void thread(GuiGraphics g,int c,int y) {
        int hole=0xff94552f, cord=0xffb17141, warm=0xffe5a968;
        for(int d:new int[]{-4,4}){
            g.fill(c+d-1,y-1,c+d+1,y+2,0xffd3a065);
            g.fill(c+d-1,y,c+d+1,y+2,hole);
        }
        g.fill(c-4,y-1,c+4,y+1,cord);
        g.fill(c-3,y-1,c+3,y,warm);
        g.fill(c-1,y-1,c+1,y,0xffffdb90);
    }
    static void binding(GuiGraphics g,int l,int t,int mid,int r,int b) {
        // Leaves under the fore-edge, laid in the space inside the wooden cover.
        for(int side=0;side<2;side++){
            int u=side==0?l:mid+1, v=side==0?mid-1:r;
            int x=side==0?l-1:r;
            g.fill(x,t+1,x+1,b,LIP);
            g.fill(u+1,b,v-1,b+1,LIP);
            g.fill(u+2,b+1,v-2,b+2,LEAF);
            g.fill(u+4,b+2,v-3,b+3,0xffe0ad75);
            g.fill(u+6,b+3,v-5,b+4,0xffffe4ac);
            g.fill(u+1,b-1,v-1,b,0xfffff3d1);
            g.fill(u,t,v,t+1,0xffe8bd87);
            g.fill(u,t+1,v,t+2,0xfffff2cd);
            fibres(g,u+3,t+2,v-4,b-2,side==1);
        }
        g.fill(r+1,t+4,r+2,b+1,0xffffe6ab);
        g.fill(r+2,t+6,r+3,b,0xffdea873);
        g.fill(r+3,t+8,r+4,b-2,LEAF);
        g.fill(l,t+1,l+1,b-2,0xfffff3d3);
        g.fill(r-1,t+1,r,b-2,0xfffff3d3);
        // A single muted madder margin belongs only to the handwritten side.
        g.fill(l+6,t+4,l+7,b-4,0xffe8b287);
        g.fill(mid-3,t,mid+3,b,0xfff7daa4);
        g.fill(mid-1,t,mid+1,b+2,0xffcb915b);
        g.fill(mid+1,t+1,mid+2,b,STRAW);
        for(int i=0;i<3;i++){
            int y=t+20+i*(b-t-43)/2;
            thread(g,mid,y);
            thread(g,mid,y+6);
        }
    }
    static void row(GuiGraphics g,int x,int r,int y,boolean blank) {
        g.fill(x,y,x+1,y+1,FAINT);
        g.fill(x+1,y,r-2,y+1,blank?BLANK:RULE);
        g.fill(r-2,y,r-1,y+1,FAINT);
    }
    static void ledger(GuiGraphics g,int x,int r,int y) {
        g.fill(x+19,y,r-6,y+1,0xffe8dbb6);
    }
}
