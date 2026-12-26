package dev.kansamu.pyrion;

import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.item.Items.*;

final class TrailFood {
    private final TrailBag bag;
    private final ServerLevel level;
    private final long start = System.nanoTime();
    private BlockPos plot;
    private int grassCut;

    private TrailFood(TrailBag bag) {
        this.bag = bag;
        level = bag.player.serverLevel();
    }

    static void prepare(TrailBag bag) {
        new TrailFood(bag).run();
    }

    private int cooked() {
        return bag.count(COOKED_BEEF) + bag.count(COOKED_PORKCHOP);
    }

    private int missing() {
        return 32 - cooked() - bag.count(BEEF) - bag.count(PORKCHOP);
    }

    private void budget() {
        bag.check(System.nanoTime() - start < 25_000_000_000L,
                "Food search timed out, retry with stock retained. Missing " + missing());
    }

    private void run() {
        bag.check(!bag.player.isCreative() && !bag.player.isSpectator(), "Survival required");
        if (missing() > 0) {
            ItemStack held = bag.player.getMainHandItem();
            bag.player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            try {
                hunt();
            } finally {
                bag.player.setItemInHand(MAIN_HAND, held);
            }
        }
        cook(BEEF, COOKED_BEEF);
        cook(PORKCHOP, COOKED_PORKCHOP);
        bag.log("Food steak=" + bag.count(COOKED_BEEF) + " cooked pork=" + bag.count(COOKED_PORKCHOP));
        bag.check(cooked() >= 32, "Insufficient livestock near workshop, retry after chunks tick. Meals=" + cooked());
    }

    private void cook(Item raw, Item meal) {
        int n = Math.min(32 - cooked(), bag.count(raw));
        if (n <= 0) return;
        int coal = (n + 7) / 8 - bag.count(COAL);
        if (coal > 0) bag.gather(Blocks.COAL_ORE, coal);
        bag.cook(raw, n, meal);
    }

    private void hunt() {
        var herd = level.getEntitiesOfClass(Animal.class, new AABB(bag.base).inflate(192, 96, 192),
                a -> (a.getType() == EntityType.COW || a.getType() == EntityType.PIG)
                        && a.isAlive() && !a.hasCustomName() && !a.isLeashed() && !a.isVehicle());
        herd.sort(Comparator.comparingDouble(a -> a.blockPosition().distSqr(bag.base)));
        var cows = herd.stream().filter(Cow.class::isInstance).map(Cow.class::cast).toList();
        bag.log("Loaded cows=" + cows.size() + " pigs=" + (herd.size() - cows.size()));
        if (cows.size() >= 2) {
            herd.remove(cows.getFirst());
            herd.remove(cows.get(1));
        }
        for (Animal animal : herd) {
            if (missing() <= 0) return;
            harvest(animal);
        }
        if (missing() <= 0 || cows.size() < 2) return;

        Cow first = cows.getFirst();
        Cow second = cows.get(1);
        int births = 0;
        while (missing() > 0 && births < 32) {
            budget();
            feed(first);
            feed(second);
            bag.check(first.canMate(second), "Cows did not accept wheat");
            var area = first.getBoundingBox().inflate(2);
            var before = level.getEntitiesOfClass(Cow.class, area);
            first.spawnChildFromBreeding(level, second);
            var calves = level.getEntitiesOfClass(Cow.class, area, c -> c.isBaby() && !before.contains(c));
            bag.check(calves.size() == 1, "Breeding did not yield a calf");
            births++;
            harvest(calves.getFirst());
        }
        bag.log("Calves raised=" + births);
    }

    private void harvest(Animal animal) {
        budget();
        if (animal.isBaby()) animal.setAge(0);
        AABB area = animal.getBoundingBox().inflate(2);
        collect(area, () -> {
            for (int hit = 0; hit < 64 && animal.isAlive(); hit++) {
                bag.player.attack(animal);
                // Advance the victim's normal hurt cooldown between bare-handed attacks.
                for (int i = 0; i < 10 && animal.isAlive(); i++) animal.baseTick();
            }
        });
        bag.check(!animal.isAlive(), "Failed to hunt " + animal.blockPosition());
    }

    private void collect(AABB area, Runnable action) {
        var before = level.getEntitiesOfClass(ItemEntity.class, area);
        action.run();
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, area)) {
            if (before.contains(drop) || !drop.isAlive()) continue;
            bag.keep(drop.getItem().copy());
            drop.discard();
        }
    }

    private void feed(Cow cow) {
        if (cow.isInLove()) return;
        if (bag.count(WHEAT) == 0) growWheat();
        cow.setAge(0);
        use(WHEAT, () -> cow.mobInteract(bag.player, MAIN_HAND));
    }

    private void use(Item item, Runnable action) {
        bag.player.setItemInHand(MAIN_HAND, bag.take(item, 1));
        try {
            action.run();
        } finally {
            ItemStack rest = bag.player.getMainHandItem();
            bag.player.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
            if (!rest.isEmpty()) bag.keep(rest);
        }
    }

    private void useOnSoil(Item item) {
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(plot), Direction.UP, plot.below(), false);
        use(item, () -> bag.player.getMainHandItem().useOn(new UseOnContext(bag.player, MAIN_HAND, hit)));
    }

    private void growWheat() {
        if (plot == null) plot = findPlot();
        if (!level.getBlockState(plot).is(Blocks.WHEAT)) {
            if (bag.count(WHEAT_SEEDS) == 0) findSeed();
            if (!level.getBlockState(plot.below()).is(Blocks.FARMLAND)) {
                if (bag.count(WOODEN_HOE) == 0) {
                    int boards = bag.count(STICK) >= 2 ? 2 : 4;
                    if (bag.count(OAK_PLANKS) < boards) {
                        if (bag.count(OAK_LOG) == 0) bag.gather(Blocks.OAK_LOG, 1);
                        bag.craft(OAK_PLANKS, 1, OAK_LOG);
                    }
                    if (bag.count(STICK) < 2) bag.craft(STICK, 1, OAK_PLANKS, OAK_PLANKS);
                    bag.craft(WOODEN_HOE, 2, OAK_PLANKS, OAK_PLANKS, null, STICK, null, STICK);
                }
                useOnSoil(WOODEN_HOE);
            }
            useOnSoil(WHEAT_SEEDS);
        }
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        for (int i = 0; i < 512; i++) {
            var state = level.getBlockState(plot);
            bag.check(state.is(wheat), "Wheat planting failed at " + plot);
            if (wheat.isMaxAge(state)) {
                collect(new AABB(plot).inflate(1), () -> bag.player.gameMode.destroyBlock(plot));
                bag.check(bag.count(WHEAT) > 0, "No wheat harvested");
                return;
            }
            state.randomTick(level, plot, level.random);
        }
        bag.check(false, "Wheat stalled, retry in daylight at " + plot);
    }

    private BlockPos findPlot() {
        BlockPos soil = null;
        for (BlockPos p : BlockPos.spiralAround(bag.base, 48, Direction.EAST, Direction.SOUTH)) {
            if (!level.hasChunkAt(p)) continue;
            var top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, p);
            if (level.getBlockState(top.below()).is(Blocks.WHEAT)) top = top.below();
            if (level.getRawBrightness(top, 0) < 9) continue;
            if (!level.isEmptyBlock(top) && !level.getBlockState(top).is(Blocks.WHEAT)) continue;
            var ground = level.getBlockState(top.below());
            if (ground.is(Blocks.FARMLAND)) return top;
            if (soil == null && (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT))) soil = top;
        }
        bag.check(soil != null, "No nearby soil for wheat");
        return soil;
    }

    private void findSeed() {
        for (BlockPos p : BlockPos.spiralAround(bag.base, 64, Direction.EAST, Direction.SOUTH)) {
            if (grassCut >= 128) break;
            if (!level.hasChunkAt(p)) continue;
            var grass = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, p).below();
            if (!level.getBlockState(grass).is(Blocks.SHORT_GRASS)) continue;
            budget();
            grassCut++;
            collect(new AABB(grass).inflate(1), () -> bag.player.gameMode.destroyBlock(grass));
            if (bag.count(WHEAT_SEEDS) > 0) return;
        }
        bag.check(false, "No wheat seeds after cutting " + grassCut + " grass");
    }
}
