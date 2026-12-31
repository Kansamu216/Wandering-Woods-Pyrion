package dev.kansamu.pyrion;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Exposed fragments on the lee side of Sova. The wing follows the moraine. */
final class SovaRemains {
    private static final byte BONE=1, SHELL=2, ICE=3, VEIN=4;
    static final byte BED=5;
    static final int LOW=68, HIGH=317, STRIDE=HIGH-LOW+1;

    // Compile once on the first visit. Each chunk retains only vertical runs, in column order.
    private static final class Range {
        static final Map<Long,int[]> RUNS = new SovaRemains().compile();
    }

    private final Map<Long,byte[]> parts=new HashMap<>();
    private Map<Long,int[]> compile() {
        wing();
        settleWing();
        liftedEdge();
        // Broken thumb above the shoulder.
        line(SHELL,-1954,216,2289,15,-1951,257,2280,13,-1937,278,2272,9,-1914,294,2271,4);
        line(BONE,-1946,241,2289,10,-1943,263,2282,9,-1932,279,2276,6,-1915,294,2272,3);
        line(BONE,-1922,289,2273,5,-1911,300,2267,1.9);
        horns();
        ribs();
        Map<Long,int[]> result=new HashMap<>();
        int[] scratch=new int[256*STRIDE];
        parts.forEach((key,data)->{
            int n=0;
            for (int i=0;i<data.length;) {
                if (data[i]==0) { i++; continue; }
                int start=i++, limit=(start/STRIDE+1)*STRIDE;
                while (i<limit && data[i]==data[start]) i++;
                scratch[n++]=(start<<16)|((i-start)<<8)|data[start];
            }
            if (n>0) result.put(key,Arrays.copyOf(scratch,n));
        });
        return Map.copyOf(result);
    }

    static int[] runs(ChunkPos chunk) {
        if (chunk.getMaxBlockX() < -2070 || chunk.getMinBlockX() > -1660
                || chunk.getMaxBlockZ() < 1900 || chunk.getMinBlockZ() > 2630) return null;
        return Range.RUNS.get(chunk.toLong());
    }

    static void place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        int[] runs=runs(chunk);
        if (runs==null) return;
        var terrain=world.getChunk(chunk.x,chunk.z);
        if (!terrain.getBlockEntitiesPos().isEmpty() ||
                terrain.getAllReferences().values().stream().anyMatch(starts -> !starts.isEmpty())) return;
        int last=-1, x=0,z=0,ground=0;
        double patina=0;
        for (int run:runs) {
            int start=run>>>16, column=start/STRIDE;
            if (last!=column) {
                last=column;
                x=chunk.getBlockX(column&15);
                z=chunk.getBlockZ(column>>4);
                ground=HorizonFringe.protectedSite(x,z) || RegionMap.at(x,z)!=RegionMap.Region.SOVA
                        ? HIGH : SovaUplands.ground(world,pos,x,z);
                patina=ForestFloor.noise(0x51cL,x,z,9);
            }
            int first=LOW+start%STRIDE, end=first+((run>>>8)&255);
            for (int y=Math.max(ground+1,first);y<end;y++) {
                pos.set(x,y,z);
                if (world.isOutsideBuildHeight(pos) || !world.ensureCanWrite(pos) || ArenaBoundary.contains(pos)) continue;
                var state=world.getBlockState(pos);
                if (!state.isAir() && !state.is(Blocks.SNOW)) continue;
                Block material=switch(run&255) {
                    case BED -> Pyrion.FROST_GNEISS.get();
                    case SHELL -> Pyrion.SCALE_ICE.get();
                    case ICE -> Pyrion.BANDED_ICE.get();
                    case VEIN -> Pyrion.VEIN_ICE.get();
                    default -> patina>.57 ? Blocks.DIORITE : Blocks.CALCITE;
                };
                world.setBlock(pos,material.defaultBlockState(),Block.UPDATE_CLIENTS);
            }
        }
    }

    private void stamp(byte mat,double x,double y,double z,double radius) {
        for(int i=(int)Math.ceil(x-radius);i<=x+radius;i++) {
            for(int k=(int)Math.ceil(z-radius);k<=z+radius;k++) {
                double dx=Math.abs(i-x), dz=Math.abs(k-z);
                double half=radius-Math.max(dx,dz)-.45*Math.min(dx,dz);
                if(half<0) continue;
                int lo=(int)Math.ceil(y-half),hi=(int)Math.floor(y+half);
                if(lo>hi) continue;
                if(lo<LOW || hi>HIGH) throw new IllegalStateException("Exposed ice outside build limits");
                byte[] data=parts.computeIfAbsent(ChunkPos.asLong(i>>4,k>>4), key -> new byte[256*STRIDE]);
                int offset=((k&15)*16+(i&15))*STRIDE;
                Arrays.fill(data,offset+lo-LOW,offset+hi-LOW+1,mat);
            }
        }
    }

    private record Point(double x,double y,double z,double r) {
        Point to(Point b,double t) {
            return new Point(x+t*(b.x-x),y+t*(b.y-y),z+t*(b.z-z),r+t*(b.r-r));
        }
    }

    private void line(byte mat,double... nodes) {
        Point from=null;
        for (int i=0;i<nodes.length;i+=4) {
            Point to=new Point(nodes[i],nodes[i+1],nodes[i+2],nodes[i+3]);
            if (from!=null) {
                int n=1+(int)(1.5*Math.max(Math.abs(to.x-from.x),Math.max(Math.abs(to.y-from.y),Math.abs(to.z-from.z))));
                for(int j=0;j<=n;j++) {
                    Point p=from.to(to,(double)j/n);
                    stamp(mat,p.x,p.y,p.z,p.r);
                }
            }
            from=to;
        }
    }

    // Build the wing in relief around Y=128, then project each column onto the flank.
    // Bedrock and snow close the gaps below it. Leave the horns and ribs in world space.
    private void settleWing() {
        parts.forEach((key,data)->{
            ChunkPos chunk=new ChunkPos(key);
            byte[] relief=new byte[STRIDE];
            for (int column=0;column<256;column++) {
                int start=column*STRIDE, last=STRIDE-1;
                while (last>=0 && data[start+last]==0) last--;
                if (last<0) continue;
                int x=chunk.getBlockX(column&15), z=chunk.getBlockZ(column>>4);
                double weather=ForestFloor.noise(0x3682L,x,z,14)*4+ForestFloor.noise(0x78aL,x,z,5)*2;
                int shift=(int)Math.round(SovaDragon.flank(x,z)+weather)-128;
                // Settle the low side of every plate onto the actual eroded slope.
                int rock=(int)SovaDragon.height(x,z,Horizons.iceDistance(x,z));
                int reliefLimit=data[start+last]==BONE ? 12 : 5;
                shift=Math.min(shift,Math.max(85,rock)+reliefLimit-LOW-last);
                System.arraycopy(data,start,relief,0,last+1);
                Arrays.fill(data,start,start+STRIDE,(byte)0);
                int top=last+shift;
                if (top>=STRIDE) throw new IllegalStateException("Wing above build height");
                for (int j=0;j<=top;j++) {
                    byte mat=j<shift ? 0 : relief[j-shift];
                    data[start+j]=mat==0 ? BED : mat;
                }
            }
        });
    }

    private static final Point WRIST=new Point(-1950,139,2280,12);
    private record Finger(Point root,Point joint,Point tipControl,Point end) {
        Finger(Point joint,Point end) { this(WRIST,joint,null,end); }
        Point at(double t) {
            Point start=root.to(joint,t);
            if (tipControl==null) return start.to(joint.to(end,t),t);
            Point mid=joint.to(tipControl,t);
            return start.to(mid,t).to(mid.to(tipControl.to(end,t),t),t);
        }
    }

    private void wing() {
        Finger[] fingers={
            new Finger(new Point(-1952,117,2194,16),new Point(-1890,104,2173,18)),
            new Finger(new Point(-1841,153,2247,9),new Point(-1778,117,2208,3)),
            new Finger(new Point(-1821,152,2311,8),new Point(-1781,117,2360,3)),
            new Finger(new Point(-1831,147,2404,7),new Point(-1736,126,2488,3)),
            new Finger(WRIST,new Point(-1918,171,2415,10),new Point(-1820,116,2510,7),new Point(-1870,99,2604,3))
        };
        for(int i=1;i<fingers.length;i++) panel(fingers[i-1],fingers[i],i);
        for(int i=0;i<fingers.length;i++) {
            Finger ray=fingers[i];
            // The penultimate finger snapped off, leaving no outlying segment.
            int end=i==3 ? 299 : 480;
            for(int k=0;k<=end;k++) {
                double t=k/480.0;
                Point p=ray.at(t);
                stamp(SHELL,p.x,p.y,p.z,p.r+.6);
            }
            // Expose a broken seam of pale bone above the ice.
            for(int k=0;k<=end;k++) {
                Point p=ray.at(k/480.0);
                stamp(BONE,p.x,p.y+1.1,p.z,p.r+.35);
                stamp(BONE,p.x+.78*p.r,p.y-1,p.z,.71*p.r);
                stamp(VEIN,p.x-.74*p.r,p.y+.8,p.z,.58*p.r);
                if (i==4 || i==0) stamp(BONE,p.x,p.y+.8*p.r,p.z,.62*p.r);
            }
        }
    }

    // The exposed edge grows from the buried knuckle on the valley side. These
    // three splinters end in air or snow, without a second support across the valley.
    private void liftedEdge() {
        Point knuckle=new Point(-1921,193,2368,12);
        Finger rim=new Finger(knuckle,new Point(-1909,243,2404,10),
                new Point(-1886,254,2465,5.5),new Point(-1878,256,2515,1.5));
        Finger middle=new Finger(knuckle,new Point(-1898,206,2394,6),
                new Point(-1878,194,2419,3.5),new Point(-1860,184,2441,1.7));
        Finger lower=new Finger(knuckle,new Point(-1894,182,2386,6),
                new Point(-1863,151,2398,4),new Point(-1844,129,2414,2));
        panel(middle,rim,5);
        panel(lower,middle,6);
        for (Finger ray:new Finger[]{lower,middle,rim}) {
            for (int k=0;k<=320;k++) {
                Point p=ray.at(k/320.0);
                // Thin internal struts disappear into the membrane before the torn hem.
                if (ray!=rim && p.r<3.5) {
                    stamp(ICE,p.x,p.y,p.z,p.r);
                    continue;
                }
                stamp(SHELL,p.x,p.y,p.z,p.r+.7);
                stamp(BONE,p.x+.48*p.r,p.y+.22*p.r,p.z,p.r*.86);
                stamp(VEIN,p.x-.55*p.r,p.y,p.z,p.r*.56);
            }
        }
    }

    // Uneven strips still attached to each spar, in (across, along) coordinates.
    // A single trailing edge for every strip keeps the torn ends connected to the wrist.
    private static final double[][] EDGES={
        {0,.86, .24,.68, .39,.27, .50,.41, .66,.30, .85,.64, 1,.73},
        {0,.74, .12,.65, .25,.52, .32,.61, .44,.23, .65,.43, .72,.67, .78,.43, 1,.83},
        {0,.82, .14,.79, .23,.54, .30,.68, .46,.41, .57,.49, .66,.19, .77,.37, .88,.38, 1,.45},
        {0,.42, .12,.46, .26,.24, .42,.36, .57,.58, .65,.35, .79,.61, .85,.49, 1,.67},
        {0,1, .14,.96, .23,.88, .32,.96, .43,.78, .51,.86, .60,.68, .76,.92, .82,.85, 1,.99},
        {0,.77, .14,.69, .29,.79, .39,.51, .56,.85, .63,.75, .78,.95, .91,.92, 1,1}
    };

    private void panel(Finger inner,Finger outer,int panel) {
        double[] edge=EDGES[panel-1];
        int knot=0;
        for(int k=0;k<=144;k++) {
            double u=k/144.0, arc=4*u*(1-u);
            while (u>edge[knot+2]) knot+=2;
            double f=(u-edge[knot])/(edge[knot+2]-edge[knot]);
            double limit=edge[knot+1]+f*(edge[knot+3]-edge[knot+1])
                    +arc*(.021*Math.sin(61*u+panel)+.013*Math.sin(113*u-panel));
            for(int j=0;j<=420*limit;j++) {
                double t=j/420.0;
                double slit=u+.18*t+.012*Math.sin(t*36);
                if (panel==4 && slit>.76 && slit<.91 && t>.17 && t<.36) continue;
                if (panel==3 && slit>.33 && slit<.44 && t>.23 && t<.54) continue;
                if (panel==2 && slit>.83 && slit<.92 && t>.24) continue;
                if (panel==5 && slit>.77 && slit<.88 && t>.46 && t<.68) continue;
                double fold=arc*t*(1-t);
                Point p=inner.at(t).to(outer.at(t),u);
                double x=p.x-10*fold,y=p.y-28*fold,z=p.z+9*fold;
                if (panel>=5) {
                    // The wind pulls the loose hem downhill. Keep both seams on their spars.
                    y-=arc*t*t*(panel==5 ? 10 : 7);
                    x+=arc*t*9;
                }
                byte mat=t>limit-.028 ? VEIN : (u<.08 || u>.91 ? ICE : SHELL);
                stamp(mat,x,y,z,2.35);
            }
        }
    }

    private void horns() {
        // A short split crown and one longer dark shard. Both disappear beneath the snow line.
        line(SHELL,-1719,157,2044,17,-1748,213,2052,16,-1802,255,2058,12,-1841,269,2046,7);
        line(BONE,-1726,184,2056,10,-1755,217,2061,9,-1803,257,2066,6,-1840,269,2051,4);
        line(VEIN,-1741,218,2055,5,-1790,255,2059,3,-1820,269,2055,2);
        line(BONE,-1835,268,2045,7,-1856,275,2031,2);
        line(SHELL,-1735,177,1961,16,-1770,233,1958,13,-1820,264,1932,6);
        line(BONE,-1746,199,1951,10,-1776,235,1950,9,-1817,267,1934,5,-1828,269,1930,2);
        line(BONE,-1811,262,1932,5,-1820,274,1928,1.8);
    }

    private void ribs() {
        line(BONE,-1955,144,2146,13,-1911,218,2168,10,-1878,221,2207,8,
                -1855,192,2225,7,-1847,102,2247,5);
        line(BONE,-1901,128,2148,12,-1869,191,2162,9,-1841,202,2176,7,-1810,184,2198,6,-1802,141,2205,3);
        line(BONE,-1854,126,2112,10,-1813,181,2125,8,-1783,194,2144,5,-1776,193,2150,1.8);
    }
}

