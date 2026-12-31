package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** The summit, saddle and western escarpment are one watershed. No structure or entity. */
final class SovaDragon {
    private SovaDragon() {}

    // The axis points downhill to the northeast. The surviving flank extends southwest.
    static final int X = -1710, Z = 1988;

    static double weight(double x, double z, double river) {
        if (x < -2490 || x > -1440 || z < 1710 || z > 2750 || river <= 68) return 0;
        return fade(river,68,129) * fade(RegionMap.outer(x,z),85,142) * SovaGlacier.interior((int)x,(int)z)
                * fade(x,-2490,-2410) * fade(-x,1440,1530) * fade(z,1710,1820) * fade(-z,-2750,-2660);
    }

    // A softer altitude field for the noise router. Keep both branches of the iceway intact.
    static double ridge(double x, double z, double land, double river, double rain, double detail) {
        double w=weight(x,z,river);
        if (w==0) return land;
        double a=.8*(x-X)-.6*(z-Z), b=.6*(x-X)+.8*(z-Z);
        double spine=b+42*Math.sin(a/94)-.16*Math.max(0,-a-215)+14*rain;
        double back=157-.65*Math.abs(spine)+22*Math.cos((a+55)/62);
        double brow=198-.45*Math.abs(a+14)-.88*Math.abs(b+7);
        double shelf=154-.25*Math.abs(a-107)-1.16*Math.abs(b-2);
        double flank=181-.39*Math.abs(a+700)-.56*Math.abs(b-61-.57*(a+700));
        double ridge=Math.max(Math.max(back,brow),Math.max(shelf,flank));
        double cut=19*detail+10*rain+6*Math.sin(.096*a+.07*b+detail);
        return land+w*Math.max(0,ridge+cut-land);
    }

    // Each facet is steeper on the lee side. Its height vanishes into the surrounding rock.
    private static double facet(double u, double v, double h, double front, double rear, double width) {
        return h-Math.max(u*front,-u*rear)-width*Math.abs(v);
    }

    // One flank descends east into the valley and south along the iceway.
    // Both the exposed wing and the moraine use this datum. Only the snow has deep drifts.
    static double flank(double x,double z) {
        double u=x+1960, v=z-2280;
        return 247-Math.max(.55*u,-1.17*u)-Math.max(.31*v,-.57*v)
                +6*Math.sin(v*.047+u*.029)+4*Math.cos(.072*u-.028*v);
    }

    static double height(int x, int z, double river) {
        double w=weight(x,z,river);
        if (w==0) return 0;
        double wind=ForestFloor.noise(0x6bdaL,x,z,35);
        double scar=ForestFloor.noise(0x82caL,x,z,10);
        double a=.8*(x-X)-.6*(z-Z)+8*wind+2*scar, b=.6*(x-X)+.8*(z-Z)+6*wind;
        double spine=b+42*Math.sin(a/94)-.16*Math.max(0,-a-215);
        double h=facet(a+20,b,222,.57,1.07,1.21);
        // Two unequal swept summits rise out of a common shoulder.
        h=Math.max(h,facet(a+111,b-36+.18*(a+111),304,.85,5.7,3.0));
        h=Math.max(h,facet(a+39,b+40+.28*(a+39),277,1.32,5.3,3.05));
        h=Math.max(h,facet(a-10,b-37+.27*a,213,.65,1.35,2.6));
        h=Math.max(h,facet(a-133,b-6,180,.36,.32,1.8)-Math.max(0,a-170)*2);
        // Unequal folds lead into a sunken pass. Only parts of the ridge break the snow.
        h=Math.max(h,facet(a+197,spine,209,.89,2.3,2.2));
        h=Math.max(h,facet(a+296,spine+14,226,.72,2.32,1.7));
        h=Math.max(h,facet(a+354,spine-6,193,.81,2.9,2.1));
        h=Math.max(h,facet(a+530,spine,212,.9,2.3,1.9));
        // Weathered strata fan out on just one side of the divide.
        double k=a+729;
        h=Math.max(h,facet(k,b-53-.68*k,286,.52,2.5,1.5));
        h=Math.max(h,facet(k+49,b-114-.25*k,249,.64,2.7,1.9));
        h=Math.max(h,facet(k+128,b-149+.19*k,205,.78,2.8,1.72));
        h=Math.max(h,facet(k+203,b-166+.38*k,215,1.3,2.7,1.87));
        if (x < -1560 && x > -2160 && z>2100) {
            double u=x+1960, v=z-2280;
            double drift=13*Math.sin(.055*v-.079*u+wind)+8*Math.sin(.095*v+.033*u);
            double bank=flank(x,z)+drift+5*wind;
            bank=Math.max(bank,facet(u+44,v+8+.52*u,282,1.02,1.98,1.38));
            bank=Math.max(bank,facet(u-34,v-152-.42*u,206,1.29,.57,1.81));
            // Ease into the original lake bench north of the divide.
            h=Math.max(h,bank*fade(z,2100,2210));
        }
        h+=11*wind+7*scar+3*ForestFloor.noise(0x8b6L,x,z,4);
        return w*Math.min(311,Math.max(0,h));
    }

    // Finish the sharp ridges before the usual snow, cedar and ground-cover passes.
    static int rock(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int ground, double river) {
        int top=(int)height(x,z,river);
        if (top<=ground || ground<63 || HorizonFringe.protectedSite(x,z)) return ground;
        double strata=ForestFloor.noise(0x785L,x,z,21);
        double chip=ForestFloor.noise(0x91bL,x,z,6);
        double a=.8*(x-X)-.6*(z-Z);
        double b=.6*(x-X)+.8*(z-Z);
        double fracture=ForestFloor.noise(0x485L,x,z,43);
        // Undercut only newly raised strata. Preserve a slanted cornice above the windward face.
        double lip=Math.max(a<0 && b>0 ? 294-1.19*(a+111) : 0,
                a<0 && b<0 ? 265-1.70*(a+39) : 0);
        double alcove=181-.29*a-9*chip;
        double recess=Math.min(Math.min(a+20,103-a),b-24+7*fracture);
        for(int y=ground+1;y<=top;y++) {
            if (y>196 && y<Math.min(lip-11+4*strata,top-9) && lip>208
                    && a>-124 && b<64 && b>-67 && top>232) {
                double depth=Math.min(y-196,lip-y-11);
                if (depth>Math.abs(b-(b>0?39:-39))*.72+5*chip) continue;
            }
            if (recess>0 && y<top-6 && top>alcove+12 && Math.abs(y-alcove)<Math.min(recess*.73,13+2*strata)) continue;
            pos.set(x,y,z);
            if (!world.ensureCanWrite(pos) || world.isOutsideBuildHeight(pos) || ArenaBoundary.contains(pos)) return y-1;
            var here=world.getBlockState(pos);
            if (!here.isAir() && !here.is(Blocks.SNOW)) return y-1;
            double bed=y+.48*x-.25*z+strata*10+chip*6+fracture*26;
            double seam=Math.abs(bed-45*Math.rint(bed/45));
            Block block=Pyrion.FROST_GNEISS.get();
            if ((strata+.24*chip>.46 && seam<11) || (recess>1 && Math.abs(y-alcove)<17)) block=Pyrion.SCALE_ICE.get();
            else if (seam<2.0 && strata+chip*.32>0) block=Pyrion.VEIN_ICE.get();
            else if (strata<-.39 && seam<8) block=Pyrion.BANDED_ICE.get();
            else if (top-y<2+3*chip && strata<.25) block=Blocks.SNOW_BLOCK;
            world.setBlock(pos,block.defaultBlockState(),Block.UPDATE_CLIENTS);
        }
        return top;
    }
}

