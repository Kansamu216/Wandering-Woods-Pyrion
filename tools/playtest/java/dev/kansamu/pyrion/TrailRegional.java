package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;

import static dev.kansamu.pyrion.TrailBag.check;
import static dev.kansamu.pyrion.TrailBag.log;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

/** Server-side continuation of TrailReturn. The player stays at the workshop. */
final class TrailRegional {

    static void finish(TrailBag bag) {
        var player = bag.player;
        check(player.serverLevel() == bag.home && player.isAlive()
                && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL,
                "regional trip requires the returning survival player");
        int conches = bag.count(Pyrion.TIDE_CONCH.get());
        check(conches > 0, "missing return conch");
        var woods = bag.home.getServer().getLevel(GroveTravel.WOODS);
        check(woods != null, "regional forest unavailable");

        var raw = Pyrion.RAW_RING.get();
        var floss = Pyrion.WIND_FLOSS.get();
        var resin = Pyrion.FROST_RESIN.get();
        var sulfur = HorizonMaterials.SULFUR.get();
        supplyIron(bag, woods, raw);
        // Fixed beds beside the last ladder, the ice arch's east foot and the amber seam.
        var meadow = new BlockPos(ElanRootway.X, 152, 34);
        harvest(bag, woods, meadow, meadow.west(2), Pyrion.WIND_FLAX.get(), floss);
        TrailGuide.record(player, "remote_trail_elan");
        var arch = new BlockPos(SovaIceway.X, SovaIceway.ICE, SovaIceway.Z);
        harvest(bag, woods, arch.offset(3, 1, -1), arch.offset(5, 2, -1), Pyrion.RESIN_ICE.get(), resin);
        TrailGuide.record(player, "remote_trail_sova");
        var mouth = new BlockPos(-692, 66, 2373);
        harvest(bag, woods, mouth.offset(2, 1, 0), mouth.offset(4, 2, 0), HorizonMaterials.SULFUR_CRUST.get(), sulfur);
        TrailGuide.record(player, "remote_trail_canyon");

        forge(bag, new Item[]{raw, floss, resin, sulfur}, "horizon_springs", 500, Pyrion.REED_SPRING.get(), 4);
        var core = Pyrion.GOLEM_CORE.get();
        check(bag.count(core) == 1, "expected the one golem drop");
        forge(bag, new Item[]{core, Pyrion.REED_SPRING.get(), Pyrion.TIDE_PEARL.get(), Pyrion.STEEL_PLATE.get()},
                "horizon_core", 1000, core, 2);
        check(bag.count(core) == 2 && bag.count(Pyrion.REED_SPRING.get()) == 3, "core replication balance");
        check(bag.count(Pyrion.TIDE_CONCH.get()) == conches, "regional forge changed conch stock");
        log("REGIONAL raw_ring=-1 wind_floss=-1 frost_resin=-1 sulfur_crystal=-1 mB=-1500 ring_spring=+3 golem_core=1->2 conch=" + conches);
    }

    private static void supplyIron(TrailBag bag, ServerLevel woods, Item raw) {
        var inv = bag.player.getInventory();
        if (bag.count(raw) > 0) {
            log("REGIONAL raw_ring from stock=" + bag.count(raw));
            return;
        }
        for (int i = 0; i < inv.items.size(); i++) {
            if (!inv.getItem(i).is(raw)) continue;
            bag.keep(inv.removeItem(i, 1));
            log("REGIONAL raw_ring from inventory slot=" + i);
            return;
        }
        // TrailGlue already mined both bend blocks. Use the upper face of the first pit vein.
        var origin = new BlockPos(QuarryTrail.X, QuarryTrail.HEIGHT, QuarryTrail.Z);
        var vein = RootPitLayout.CLUSTERS[0];
        var ore = origin.offset(vein[0], vein[1] + 1, vein[2]);
        harvest(bag, woods, ore.east(2).below(), ore, Pyrion.RING_ORE.get(), raw);
    }

    // Remote harvest like TrailReturn's reef. Trace from standing height on the surveyed path.
    private static void harvest(TrailBag bag, ServerLevel woods, BlockPos feet, BlockPos pos, Block source, Item drop) {
        var player = bag.player;
        var state = woods.getBlockState(pos);
        check(state.is(source) && state.canSurvive(woods, pos), "expected " + source + " at " + pos + ", found " + state);
        check(woods.getBlockState(feet.below()).isFaceSturdy(woods, feet.below(), Direction.UP), "no footing " + feet);
        for (var p : new BlockPos[]{feet, feet.above()}) {
            var space = woods.getBlockState(p);
            check(space.getFluidState().isEmpty() && space.getCollisionShape(woods, p).isEmpty()
                    && !space.is(Blocks.POWDER_SNOW), "blocked regional path " + p + " " + space);
        }
        var eye = Vec3.atBottomCenterOf(feet).add(0, player.getEyeHeight(Pose.STANDING), 0);
        var target = state.getShape(woods, pos).bounds().getCenter().add(Vec3.atLowerCornerOf(pos));
        var hit = woods.clip(new ClipContext(eye, target, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        check(hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)
                && eye.distanceTo(hit.getLocation()) <= player.blockInteractionRange(),
                "cannot reach " + pos + " from " + feet + ", hit " + hit.getBlockPos());

        int before = bag.count(drop);
        var held = player.getMainHandItem();
        var tool = source == Pyrion.WIND_FLAX.get() ? ItemStack.EMPTY : bag.take(Items.IRON_PICKAXE, 1);
        try {
            player.setItemInHand(MAIN_HAND, tool);
            check(player.hasCorrectToolForDrops(state) && (tool.isEmpty() || tool.isCorrectToolForDrops(state)),
                    "unsuitable tool " + tool + " for " + state);
            var drops = Block.getDrops(state, woods, pos, woods.getBlockEntity(pos), player, tool);
            check(drops.size() == 1 && drops.getFirst().is(drop) && drops.getFirst().getCount() == 1,
                    "unexpected drops at " + pos + " " + drops);
            check(woods.destroyBlock(pos, false, player) && !woods.getBlockState(pos).is(source),
                    "failed harvest " + pos);
            if (!tool.isEmpty()) {
                int wear = tool.getDamageValue();
                tool.mineBlock(woods, state, pos, player);
                check(tool.isEmpty() || tool.getDamageValue() == wear + 1, "iron pick wear at " + pos);
            }
            bag.keep(drops.getFirst());
            check(bag.count(drop) == before + 1, "missing harvest " + drop);
            log("REGIONAL remote_harvest=" + drop + " at=" + pos + " feet=" + feet + " tool=" + tool);
        } finally {
            player.setItemInHand(MAIN_HAND, held);
            bag.keep(tool);
        }
    }

    private static void fire(TrailBag bag, Kiln kiln, ForgingTable table, int cost) {
        check(kiln.isEmpty() && kiln.output.getFluidInTank(0).isEmpty() && kiln.menuValue(0) == 0,
                "regional kiln still occupied");
        var crystal = Pyrion.CRYSTAL.get();
        var raw = Pyrion.RAW.get();
        int batches = cost / Kiln.BATCH;
        int shortfall = batches - bag.count(crystal);
        if (shortfall > 0) {
            if (bag.count(raw) < shortfall) bag.gather(Pyrion.ORE.get(), shortfall - bag.count(raw));
            if (bag.count(Items.COAL) == 0) bag.gather(Blocks.COAL_ORE, 1);
            bag.cook(raw, shortfall, crystal);
        }
        int crystals = bag.count(crystal);
        kiln.setItem(0, bag.take(crystal, batches));
        // TrailReturn's coal may still be burning. Refill only on a real fuel request.
        int coal = 0;
        for (int i = 0; i <= batches * Kiln.DURATION + 1 && table.data.get(0) < cost; i++) {
            Kiln.tick(bag.home, kiln.getBlockPos(), kiln.getBlockState(), kiln);
            if (kiln.menuValue(1) == 3 && coal == 0) {
                if (bag.count(Items.COAL) == 0) bag.gather(Blocks.COAL_ORE, 1);
                kiln.setItem(1, bag.take(Items.COAL, 1));
                coal++;
            }
        }
        check(kiln.isEmpty() && kiln.output.getFluidInTank(0).isEmpty()
                && bag.count(crystal) == crystals - batches && table.data.get(0) == cost,
                "regional kiln status=" + kiln.menuValue(1) + " delivered=" + table.data.get(0));
        log("REGIONAL crystals=" + batches + " kilnCoal=" + coal + " delivered=" + table.data.get(0));
    }

    private static void forge(TrailBag bag, Item[] inputs, String recipe, int cost, Item result, int yieldCount) {
        var level = bag.home;
        var pos = bag.at(14, -2);
        var table = (ForgingTable) level.getBlockEntity(pos);
        var kiln = (Kiln) level.getBlockEntity(pos.south(3));
        var handle = (DriveUnit) level.getBlockEntity(pos.west(2));
        var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.UP);
        var tray = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.NORTH);
        check(table != null && kiln != null && handle != null && feed != null && tray != null
                && table.inventory.isEmpty() && table.data.get(0) == 0 && table.data.get(1) == 0,
                "return forge unavailable or occupied at " + pos);
        fire(bag, kiln, table, cost);

        int[] before = new int[inputs.length];
        int initial = bag.count(result);
        for (int i = 0; i < inputs.length; i++) {
            before[i] = bag.count(inputs[i]);
            var remainder = feed.insertItem(i, bag.take(inputs[i], 1), false);
            if (!remainder.isEmpty()) {
                bag.keep(remainder);
                throw new IllegalStateException("regional forge rejected " + inputs[i]);
            }
        }
        var plan = ForgingPlan.find(level, table.inventory);
        check(plan != null && plan.id().equals(Pyrion.id("forging/" + recipe))
                && plan.value().cost == cost, "wrong regional recipe " + recipe);
        handle.turn(false);
        var drive = MechanicalDrive.input(table, 4);
        check(drive.running() && Math.abs(drive.rpm()) > 0, "regional crank " + drive);
        int ticks = 0;
        while (ticks < plan.value().ticks * 2 && tray.getStackInSlot(ForgingTable.OUTPUT).isEmpty()) {
            if (ticks > 0 && ticks % 4 == 0) handle.turn(false);
            ForgingTable.tick(level, pos, table.getBlockState(), table);
            ticks++;
        }
        var product = tray.extractItem(ForgingTable.OUTPUT, yieldCount, false);
        check(product.is(result) && product.getCount() == yieldCount
                && table.inventory.isEmpty() && table.data.get(0) == 0,
                "regional output=" + product + " status=" + table.data.get(4) + " mB=" + table.data.get(0));
        check(bag.count(result) == initial - (inputs[0] == result ? 1 : 0), "unexpected regional product");
        for (int i = 0; i < inputs.length; i++)
            check(bag.count(inputs[i]) == before[i] - 1, "regional input balance " + inputs[i]);
        bag.keep(product);
        log("REGIONAL plan=" + recipe + " forge=" + pos + " rpm=" + drive.rpm() + " acceleratedTicks=" + ticks);
    }
}
