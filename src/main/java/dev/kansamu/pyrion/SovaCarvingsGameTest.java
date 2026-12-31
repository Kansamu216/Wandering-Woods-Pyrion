package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SovaCarvingsGameTest {
    @GameTest(template = "tree_test")
    public static void iceSilhouettes(GameTestHelper test) {
        var fluke = SovaCarvings.plan();
        var centre = new BlockPos(SovaCarvings.X, 80, SovaCarvings.Z);
        var chunk = new ChunkPos(centre);
        for (var p : fluke.keySet()) test.assertTrue(new ChunkPos(centre.offset(p)).equals(chunk), "Split fluke");
        int min=0,max=0,peak=0;
        for(int x=-2500;x<-1430;x+=3) for(int z=1700;z<2760;z+=3) {
            double river=Horizons.iceDistance(x,z);
            int h=(int)SovaDragon.height(x,z,river);
            if(h==0) continue;
            test.assertTrue(h<=311 && river>68 && RegionMap.at(x,z)==RegionMap.Region.SOVA
                    && !HorizonFringe.protectedSite(x,z) && !ArenaBoundary.contains(new BlockPos(x,h,z)),
                    "Clipping at "+x+" "+z);
            if(h<145) continue;
            int a=(int)(.8*(x-SovaDragon.X)-.6*(z-SovaDragon.Z));
            min=Math.min(a,min);
            max=Math.max(a,max);
            peak=Math.max(peak,h);
        }
        System.out.println("SOVA ridge span="+(max-min)+" peak="+peak);
        test.assertTrue(max-min>=1000 && peak>=275, "Missing summit or flank");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void westernWing(GameTestHelper test) {
        int shoulder=0, tip=0, lifted=0;
        int count=0, runs=0, high=0, lastZ=0,firstZ=9999;
        for(int a=-130;a<=-103;a++) for(int b=118;b<=165;b++) {
            var chunk=new ChunkPos(a,b);
            var data=SovaRemains.runs(chunk);
            if(data==null) continue;
            int previous=-1;
            for(int run:data) {
                int start=run>>>16, length=(run>>>8)&255;
                int column=start/SovaRemains.STRIDE;
                int x=chunk.getBlockX(column&15),z=chunk.getBlockZ(column>>4);
                int top=SovaRemains.LOW+start%SovaRemains.STRIDE+length-1;
                if (start<=previous || length==0 || top>SovaRemains.HIGH ||
                        HorizonFringe.protectedSite(x,z) || Horizons.iceDistance(x,z)<62 ||
                        RegionMap.at(x,z)!=RegionMap.Region.SOVA || ArenaBoundary.contains(new BlockPos(x,top,z))) {
                    test.fail("Invalid remains at "+x+" "+top+" "+z);
                    return;
                }
                previous=start+length-1;
                runs++;
                if ((run&255)==SovaRemains.BED) {
                    int rock=(int)SovaDragon.height(x,z,Horizons.iceDistance(x,z));
                    test.assertTrue(top<=Math.max(85,rock)+12, "Vertical wall below wing");
                    continue;
                }
                if (z>=2220 && z<=2330 || z>=2450 && z<=2530) {
                    int slope=(int)SovaDragon.height(x,z,Horizons.iceDistance(x,z));
                    if (z>=2450 && top>220 && top>slope+18) lifted++;
                    if (top<=slope-5) {
                        if (z<=2330) shoulder+=length;
                        else tip+=length;
                    }
                }
                count+=length;
                if(z>=2170 && x<-1820) {
                    high=Math.max(high,top);
                    lastZ=Math.max(lastZ,z);
                    firstZ=Math.min(firstZ,z);
                }
            }
        }
        System.out.println("SOVA wing extent="+(lastZ-firstZ)+" summit="+high+" runs="+runs+" volume="+count);
        System.out.println("SOVA covered shoulder="+shoulder+" tip="+tip);
        test.assertTrue(lifted>=300, "Missing exposed edge above the valley");
        test.assertTrue(shoulder>1000 && tip>500, "Wing must pass beneath the drifts");
        test.assertTrue(lastZ-firstZ>=420 && high>=298 && runs<500000,"Missing wing or excessive run storage");
        test.succeed();
    }
}
