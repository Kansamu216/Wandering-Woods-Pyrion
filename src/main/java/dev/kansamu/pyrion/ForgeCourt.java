package dev.kansamu.pyrion;

import net.minecraft.world.level.block.Blocks;

/** Remains of a circular forging floor among the old buttress roots. Each chunk writes its own columns. */
final class ForgeCourt {
    static void place(UndergroveFeature.Slice slice) {
        var center = CrownStone.FLOOR_CENTER;
        if (Math.abs(slice.chunk.getMiddleBlockX()-center.getX())>34 || Math.abs(slice.chunk.getMiddleBlockZ()-center.getZ())>34) return;
        int floor = center.getY()-1;
        for (int i=0; i<256; i++) {
            int x=slice.chunk.getBlockX(i&15), z=slice.chunk.getBlockZ(i>>4);
            int dx=x-center.getX(), dz=z-center.getZ();
            double r=Math.hypot(dx,dz), a=Math.atan2(dx,dz);
            if (r > 24 + 1.3*Math.sin(5*a) + Math.cos(9*a)) continue;
            long hash=RootWalk.siteKey(slice.world.getSeed(),x,z);
            int base = slice.column(x,z).floor();
            for (int y=Math.min(base,floor)-1;y<floor;y++) slice.set(x,y,z,Pyrion.CREEKSTONE.get().defaultBlockState());
            for (int y=floor+1;y<=Math.max(floor+10,base+2);y++) slice.set(x,y,z,Blocks.CAVE_AIR.defaultBlockState());
            boolean spoke = Math.abs(Math.sin(a*4))*r < 1.55 && r>6;
            boolean rim = Math.abs(r-18)<.62 || Math.abs(r-6)<.53;
            boolean worn = (hash&15)<3;
            var tile = worn ? Blocks.MOSSY_STONE_BRICKS : Pyrion.DUSK_SLATE.get();
            if (r>20 && !spoke) tile = worn ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSS_BLOCK;
            if ((rim || spoke) && !worn) tile = Blocks.WAXED_EXPOSED_CUT_COPPER;
            if (r < 2 || rim && spoke || Math.abs(r-12)<.6 && Math.abs(Math.cos(4*a))*r<2) tile=Pyrion.GLOW_AMBER.get();
            slice.set(x,floor,z,tile.defaultBlockState());
            if (x==CrownStone.FORGE.getX() && z==CrownStone.FORGE.getZ()) {
                slice.set(x,floor+1,z,Pyrion.FORGE_SEAL.get().defaultBlockState());
            }
            if (r>20 && r<23 && Math.abs(Math.cos(4*a))<.28) {
                int h=3+(int)Math.round(2.2*Math.cos(3*a))+(int)(hash & 1);
                for (int j=1;j<=h;j++) slice.set(x,floor+j,z,(j==2?Blocks.WAXED_CUT_COPPER:Pyrion.DUSK_SLATE.get()).defaultBlockState());
                slice.set(x,floor+h+1,z,(worn?Pyrion.GLOW_AMBER.get():Blocks.MOSS_BLOCK).defaultBlockState());
            }
        }
    }
}
