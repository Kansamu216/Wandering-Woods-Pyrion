package dev.kansamu.pyrion;
import net.minecraft.client.Minecraft;
import net.minecraft.Util;
final class JournalMotion {
 static boolean enabled(){return Minecraft.getInstance().options.screenEffectScale().get()>.01;}
 static long now(){return Util.getMillis();}
 static float curve(float t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
 private boolean target;
 private long started=-1000;
 private float from;
 float hover(boolean to){
   long time=now();float f=curve((time-started)/(target?144f:176f));
   float here=from+((target?1:0)-from)*f;
   if(to!=target){from=here;started=time;target=to;}
   return enabled()?here:to?1:0;
 }
 static int blend(int a,int b,float t){
   int color=0xff000000;
   for(int i=0;i<24;i+=8)color|=Math.round(((a>>i)&255)*(1-t)+((b>>i)&255)*t)<<i;
   return color;
 }
}
