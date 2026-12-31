package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RenewableSitesGameTest {
    @GameTest(template = "kiln_test", timeoutTicks = 1200)
    public static void regionalSitesMatchNaturalTerrain(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var seen = new HashSet<BlockPos>();
        var counts = new HashMap<Block, Integer>();
        var passages = new HashMap<Block, BlockPos>();
        for (var chunk : RenewableSites.chunks()) {
            world.getChunk(chunk.x, chunk.z);
            for (var pos : RenewableSites.candidates(world, chunk)) {
                test.assertTrue(chunk.equals(new ChunkPos(pos)) && seen.add(pos), "Misplaced or duplicate site " + pos);
                var expected = RenewableSites.original(world, pos);
                test.assertTrue(expected != null && world.getBlockState(pos) == expected,
                        "Unexpected natural state at " + pos + " expected " + expected + " found " + world.getBlockState(pos));
                counts.merge(expected.getBlock(), 1, Integer::sum);
                if (RenewableSites.passage(pos)) passages.putIfAbsent(expected.getBlock(), pos);
            }
        }
        for (Block block : List.of(Pyrion.RING_BLOOM.get(), Pyrion.PEARL_REEF.get(), Pyrion.WIND_FLAX.get(),
                Pyrion.RESIN_ICE.get(), HorizonMaterials.SULFUR_CRUST.get())) {
            test.assertTrue(counts.getOrDefault(block, 0) >= 2, "Too few sites for " + block + " " + counts);
        }
        for (int z : new int[] {2371, 2375}) {
            for (int y = 67; y <= 68; y++) {
                test.assertTrue(RenewableSites.original(world, new BlockPos(-685, y, z)) == null,
                        "Sulfur would block the spring passage");
            }
        }
        System.out.println("RENEWABLE sites=" + counts);
        test.assertTrue(passages.size() == 4, "Missing return routes " + passages);
        var bench = test.absolutePos(new BlockPos(2, 2, 2));
        var frame = Pyrion.FORGING_TABLE.get();
        var home = test.getLevel();
        home.setBlockAndUpdate(bench, frame.defaultBlockState());
        frame.setPlacedBy(home, bench, frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.crank(home, bench.west(2));
        var forge = (ForgingTable) home.getBlockEntity(bench);
        for (int round = 0; round < 2; round++) {
            var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "Gather" + round));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            for (var region : List.of(Infusion.TIDE, Infusion.DRIFT, Infusion.RIME, Infusion.CINDER)) {
                var block = switch (region) {
                    case TIDE -> Pyrion.PEARL_REEF.get();
                    case DRIFT -> Pyrion.WIND_FLAX.get();
                    case RIME -> Pyrion.RESIN_ICE.get();
                    case CINDER -> HorizonMaterials.SULFUR_CRUST.get();
                    default -> throw new AssertionError();
                };
                var pos = passages.get(block);
                var cap = world.getBlockState(pos.above());
                if (region == Infusion.CINDER) world.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
                var original = world.getBlockState(pos);
                player.setPos(pos.above().getBottomCenter());
                test.assertTrue(player.gameMode.destroyBlock(pos), "Cannot harvest " + pos);
                var drops = world.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                        drop -> drop.getItem().is(region.sample.get().asItem()));
                test.assertTrue(!drops.isEmpty(), "Missing natural sample " + region);
                var sample = drops.getFirst().getItem().copyWithCount(1);
                drops.forEach(ItemEntity::discard);
                test.assertTrue(ItemHandlerHelper.insertItemStacked(forge.automation, sample, false).isEmpty(),
                        "Forge rejected " + region);
                if (block == Pyrion.PEARL_REEF.get())
                    world.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
                var empty = world.getBlockState(pos);
                var registry = world.registryAccess();
                var data = ResourceRenewal.get(world);
                var loaded = ResourceRenewal.load(data.save(new CompoundTag(), registry), registry);
                var blank = ResourceRenewal.load(new CompoundTag(), registry);
                long due = world.getGameTime() + ResourceRenewal.interval(original);
                blank.visit(world, pos, world.getGameTime());
                blank.visit(world, pos, due);
                loaded.visit(world, pos, due - 1);
                test.assertTrue(world.getBlockState(pos) == empty, "Early or phantom regrowth " + pos);
                world.setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
                loaded.visit(world, pos, due);
                test.assertTrue(world.getBlockState(pos).is(Blocks.COBBLESTONE), "Overwrote a building");
                world.setBlockAndUpdate(pos, empty);
                loaded.visit(world, pos, due);
                test.assertTrue(world.getBlockState(pos) == original, "No second harvest " + pos);
                data.visit(world, pos, due);
                if (region == Infusion.CINDER) world.setBlockAndUpdate(pos.above(), cap);
            }
            forge.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 500), FluidAction.EXECUTE);
            for (int i=0; i<140; i++) ForgingTable.tick(home, bench, forge.getBlockState(), forge);
            var made = forge.automation.extractItem(ForgingTable.OUTPUT, 64, false);
            test.assertTrue(made.is(Pyrion.FOCUS.get()) && made.getCount() == 2
                    && forge.inventory.isEmpty() && forge.data.get(0) == 0, "Unsettled batch " + round);
            for (var input : List.of(new ItemStack(Pyrion.STEEL_PLATE.get(), 4), made,
                    new ItemStack(Pyrion.RING_INGOT.get(), 2), new ItemStack(Pyrion.RING_RESIN.get()))) {
                test.assertTrue(ItemHandlerHelper.insertItemStacked(forge.automation, input, false).isEmpty(),
                        "Rejected drive materials " + input);
            }
            forge.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 1000), FluidAction.EXECUTE);
            for (int i=0; i<240; i++) ForgingTable.tick(home, bench, forge.getBlockState(), forge);
            var core = forge.automation.extractItem(ForgingTable.OUTPUT, 64, false);
            test.assertTrue(core.is(Pyrion.DRIVE_CORE.get()) && core.getCount() == 1
                    && forge.inventory.isEmpty() && forge.data.get(0) == 0, "Missing drive core " + round);
            var machine = new EquipmentAssembly();
            machine.fill(750, false);
            var pick = AssemblyGameTest.assemble(test, machine, 750, new ItemStack(SteelGear.PICKAXE.get()),
                    core, new ItemStack(Pyrion.GLOW_AMBER.get()), new ItemStack(Pyrion.RING_RESIN.get()));
            test.assertTrue(pick.is(DrivenTools.PICKAXE.get()), "Wrong expedition upgrade");
            var flask = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
            flask.fill(new FluidStack(Pyrion.SOURCE.get(), 5), FluidAction.EXECUTE);
            GearCharge.refill(pick, flask);
            player.setItemInHand(InteractionHand.MAIN_HAND, pick);
            player.setOnGround(true);
            var face = passages.get(Pyrion.RESIN_ICE.get());
            player.setPos(face.above().getBottomCenter());
            var ice = world.getBlockState(face);
            player.setShiftKeyDown(true);
            float normal = player.getDigSpeed(ice, face);
            player.setShiftKeyDown(false);
            test.assertTrue(normal > 0 && player.getDigSpeed(ice, face) == 2 * normal
                    && player.gameMode.destroyBlock(face) && GearCharge.stored(pick) == 0,
                    "Revisit did not benefit from the forged pickaxe");
            world.getEntitiesOfClass(ItemEntity.class, new AABB(face).inflate(1)).forEach(ItemEntity::discard);
            ResourceRenewal.get(world).visit(world, face, world.getGameTime() + ResourceRenewal.interval(ice));
            test.assertTrue(world.getBlockState(face) == ice, "Powered mining broke renewal");
            System.out.println("PASSAGE gatherer=" + round + " natural=4 focus=2 drive=1 pick=1 iceSpeed=2x fuel=2250+5");
        }
        test.succeed();
    }
}
