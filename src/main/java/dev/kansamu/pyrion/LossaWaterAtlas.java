package dev.kansamu.pyrion;

import com.mojang.blaze3d.platform.NativeImage;
import dev.kansamu.fx.FxBatch;
import dev.kansamu.fx.FxFields;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Four scrolling bands for the Iris path. The bright lip and the body share one texture sample. */
final class LossaWaterAtlas {
    static final ResourceLocation TEXTURE = Pyrion.id("dynamic/lossa_wave");
    private static final int SIDE = 128;
    private static final int TILE = 96, SIZE = 8*TILE;
    static final int HEIGHT = SIZE+SIDE;
    static final double PERIOD = (double)SIDE/SIZE;
    private static final int RING = 8, SWEEP = 40;

    private LossaWaterAtlas() {}

    static void reload() {
        var pixels = new NativeImage(SIZE, HEIGHT, true);
        for (int u = 0; u < SIZE; u++) {
            double a = u * Math.TAU / SIDE;
            int lip = (int)Math.round(4 + 1.8*Math.sin(5*a) + 1.2*Math.cos(11*a));
            int thread = (int)Math.round(17 + 5*Math.cos(3*a) + 2*Math.sin(7*a));
            for (int y = 0; y < 32; y++) {
                // Lines wrap in U. Pair a continuous crest with broken, offset caustics.
                double v = y / 31.0;
                boolean glint = Math.abs(y-thread)<2 && Math.cos(8*a+.21*y)>.23;
                put(pixels,u,y, y<=lip ? 0xffffff : y<lip+4 ? 0x0c407a : glint ? 0xadffff : 0x4edbff,
                        y<lip+4 ? 1 : glint ? .94 : .65*(1-v));
                int edge = 7+(u%SIDE/5)%6;
                put(pixels,u,y+32, y<edge ? 0xffffff : y<edge+5 ? 0x0c2981 : 0x5dcfff,
                        y<edge+5 ? 1 : y==thread ? .91 : .83*(1-v*v));
                int channel = Math.abs(16-y);
                put(pixels,u,y+64, channel>11 ? 0xd3ffff : glint ? 0xb6fffc : 0x42d3ef,
                        channel>11 ? .91 : glint ? .74 : .32);
                put(pixels,u,y+96, y<=lip || glint ? 0xdcffff : 0x8ddcff,
                        y<=lip ? .9 : glint ? .62 : .48*(1-v));
            }
        }
        bakeFields(pixels);
        var texture = new DynamicTexture(pixels);
        texture.setFilter(false,false);
        Minecraft.getInstance().getTextureManager().register(TEXTURE,texture);
    }

    private static void bakeFields(NativeImage art) {
        // Local grids from tide_field. Rows 1..4 are hollow prints, 5..7 the receding fan.
        for (int y=0;y<TILE;y++) for (int x=0;x<TILE;x++) {
            double dx=x+.5-TILE/2, dz=y+.5-TILE/2;
            double a=Math.atan2(dx,dz), r=Math.hypot(dx,dz), d=40-r;
            double grain=.5+.5*Math.sin(1.1*x+.8*y+2*Math.cos(y*.63));
            if (d<0) continue;
            // The small warning rosette and the broad chevrons share the blade's true angle.
            for (int i=0;i<2;i++) {
                if (i==1 && Math.abs(a)>LossaSurf.HALF_SWEEP) continue;
                double k=a/Math.TAU*(i==0?4:12);
                double tick=Math.abs(k-Math.rint(k))*(i==0?10:17);
                double edge=i==0 ? d : Math.min(d,(LossaSurf.HALF_SWEEP-Math.abs(a))*r);
                double ink=edge<1.65 ? 1 : edge<2.9 ? -.94 : Math.abs(d-4)<.72 ? .68 :
                        tick<2.5 && Math.abs(d-8-tick)<1 ? 1 : Math.abs(d-12)+tick<1.45 ? .83 : .038;
                mark(art,i,x,y,ink);
            }
            double drift=1.05*Math.sin(a*6)+.6*Math.cos(a*13);
            for (int i=RING;i<SWEEP;i++) {
                double width=40*(1-(i-RING)/34.0);
                if (d>width) continue;
                double line=d-.49*width-drift*Math.min(1,.18*width);
                double foam=Math.abs(line)<1.23 ? 1 : line>1 && line<2.6 ? -.95 :
                        Math.abs(line+2.7)<.82 && grain>.33 ? .87 :
                        Math.abs(line-.9)<2.6 && grain>.36 ? .65 : d<1 ? .62 : .039;
                mark(art,i,x,y,foam);
            }
            if (a>0 || d>18) continue;
            for (int i=SWEEP;i<64;i++) {
                double length=(i-SWEEP+1)*1.94/24;
                if (-a>length) continue;
                double cut=2+12*(1+a/length)+1.5*grain;
                mark(art,i,x,y,d<1.9 || -a*r<1.35 ? 1 : d<3.1 ? -.95 : Math.abs(d-cut)<.77 ? .87 : d<cut ? .46 : .045);
            }
        }
        mark(art,2,0,0,1);
        for (int f=0;f<8;f++) {
            // Eight phases, 32x8 ribbon and 48x32 uprising channels.
            double beat=f*Math.TAU/8;
            for (int x=0;x<32;x++) for (int y=0;y<8;y++) {
                double u=(x+.5)/32, k=y-3.5-.78*Math.sin(8*u+beat);
                if (Math.abs(k)<Math.min(2.75,Math.min(u*9.6,(1-u)*14)))
                    mark(art,3,x,f*8+y,Math.abs(k-.4)<.98?1:k<-.5?-.97:.6+.22*Math.cos(beat-x*.82));
            }
            for (int x=0;x<48;x++) for (int y=0;y<32;y++) {
                double a=(x+.5)*Math.TAU/48, v=(y+.5)/32;
                double flow=6*a-3.4*v-beat, gap=(.73+.16*Math.cos(flow)+.1*Math.sin(12*a+beat)-v)*32;
                double line=Math.sin(flow+.36*Math.sin(7*v-2*beat));
                double value=Math.abs(gap-1.2)<1 ? 1 : gap<0 ? 0 :
                        Math.abs(line)<.32 ? .98 : line<-.32 && line>-.72 ? -.82 : line>0 ? .42 : 0;
                mark(art,4+f/2,x+(f%2)*48,y,value);
            }
        }
    }

    private static void mark(NativeImage img, int cell, int x, int y, double strength) {
        int rgb=strength<0 ? 0x071f50 : strength>.7 ? 0xffffff : 0x5cb6ff;
        put(img,cell%8*TILE+x,SIDE+cell/8*TILE+y,rgb,Math.abs(strength));
    }

    /** Consume the actual FxFields paths, prism faces and plane parameters. Iris owns UV1/UV2. */
    static void emit(FxFields fields,FxBatch batch) {
        fields.flush((p,u,v,paint)->{
            int param=paint.shaderId()>>4;
            double ticks=paint.clock()/128.0;
            double power=(paint.argb()>>>24)/255.0;
            int cell;
            float x,y;
            switch (paint.material()) {
                case STAR -> {
                    cell=2;
                    x=y=.5f;
                    power*=param==3?.93:param==1?.62:.72;
                }
                case COLUMN -> {
                    int frame=Math.floorMod((int)Math.floor(ticks*.4),8);
                    cell=4+frame/2;
                    x=(frame%2)*48+.5f+47*u;
                    y=.5f+31*v;
                    power*=5.2*(1-.67*paint.erosion()/32767.0);
                }
                case RIBBON -> {
                    cell=3;
                    x=.5f+31*u;
                    y=Math.floorMod((int)Math.floor(ticks*.46),8)*8+.5f+7*v;
                    power*=1-paint.erosion()/32767.0;
                }
                case DISC, SECTOR, FOAM, SWEEP -> {
                    cell=switch (paint.material()) {
                        case DISC -> 0;
                        case SECTOR -> 1;
                        case FOAM -> RING+Math.clamp(Math.round(34f*paint.phase()/32767),0,31);
                        default -> SWEEP+Math.clamp(Math.round((paint.erosion()>>7)*Math.TAU/255*24/1.94)-1,0,23);
                    };
                    float scale=40*64f/param;
                    x=TILE*.5f+Math.clamp(u*scale,-47.5f,47.5f);
                    y=TILE*.5f+Math.clamp(v*scale,-47.5f,47.5f);
                    power*=1-.54*(paint.erosion()&127)/127;
                }
                default -> throw new IllegalStateException("Unsupported water material "+paint.material());
            }
            int rgb=paint.argb()&0xffffff;
            int pearl=(rgb>>>1&0x7f7f7f)+0x808080;
            int alpha=(int)Math.round(255*Math.min(1,power*2.25));
            batch.surface((float)p.x(),(float)p.y(),(float)p.z(),(cell%8*TILE+x)/SIZE,(SIDE+cell/8*TILE+y)/HEIGHT,
                    alpha<<24 | pearl);
        });
    }

    private static void put(NativeImage image, int x, int y, int rgb, double opacity) {
        image.setPixelRGBA(x,y,(int)Math.round(255*opacity)<<24 | (rgb&255)<<16 | (rgb&0xff00) | rgb>>16);
    }
}
