package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.InteractionHand.MAIN_HAND;

final class TrailGlue {
    static void source(TrailBag bag) {
        var player = bag.player;
        var woods = player.serverLevel();
        bag.check(woods.dimension() == GroveTravel.WOODS, "Expected forest arrival");
        var origin = player.position();
        var held = player.getMainHandItem();
        var raw = Pyrion.RAW_RING.get();
        var resin = Pyrion.RING_RESIN.get();
        int oreBefore = bag.count(raw), resinBefore = bag.count(resin);
        var pick = bag.take(Items.IRON_PICKAXE, 1);
        try {
            var bend = ResinBend.site(0, 0);
            player.teleportTo(bend.getX() + .5, bend.getY(), bend.getZ() + .5);
            player.setItemInHand(MAIN_HAND, pick);
            for (int side : new int[]{-1, 1}) {
                var pos = ResinBend.site(-3, side);
                var state = woods.getBlockState(pos);
                bag.check(state.is(Pyrion.RING_ORE.get()) && player.hasCorrectToolForDrops(state),
                        "Missing ring ore or unsuitable pick at " + pos);
                var drops = Block.getDrops(state, woods, pos, woods.getBlockEntity(pos), player, pick);
                bag.check(drops.stream().anyMatch(stack -> stack.is(raw)) && woods.destroyBlock(pos, false, player),
                        "Ring ore harvest failed at " + pos);
                pick.mineBlock(woods, state, pos, player);
                for (var drop : drops) bag.check(player.addItem(drop), "No room for ring ore");
            }

            player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            for (int side : new int[]{-1, 1}) {
                var knot = ResinBend.site(3, side).above();
                var state = woods.getBlockState(knot);
                bag.check(state.is(Pyrion.SAP_KNOT.get()) && state.getValue(SapKnot.RIPE), "No ripe knot at " + knot);
                state.useWithoutItem(woods, player, new BlockHitResult(knot.getCenter(), Direction.WEST, knot, false));
                bag.check(!woods.getBlockState(knot).getValue(SapKnot.RIPE), "Resin untouched at " + knot);
            }

            FieldJournal.reviewInventory(player);
            long journal = FieldJournal.snapshot(player);
            bag.check((FieldStudy.IRON.evidence(journal) & FieldStudy.SAMPLE) != 0
                    && (FieldStudy.RESIN.evidence(journal) & FieldStudy.SAMPLE) != 0, "Missing bend journal samples");
            var inventory = player.getInventory();
            for (int i = 0; i < inventory.items.size(); i++) {
                var stack = inventory.getItem(i);
                if (stack.is(raw) || stack.is(resin)) bag.keep(inventory.removeItemNoUpdate(i));
            }
            bag.check(bag.count(raw) == oreBefore + 2 && bag.count(resin) == resinBefore + 2,
                    "Unexpected bend yield at " + bend);
            bag.log("BEND raw_ring=2 resin=2 journal=iron,resin at=" + bend);
            player.setItemInHand(MAIN_HAND, pick);
            gather(bag, Pyrion.GLOW_AMBER.get(), new BlockPos(-205, -37, 310), 11, 32);
            gather(bag, Pyrion.STRANDED_FRUIT.get(), new BlockPos(248, 63, 408), 27, 1);
        } finally {
            var hand = player.getMainHandItem();
            player.setItemInHand(MAIN_HAND, held);
            if (hand != held && hand != pick) bag.keep(hand);
            bag.keep(pick);
            player.teleportTo(origin.x, origin.y, origin.z);
        }
    }

    private static void gather(TrailBag bag, Block block, BlockPos center, int radius, int height) {
        var player = bag.player;
        var level = player.serverLevel();
        var tool = player.getMainHandItem();
        for (var pos : BlockPos.betweenClosed(center.offset(-radius, 0, -radius), center.offset(radius, height - 1, radius))) {
            var state = level.getBlockState(pos);
            if (!state.is(block) || !player.hasCorrectToolForDrops(state)) continue;
            var drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), player, tool);
            if (drops.stream().noneMatch(s -> s.is(block.asItem()))) continue;
            bag.check(level.destroyBlock(pos, false, player), "Harvest failed " + pos);
            tool.mineBlock(level, state, pos, player);
            drops.forEach(bag::keep);
            bag.log("STAG harvest=" + block + " at=" + pos);
            return;
        }
        throw new IllegalStateException("Missing " + block + " near " + center);
    }

    static void process(TrailBag bag) {
        bag.check(bag.player.serverLevel().dimension() == Level.OVERWORLD, "Expected workshop return");
        var ring = Pyrion.RING_INGOT.get();
        var resin = Pyrion.RING_RESIN.get();
        var glue = WorkshopMaterials.GLUE.get();
        // TrailStart researches glue and brews four portions. The two shields use one each.
        bag.check(WorkshopKnowledge.known(bag.player).contains("glue") && bag.count(glue) >= 1,
                "Missing TrailStart glue research or reserve");
        bag.craft(Pyrion.GLOWFRUIT.get(), 2, Pyrion.GLOW_AMBER.get(), Pyrion.STRANDED_FRUIT.get());
        bag.craft(Pyrion.RESONANT_FRUIT.get(), 2, Pyrion.GLOWFRUIT.get(), resin);
        bag.log("STAG crafted=" + bag.count(Pyrion.RESONANT_FRUIT.get()) + " resonant fruit");
        int before = bag.count(ring);
        if (bag.count(Items.COAL) == 0) bag.gather(Blocks.COAL_ORE, 1);
        bag.cook(Pyrion.RAW_RING.get(), 2, ring);
        bag.check(bag.count(ring) == before + 2 && bag.count(resin) >= 1 && bag.count(glue) >= 1,
                "Missing return forge supplies");
        bag.log("FORGE_RESERVE ring=" + bag.count(ring) + " resin=" + bag.count(resin)
                + " glue=" + bag.count(glue) + " glueSource=TrailStart");
    }
}
