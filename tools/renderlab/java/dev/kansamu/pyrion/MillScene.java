package dev.kansamu.pyrion;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** Independent paired cells. No fake rotation, injected progress or forced machines. */
final class MillScene {
    static final Vec3 VIEW=new Vec3(.5,-30,47.5);
    final boolean large;
    final boolean tour;
    final int count;
    private final SteamLine steam=new SteamLine();
    private final ConveyorLine conveyor=new ConveyorLine();
    private final RotorLine rotorsLine=new RotorLine();
    final boolean nativeLine,create;
    private final BlockPos[] roots;
    private final int[] plates, sheets;
    private long age;
    private volatile Output output=new Output(0,0,0,0);
    record Output(int tables,int presses,int plates,int sheets) {}
    static BlockState machine(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create",id)).orElseThrow().defaultBlockState();
    }
    MillScene(String scenario) {
        large=scenario.startsWith("millx");
        tour=scenario.startsWith("millxwalk") || scenario.startsWith("millxref");
        count=large?504:120;
        roots=new BlockPos[count];
        sheets=new int[count];
        plates=new int[count];
        create=!scenario.startsWith("millown") && !scenario.startsWith("millhall");
        nativeLine=!scenario.startsWith("millcreate") && !scenario.startsWith("millhall");
        for(int i=0;i<count;i++) roots[i]=large?new BlockPos(-72+i%21*7,-59+i/21*2,10-i/21*5):new BlockPos(-40+i%12*7,-59+i/12*2,10-i/12*5);
    }
    private static void put(ServerLevel world,BlockPos pos,BlockState state) {
        if (!world.isEmptyBlock(pos) || !world.setBlockAndUpdate(pos,state)) throw new IllegalStateException("Placement "+pos+" "+state);
    }
    private static void tile(ServerLevel world,BlockPos pos,Block block) {
        world.setBlock(pos,block.defaultBlockState(),Block.UPDATE_CLIENTS);
    }
    void build(ServerLevel world) {
        if (large) { steam.build(world); conveyor.build(world); rotorsLine.build(world); }
        if (tour) AnimationLine.build(world);
        for(int i=0;i<count;i++) {
            var root=roots[i];
            for(int x=-2;x<=4;x++) for(int z=-3;z<=1;z++) {
                var p=root.offset(x,-1,z);
                tile(world,p,z==1 ? (x==4?Blocks.OCHRE_FROGLIGHT:Blocks.WAXED_CUT_COPPER)
                        : x==-2?Blocks.POLISHED_ANDESITE:Blocks.DEEPSLATE_BRICKS);
                if(z==1 && i>=(large?21:12)) tile(world,p.below(),Blocks.STRIPPED_DARK_OAK_LOG);
            }
            for(int y=0;y<5;y++) tile(world,root.offset(4,y,-3),y==4?Blocks.OCHRE_FROGLIGHT:Blocks.POLISHED_DEEPSLATE);
            for(int x=-2;x<4;x++) tile(world,root.offset(x,4,-3),Blocks.STRIPPED_SPRUCE_LOG);
            if (nativeLine) {
                var frame=Pyrion.FORGING_TABLE.get();
                var state=frame.defaultBlockState().setValue(WorkshopFrame.FACING,Direction.SOUTH);
                put(world,root,state);
                frame.setPlacedBy(world,root,state,null,ItemStack.EMPTY);
                put(world,root.east(2),Pyrion.SHAFT.get().defaultBlockState().setValue(DriveBlock.FACING,Direction.EAST));
                put(world,root.east(3),Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING,Direction.EAST));
            }
            if (create) {
                var p=root.east(5);
                put(world,p,machine("depot"));
                put(world,p.above(2),machine("mechanical_press").setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.SOUTH));
                put(world,p.above(2).north(),machine("cogwheel").setValue(BlockStateProperties.AXIS,Direction.Axis.Z));
                put(world,p.above(2).north(2),machine("shaft").setValue(BlockStateProperties.AXIS,Direction.Axis.Z));
                put(world,p.above(2).north(3),machine("creative_motor").setValue(BlockStateProperties.FACING,Direction.SOUTH));
            }
        }
    }

    void tick(ServerLevel world) {
        age++;
        if(large){ steam.tick(world); conveyor.tick(world); rotorsLine.tick(world); }
        if(tour) AnimationLine.tick(world);
        int forged=0,stamped=0,n=0,m=0;
        for(int i=0;i<count;i++) {
            var root=roots[i];
            if (!world.hasChunkAt(root) || age<1+i*37%80) continue;
            if(nativeLine && world.getBlockEntity(root) instanceof ForgingTable table
                    && world.getBlockEntity(root.east(3)) instanceof DriveUnit crank) {
                if ((age+i)%4==0) crank.turn((i&1)!=0);
                var inv=table.inventory;
                if (inv.getItem(0).isEmpty()) inv.setItem(0,new ItemStack(SteelGear.INGOT.get(),32));
                if (!inv.getItem(ForgingTable.OUTPUT).isEmpty()) plates[i]+=inv.removeItem(ForgingTable.OUTPUT,64).getCount();
            }
            if(create && world.getBlockEntity(root.east(5)) instanceof DepotBlockEntity depot) {
                var item=depot.getHeldItem();
                if (!item.is(Items.IRON_INGOT)) {
                    if (!item.isEmpty()) {
                        if (!BuiltInRegistries.ITEM.getKey(item.getItem()).toString().equals("create:iron_sheet"))
                            throw new IllegalStateException("Unexpected output "+item);
                        sheets[i]+=item.getCount();
                    }
                    depot.setHeldItem(new ItemStack(Items.IRON_INGOT));
                    depot.notifyUpdate();
                }
            }
            if (plates[i]>0) n++;
            if (sheets[i]>0) m++;
            forged+=plates[i];
            stamped+=sheets[i];
        }
        output=new Output(n,m,forged,stamped);
        if(age%100==0) System.out.println("[MILL] "+age+" "+output);
    }
    Output output() { return output; }
    String audit(Level world) {
        var status=output;
        if (nativeLine && status.tables!=count || create && status.presses!=count) return null;
        int rotors=0,kinetics=0,working=0;
        for(var root:roots) {
            if (nativeLine) {
                if (!(world.getBlockEntity(root) instanceof ForgingTable table) || table.animationDuration()<=1) return null;
                if(table.working()) working++;
                for(int offset=2;offset<=3;offset++) {
                    if (!(world.getBlockEntity(root.east(offset)) instanceof DriveRotor d)
                            || Math.abs(d.rotation().motion.rpm(world.getGameTime()))!=32) return null;
                    rotors++;
                }
            }
            if(create) for(int offset=0;offset<=3;offset++) {
                if (!(world.getBlockEntity(root.east(5).above(2).north(offset)) instanceof KineticBlockEntity k)
                        || Math.abs(k.getSpeed())!=16) return null;
                kinetics++;
            }
        }
        String lines="";
        if (large) {
            String a=steam.audit(world), b=conveyor.audit(world), c=rotorsLine.audit(world);
            if (a==null || b==null || c==null) {
                System.out.println("[MILL] sync steam="+a+" conveyor="+b+" rotors="+c);
                return null;
            }
            lines=" "+a+" "+b+" "+c;
            if (tour) {
                String models=AnimationLine.audit(world);
                if (models==null) return null;
                lines+=" "+models;
            }
        }
        return status+" active="+working+" rotors="+rotors+" createKinetics="+kinetics+lines;
    }
}
