package dev.kansamu.pyrion;
import net.minecraft.client.gui.GuiGraphics;

/** A hand-pixelled meniscus and two eddies, all clipped to the measured volume. */
final class PyrionGauge {
 static final int INK=0xff342331, DARK=0xff7e1e39, BURG=0xffaa2340, RUBY=0xffd52e3c, EMBER=0xfff45330, FIRE=0xffff922f, LIGHT=0xffffdc78;
 static final int[] dye={DARK,BURG,RUBY,EMBER,FIRE,LIGHT};
 static final String[] POOL={
   "4555544444455444444554",
   "3444333334444443333344",
   "2333332233433333333333",
   "2222222223332222233332",
   "1222222233322222222222",
   "1122223333222222222211",
   "1112233322222112222111",
   "1112222222211122222111",
   "0111222211111222222211",
   "0011111111122222332211",
   "0111111122222233332211",
   "0111111222223333222110",
   "1111112222233222221100",
   "1111122222232222111100",
   "1111122222222211111100",
   "1111111222221111111110",
   "0111111111111000111111",
   "0011111111100000111111",
   "0000011111100000001110",
   "0000000111110000000000"};
 static final String[] RUN={
   "443333333444443333344433333344433333344",
   "333322233333322223333222233333222223333",
   "222222333222222222222222333222222233322",
   "122223322222111122222233322222111222221",
   "112222222111112222222222211122222222111",
   "111222211111222222221111111112222211111",
   "111111111122222221111111222222211111110",
   "011111111111111111100011111111111111000",
   "000011111100000011111111000000111000000"};
 static void drawBand(GuiGraphics g,int x,int y,int w,int h,int span,boolean vertical,long now){
    if(span<=0)return;
    int y0=vertical?y+h-span:y, width=vertical?w:span, depth=vertical?span:h;
    String[] map=vertical?POOL:RUN;
    int frame=(int)(now/130%24);
    int unit=vertical?2:1;
    for(int j=0;j<depth;j+=unit){
      int v=vertical?(j<8?j/2:4+(j-8)*16/Math.max(1,depth-8)):j*9/h;
      String row=map[v];
      int shift=vertical?0:(frame<12?frame/4:(23-frame)/4);
      if(vertical&&v>=4&&v<=14)shift=frame<6?0:frame<12?1:frame<18?0:-1;
      for(int i=0;i<width;i+=2){
         int col=Math.clamp((!vertical&&w>78?i*row.length()/w:i/2)+shift,0,row.length()-1);
         int c=dye[row.charAt(col)-'0'];
         g.fill(x+i,y0+j,x+Math.min(width,i+2),y0+Math.min(depth,j+unit),c);
      }
    }
    if(vertical){
      // Broken crests remain inside the two surface rows.
      int step=frame<12?frame/3:(23-frame)/3;
      if(depth>=4){
        g.fill(x+7+step,y0+2,x+12+step,y0+3,LIGHT);
        g.fill(x+26-step,y0,x+32-step,y0+1,LIGHT);
      }
      if(depth>=15)for(int i=0;i<3;i++){
         int t=(frame+i*8)%24;
         int rise=(depth-10)*(t*t+18*t)/966;
         int bx=x+(i==0?8:i==1?28:18)+(t>12?1:0);
         int by=y+h-5-rise;
         if(t<3||t>=22){g.fill(bx,by,bx+2,by+2,FIRE);continue;}
         g.fill(bx,by-1,bx+2,by,LIGHT);
         g.fill(bx-1,by,bx,by+2,FIRE);
         g.fill(bx+2,by,bx+3,by+2,EMBER);
         g.fill(bx,by+2,bx+2,by+3,EMBER);
      }
    } else {
       if(span>7)g.fill(x+2,y,x+6,y+1,LIGHT);
       if(span>17){
         int u=x+7+(frame*frame*(span-13)/576);
         g.fill(u,y+1,u+3,y+2,FIRE);
       }
       g.fill(x+span-1,y,x+span,y+h,FIRE);
    }
 }
 void draw(GuiGraphics g,int x,int y,int w,int h,int amount,int max){
    int r=x+w,b=y+h;boolean up=h>w;
    int len=up?h:w,span=amount<=0?0:amount>=max?len:Math.clamp(Math.round(len*(amount/(float)Math.max(max,1))),1,len-1);
    Folio.cut(g,x-2,y-2,w+4,h+4,2,0xffaa582f);
    Folio.cut(g,x-1,y-1,w+2,h+2,1,INK);
    g.fill(x,y,r,b,0xff312938);
    if(up){
      g.fill(x+2,y+2,r-2,b-2,0xff443444);
      g.fill(x+2,y+2,x+6,y+4,0xff614456);
      g.fill(x+2,y+4,x+4,y+7,0xff614456);
    }
    drawBand(g,x,y,w,h,span,up,JournalMotion.enabled() ? JournalMotion.now() : 0L);
    for(int i=1;i<8;i++){
       int tick=i*len/8,n=i==4?5:i%2==0?3:2;
       if(up){
         g.fill(r-n-1,b-tick,r,b-tick+1,INK);
         g.fill(r-n,b-tick-1,r,b-tick,0xffffd897);
       } else {
         g.fill(x+tick,b-(i==4?3:2),x+tick+1,b,0xfff7c28b);
       }
    }
 }
}
