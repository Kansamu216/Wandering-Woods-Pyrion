package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;

final class TrailReturn {
    private static final int COST = 750;
    private final TrailBag bag;

    private TrailReturn(TrailBag bag) {
        this.bag = bag;
    }

    static void finish(TrailBag bag) {
        bag.check(bag.player.level().dimension() == Level.OVERWORLD && bag.player.isAlive(), "return to workshop");
        new TrailReturn(bag).run();
    }

    private void gather(Block source, ItemLike drop, int target) {
        int missing = target - bag.count(drop);
        if (missing > 0) bag.gather(source, missing);
        bag.check(bag.count(drop) >= target, "short of " + drop + " after gathering " + source);
    }

    private void cook(Block ore, ItemLike raw, ItemLike product, int target) {
        int n = target - bag.count(product);
        if (n <= 0) return;
        gather(ore, raw, n);
        gather(Blocks.COAL_ORE, Items.COAL, (n + 7) / 8);
        bag.cook(raw, n, product);
    }

    private void run() {
        if (bag.count(Pyrion.TIDE_PEARL.get()) == 0) harvestPearl();
        ItemLike[] inputs = {Pyrion.TIDE_PEARL.get(), Pyrion.TWIN_CREST.get(),
                Pyrion.SLUICE_PIN.get(), Pyrion.STORM_BARB.get()};
        for (var item : inputs) bag.check(bag.count(item) > 0, "missing return material " + item);
        var steel = SteelGear.INGOT.get();
        var ring = Pyrion.RING_INGOT.get();
        var resin = Pyrion.RING_RESIN.get();
        var pipe = Pyrion.PIPE.get();
        var wood = WorkshopTrees.REDHEART;
        var plank = wood.planks.get();
        var log = wood.log.get();
        var copper = Items.COPPER_INGOT;
        var stick = Items.STICK;
        var shaft = Pyrion.SHAFT.get();
        var crank = Pyrion.CRANK.get();
        var hub = Pyrion.HUB.get();
        var crown = Pyrion.SHED_CROWN.get();
        bag.check(bag.count(ring) >= 2 && bag.count(resin) >= 1 && bag.count(crown) >= 1, "stag/golem loot");
        bag.check(bag.count(pipe) > 0 || bag.count(WorkshopMaterials.GLUE.get()) > 0, "missing starter glue for pipe");
        boolean makeCrank = bag.count(crank) == 0;
        boolean makeShaft = makeCrank && bag.count(shaft) == 0;
        int sticks = makeCrank ? 3 : 2;
        int planks = 4 + (bag.count(stick) < sticks ? 2 : 0);
        int logs = Math.max(0, planks - bag.count(plank) + 3) / 4;
        gather(log, log, logs + (makeShaft ? 1 : 0));
        for (int i = 0; i < logs; i++) bag.craft(plank, 1, log);
        if (bag.count(stick) < sticks) bag.craft(stick, 1, plank, plank);
        cook(Blocks.COPPER_ORE, Items.RAW_COPPER, copper,
                8 + (makeCrank ? 1 : 0) + (makeShaft ? 2 : 0) + (bag.count(pipe) == 0 ? 2 : 0));
        if (makeShaft) bag.craft(shaft, 3, copper, log, copper);
        if (makeCrank) {
            cook(Blocks.IRON_ORE, Items.RAW_IRON, Items.IRON_INGOT, 1);
            bag.craft(crank, 3, null, null, stick, null, copper, Items.IRON_INGOT, shaft, null, null);
        }
        if (bag.count(pipe) == 0) bag.craft(pipe, 3, copper, WorkshopMaterials.GLUE.get(), copper);
        int before = bag.count(hub);
        bag.craft(hub, 3, copper, plank, copper, stick, crown, stick, copper, plank, copper);
        bag.check(bag.count(hub) == before + 1, "shed crown -> sail hub");
        bag.log("return: stag crown -> sail hub, using two ring iron ingots for forge");
        if (bag.count(steel) < 3) makeSteel(3 - bag.count(steel));
        bag.craft(Pyrion.FORGING_TABLE.get(), 3, steel, steel, steel, ring, pipe, ring, plank, resin, plank);
        makeKiln();
        forge(inputs);
    }

    private void harvestPearl() {
        var woods = bag.player.serverLevel().getServer().getLevel(GroveTravel.WOODS);
        bag.check(woods != null, "forest unavailable");
        var shoal = new BlockPos(Lossa.X + 10, 59, Lossa.Z - 91);
        for (var column : BlockPos.spiralAround(shoal, 48, Direction.EAST, Direction.SOUTH)) {
            for (int y = 59; y >= 56; y--) {
                var pos = column.atY(y);
                var state = woods.getBlockState(pos);
                if (!state.is(Pyrion.PEARL_REEF.get())) continue;
                for (var tool : java.util.List.of(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE,
                        Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, SteelGear.PICKAXE.get())) {
                    if (bag.count(tool) == 0) continue;
                    var pick = bag.take(tool, 1);
                    try {
                        if (!pick.isCorrectToolForDrops(state)) continue;
                        var drops = Block.getDrops(state, woods, pos, woods.getBlockEntity(pos), bag.player, pick);
                        bag.check(woods.destroyBlock(pos, false, bag.player), "reef harvest " + pos);
                        pick.mineBlock(woods, state, pos, bag.player);
                        drops.forEach(bag::keep);
                        bag.log("return: pearl harvest " + pos);
                        return;
                    } finally {
                        bag.keep(pick);
                    }
                }
                throw new IllegalStateException("no reef pickaxe in stock");
            }
        }
        throw new IllegalStateException("no remaining reef near " + shoal);
    }

    private void makeKiln() {
        var brick = Pyrion.FIREBRICK.get();
        var green = Pyrion.GREEN_BRICK.get();
        var clay = Items.CLAY_BALL;
        var sand = Blocks.SAND;
        int n = 4 - bag.count(brick);
        if (n > bag.count(green)) {
            if (bag.count(clay) < 2) bag.gather(Blocks.CLAY, 1);
            gather(sand, sand, 2);
            bag.craft(green, 2, clay, clay, sand, sand);
        }
        if (n > 0) {
            gather(Blocks.COAL_ORE, Items.COAL, 1);
            bag.cook(green, n, brick);
        }
        var stone = Blocks.COBBLESTONE;
        gather(Blocks.STONE, stone, 8);
        bag.craft(Blocks.FURNACE, 3, stone, stone, stone, stone, null, stone, stone, stone, stone);
        var c = Items.COPPER_INGOT;
        bag.craft(Pyrion.CORE.get(), 3, brick, c, brick, c, Blocks.FURNACE, c, brick, c, brick);
    }

    // Reuse the starter furnace and its direct kiln without replacing any existing feed.
    private void makeSteel(int n) {
        var level = bag.player.serverLevel();
        var pos = bag.at(4, 3);
        var furnace = (SteelFurnace) level.getBlockEntity(pos);
        var handle = (DriveUnit) level.getBlockEntity(pos.west(2));
        var kiln = (Kiln) level.getBlockEntity(pos.east(3).south());
        bag.check(furnace != null && furnace.inventory.isEmpty() && handle != null && kiln != null
                && kiln.directSide() == Direction.WEST && kiln.getItem(0).isEmpty(), "starter steel line unavailable");
        int missing = n * SteelFurnace.FLUID_COST - furnace.inlet().getFluidInTank(0).getAmount();
        if (missing > 0) fire(kiln, Math.ceilDiv(missing, Kiln.BATCH));
        cook(Blocks.IRON_ORE, Items.RAW_IRON, Items.IRON_INGOT, n);
        gather(Blocks.COAL_ORE, Items.COAL, n);
        furnace.inventory.setItem(SteelFurnace.IRON, bag.take(Items.IRON_INGOT, n));
        furnace.inventory.setItem(SteelFurnace.COAL, bag.take(Items.COAL, n));
        for (int i = 0; i <= n * SteelFurnace.TICKS; i++) {
            if (i % 4 == 0) handle.turn(false);
            SteelFurnace.tick(level, pos, furnace.getBlockState(), furnace);
        }
        var out = furnace.inventory.removeItem(SteelFurnace.OUTPUT, n);
        bag.check(out.is(SteelGear.INGOT.get()) && out.getCount() == n, "starter furnace steel");
        bag.keep(out);
    }

    private void fire(Kiln kiln, int batches) {
        cook(Pyrion.ORE.get(), Pyrion.RAW.get(), Pyrion.CRYSTAL.get(), batches);
        boolean addedCoal = kiln.getItem(1).isEmpty();
        if (addedCoal) {
            gather(Blocks.COAL_ORE, Items.COAL, 1);
            kiln.setItem(1, bag.take(Items.COAL, 1));
        }
        kiln.setItem(0, bag.take(Pyrion.CRYSTAL.get(), batches));
        // The last batch leaves the buffer on the following machine tick.
        for (int i = 0; i <= batches * Kiln.DURATION; i++)
            Kiln.tick(kiln.getLevel(), kiln.getBlockPos(), kiln.getBlockState(), kiln);
        bag.check(kiln.getItem(0).isEmpty() && kiln.output.getFluidInTank(0).isEmpty(), "kiln delivery");
        if (addedCoal && !kiln.getItem(1).isEmpty()) bag.keep(kiln.removeItem(1, 1));
    }

    private void forge(ItemLike[] inputs) {
        var level = bag.player.serverLevel();
        var pos = bag.at(14, -2);
        var kilnPos = pos.south(3);
        var frame = Pyrion.FORGING_TABLE.get();
        bag.install(pos, frame.defaultBlockState());
        bag.install(pos.west(2), Pyrion.CRANK.get().defaultBlockState());
        bag.install(kilnPos, Pyrion.CORE.get().defaultBlockState().setValue(KilnBlock.FACING, Direction.SOUTH));
        var table = (ForgingTable) level.getBlockEntity(pos);
        var kiln = (Kiln) level.getBlockEntity(kilnPos);
        var handle = (DriveUnit) level.getBlockEntity(pos.west(2));
        var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.UP);
        var tray = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.NORTH);
        bag.check(table != null && kiln != null && handle != null && feed != null && tray != null, "forge ports");
        fire(kiln, COST / Kiln.BATCH);
        bag.check(table.data.get(0) == COST, "forge received " + table.data.get(0) + " mB");
        for (int i = 0; i < inputs.length; i++) {
            var rest = feed.insertItem(i, bag.take(inputs[i], 1), false);
            if (!rest.isEmpty()) {
                bag.keep(rest);
                throw new IllegalStateException("forge rejected " + inputs[i]);
            }
        }
        var plan = ForgingPlan.find(level, table.inventory);
        bag.check(plan != null && plan.id().equals(Pyrion.id("forging/tide_conch"))
                && plan.value().cost == COST, "wrong conch recipe");
        for (int i = 0; i <= plan.value().ticks * 2 && tray.getStackInSlot(ForgingTable.OUTPUT).isEmpty(); i++) {
            if (i % 4 == 0) handle.turn(false);
            ForgingTable.tick(level, pos, table.getBlockState(), table);
        }
        var result = tray.extractItem(ForgingTable.OUTPUT, 1, false);
        bag.check(result.is(Pyrion.TIDE_CONCH.get()) && result.getCount() == 1
                && table.inventory.isEmpty() && table.data.get(0) == 0, "conch forge status " + table.data.get(4));
        bag.log("return: tide pearl + twin crest + sluice pin + storm barb + 750 mB -> tide conch");
        try {
            sound(result);
        } finally {
            bag.keep(result);
        }
    }

    private BlockPos water() {
        var level = bag.player.serverLevel();
        var found = new java.util.ArrayList<BlockPos>(1);
        for (var offset : BlockPos.spiralAround(BlockPos.ZERO, 4, Direction.EAST, Direction.SOUTH)) {
            var chunk = level.getChunk((bag.base.getX() >> 4) + offset.getX(), (bag.base.getZ() >> 4) + offset.getZ());
            chunk.findBlocks(s -> s.is(Blocks.WATER) && s.getFluidState().isSource(), (pos, state) -> {
                if (!found.isEmpty()) return;
                var above = chunk.getBlockState(pos.above());
                if (above.isAir() || above.is(Blocks.WATER)) found.add(pos.immutable());
            });
            if (!found.isEmpty()) return found.getFirst();
        }
        throw new IllegalStateException("no accessible water near " + bag.base);
    }

    private void sound(ItemStack conch) {
        var player = bag.player;
        var level = player.serverLevel();
        var hand = InteractionHand.MAIN_HAND;
        var previous = player.getMainHandItem();
        var origin = player.position();
        boolean shift = player.isShiftKeyDown();
        var water = water();
        try {
            player.teleportTo(water.getX() + .5, water.getY() + .1, water.getZ() + .5);
            player.baseTick();
            player.setShiftKeyDown(false);
            player.setItemInHand(hand, conch);
            var call = conch.use(level, player, hand);
            var grace = player.getEffect(MobEffects.DOLPHINS_GRACE);
            bag.check(call.getResult().consumesAction() && grace != null && grace.getDuration() >= 240
                    && player.getCooldowns().isOnCooldown(Pyrion.TIDE_CONCH.get())
                    && conch.getCount() == 1, "conch call, cooldown or reuse failed at " + water);
            bag.log("return: conch at " + water + " dolphin grace=" + grace.getDuration() + "t, cooldown active");
        } finally {
            player.setItemInHand(hand, previous);
            player.setShiftKeyDown(shift);
            player.teleportTo(origin.x, origin.y, origin.z);
            player.baseTick();
        }
    }
}
