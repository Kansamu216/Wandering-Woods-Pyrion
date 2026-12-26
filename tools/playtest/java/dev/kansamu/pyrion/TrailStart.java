package dev.kansamu.pyrion;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.item.Items.*;

final class TrailStart {
    private final TrailBag bag;
    private final ServerLevel level;
    final BlockPos furnace;
    final BlockPos sill;

    TrailStart(TrailBag bag) {
        this.bag = bag;
        level = bag.player.serverLevel();
        furnace = bag.at(1, 3);
        sill = bag.at(-5, 8);
    }

    void build() {
        tools();
        materials();
        TrailGuide.record(bag.player, "materials");
        steel();
        TrailGuide.record(bag.player, "first_ingot");
        alchemy();
        TrailGuide.record(bag.player, "research");
        gear();
        gate();
        bag.log("START armor=4 swords=2 shields=2 totem=1 gate=" + sill + " furnace=" + furnace);
    }

    private void pick(ItemLike result, ItemLike head) {
        bag.craft(result, 3, head, head, head, null, STICK, null, null, STICK, null);
    }

    private void tools() {
        var p = OAK_PLANKS;
        bag.gather(Blocks.OAK_LOG, 9);
        for (int i = 0; i < 5; i++) bag.craft(p, 1, OAK_LOG);
        bag.craft(CRAFTING_TABLE, 2, p, p, p, p);
        bag.install(bag.at(1, 1), Blocks.CRAFTING_TABLE.defaultBlockState());
        for (int i = 0; i < 5; i++) bag.craft(STICK, 1, p, p);
        pick(WOODEN_PICKAXE, p);
        var c = COBBLESTONE;
        bag.gather(Blocks.STONE, 3);
        pick(STONE_PICKAXE, c);
        bag.gather(Blocks.STONE, 8);
        bag.craft(FURNACE, 3, c, c, c, c, null, c, c, c, c);
        bag.install(furnace, Blocks.FURNACE.defaultBlockState());

        bag.gather(Blocks.COAL_ORE, 1);
        bag.gather(Blocks.IRON_ORE, 3);
        bag.cook(RAW_IRON, 3, IRON_INGOT);
        pick(IRON_PICKAXE, IRON_INGOT);
        bag.gather(Blocks.STONE, 19);
        for (int i = 0; i < 2; i++) bag.craft(FURNACE, 3, c, c, c, c, null, c, c, c, c);
    }

    private void materials() {
        // 34 steel, 8 for the smelter and crank, 3 for the crucible and pot, 3 for the bucket.
        bag.gather(Blocks.COAL_ORE, 54);
        bag.gather(Blocks.IRON_ORE, 48);
        bag.gather(Blocks.COPPER_ORE, 6);
        bag.gather(Pyrion.ORE.get(), 29);
        bag.gather(Blocks.DIAMOND_ORE, 1);
        bag.gather(Blocks.CLAY, 4);
        bag.gather(Blocks.SAND, 4);
        bag.gather(WorkshopTrees.JADEVEIN.log.get(), 7);
        bag.gather(WorkshopTrees.REDHEART.log.get(), 10);
        bag.cook(RAW_IRON, 48, IRON_INGOT);
        bag.cook(RAW_COPPER, 11, COPPER_INGOT);
        bag.cook(Pyrion.RAW.get(), 29, Pyrion.CRYSTAL.get());
        bag.cook(COBBLESTONE, 3, STONE);
        bag.cook(STONE, 3, SMOOTH_STONE);
        bag.cook(CLAY_BALL, 6, BRICK);
        for (int i = 0; i < 2; i++) bag.craft(Pyrion.GREEN_BRICK.get(), 2, CLAY_BALL, CLAY_BALL, SAND, SAND);
        bag.cook(Pyrion.GREEN_BRICK.get(), 8, Pyrion.FIREBRICK.get());
    }

    private void steel() {
        var iron = IRON_INGOT;
        var copper = COPPER_INGOT;
        var b = Pyrion.FIREBRICK.get();
        var crystal = Pyrion.CRYSTAL.get();
        bag.craft(BLAST_FURNACE, 3, iron, iron, iron, iron, FURNACE, iron, SMOOTH_STONE, SMOOTH_STONE, SMOOTH_STONE);
        bag.craft(Pyrion.CORE.get(), 3, b, copper, b, copper, FURNACE, copper, b, copper, b);
        bag.craft(Pyrion.STEEL_FURNACE.get(), 3, b, iron, b, crystal, BLAST_FURNACE, crystal, b, iron, b);
        bag.craft(Pyrion.SHAFT.get(), 3, copper, OAK_LOG, copper);
        bag.craft(Pyrion.CRANK.get(), 3, null, null, STICK, null, copper, iron, Pyrion.SHAFT.get(), null, null);

        var forge = bag.at(4, 3);
        var root = forge.east(3).south();
        var handle = forge.west(2);
        bag.install(root, Pyrion.CORE.get().defaultBlockState().setValue(KilnBlock.FACING, Direction.NORTH));
        bag.install(forge, Pyrion.STEEL_FURNACE.get().defaultBlockState().setValue(SteelFurnaceBlock.FACING, Direction.NORTH));
        bag.install(handle, Pyrion.CRANK.get().defaultBlockState());
        var kiln = (Kiln) level.getBlockEntity(root);
        var smelter = (SteelFurnace) level.getBlockEntity(forge);
        var crank = (DriveUnit) level.getBlockEntity(handle);
        bag.check(kiln.directSide() == Direction.WEST, "Kiln outlet disconnected at " + root);
        kiln.setItem(1, bag.take(COAL, 2));
        // 17 crystals exceed the 4,000 mB inlet. Empty it before the last charge.
        for (int charges : new int[]{16, 1}) {
            kiln.setItem(0, bag.take(crystal, charges));
            for (int t = 0; t <= charges * Kiln.DURATION; t++) Kiln.tick(level, root, kiln.getBlockState(), kiln);
            int ingots = charges * Kiln.BATCH / SteelFurnace.FLUID_COST;
            smelter.inventory.setItem(SteelFurnace.IRON, bag.take(iron, ingots));
            smelter.inventory.setItem(SteelFurnace.COAL, bag.take(COAL, ingots));
            for (int t = 0; t < ingots * SteelFurnace.TICKS; t++) {
                if (t % 4 == 0) crank.turn(false);
                SteelFurnace.tick(level, forge, smelter.getBlockState(), smelter);
            }
            var made = smelter.inventory.getItem(SteelFurnace.OUTPUT);
            bag.check(made.is(SteelGear.INGOT.get()) && made.getCount() == ingots && smelter.data.get(1) == 0,
                    "Steel expected=" + ingots + " got=" + made + " liquid=" + smelter.data.get(1));
            bag.keep(smelter.inventory.removeItem(SteelFurnace.OUTPUT, ingots));
            bag.check(smelter.inventory.isEmpty(), "Steel inputs left over");
            bag.log("STEEL crystals=" + charges + " ingots=" + ingots + " crankTicks=" + ingots * SteelFurnace.TICKS);
        }
        SteelFurnace.tick(level, forge, smelter.getBlockState(), smelter);
    }

    private BlockPos find(Block block) {
        var center = new ChunkPos(bag.base);
        var found = new ArrayList<BlockPos>();
        for (int r = 0; r <= 9; r++) {
            for (var pos : ChunkPos.rangeClosed(center, r).toList()) {
                if (pos.getChessboardDistance(center) != r) continue;
                level.getChunk(pos.x, pos.z).findBlocks(state -> state.is(block)
                                && (block != Blocks.WATER || state.getFluidState().isSource()),
                        (at, state) -> {
                            if (found.isEmpty()) found.add(at.immutable());
                        });
                if (!found.isEmpty()) return found.getFirst();
            }
        }
        throw new IllegalStateException("No natural " + block + " within 9 chunks of " + center);
    }

    private void water() {
        var pos = find(Blocks.WATER);
        var bucket = bag.take(BUCKET, 1);
        var filled = ((BucketPickup) Blocks.WATER).pickupBlock(bag.player, level, pos, level.getBlockState(pos));
        if (!filled.is(WATER_BUCKET)) {
            bag.keep(bucket);
            throw new IllegalStateException("Failed to collect water at " + pos);
        }
        bucket.shrink(1);
        bag.keep(filled);
    }

    private void gatherString() {
        for (var spider : level.getEntitiesOfClass(Spider.class, new AABB(bag.base).inflate(128))) {
            if (spider.isAlive() && !spider.hasCustomName() && !spider.isVehicle()) hunt(spider);
            if (bag.count(STRING) > 0) return;
        }
        var pos = find(Blocks.COBWEB);
        bag.gather(Blocks.STONE, 2);
        bag.craft(STONE_SWORD, 1, COBBLESTONE, COBBLESTONE, STICK);
        var sword = bag.take(STONE_SWORD, 1);
        var state = level.getBlockState(pos);
        var drops = Block.getDrops(state, level, pos, null, bag.player, sword);
        bag.check(drops.stream().anyMatch(stack -> stack.is(STRING)) && level.destroyBlock(pos, false, bag.player),
                "Failed to cut cobweb at " + pos);
        sword.mineBlock(level, state, pos, bag.player);
        bag.keep(sword);
        drops.forEach(bag::keep);
        bag.log("STRING web=" + pos);
    }

    private void hunt(Mob target) {
        var area = target.getBoundingBox().inflate(2);
        var before = level.getEntitiesOfClass(ItemEntity.class, area);
        for (int hit = 0; hit < 160 && target.isAlive(); hit++) {
            bag.player.attack(target);
            for (int i = 0; i < 10 && target.isAlive(); i++) target.baseTick();
        }
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, area)) {
            if (!drop.isAlive() || before.contains(drop)) continue;
            bag.keep(drop.getItem().copy());
            drop.discard();
        }
        bag.log("HUNT " + target.getType() + " at=" + target.blockPosition()
                + " leather=" + bag.count(LEATHER) + " string=" + bag.count(STRING));
    }

    private void gatherLeather() {
        var animals = level.getEntitiesOfClass(Animal.class, new AABB(bag.base).inflate(192),
                a -> (a instanceof Cow || a instanceof AbstractHorse horse && !horse.isTamed())
                        && a.isAlive() && !a.isBaby() && !a.hasCustomName() && !a.isLeashed() && !a.isVehicle());
        // Leave a breeding pair for food production whenever other animals suffice.
        var cows = animals.stream().filter(Cow.class::isInstance).limit(2).toList();
        animals.removeAll(cows);
        animals.addAll(cows);
        for (var animal : animals) {
            if (bag.count(LEATHER) >= 2) break;
            hunt(animal);
        }
        bag.check(bag.count(LEATHER) >= 2, "Need 2 leather from local herds, got " + bag.count(LEATHER));
    }

    private void alchemy() {
        var copper = COPPER_INGOT;
        var iron = IRON_INGOT;
        var jade = WorkshopTrees.JADEVEIN;
        var red = WorkshopTrees.REDHEART;
        var board = jade.planks.get();
        var plank = red.planks.get();
        for (int i = 0; i < 2; i++) bag.craft(board, 1, jade.log.get());
        for (int i = 0; i < 3; i++) bag.craft(plank, 1, red.log.get());
        bag.craft(Pyrion.CRUCIBLE.get(), 3, copper, null, copper, BRICK, iron, BRICK, null, BRICK, null);
        bag.craft(Pyrion.FRAME.get(), 3, board, null, board, STICK, null, STICK, board, null, board);
        bag.craft(Pyrion.RESEARCH_TABLE.get(), 3, OAK_PLANKS, OAK_PLANKS, OAK_PLANKS, STICK, Pyrion.FRAME.get(), STICK);
        var desk = bag.at(-1, 3);
        bag.install(desk, Pyrion.RESEARCH_TABLE.get().defaultBlockState());
        bag.craft(Pyrion.BREW_POT.get(), 3, copper, null, copper, iron, Pyrion.CRUCIBLE.get(), iron, BRICK, BRICK, BRICK);
        bag.craft(CAMPFIRE, 3, null, STICK, null, STICK, COAL, STICK, OAK_LOG, OAK_LOG, OAK_LOG);
        bag.craft(BUCKET, 3, iron, null, iron, null, iron, null);
        var pot = bag.at(-4, 3).above();
        bag.install(pot.below(), Blocks.CAMPFIRE.defaultBlockState());
        bag.install(pot, Pyrion.BREW_POT.get().defaultBlockState());

        var held = bag.player.getMainHandItem();
        bag.player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        try {
            for (var tree : new Block[]{jade.log.get(), red.log.get()}) {
                use(desk, tree);
                use(desk, null);
            }
            var known = WorkshopKnowledge.known(bag.player);
            bag.check(known.contains("glue") && known.contains("thread"), "Wood research failed " + known);
            gatherLeather();
            gatherString();
            water();
            use(pot, WATER_BUCKET);
            // The second pair of glue portions supplies the return workshop's pipe recipe.
            brew(pot, board, CLAY_BALL, 2, WorkshopMaterials.GLUE.get());
            brew(pot, plank, STRING, 1, WorkshopMaterials.THREAD.get());
            water();
            use(pot, WATER_BUCKET);
            brew(pot, plank, LEATHER, 2, AlchemyMaterials.LEATHER.get());
        } finally {
            bag.player.setItemInHand(MAIN_HAND, held);
        }
    }

    private void use(BlockPos pos, ItemLike item) {
        var state = level.getBlockState(pos);
        var hit = new BlockHitResult(pos.getCenter().add(0, .5, 0), Direction.UP, pos, false);
        if (item == null) {
            state.useWithoutItem(level, bag.player, hit);
        } else {
            var input = bag.take(item, 1);
            bag.player.setItemInHand(MAIN_HAND, input);
            state.useItemOn(input, level, bag.player, MAIN_HAND, hit);
        }
        var rest = bag.player.getMainHandItem();
        bag.player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
        boolean accepted = item == null || rest.isEmpty() || rest.is(BUCKET);
        bag.keep(rest);
        bag.check(accepted, "Station at " + pos + " rejected " + item);
    }

    private void brew(BlockPos pos, ItemLike source, ItemLike receiver, int portions, ItemLike product) {
        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        for (int i = 0; i < portions; i++) {
            use(pos, Pyrion.CRYSTAL.get());
            use(pos, source);
            use(pos, receiver);
        }
        use(pos, null);
        for (int phase = 0; phase < 2; phase++) {
            bag.check(pot.due > 0 && pot.manualBatch(), "Kettle stopped making " + product);
            pot.due = level.getGameTime();
            pot.getBlockState().tick(level, pos, level.random);
        }
        bag.check(pot.ready(), "No kettle output for " + product);
        use(pos, null);
        bag.check(bag.count(product) == portions * 2, "Unexpected kettle yield for " + product);
    }

    private void gear() {
        var steel = SteelGear.INGOT.get();
        var lining = AlchemyMaterials.LEATHER.get();
        var plank = WorkshopTrees.REDHEART.planks.get();
        var grip = WorkshopTrees.GRIP.get();
        var glue = WorkshopMaterials.GLUE.get();
        bag.craft(SteelGear.HELMET.get(), 3, steel, steel, steel, steel, lining, steel);
        bag.craft(SteelGear.CHEST.get(), 3, steel, lining, steel, steel, steel, steel, steel, steel, steel);
        bag.craft(SteelGear.LEGS.get(), 3, steel, steel, steel, steel, lining, steel, steel, null, steel);
        bag.craft(SteelGear.BOOTS.get(), 3, steel, null, steel, steel, lining, steel);
        bag.craft(grip, 1, plank, WorkshopMaterials.THREAD.get(), plank);
        for (int i = 0; i < 2; i++) {
            bag.craft(SteelGear.SWORD.get(), 1, steel, steel, grip);
            bag.craft(PyrionShield.STEEL.get(), 3, plank, steel, plank, steel, glue, steel, null, plank, null);
        }
        bag.check(bag.count(SteelGear.HELMET.get()) == 1 && bag.count(SteelGear.CHEST.get()) == 1
                && bag.count(SteelGear.LEGS.get()) == 1 && bag.count(SteelGear.BOOTS.get()) == 1
                && bag.count(SteelGear.SWORD.get()) == 2 && bag.count(PyrionShield.STEEL.get()) == 2,
                "Incomplete steel loadout");
    }

    private void gate() {
        var crystal = Pyrion.CRYSTAL.get();
        bag.craft(Pyrion.TOTEM.get(), 2, STICK, crystal);
        bag.craft(Pyrion.GROVE_SILL.get(), 3, null, crystal, null, crystal, DIAMOND, crystal, null, crystal, null);
        for (int y = 0; y <= 4; y++) {
            for (int x = -1; x <= 2; x++) {
                var block = GroveFrame.material(x, y);
                if (block == null || block == Blocks.AIR) continue;
                var state = block.defaultBlockState();
                if (y == 4) state = state.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
                bag.install(sill.east(x).above(y), state);
            }
        }
        bag.check(bag.count(Pyrion.TOTEM.get()) == 1 && level.getBlockState(sill).is(Pyrion.GROVE_SILL.get())
                && GroveFrame.matches(level, sill), "Gate incomplete at " + sill);
    }
}
