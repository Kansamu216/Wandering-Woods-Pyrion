package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.item.Items.*;

final class TrailBrewing {
    private static final int BOTTLES = 12;
    private final TrailBag bag;
    private final ServerPlayer player;
    private final ServerLevel level;

    private TrailBrewing(TrailBag bag) {
        this.bag = bag;
        player = bag.player;
        level = player.serverLevel();
    }

    static void prepare(TrailBag bag) {
        new TrailBrewing(bag).run();
    }

    private void run() {
        bag.check(level.dimension() == Level.OVERWORLD && !player.isCreative() && !player.isSpectator(),
                "Brew in overworld survival");
        var drink = Infusion.TIDE.vial.get();
        int before = bag.count(drink);
        var desk = bag.at(-7, -6);
        var fire = bag.at(-5, -6);
        var stand = bag.at(-6, -4);
        for (var pos : List.of(desk, fire, stand)) {
            bag.check(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()), "Brewing space occupied " + pos);
        }
        supplies();
        var sources = waterSources();
        bag.install(desk, Pyrion.RESEARCH_TABLE.get().defaultBlockState());
        bag.install(fire, Blocks.CAMPFIRE.defaultBlockState());
        bag.install(fire.above(), Pyrion.BREW_POT.get().defaultBlockState());

        var held = player.getMainHandItem();
        boolean sneaking = player.isShiftKeyDown();
        player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        try {
            player.setShiftKeyDown(false);
            player.teleportTo(stand.getX() + .5, stand.getY(), stand.getZ() + .5);
            study(desk);
            for (var source : sources) brew(fire.above(), source);
            bag.check(bag.count(drink) == before + BOTTLES, "Tide vial ledger mismatch");
            bag.log("Brewed 12 tide_vial in four batches at " + fire.above());
        } finally {
            stashHand();
            player.setItemInHand(MAIN_HAND, held);
            player.setShiftKeyDown(sneaking);
        }
    }

    private void gather(Block block, ItemLike drop, int target) {
        int missing = target - bag.count(drop);
        if (missing > 0) bag.gather(block, missing);
    }

    private void smelt(Block block, ItemLike raw, ItemLike product, int target) {
        int missing = target - bag.count(product);
        if (missing <= 0) return;
        int drops = block == Blocks.CLAY ? 4 : 1;
        int needed = missing - bag.count(raw);
        if (needed > 0) bag.gather(block, Math.ceilDiv(needed, drops));
        gather(Blocks.COAL_ORE, COAL, Math.ceilDiv(missing, 8));
        bag.cook(raw, missing, product);
    }

    private void supplies() {
        int batches = Math.max(0, Math.ceilDiv(BOTTLES - bag.count(Pyrion.VIAL.get()), 3));
        if (bag.count(HONEYCOMB) < batches) findComb(batches);
        smelt(Pyrion.ORE.get(), Pyrion.RAW.get(), Pyrion.CRYSTAL.get(), BOTTLES);
        smelt(Blocks.SAND, SAND, GLASS, 3 * Math.max(0, batches - bag.count(GLASS_BOTTLE) / 3));
        for (int i = 0; i < batches; i++) {
            if (bag.count(GLASS_BOTTLE) < 3) bag.craft(GLASS_BOTTLE, 3, GLASS, null, GLASS, null, GLASS, null);
            bag.craft(Pyrion.VIAL.get(), 3, null, HONEYCOMB, null, GLASS_BOTTLE, GLASS_BOTTLE, GLASS_BOTTLE);
        }

        smelt(Blocks.CLAY, CLAY_BALL, BRICK, 6);
        smelt(Blocks.COPPER_ORE, RAW_COPPER, COPPER_INGOT, 4);
        smelt(Blocks.IRON_ORE, RAW_IRON, IRON_INGOT, bag.count(BUCKET) == 0 ? 6 : 3);
        if (bag.count(BUCKET) == 0) bag.craft(BUCKET, 3, IRON_INGOT, null, IRON_INGOT, null, IRON_INGOT, null);
        bag.craft(Pyrion.CRUCIBLE.get(), 3, COPPER_INGOT, null, COPPER_INGOT,
                BRICK, IRON_INGOT, BRICK, null, BRICK, null);
        bag.craft(Pyrion.BREW_POT.get(), 3, COPPER_INGOT, null, COPPER_INGOT,
                IRON_INGOT, Pyrion.CRUCIBLE.get(), IRON_INGOT, BRICK, BRICK, BRICK);

        int sticks = bag.count(Pyrion.FRAME.get()) == 0 ? 7 : 5;
        while (bag.count(STICK) < sticks) {
            if (bag.count(OAK_PLANKS) < 2) planks();
            bag.craft(STICK, 1, OAK_PLANKS, OAK_PLANKS);
        }
        if (bag.count(Pyrion.FRAME.get()) == 0) {
            var wood = WorkshopTrees.JADEVEIN;
            var board = wood.planks.get();
            if (bag.count(board) < 4) {
                gather(wood.log.get(), wood.log.get(), 1);
                bag.craft(board, 1, wood.log.get());
            }
            bag.craft(Pyrion.FRAME.get(), 3, board, null, board, STICK, null, STICK, board, null, board);
        }
        if (bag.count(OAK_PLANKS) < 3) planks();
        bag.craft(Pyrion.RESEARCH_TABLE.get(), 3, OAK_PLANKS, OAK_PLANKS, OAK_PLANKS, STICK, Pyrion.FRAME.get(), STICK);
        gather(Blocks.OAK_LOG, OAK_LOG, 3);
        gather(Blocks.COAL_ORE, COAL, 1);
        bag.craft(CAMPFIRE, 3, null, STICK, null, STICK, COAL, STICK, OAK_LOG, OAK_LOG, OAK_LOG);
        pearls();
    }

    private void planks() {
        gather(Blocks.OAK_LOG, OAK_LOG, 1);
        bag.craft(OAK_PLANKS, 1, OAK_LOG);
    }

    private void pearls() {
        var pearl = Pyrion.TIDE_PEARL.get();
        if (bag.count(pearl) >= BOTTLES) return;
        var woods = level.getServer().getLevel(GroveTravel.WOODS);
        bag.check(woods != null, "Forest unavailable");
        var shoal = new BlockPos(Lossa.X + 10, 59, Lossa.Z - 91);
        var pick = ItemStack.EMPTY;
        try {
            for (var column : BlockPos.spiralAround(shoal, 32, Direction.EAST, Direction.SOUTH)) {
                for (int y = 59; y >= 56; y--) {
                    var pos = column.atY(y);
                    var state = woods.getBlockState(pos);
                    if (!state.is(Pyrion.PEARL_REEF.get())) continue;
                    if (pick.isEmpty()) pick = pickaxe();
                    bag.check(pick.isCorrectToolForDrops(state), "Wrong reef tool " + pick);
                    var drops = Block.getDrops(state, woods, pos, woods.getBlockEntity(pos), player, pick);
                    bag.check(drops.stream().anyMatch(s -> s.is(pearl)) && woods.destroyBlock(pos, false, player),
                            "Pearl harvest failed at " + pos);
                    pick.mineBlock(woods, state, pos, player);
                    drops.forEach(bag::keep);
                    if (bag.count(pearl) >= BOTTLES) {
                        bag.log("Pearls=" + bag.count(pearl) + " last reef=" + pos);
                        return;
                    }
                }
            }
            throw new IllegalStateException("Insufficient pearls at " + shoal);
        } finally {
            bag.keep(pick);
        }
    }

    private ItemStack pickaxe() {
        for (var pick : List.of(WOODEN_PICKAXE, STONE_PICKAXE, IRON_PICKAXE, DIAMOND_PICKAXE)) {
            if (bag.count(pick) > 0) return bag.take(pick, 1);
        }
        if (bag.count(STICK) < 2) {
            if (bag.count(OAK_PLANKS) < 2) planks();
            bag.craft(STICK, 1, OAK_PLANKS, OAK_PLANKS);
        }
        if (bag.count(OAK_PLANKS) < 3) planks();
        bag.craft(WOODEN_PICKAXE, 3, OAK_PLANKS, OAK_PLANKS, OAK_PLANKS, null, STICK, null, null, STICK, null);
        return bag.take(WOODEN_PICKAXE, 1);
    }

    // Only load the entrance and barrel pieces that can contain comb in vanilla 1.21.1.
    private void findComb(int target) {
        var chambers = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getHolderOrThrow(BuiltinStructures.TRIAL_CHAMBERS);
        var generator = level.getChunkSource().getGeneratorState();
        var center = new ChunkPos(bag.base);
        for (var placement : generator.getPlacementsForStructure(chambers)) {
            if (!(placement instanceof RandomSpreadStructurePlacement spread)) continue;
            for (var offset : BlockPos.spiralAround(BlockPos.ZERO, 2, Direction.EAST, Direction.SOUTH)) {
                var chunk = spread.getPotentialStructureChunk(generator.getLevelSeed(),
                        center.x + offset.getX() * spread.spacing(), center.z + offset.getZ() * spread.spacing());
                var start = level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(chambers.value());
                if (start == null || !start.isValid()) continue;
                for (var piece : start.getPieces()) {
                    if (!(piece instanceof PoolElementStructurePiece pool)) continue;
                    String template = pool.getElement().toString();
                    if (!template.contains("trial_chambers/corridor/entrance_")
                            && !template.contains("trial_chambers/decor/barrel")) continue;
                    var bounds = piece.getBoundingBox();
                    for (var part : bounds.intersectingChunks().toList()) {
                        var section = level.getChunk(part.x, part.z);
                        for (var pos : section.getBlockEntitiesPos()) {
                            if (!bounds.isInside(pos)) continue;
                            if (level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
                                lootComb(chest, target);
                                if (bag.count(HONEYCOMB) >= target) return;
                            }
                        }
                    }
                }
            }
        }
        throw new IllegalStateException("Trial chamber honeycomb " + bag.count(HONEYCOMB) + "/" + target);
    }

    private void lootComb(RandomizableContainerBlockEntity chest, int target) {
        var table = chest.getLootTable();
        if (!BuiltInLootTables.TRIAL_CHAMBERS_ENTRANCE.equals(table)
                && !BuiltInLootTables.TRIAL_CHAMBERS_CORRIDOR.equals(table)) return;
        chest.unpackLootTable(player);
        chest.setChanged();
        for (int i = 0; i < chest.getContainerSize() && bag.count(HONEYCOMB) < target; i++) {
            if (chest.getItem(i).is(HONEYCOMB)) {
                var stack = chest.removeItem(i, target - bag.count(HONEYCOMB));
                bag.log("Trial chamber honeycomb=" + stack.getCount() + " at " + chest.getBlockPos());
                bag.keep(stack);
            }
        }
    }

    private List<BlockPos> waterSources() {
        var sources = new ArrayList<BlockPos>();
        var center = new ChunkPos(bag.base);
        for (var offset : BlockPos.spiralAround(BlockPos.ZERO, 3, Direction.EAST, Direction.SOUTH)) {
            var chunk = level.getChunk(center.x + offset.getX(), center.z + offset.getZ());
            chunk.findBlocks(state -> state.is(Blocks.WATER) && state.getFluidState().isSource(), (pos, state) -> {
                if (sources.size() < BOTTLES / 3) sources.add(pos.immutable());
            });
            if (sources.size() == BOTTLES / 3) return sources;
        }
        throw new IllegalStateException("Missing water near " + bag.base);
    }

    private void stashHand() {
        var stack = player.getMainHandItem();
        player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        bag.keep(stack);
    }

    private BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(pos.getCenter().add(0, .5, 0), Direction.UP, pos, false);
    }

    private void insert(BlockPos pos, ItemLike item) {
        var stack = bag.take(item, 1);
        player.setItemInHand(MAIN_HAND, stack);
        level.getBlockState(pos).useItemOn(stack, level, player, MAIN_HAND, hit(pos));
        bag.check(player.getMainHandItem().isEmpty(), "Rejected " + item + " at " + pos);
    }

    private void study(BlockPos desk) {
        // The built-in quill studies one loose specimen. Tide pearls survive the observation.
        insert(desk, Pyrion.TIDE_PEARL.get());
        level.getBlockState(desk).useWithoutItem(level, player, hit(desk));
        String key = WorkshopKnowledge.required(Infusion.TIDE.vial.get());
        bag.check(WorkshopKnowledge.known(player).contains(key), "Missing tide research");
        player.setShiftKeyDown(true);
        ResearchTable.takeSample(new PlayerInteractEvent.RightClickBlock(player, MAIN_HAND, desk, hit(desk)));
        player.setShiftKeyDown(false);
        bag.check(player.getMainHandItem().is(Pyrion.TIDE_PEARL.get()), "Lost research pearl");
        stashHand();
        bag.log("Research=" + key + " recovered specimen at " + desk);
    }

    private void brew(BlockPos pos, BlockPos source) {
        var water = level.getBlockState(source);
        bag.check(water.is(Blocks.WATER) && water.getFluidState().isSource(), "Missing source " + source);
        player.setItemInHand(MAIN_HAND, bag.take(BUCKET, 1));
        var filled = ((BucketPickup) water.getBlock()).pickupBlock(player, level, source, water);
        bag.check(filled.is(WATER_BUCKET), "Bucket pickup failed");
        player.setItemInHand(MAIN_HAND, filled);
        var state = level.getBlockState(pos);
        state.useItemOn(filled, level, player, MAIN_HAND, hit(pos));
        bag.check(player.getMainHandItem().is(BUCKET), "Pot rejected water");
        stashHand();

        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        for (int i = 0; i < 3; i++) {
            insert(pos, Pyrion.TIDE_PEARL.get());
            insert(pos, Pyrion.VIAL.get());
            insert(pos, Pyrion.CRYSTAL.get());
        }
        var drink = Infusion.TIDE.vial.get();
        bag.check(pot.heated() && pot.product() == drink, "Expected heated tide vial recipe");
        state.useWithoutItem(level, player, hit(pos));
        // Advance the two scheduled stages, leaving validation and all consumption to the pot.
        for (int stage = 0; stage < 2; stage++) {
            bag.check(pot.due > 0 && pot.manualBatch(), "Brew stalled at stage " + stage);
            pot.due = level.getGameTime() == 0 ? -1 : level.getGameTime();
            state.tick(level, pos, level.random);
        }
        bag.check(pot.ready() && pot.water == 0, "Incomplete brew");
        state.useWithoutItem(level, player, hit(pos));
        var result = player.getMainHandItem();
        bag.check(result.is(drink) && result.getCount() == 3 && !pot.ready() && !pot.hasIngredients(),
                "Unexpected kettle output " + result);
        stashHand();
    }
}
