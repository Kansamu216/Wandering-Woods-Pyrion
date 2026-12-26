package dev.kansamu.pyrion;

import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.belt.transport.ItemHandlerBeltSegment;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Four terraces descending south. Each motor drives two adjacent belts through their pulleys. */
final class ConveyorLine {
    private static final int TIERS=4, BAYS=3, LENGTH=9, RPM=64, INTERVAL=14;
    private final BlockPos[] starts=new BlockPos[TIERS*BAYS*2];
    private final long[] lastDelivery=new long[starts.length];
    private long age, fed, collected;
    private record Progress(int powered, int delivering, long fed, long collected) {}
    private volatile Progress progress=new Progress(0,0,0,0);

    ConveyorLine() {
        for(int i=0;i<starts.length;i++) {
            int tier=i/(2*BAYS), bay=i/2%BAYS;
            starts[i]=new BlockPos(-14+bay*(LENGTH+1),-51-2*tier,16+3*tier+i%2);
        }
    }

    private static BlockState machine(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create",id))
                .orElseThrow().defaultBlockState();
    }

    private static void put(ServerLevel world,BlockPos pos,BlockState state) {
        if(!world.isEmptyBlock(pos) || !world.setBlockAndUpdate(pos,state))
            throw new IllegalStateException("Conveyor placement "+pos+" "+state);
    }

    private static int speed(int lane) {
        return (lane/2)%2==0 ? RPM : -RPM;
    }

    void build(ServerLevel world) {
        var shaft=machine("shaft").setValue(BlockStateProperties.AXIS,Direction.Axis.Z);
        var motor=machine("creative_motor").setValue(BlockStateProperties.FACING,Direction.SOUTH);
        for(int i=0;i<starts.length;i++) {
            var start=starts[i];
            var end=start.east(LENGTH-1);
            // Shared solid stops keep cargo on the belt even during a missed extraction.
            for(int x=-1;x<=LENGTH;x++) {
                var pos=start.east(x);
                if(x==-1 && i/2%BAYS!=0) continue;
                if(x==-1 || x==LENGTH) {
                    for(int y=-59;y<pos.getY()-1;y++)
                        put(world,new BlockPos(pos.getX(),y,pos.getZ()),Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                    put(world,pos,(i%2==0 ? Blocks.POLISHED_ANDESITE : Blocks.OCHRE_FROGLIGHT).defaultBlockState());
                }
                put(world,pos.below(),(i%2==0 ? Blocks.DEEPSLATE_BRICKS : Blocks.WAXED_CUT_COPPER).defaultBlockState());
            }
            put(world,start,shaft);
            put(world,end,shaft);
            if(!BeltConnectorItem.canConnect(world,start,end))
                throw new IllegalStateException("Cannot connect belt at "+start);
            BeltConnectorItem.createBelts(world,start,end);
            BeltBlock.initBelt(world,start);
            if(i%2==1) {
                var drive=starts[i-1].north();
                put(world,drive.below(),Blocks.POLISHED_ANDESITE.defaultBlockState());
                put(world,drive,motor);
                if(!(world.getBlockEntity(drive) instanceof CreativeMotorBlockEntity source))
                    throw new IllegalStateException("Missing conveyor motor at "+drive);
                source.generatedSpeed.setValue(speed(i));
            }
        }
    }

    void tick(ServerLevel world) {
        age++;
        int powered=0, delivering=0;
        for(int i=0;i<starts.length;i++) {
            var start=starts[i];
            if(!world.hasChunkAt(start) || !world.hasChunkAt(start.east(LENGTH-1))
                    || !(world.getBlockEntity(start) instanceof BeltBlockEntity belt)
                    || !belt.isController() || belt.beltLength!=LENGTH || belt.getSpeed()!=speed(i)) continue;
            powered++;
            // Index zero is the controller. Actual travel can be in either direction.
            int input=belt.getDirectionAwareBeltMovementSpeed()>0 ? 0 : LENGTH-1;
            var inventory=belt.getInventory();
            var output=new ItemHandlerBeltSegment(inventory,LENGTH-1-input);
            var stack=output.extractItem(0,64,false);
            if(!stack.isEmpty()) {
                collected+=stack.getCount();
                lastDelivery[i]=age;
            }
            if(lastDelivery[i]>0 && age-lastDelivery[i]<100) delivering++;
            if((age+5*i)%INTERVAL==0) {
                var cargo=switch(i%3) {
                    case 0 -> Items.IRON_INGOT;
                    case 1 -> Items.COPPER_INGOT;
                    default -> Items.GOLD_INGOT;
                };
                if(new ItemHandlerBeltSegment(inventory,input).insertItem(0,new ItemStack(cargo),false).isEmpty())
                    fed++;
            }
        }
        progress=new Progress(powered,delivering,fed,collected);
        if(age%100==0) System.out.println("[CONVEYOR] tick="+age+" belts="+starts.length+" "+progress);
    }

    String audit(Level world) {
        var status=progress;
        if(status.powered!=starts.length || status.delivering!=starts.length) return null;
        for(int i=0;i<starts.length;i++) {
            var start=starts[i];
            if(i%2==0 && (!(world.getBlockEntity(start.north()) instanceof CreativeMotorBlockEntity motor)
                    || motor.getSpeed()!=speed(i))) return null;
            for(int j=0;j<LENGTH;j++) {
                if(!(world.getBlockEntity(start.east(j)) instanceof BeltBlockEntity belt)
                        || belt.index!=j || belt.beltLength!=LENGTH || !start.equals(belt.getController())
                        || belt.getSpeed()!=speed(i)) return null;
            }
        }
        return "belts="+starts.length+" segments="+starts.length*LENGTH+" motors="+starts.length/2
                +" rpm="+RPM+" fed="+status.fed+" collected="+status.collected;
    }
}
