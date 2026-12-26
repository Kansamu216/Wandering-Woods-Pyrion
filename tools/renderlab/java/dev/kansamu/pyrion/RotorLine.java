package dev.kansamu.pyrion;

import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

final class RotorLine {
    private final BlockPos[] bearings=new BlockPos[6];
    private final float[] angles=new float[bearings.length];
    private final int[] changed=new int[bearings.length];
    private int age;
    private volatile int running;
    void build(ServerLevel world) {
        for(int i=0;i<bearings.length;i++) {
            BlockPos pos=new BlockPos(20+i*6,-55,21);
            bearings[i]=pos;
            for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++)
                world.setBlockAndUpdate(pos.offset(x,-4,z),Blocks.DEEPSLATE_TILES.defaultBlockState());
            for(int y=1;y<=3;y++) world.setBlockAndUpdate(pos.below(y),Blocks.POLISHED_ANDESITE.defaultBlockState());
            world.setBlockAndUpdate(pos,MillScene.machine("mechanical_bearing").setValue(BlockStateProperties.FACING,Direction.SOUTH));
            var hub=pos.south();
            for(int x=-2;x<=2;x++) world.setBlockAndUpdate(hub.offset(x,0,0),
                    (x==-2 ? Blocks.OCHRE_FROGLIGHT : x==2 ? Blocks.EXPOSED_COPPER : Blocks.STRIPPED_SPRUCE_LOG).defaultBlockState());
            world.addFreshEntity(new SuperGlueEntity(world,SuperGlueEntity.span(hub.west(2),hub.east(2))));
            world.setBlockAndUpdate(pos.north(),MillScene.machine("creative_motor").setValue(BlockStateProperties.FACING,Direction.SOUTH));
        }
    }
    void tick(ServerLevel world) {
        age++;
        int count=0;
        for (int i=0;i<bearings.length;i++) {
            if (!(world.getBlockEntity(bearings[i]) instanceof MechanicalBearingBlockEntity b)) continue;
            if (!b.isRunning() && age==40+i*2 && b.getSpeed()!=0) b.assemble();
            var rotor=b.getMovedContraption();
            if (rotor==null || !rotor.isAlive() || rotor.getContraption().getBlocks().size()!=5) continue;
            float angle=rotor.getAngle(1);
            if(angle!=angles[i]) changed[i]=age;
            angles[i]=angle;
            if (changed[i]>0 && age-changed[i]<3 && b.getSpeed()!=0) count++;
        }
        running=count;
        if(age%100==0) System.out.println("[ROTORS] moving="+count);
    }
    String audit(Level level) {
        if(running!=bearings.length) return null;
        var seen=level.getEntitiesOfClass(ControlledContraptionEntity.class,new AABB(16,-60,16,53,-48,26));
        return seen.size()==bearings.length ? "moving="+seen.size()+" movingBlocks="+(5*seen.size()) : null;
    }
}
