package dev.kansamu.pyrion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.world.item.ItemStack;
import java.util.Map;
import java.util.WeakHashMap;

final class JournalImprint {
    private static final int INK=0x1c6a4022;
    private static final Map<SpriteContents,int[]> edges=new WeakHashMap<>();
    private static int[] rim(SpriteContents s){
        int[] rows=new int[17];
        for(int y=0;y<16;y++)for(int x=0;x<16;x++)
            if(!s.isTransparent(0,x,y))rows[y]|=1<<x;
        for(int i=16;i>0;i--)rows[i]=(rows[i-1]<<1)&~rows[i];
        rows[0]=0;
        return rows;
    }
    static void draw(GuiGraphics g,ItemStack stack,int x,int y){
        var mc=Minecraft.getInstance();
        var model=mc.getItemRenderer().getModel(stack,mc.level,mc.player,0);
        var sprite=model.getParticleIcon().contents();
        if(model.isGui3d()||sprite.width()!=16||sprite.height()!=16){
            g.fill(x+6,y+15,x+13,y+16,0x186a4022);
            return;
        }
        int[] a=edges.computeIfAbsent(sprite,JournalImprint::rim);
        for(int j=1;j<=16;j++){
            int bits=a[j];
            while(bits!=0){
                int start=Integer.numberOfTrailingZeros(bits),end=start+Integer.numberOfTrailingZeros(~(bits>>>start));
                g.fill(x+start,y+j,x+end,y+j+1,INK);
                bits&=-1<<end;
            }
        }
    }
}
