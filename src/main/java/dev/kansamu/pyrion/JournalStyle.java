package dev.kansamu.pyrion;
import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.systems.RenderSystem;
final class JournalStyle {
    static final int ACC = 0xff762c17, INK = 0xff4b291e, EMPH = 0xff913415, PAPER = 0xffffe9b6;
    static final int TOP = 0xffffda99, TEXT = 0xff472720, SEL = 0xff923e22, SELINK = 0xfffff4cb;
    static final int HOVER = 0xff6c2e1a, FLAG = 0xffffdb88, SUB = TOP, NIGHT = 0xfff6c587;
    static final int GOLD = ACC, PALE = TEXT;
 static void lozenge(GuiGraphics g,int x,int y,int s,int c){
  for(int i=-s;i<=s;i++){int q=s-Math.abs(i);g.fill(x-q,y+i,x+q+1,y+i+1,c);}
 }
 static void cut(GuiGraphics g,int x,int y,int w,int h,int d,int c){
  g.fill(x,y+d,x+w,y+h-d,c);
  for(int i=0;i<d;i++){int b=d-i;g.fill(x+b,y+i,x+w-b,y+i+1,c);g.fill(x+b,y+h-1-i,x+w-b,y+h-i,c);}
 }
 static void page(GuiGraphics g,int x,int y,int w,int h,boolean split){
  timber(g,x,y,w,h);
  int e=x+w-9,b=y+h-9,m=x+w/2;
  g.fill(x+9,y+25,e-3,b-3,0xfff7e8c9);
  RenderSystem.enableBlend();
  g.blit(Pyrion.id("textures/gui/field_journal.png"),x+9,y+25,w-21,h-37,171f,20f,126,139,320,180);
  g.fill(x+9,y+25,e-3,b-3,(JournalStyle.PAPER&0xffffff)|0xc9000000);

  if(split){
   g.fill(x+9,y+25,m-1,b-3,NIGHT);

   JournalStyle.binding(g,m,y+25,b-y-28);
  }
 }
 static final int BARK=0xff633723, DEEP=0xff893f21, END=0xffa7572e,
  WOOD=0xffca7339, SAWN=0xffe9974d, EDGE=0xffffbf69, MILK=0xffffefbb;
 // Corners follow the bevel on the long edges. Digits index the maple ramp.
 static final String[] MITRE={
    ".....1111111","...116666666","..1765555555",".17655555555",
    ".16554444444","165544443333","165544332222","16554332....",
    "1654322.....","165432......","165432......","165432......"};
 static final int[][] MAPLE={
   {0,BARK,END,0xffcf7436,0xffe38b44,0xfff8a952,0xffffcf7a,0xffffe096},
   {0,BARK,END,0xffbd632e,0xffdb7b36,0xffe98c41,0xffed974a,EDGE},
   {0,BARK,0xffac5a2e,0xffc76b35,0xffd27332,0xffbc602d,DEEP,WOOD},
   {0,BARK,0xffa8582f,0xffbc602e,0xffc76932,0xffac5226,DEEP,WOOD}};
 static void timber(GuiGraphics g,int x,int y,int w,int h){
   int b=x+w,t=y+h;
   JournalStyle.cut(g,x+4,y+4,w-8,h-8,3,JournalStyle.TOP);
   for(int i=0;i<4;i++){
     boolean right=(i&1)>0, low=i>=2;
     int[] ramp=MAPLE[i];
     for(int v=0;v<12;v++){
       String line=MITRE[v];int py=low?t-1-v:y+v;
       for(int j=0;j<12;){
         int k=j;char c=line.charAt(j++);while(j<12&&line.charAt(j)==c&&(k>=v)==(j>=v))j++;
         if(c!='.') g.fill(right?b-j:x+k,py,right?b-k:x+j,py+1,MAPLE[k>=v?(low?2:0):(right?1:0)][c-'0']);
       }
       if(v<7&&!right)g.fill(x+12,py,b-12,py+1,ramp[line.charAt(11)-'0']);
       if(v<6&&!low){
          int u=right?b-v-1:x+v;
          g.fill(u,y+12,u+1,t-12,ramp[MITRE[11].charAt(v)-'0']);
       }
     }
   }
   // Tapered patches of end grain stay entirely within the rails.
   int honey=0xffed984a, amber=0xffffb55b;
   for(int i:new int[]{x+w/7,b-w/4}){
     g.fill(i-9,y+3,i+11,y+4,honey);g.fill(i-2,y+2,i+6,y+3,honey);
     g.fill(i+5,y+3,i+14,y+4,amber);g.fill(i+10,y+2,i+22,y+3,amber);
   }
   int a=y+h/3;
   g.fill(x+3,a-11,x+4,a+13,honey);g.fill(x+2,a-6,x+3,a+4,honey);
   g.fill(x+2,a+6,x+3,a+19,amber);
   int d=b-w/3;
   g.fill(d-14,t-5,d+8,t-4,0xffc96d32);g.fill(d-5,t-4,d+19,t-3,0xffcc6a32);
 }
 static void binding(GuiGraphics g,int m,int y,int h){
   g.fill(m-2,y,m+2,y+h,0xffd99a59);g.fill(m-1,y,m+1,y+h,0xffae6035);
   for(int k:new int[]{y+17,y+h-23}){
     for(int u:new int[]{m-5,m+2})JournalStyle.cut(g,u,k,3,6,1,DEEP);
     JournalStyle.cut(g,m-6,k+1,12,4,1,BARK);
     g.fill(m-5,k+2,m+5,k+4,0xffcb6f37);g.fill(m-4,k+2,m+3,k+3,EDGE);
     g.fill(m-2,k+2,m+1,k+3,MILK);
   }
 }
 static void tab(GuiGraphics g,int x,int y,int w,int h,boolean active,float amount,boolean unseen){
    int paper=active?JournalMotion.blend(JournalStyle.SEL,JournalStyle.HOVER,amount):JournalMotion.blend(JournalStyle.TOP,MILK,amount);
    JournalStyle.cut(g,x,y,w,h,3,BARK);
    JournalStyle.cut(g,x+1,y+1,w-2,h-2,2,active?DEEP:0xffca8645);
    JournalStyle.cut(g,x+1,y+1,w-2,h-4,2,paper);
    if(unseen)for(int r=0;r<4;r++)g.fill(x+w-7+r,y+2+r,x+w-3,y+3+r,active?JournalStyle.FLAG:JournalStyle.ACC);
 }
 static void pocket(GuiGraphics g,int x,int y,boolean out){
   JournalStyle.cut(g,x-1,y-1,18,18,1,out?0xff904421:0xffb06b37);
   g.fill(x,y,x+16,y+16,out?0xffffc064:0xffe8ab65);
   g.fill(x+1,y+1,x+16,y+16,out?0xffffeebc:0xffffdb99);
 }
}
