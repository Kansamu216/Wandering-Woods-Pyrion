package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One inventory. Flat-world resources are fixtures. Never count this as unaided survival. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ExpeditionContinuitySurvey {
    @GameTest(template = "root_walk_test", batch = "pyrion_continuity", timeoutTicks = 1600)
    public static void fromEmptyToEstuary(GameTestHelper test) {
        NaturalWorld.enable(test);
        new Run(test).start();
    }

    private static final class Run {
        final GameTestHelper test;
        final ServerLevel home, woods;
        final FakePlayer player;
        final BlockPos sill, desk, pot, steel;
        final InteractionHand hand = InteractionHand.MAIN_HAND;
        AbstractFurnaceBlockEntity oven;
        SteelFurnace furnace;
        int paused;
        final ItemLike jade = WorkshopTrees.JADEVEIN.log.get(), red = WorkshopTrees.REDHEART.log.get();
        final ItemLike board = WorkshopTrees.JADEVEIN.planks.get();
        final ItemLike iron = Items.IRON_INGOT, copper = Items.COPPER_INGOT, crystal = Pyrion.CRYSTAL.get();

        Run(GameTestHelper test) {
            this.test = test;
            home = test.getLevel();
            woods = home.getServer().getLevel(GroveTravel.WOODS);
            sill = pos(4, 11);
            desk = pos(2, 7);
            pot = pos(4, 7);
            steel = pos(4, 3);
            // No login, network or player-list mutation. GroveTravel still selects and validates both ends.
            player = new FakePlayer(home, new GameProfile(UUID.randomUUID(), "PyrionRoute")) {
                @Override public boolean teleportTo(ServerLevel level, double x, double y, double z,
                        Set<RelativeMovement> relative, float yaw, float pitch) {
                    if (!relative.isEmpty()) return false;
                    setServerLevel(level);
                    gameMode.setLevel(level);
                    moveTo(x, y, z, yaw, pitch);
                    return level() == level;
                }
            };
        }

        BlockPos pos(int x, int z) { return test.absolutePos(new BlockPos(x, 2, z)); }

        void log(String event) {
            test.assertTrue(player.isAlive() && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL,
                    "Lost survival player");
            System.out.println("EXPEDITION continuous=assisted player=" + player.getUUID() + " tick=" + test.getTick()
                    + " world=" + player.level().dimension().location() + " pos=" + player.blockPosition()
                    + " journal=" + FieldJournal.snapshot(player) + " " + event);
        }

        int count(ItemLike item) { return player.getInventory().countItem(item.asItem()); }

        ItemStack take(ItemLike item, int n) {
            for (var stack : player.getInventory().items) {
                if (stack.is(item.asItem()) && stack.getCount() >= n) return stack.split(n);
            }
            throw new IllegalStateException("Need " + n + " " + item + ", have " + count(item));
        }

        void keep(ItemStack stack) {
            test.assertTrue(!stack.isEmpty(), "Empty yield");
            FieldJournal.receive(player, stack);
            player.addItem(stack);
            test.assertTrue(stack.isEmpty(), "Inventory overflow " + stack);
        }

        void hold(ItemLike item) {
            var bag = player.getInventory();
            var old = player.getMainHandItem();
            if (item == null ? old.isEmpty() : old.is(item.asItem())) return;
            for (int i = 0; i < bag.items.size(); i++) {
                var stack = bag.items.get(i);
                if (item == null ? stack.isEmpty() : stack.is(item.asItem())) {
                    player.setItemInHand(hand, stack);
                    bag.setItem(i, old);
                    return;
                }
            }
            throw new IllegalStateException("Cannot select " + item);
        }

        void craft(ItemLike result, int width, ItemLike... slots) {
            var input = new ItemStack[slots.length];
            for (int i = 0; i < slots.length; i++)
                input[i] = slots[i] == null ? ItemStack.EMPTY : take(slots[i], 1);
            var made = SurvivalSurvey.craft(test, width, input);
            test.assertTrue(made.is(result.asItem()), "Expected " + result + " got " + made);
            keep(made);
        }

        void install(BlockPos pos, BlockState state) {
            test.assertTrue(home.isEmptyBlock(pos), "Occupied " + pos);
            SurvivalSurvey.install(test, pos, state, take(state.getBlock(), 1));
        }

        void cook(ItemLike item, int amount, ItemLike out) {
            keep(SurvivalSurvey.smelt(test, oven, take(item, amount), out.asItem()));
        }

        BlockHitResult aim(BlockPos target) {
            var level = player.serverLevel();
            var shape = level.getBlockState(target).getShape(level, target);
            var point = Vec3.atLowerCornerOf(target).add(shape.bounds().getCenter());
            var eye = player.getEyePosition();
            var hit = level.clip(new ClipContext(eye, point, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            test.assertTrue(hit.getType() == HitResult.Type.BLOCK && target.equals(hit.getBlockPos())
                    && eye.distanceTo(hit.getLocation()) <= player.blockInteractionRange(),
                    "Cannot reach " + target + " from " + eye + " hit " + hit.getBlockPos());
            return hit;
        }

        void mine(BlockPos target, Block block) {
            var level = player.serverLevel();
            var state = level.getBlockState(target);
            test.assertTrue(state.is(block) && player.hasCorrectToolForDrops(state), "Wrong block/tool at " + target);
            aim(target);
            var tool = player.getMainHandItem();
            var drops = Block.getDrops(state, level, target, null, player, tool);
            test.assertTrue(!drops.isEmpty() && level.destroyBlock(target, false, player), "No harvest " + target);
            tool.mineBlock(level, state, target, player);
            drops.forEach(this::keep);
        }

        void gather(Block block, int n) {
            var target = pos(10, 2);
            player.setPos(target.south(2).getBottomCenter());
            for (int i = 0; i < n; i++) {
                test.assertTrue(home.isEmptyBlock(target) && home.setBlockAndUpdate(target, block.defaultBlockState()),
                        "Fixture blocked " + target);
                mine(target, block);
            }
        }

        void pick(ItemLike tool, ItemLike head) {
            craft(tool, 3, head,head,head, null,Items.STICK,null, null,Items.STICK,null);
            hold(tool);
        }

        void start() {
            test.assertTrue(woods != null && player.getInventory().isEmpty(), "Not an empty start");
            log("stage=empty seed=" + woods.getSeed() + " assists=flat_resource_blocks,water_heat,loot_to_bag,"
                    + "recipe_grid,station_placement,fast_smelt_steel_press,manual_journal_events,position_steps,"
                    + "arrival_job,fake_dimension_switch,cooldown_ticks,known_coordinates,restore_shared_samples");
            var p = Items.OAK_PLANKS;
            gather(Blocks.OAK_LOG, 7);
            for (int i = 0; i < 6; i++) craft(p, 1, Items.OAK_LOG);
            craft(Items.CRAFTING_TABLE, 2, p,p,p,p);
            install(pos(1, 1), Blocks.CRAFTING_TABLE.defaultBlockState());
            for (int i = 0; i < 4; i++) craft(Items.STICK, 1, p,p);
            pick(Items.WOODEN_PICKAXE, p);
            var c = Items.COBBLESTONE;
            gather(Blocks.STONE, 3);
            pick(Items.STONE_PICKAXE, c);
            gather(Blocks.STONE, 27);
            for (int i = 0; i < 3; i++) craft(Items.FURNACE, 3, c,c,c, c,null,c, c,c,c);
            install(pos(1, 3), Blocks.FURNACE.defaultBlockState());
            oven = (AbstractFurnaceBlockEntity) home.getBlockEntity(pos(1, 3));
            gather(Blocks.COAL_ORE, 20);
            gather(Blocks.IRON_ORE, 25);
            oven.setItem(1, take(Items.COAL, 11));
            cook(Items.RAW_IRON, 25, iron);
            pick(Items.IRON_PICKAXE, iron);
            gather(Blocks.COPPER_ORE, 8);
            gather(Pyrion.ORE.get(), 11);
            gather(Blocks.DIAMOND_ORE, 1);
            gather(Blocks.CLAY, 4);
            gather(Blocks.SAND, 4);
            gather(WorkshopTrees.JADEVEIN.log.get(), 7);
            gather(WorkshopTrees.REDHEART.log.get(), 7);
            log("stage=stock raw=" + count(Pyrion.RAW.get()) + " jade=" + count(jade) + " red=" + count(red)
                    + " diamonds=" + count(Items.DIAMOND) + " iron=" + count(iron) + " copper=" + count(Items.RAW_COPPER));
            cook(Items.RAW_COPPER, 16, copper);
            cook(Pyrion.RAW.get(), 11, crystal);
            cook(c, 3, Items.STONE);
            cook(Items.STONE, 3, Items.SMOOTH_STONE);
            cook(Items.CLAY_BALL, 9, Items.BRICK);
            for (int i = 0; i < 2; i++)
                craft(Pyrion.GREEN_BRICK.get(), 2, Items.CLAY_BALL,Items.CLAY_BALL,Items.SAND,Items.SAND);
            var b = Pyrion.FIREBRICK.get();
            cook(Pyrion.GREEN_BRICK.get(), 8, b);
            var s = Items.SMOOTH_STONE;
            craft(Items.BLAST_FURNACE, 3, iron,iron,iron, iron,Items.FURNACE,iron, s,s,s);
            craft(Pyrion.CORE.get(), 3, b,copper,b, copper,Items.FURNACE,copper, b,copper,b);
            craft(Pyrion.STEEL_FURNACE.get(), 3, b,iron,b, crystal,Items.BLAST_FURNACE,crystal, b,iron,b);
            craft(Pyrion.SHAFT.get(), 3, copper,Items.OAK_LOG,copper);
            for (int i = 0; i < 2; i++)
                craft(Pyrion.CRANK.get(), 3, null,null,Items.STICK, null,copper,iron, Pyrion.SHAFT.get(),null,null);
            var root = steel.east(3).south();
            install(root, Pyrion.CORE.get().defaultBlockState().setValue(KilnBlock.FACING, Direction.NORTH));
            install(steel, Pyrion.STEEL_FURNACE.get().defaultBlockState().setValue(SteelFurnaceBlock.FACING, Direction.NORTH));
            install(steel.west(2), Pyrion.CRANK.get().defaultBlockState());
            var kiln = (Kiln) home.getBlockEntity(root);
            furnace = (SteelFurnace) home.getBlockEntity(steel);
            test.assertTrue(kiln.directSide() == Direction.WEST, "No direct kiln connection");
            kiln.setItem(0, take(crystal, 1));
            kiln.setItem(1, take(Items.COAL, 1));
            feed(1);
            player.setPos(steel.west(2).north().getBottomCenter());
            // Never add callbacks while GameTestInfo is iterating its timer map.
            test.onEachTick(this::tick);
        }

        GroveArrival arrival;
        boolean returning;
        long studyStarted = -1;

        void tick() {
            long tick = test.getTick();
            if (tick == 110 || (tick >= 141 && tick < 261 && (tick - 141) % 4 == 0)) {
                ExpeditionSurvey.crank(test, steel, 0);
            } else if (tick == 130) {
                paused = furnace.data.get(0);
                test.assertTrue(paused > 0 && !furnace.working()
                        && ((Kiln) home.getBlockEntity(steel.east(3).south())).isEmpty() && furnace.data.get(1) == 250,
                        "Crank did not stop after one crystal");
            } else if (tick == 140) {
                test.assertTrue(furnace.data.get(0) == paused, "Lost progress");
                log("stage=paused progress=" + paused + " liquid=250");
            } else if (tick == 270) {
                collectSteel(1, 125);
                test.assertTrue(count(crystal) == 8, "Starter crystal bill");
                log("stage=first_ingot crystalsSpent=3 remainingMb=125");
                gate();
                enter(false);
            } else if (arrival != null) {
                advanceArrival();
            } else if (studyStarted >= 0) {
                long elapsed = tick - studyStarted;
                if (elapsed == 50) brew();
                if (elapsed == 140) {
                    interact(pot, null, 0, 0);
                    test.assertTrue(count(WorkshopMaterials.GLUE.get()) == 2, "Missing glue");
                    upgrade();
                }
            }
        }

        void feed(int n) {
            furnace.inventory.setItem(SteelFurnace.IRON, take(iron, n));
            furnace.inventory.setItem(SteelFurnace.COAL, take(Items.COAL, n));
        }

        void collectSteel(int n, int remaining) {
            var product = furnace.inventory.removeItem(SteelFurnace.OUTPUT, 64);
            test.assertTrue(product.is(SteelGear.INGOT.get()) && product.getCount() == n
                    && furnace.inventory.isEmpty() && furnace.data.get(1) == remaining, "Steel settlement " + product);
            keep(product);
        }

        void gate() {
            craft(Pyrion.TOTEM.get(), 2, Items.STICK, crystal);
            craft(Pyrion.GROVE_SILL.get(), 3, null,crystal,null, crystal,Items.DIAMOND,crystal, null,crystal,null);
            craft(board, 1, jade);
            for (int y = 0; y <= 4; y++) for (int x = -1; x <= 2; x++) {
                var material = GroveFrame.material(x, y);
                if (material == null || material == Blocks.AIR) continue;
                var state = material.defaultBlockState();
                if (y == 4) state = state.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
                install(sill.east(x).above(y), state);
            }
            test.assertTrue(GroveFrame.matches(home, sill) && count(crystal) == 3 && count(Items.DIAMOND) == 0,
                    "Gate bill or frame");
            player.setPos(sill.above().getBottomCenter());
            log("stage=gate totemCost=1 sillCost=4 diamondCost=1");
        }

        void enter(boolean again) {
            hold(Pyrion.TOTEM.get());
            for (int i = 0; i < 40; i++) player.getCooldowns().tick();
            test.assertTrue(player.level() == home && player.blockPosition().equals(sill.above())
                    && sill.equals(GroveFrame.threshold(home, aim(sill).getBlockPos()))
                    && GroveFrame.matches(home, sill) && !player.getCooldowns().isOnCooldown(Pyrion.TOTEM.get()),
                    "Gate unavailable");
            // The production queue looks up logged-in players by UUID. Drive the same job directly.
            returning = again;
            arrival = new GroveArrival(woods, sill, new BlockPos(player.getId(), 0, 0));
        }

        void advanceArrival() {
            if (!arrival.advance()) {
                // Give chunk workers time on the uncapped GameTest server.
                java.util.concurrent.locks.LockSupport.parkNanos(10_000_000L);
                return;
            }
            try {
                var feet = arrival.result();
                test.assertTrue(HighwoodPlan.ARRIVAL.equals(feet) && GroveTravel.safe(woods, feet)
                        && GroveTravel.arrive(player, woods, sill, feet, true)
                        && player.level() == woods && player.blockPosition().equals(feet)
                        && sill.equals(GroveTravel.origin(player.getPersistentData(), home)), "Arrival failed");
            } finally {
                arrival.release();
                arrival = null;
            }
            log("stage=" + (returning ? "reentry" : "arrival"));
            if (returning) estuary();
            else samples();
        }

        void step(BlockPos feet) {
            test.assertTrue(woods.getBlockState(feet.below()).isCollisionShapeFullBlock(woods, feet.below())
                    && woods.getFluidState(feet).isEmpty()
                    && !woods.getBlockCollisions(player, player.getBoundingBox().move(
                            feet.getBottomCenter().subtract(player.position()))).iterator().hasNext(),
                    "Trail blocked at " + feet);
            player.setPos(feet.getBottomCenter());
        }

        int trailX(int z) { return z < ResinBend.START ? HighwoodPlan.roadX(z) : ResinBend.x(z); }

        void samples() {
            var route = new ArrayList<BlockPos>();
            for (int z = HighwoodPlan.ARRIVAL.getZ(); z <= ResinBend.MID; z++) {
                int next = z == ResinBend.MID ? trailX(z) : trailX(z + 1);
                for (int x = trailX(z); ; x += Integer.compare(next, x)) {
                    var feet = new BlockPos(x, HighwoodPlan.pathY(z), z);
                    test.assertTrue(Math.abs(feet.getY() - player.blockPosition().getY()) <= 1, "Trail rise " + feet);
                    step(feet);
                    route.add(feet);
                    if (x == next) break;
                }
            }
            test.assertTrue(player.blockPosition().equals(ResinBend.site(0, 0)), "Missed bend");
            hold(Items.IRON_PICKAXE);
            for (int side : new int[]{-1, 1}) {
                var ore = ResinBend.site(-3, side);
                var saved = woods.getBlockState(ore);
                try {
                    mine(ore, Pyrion.RING_ORE.get());
                } finally {
                    woods.setBlockAndUpdate(ore, saved);
                }
            }
            var knot = ResinBend.site(3, -1).above();
            var state = woods.getBlockState(knot);
            test.assertTrue(state.is(Pyrion.SAP_KNOT.get()), "Missing bend knot");
            try {
                if (!state.getValue(SapKnot.RIPE)) {
                    test.assertTrue(woods.getBlockTicks().hasScheduledTick(knot, state.getBlock()), "Missing regrowth");
                    log("assist=advance_shared_knot_regrowth");
                    state.tick(woods, knot, woods.random);
                }
                hold(null);
                woods.getBlockState(knot).useWithoutItem(woods, player, aim(knot));
                test.assertTrue(!woods.getBlockState(knot).getValue(SapKnot.RIPE), "Resin untouched");
            } finally {
                woods.setBlockAndUpdate(knot, state);
            }
            FieldJournal.reviewInventory(player);
            test.assertTrue(count(Pyrion.RAW_RING.get()) == 2 && count(Pyrion.RING_RESIN.get()) == 1
                    && (FieldStudy.IRON.evidence(FieldJournal.snapshot(player)) & FieldStudy.SAMPLE) != 0,
                    "Missing field samples");
            log("stage=bend ring=2 resin=1 steps=" + route.size());
            for (var feet : route.reversed()) step(feet);
            var exit = GroveLanding.get(woods).exit();
            log("stage=return_trail assist=step_to_exit exit=" + exit);
            step(exit.above());
            hold(Pyrion.TOTEM.get());
            for (int i = 0; i < 40; i++) player.getCooldowns().tick();
            var context = new UseOnContext(player, hand, aim(exit));
            test.assertTrue(Pyrion.TOTEM.get().useOn(context).consumesAction() && player.level() == home
                    && player.blockPosition().equals(sill.above()) && count(Pyrion.RAW_RING.get()) == 2
                    && count(Pyrion.RING_RESIN.get()) == 1, "Totem return or cargo lost");
            log("stage=home ring=2 resin=1");
            research();
        }

        void interact(BlockPos pos, ItemLike item, double x, double z) {
            hold(item);
            var hit = new BlockHitResult(pos.getCenter().add(x, .5, z), Direction.UP, pos, false);
            var state = home.getBlockState(pos);
            if (item == null) state.useWithoutItem(home, player, hit);
            else state.useItemOn(player.getMainHandItem(), home, player, hand, hit);
        }

        void research() {
            cook(Pyrion.RAW_RING.get(), 2, Pyrion.RING_INGOT.get());
            var b = Items.BRICK;
            for (int i = 0; i < 2; i++)
                craft(Pyrion.CRUCIBLE.get(), 3, copper,null,copper, b,iron,b, null,b,null);
            craft(Pyrion.BREW_POT.get(), 3, copper,null,copper, iron,Pyrion.CRUCIBLE.get(),iron, b,b,b);
            craft(Items.BUCKET, 3, iron,null,iron, null,iron,null);
            craft(board, 1, jade);
            craft(Pyrion.FRAME.get(), 3, board,null,board, Items.STICK,null,Items.STICK, board,null,board);
            var p = Items.OAK_PLANKS;
            craft(Pyrion.RESEARCH_TABLE.get(), 3, p,p,p, Items.STICK,Pyrion.FRAME.get(),Items.STICK);
            install(desk, Pyrion.RESEARCH_TABLE.get().defaultBlockState());
            player.setPos(desk.south().getBottomCenter());
            interact(desk, Pyrion.CRUCIBLE.get(), -.25, -.25);
            interact(desk, jade, .25, -.25);
            interact(desk, null, -.25, -.25);
            test.assertTrue(!WorkshopKnowledge.known(player).contains("glue"), "Early glue");
            studyStarted = test.getTick();
        }

        void brew() {
            test.assertTrue(WorkshopKnowledge.known(player).contains("glue"), "Study did not unlock glue");
            log("stage=research learned=glue");
            home.setBlockAndUpdate(pot.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            install(pot, Pyrion.BREW_POT.get().defaultBlockState());
            player.setPos(pot.south().getBottomCenter());
            var water = pot.east();
            home.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            var bucket = take(Items.BUCKET, 1);
            var filled = ((net.minecraft.world.level.block.BucketPickup) Blocks.WATER).pickupBlock(player, home, water, home.getBlockState(water));
            test.assertTrue(filled.is(Items.WATER_BUCKET) && bucket.is(Items.BUCKET), "No water");
            bucket.shrink(1);
            keep(filled);
            for (var ingredient : new ItemLike[]{Items.WATER_BUCKET, crystal, board, Items.CLAY_BALL, null})
                interact(pot, ingredient, 0, 0);
        }

        void upgrade() {
            player.setPos(steel.west(2).north().getBottomCenter());
            var root = steel.east(3).south();
            var kiln = (Kiln) home.getBlockEntity(root);
            kiln.setItem(0, take(crystal, 2));
            for (int i = 0; i <= 2 * Kiln.DURATION; i++) Kiln.tick(home, root, kiln.getBlockState(), kiln);
            feed(4);
            for (int i = 0; i < 4 * SteelFurnace.TICKS; i++) {
                ExpeditionSurvey.crank(test, steel, i);
                SteelFurnace.tick(home, steel, furnace.getBlockState(), furnace);
            }
            collectSteel(4, 125);
            craft(Pyrion.PIPE.get(), 3, copper,WorkshopMaterials.GLUE.get(),copper);
            var plank = WorkshopTrees.REDHEART.planks.get();
            craft(plank, 1, red);
            var ingot = SteelGear.INGOT.get();
            var ring = Pyrion.RING_INGOT.get();
            craft(Pyrion.FORGING_TABLE.get(), 3, ingot,ingot,ingot, ring,Pyrion.PIPE.get(),ring,
                    plank,Pyrion.RING_RESIN.get(),plank);
            var bench = pos(10, 9);
            install(bench.west(2), Pyrion.CRANK.get().defaultBlockState());
            install(bench, Pyrion.FORGING_TABLE.get().defaultBlockState());
            player.setPos(bench.west(2).north().getBottomCenter());
            var feed = home.getCapability(Capabilities.ItemHandler.BLOCK, bench.east().above(), Direction.UP);
            test.assertTrue(feed != null, "Missing feed");
            keep(ExpeditionSurvey.press(test, (ForgingTable) home.getBlockEntity(bench), feed,
                    ExpeditionSurvey.PLATE_TICKS, 0, take(ingot, 2)));
            test.assertTrue(count(Pyrion.STEEL_PLATE.get()) == 2 && count(ring) == 0
                    && count(Pyrion.RING_RESIN.get()) == 0 && count(ingot) == 0 && count(crystal) == 0,
                    "Upgrade settlement");
            log("stage=upgrade forge=1 steelPlates=2");
            player.setPos(sill.above().getBottomCenter());
            enter(true);
        }

        void estuary() {
            var datum = new BlockPos(Lossa.X, 0, Lossa.Z);
            hold(Items.IRON_PICKAXE);
            for (var cursor : BlockPos.betweenClosed(datum.offset(5,56,-96), datum.offset(15,59,-86))) {
                var reef = cursor.immutable();
                var state = woods.getBlockState(reef);
                if (!state.is(Pyrion.PEARL_REEF.get())) continue;
                boolean open = true;
                for (int y = reef.getY() + 1; y < Lossa.SEA; y++)
                    open &= woods.getBlockState(reef.atY(y)).is(Blocks.WATER);
                if (!open || !woods.isEmptyBlock(reef.atY(Lossa.SEA))
                        || !woods.isEmptyBlock(reef.atY(Lossa.SEA + 1))) continue;
                log("stage=approach assist=jump_to_lossa_shallows reef=" + reef);
                for (int y = Lossa.SEA; y > reef.getY(); y--) player.setPos(reef.atY(y).getBottomCenter());
                try {
                    mine(reef, Pyrion.PEARL_REEF.get());
                } finally {
                    woods.setBlockAndUpdate(reef, state);
                }
                test.assertTrue(count(Pyrion.TIDE_PEARL.get()) == 1 && count(Pyrion.STEEL_PLATE.get()) == 2
                        && count(Pyrion.TOTEM.get()) == 1 && WorkshopKnowledge.known(player).contains("glue"),
                        "Lost upgrade, totem, knowledge or pearl");
                log("stage=lossa tidePearl=1 plates=2 unaided=false");
                test.succeed();
                return;
            }
            test.fail("No open-water descent to a Lossa reef");
        }
    }
}
