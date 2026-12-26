package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class AlchemyGameTest {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    @GameTest(template = "kiln_test")
    public static void bubbleDrawsOnlyAvailableSubmergedDrops(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var sample = Alchemy.Essence.BUBBLE.vial.get();
        player.setItemInHand(HAND, new ItemStack(sample));
        var pos = test.absolutePos(new BlockPos(1, 2, 2));
        player.setPos(pos.getBottomCenter());
        sample.use(level, player, HAND);
        test.assertTrue(player.getMainHandItem().is(sample), "Dry use consumed a salvage sample");
        for (var water : BlockPos.betweenClosed(pos, pos.east(2).above())) {
            level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        }
        player.baseTick();
        player.baseTick();
        sample.use(level, player, HAND);
        test.assertTrue(player.getMainHandItem().is(Pyrion.VIAL.get()) && player.getCooldowns().isOnCooldown(sample),
                "Diver did not receive an empty vial and a salvage window");
        var drop = new ItemEntity(level, pos.getX() + 2.5, pos.getY() + .5, pos.getZ() + .5, new ItemStack(Pyrion.TIDE_PEARL.get()));
        level.addFreshEntity(drop);
        drop.baseTick();
        drop.setDeltaMovement(Vec3.ZERO);
        var pulse = new PlayerTickEvent.Post(player);
        player.tickCount = 10;
        drop.setTarget(java.util.UUID.randomUUID());
        SampleVial.salvage(pulse);
        test.assertTrue(drop.getDeltaMovement().equals(Vec3.ZERO), "Moved another player's drop");
        drop.setTarget(player.getUUID());
        drop.setDefaultPickUpDelay();
        SampleVial.salvage(pulse);
        test.assertTrue(drop.getDeltaMovement().equals(Vec3.ZERO), "Ignored pickup delay");
        drop.setNoPickUpDelay();
        SampleVial.salvage(pulse);
        test.assertTrue(drop.getDeltaMovement().x < 0 && drop.isAlive() && drop.getItem().getCount() == 1
                && player.getInventory().countItem(Pyrion.TIDE_PEARL.get()) == 0, "Expected motion before normal pickup");
        drop.setDeltaMovement(Vec3.ZERO);
        for (int tick = 0; tick < 300; tick++) player.getCooldowns().tick();
        SampleVial.salvage(pulse);
        test.assertTrue(drop.getDeltaMovement().equals(Vec3.ZERO), "Expired sample still moved drops");
        drop.discard();
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void catalogueMatchesKettles(GameTestHelper test) {
        var keys = new java.util.HashSet<String>();
        var book = new JournalRecipes(test.getLevel(), GuideRoute.routes());
        for (var batch : WorkshopMaterials.commonRecipes()) {
            test.assertTrue(keys.add(batch.key()), "Duplicate reaction " + batch.key());
            var receiver = batch.receiver() == Items.AIR ? ItemStack.EMPTY : new ItemStack(batch.receiver());
            var source = new ItemStack(batch.source());
            var recipes = Alchemy.recipes();
            var output = recipes.product(source, receiver, batch.tool());
            test.assertTrue(output == batch.product(), "Recipe does not produce the advertised " + batch.key());
            test.assertTrue(recipes.canComplete(source, ItemStack.EMPTY, batch.tool(), item -> item == output)
                    && recipes.canComplete(ItemStack.EMPTY, receiver, batch.tool(), item -> item == output)
                    && recipes.canComplete(source, receiver, batch.tool(), item -> item == output),
                    "The input filter lost a valid order for " + batch.key());
            var pages = book.making(new ItemStack(output));
            for (var pot : java.util.List.of(Pyrion.BREW_POT.get(), Pyrion.MECHANICAL_POT.get())) {
                test.assertTrue(pages.stream().anyMatch(page -> page.station().is(pot.asItem())
                        && page.result().getCount() == WorkshopMaterials.yieldCount(output)
                        && page.cells().stream().anyMatch(cell -> cell.ingredient().test(new ItemStack(batch.source())))),
                        "Missing recipe for " + batch.key() + " at " + pot);
            }
        }
        test.succeed();
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
    }

    private static void put(Player player, BlockPos pos, ItemLike item) {
        put(player, pos, new ItemStack(item));
    }

    private static void put(Player player, BlockPos pos, ItemStack stack) {
        var level = player.level();
        player.setItemInHand(HAND, stack);
        level.getBlockState(pos).useItemOn(stack, level, player, HAND, hit(pos));
    }

    private static ItemStack touch(Player player, BlockPos pos) {
        player.setItemInHand(HAND, ItemStack.EMPTY);
        player.level().getBlockState(pos).useWithoutItem(player.level(), player, hit(pos));
        return player.getMainHandItem();
    }

    private static Apothecary.Contents machine(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var block = Pyrion.MECHANICAL_POT.get();
        var state = block.defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        return (Apothecary.Contents) level.getBlockEntity(pos);
    }

    private static void feed(GameTestHelper test, Apothecary.Contents pot, IItemHandler port, int slot,
                             ItemLike item, boolean accept) {
        var registry = test.getLevel().registryAccess();
        var before = pot.saveWithoutMetadata(registry);
        var offered = new ItemStack(item, 2);
        var expected = new ItemStack(item, accept ? 1 : 2);
        var simulated = port.insertItem(slot, offered, true);
        test.assertTrue(ItemStack.matches(expected, simulated) && offered.getCount() == 2
                && before.equals(pot.saveWithoutMetadata(registry)), "Invalid simulation for " + item + " in slot " + slot);
        var actual = port.insertItem(slot, offered, false);
        boolean changed = !before.equals(pot.saveWithoutMetadata(registry));
        test.assertTrue(ItemStack.matches(expected, actual) && offered.getCount() == 2 && changed == accept,
                "Insertion disagreed with simulation for " + item + " in slot " + slot);
    }

    @GameTest(template = "kiln_test", timeoutTicks = 225)
    public static void notedPotFiltersBothOrdersAndRepeats(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var pot = machine(test, pos);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.west().above(), Direction.UP);
        var front = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.NORTH);
        var outlet = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.DOWN);
        level.setBlockAndUpdate(pos.west(2), Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.WEST));
        var crank = (DriveUnit) level.getBlockEntity(pos.west(2));
        var plank = WorkshopTrees.JADEVEIN.planks.get();
        var wrong = WorkshopTrees.REDHEART.planks.get();
        pot.water = 2 * Apothecary.WATER;
        pot.pyrion = 2 * Apothecary.DOSE;
        put(player, pos, ResearchNote.inscribe(new ItemStack(Pyrion.RESEARCH_NOTE.get()), "glue"));
        test.assertTrue(player.getMainHandItem().isEmpty(), "Could not mount the glue note first");
        put(player, pos, wrong);
        test.assertTrue(player.getMainHandItem().is(wrong.asItem()) && !pot.hasIngredients(), "Hand loading jammed the pot");
        feed(test, pot, top, Apothecary.SOURCE, wrong, false);
        feed(test, pot, front, Apothecary.RECEIVER, Items.STRING, false);
        feed(test, pot, top, Apothecary.SOURCE, Items.INK_SAC, false);
        feed(test, pot, front, 2, Pyrion.FOCUS.get(), false);
        feed(test, pot, front, Apothecary.SOURCE, plank, false);
        feed(test, pot, top, Apothecary.RECEIVER, Items.CLAY_BALL, false);
        feed(test, pot, top, Apothecary.SOURCE, plank, true);
        feed(test, pot, front, Apothecary.RECEIVER, Items.STRING, false);
        feed(test, pot, front, Apothecary.RECEIVER, Items.CLAY_BALL, true);
        for (int tick = 1; tick < 200; tick += 5) test.runAfterDelay(tick, () -> crank.turn(false));
        test.runAfterDelay(100, () -> {
            var glue = outlet.extractItem(0, 2, false);
            test.assertTrue(glue.is(WorkshopMaterials.GLUE.get()) && glue.getCount() == 2 && !pot.ready()
                    && pot.water == Apothecary.WATER && pot.pyrion == Apothecary.DOSE, "Wrong first glue batch");
            pot.loadWithComponents(pot.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            feed(test, pot, top, Apothecary.SOURCE, wrong, false);
            feed(test, pot, front, Apothecary.RECEIVER, Items.STRING, false);
            feed(test, pot, front, Apothecary.RECEIVER, Alchemy.Essence.BOND.vial.get(), true);
            feed(test, pot, top, Apothecary.SOURCE, wrong, false);
            feed(test, pot, top, Apothecary.SOURCE, plank, true);
        });
        test.runAfterDelay(202, () -> {
            var glue = outlet.extractItem(0, 2, false);
            test.assertTrue(glue.is(WorkshopMaterials.GLUE.get()) && glue.getCount() == 2
                    && outlet.extractItem(0, 1, false).is(Pyrion.VIAL.get()) && !pot.ready() && !pot.hasIngredients()
                    && pot.water == 0 && pot.pyrion == 0 && "glue".equals(ResearchNote.topic(pot.items.get(Apothecary.NOTE))),
                    "Reverse refill lost the glue, bottle, note or correct debit");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 125)
    public static void partialInputsConstrainNotesAndOldBatchesCanBeEmptied(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var pot = machine(test, pos);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var front = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.NORTH);
        var plank = WorkshopTrees.REDHEART.planks.get();
        var note = ResearchNote.inscribe(new ItemStack(Pyrion.RESEARCH_NOTE.get()), "glue");
        put(player, pos, plank);
        put(player, pos, note.copy());
        test.assertTrue(ItemStack.matches(player.getMainHandItem(), note) && pot.items.get(Apothecary.NOTE).isEmpty(),
                "A note stranded a previously loaded plank");
        feed(test, pot, front, Apothecary.RECEIVER, Items.CLAY_BALL, false);

        // Old saves can already contain the rejected combination.
        pot.items.set(Apothecary.NOTE, note.copy());
        pot.loadWithComponents(pot.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        feed(test, pot, front, Apothecary.RECEIVER, Items.STRING, false);
        player.setShiftKeyDown(true);
        test.assertTrue(ItemStack.matches(touch(player, pos), note) && touch(player, pos).is(plank.asItem())
                && !pot.hasIngredients(), "Old input or note could not be recovered");
        player.setShiftKeyDown(false);

        level.setBlockAndUpdate(pos.west(2), Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.WEST));
        var crank = (DriveUnit) level.getBlockEntity(pos.west(2));
        pot.water = Apothecary.WATER;
        pot.pyrion = Apothecary.DOSE;
        put(player, pos, Items.STRING);
        put(player, pos, ResearchNote.inscribe(new ItemStack(Pyrion.RESEARCH_NOTE.get()), "thread"));
        put(player, pos, plank);
        test.assertTrue(player.getMainHandItem().isEmpty() && pot.product() == WorkshopMaterials.THREAD.get()
                && pot.pendingResearch() == null, "Hand loading around a compatible note failed");
        for (int tick = 1; tick < 100; tick += 5) test.runAfterDelay(tick, () -> crank.turn(false));
        test.runAfterDelay(105, () -> {
            test.assertTrue(touch(player, pos).is(WorkshopMaterials.THREAD.get()), "Hand loaded thread did not finish");
            pot.loadWithComponents(pot.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            // Leather has the same research topic but a different product.
            feed(test, pot, front, Apothecary.RECEIVER, Items.LEATHER, false);
            feed(test, pot, front, Apothecary.RECEIVER, Items.STRING, true);
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void notedCoreRequiresCompatibleBaseAndReagents(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var pot = machine(test, pos);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.west().above(), Direction.UP);
        var front = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.NORTH);
        put(player, pos, ResearchNote.inscribe(new ItemStack(Pyrion.RESEARCH_NOTE.get()), "echo"));
        feed(test, pot, top, 2, Items.SAND, false);
        feed(test, pot, top, 2, Pyrion.FOCUS.get(), true);
        feed(test, pot, front, Apothecary.RECEIVER, Items.REDSTONE, false);
        feed(test, pot, top, Apothecary.SOURCE, Alchemy.Essence.TIDE.vial.get(), false);
        feed(test, pot, front, Apothecary.RECEIVER, WorkshopMaterials.SAND.get(), true);
        feed(test, pot, top, Apothecary.SOURCE, Alchemy.Essence.ECHO.vial.get(), true);
        test.assertTrue(pot.product() == InlayCore.AMPLIFY.get() && pot.pendingResearch() == null,
                "The echo note failed to authorize the matching core");
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 105)
    public static void materialSamplesReturnTheirBottles(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var glue = test.absolutePos(new BlockPos(1, 2, 2));
        var sand = glue.east();
        var crystalSample = Alchemy.Essence.CRYSTAL.vial.get();
        var conductSample = Alchemy.Essence.CONDUCT.vial.get();
        var sandItem = WorkshopMaterials.SAND.get();
        var alternatives = java.util.List.of(
                new WorkshopMaterials.Batch("glue", WorkshopTrees.JADEVEIN.planks.get().asItem(),
                        Alchemy.Essence.BOND.vial.get(), WorkshopMaterials.GLUE.get()),
                new WorkshopMaterials.Batch("sand", crystalSample, Items.REDSTONE, sandItem),
                new WorkshopMaterials.Batch("sand", Items.AMETHYST_SHARD, conductSample, sandItem),
                new WorkshopMaterials.Batch("sand", crystalSample, conductSample, sandItem));
        test.assertTrue(Alchemy.recipes().bottledMaterials().containsAll(alternatives),
                "Missing bottled material recipe in the display list");
        for (var pos : java.util.List.of(glue, sand)) {
            level.setBlockAndUpdate(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(pos, Pyrion.BREW_POT.get().defaultBlockState());
            put(player, pos, Items.WATER_BUCKET);
            put(player, pos, Pyrion.CRYSTAL.get());
        }
        put(player, glue, Alchemy.Essence.BOND.vial.get());
        put(player, glue, WorkshopTrees.JADEVEIN.planks.get());
        put(player, sand, Pyrion.CRYSTAL.get());
        for (int i = 0; i < 3; i++) {
            put(player, sand, crystalSample);
            put(player, sand, conductSample);
        }
        test.assertTrue("glue".equals(((Apothecary.Contents) level.getBlockEntity(glue)).pendingResearch())
                && "echo".equals(((Apothecary.Contents) level.getBlockEntity(sand)).pendingResearch()),
                "A substitute changed the required node");
        WorkshopKnowledge.learn(player, "glue");
        WorkshopKnowledge.learn(player, "echo");
        touch(player, glue);
        touch(player, sand);
        test.runAfterDelay(88, () -> {
            test.assertTrue(touch(player, glue).is(WorkshopMaterials.GLUE.get()) && touch(player, glue).is(Pyrion.VIAL.get()),
                    "Missing glue or bond bottle");
            var result = touch(player, sand);
            var pot = (Apothecary.Contents) level.getBlockEntity(sand);
            pot.loadWithComponents(pot.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            var bottles = touch(player, sand);
            test.assertTrue(result.is(WorkshopMaterials.SAND.get()) && result.getCount() == 4
                    && bottles.is(Pyrion.VIAL.get()) && bottles.getCount() == 4 && !pot.ready()
                    && ItemStack.matches(pot.items.get(Apothecary.SOURCE), new ItemStack(crystalSample))
                    && ItemStack.matches(pot.items.get(Apothecary.RECEIVER), new ItemStack(conductSample))
                    && pot.water == Apothecary.WATER && pot.items.get(Apothecary.CRYSTAL).isEmpty(),
                    "Wrong bottle count or lost unspent samples after reloading two portions of sand");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 155)
    public static void bottledSamplesAndOldTimersStillRequireResearch(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(pos, Pyrion.BREW_POT.get().defaultBlockState());
        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        put(player, pos, Items.WATER_BUCKET);
        put(player, pos, Pyrion.CRYSTAL.get());
        put(player, pos, Alchemy.Essence.LIGHT.vial.get());
        put(player, pos, Items.GLASS);
        test.assertTrue(pot.due == 0 && pot.product() == Alchemy.GLASS.get().asItem(), "Bottled light bypassed research");
        WorkshopKnowledge.learn(player, "light");
        test.assertTrue(touch(player, pos).isEmpty() && pot.due > 0, "Failed to resume after research");
        var saved = pot.saveWithoutMetadata(level.registryAccess());
        saved.remove("ApprovedResearch");
        saved.putInt("Stirred", Apothecary.STEEP_TIME);
        pot.loadWithComponents(saved, level.registryAccess());
        test.runAfterDelay(48, () -> {
            test.assertTrue(!pot.ready() && pot.due == 0 && pot.water == 750 && pot.items.get(Apothecary.CRYSTAL).is(Pyrion.CRYSTAL.get()),
                    "A timer saved before research checks consumed an unapproved batch");
            test.assertTrue(touch(player, pos).isEmpty() && pot.due > 0, "Failed to authorize a migrated batch");
        });
        test.runAfterDelay(135, () -> {
            test.assertTrue(touch(player, pos).is(Alchemy.GLASS.get().asItem()) && touch(player, pos).is(Pyrion.VIAL.get())
                    && !pot.ready() && pot.water == 500, "Migrated batch lost glass, bottle or water");
            WorkshopKnowledge.learn(player, "echo");
            put(player, pos, Alchemy.Essence.LIGHT.vial.get());
            put(player, pos, Alchemy.Essence.ECHO.vial.get());
            put(player, pos, Pyrion.CRYSTAL.get());
            test.assertTrue(pot.product() == Alchemy.Essence.GUIDE.vial.get() && pot.due == 0,
                    "Knowing the two inputs bypassed the guide experiment");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 210)
    public static void handBatchesNeedTheirOwnResearch(GameTestHelper test) {
        var level = test.getLevel();
        var researcher = test.makeMockPlayer(GameType.SURVIVAL);
        var novice = test.makeMockPlayer(GameType.SURVIVAL);
        WorkshopKnowledge.learn(researcher, "glue");
        WorkshopKnowledge.learn(researcher, "thread");
        WorkshopKnowledge.learn(researcher, "echo");
        int column = 0;
        for (var batch : WorkshopMaterials.batches()) {
            var pos = test.absolutePos(new BlockPos(++column, 2, 2));
            level.setBlockAndUpdate(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(pos, Pyrion.BREW_POT.get().defaultBlockState());
            var pot = (Apothecary.Contents) level.getBlockEntity(pos);
            put(novice, pos, Items.WATER_BUCKET);
            put(novice, pos, Pyrion.CRYSTAL.get());
            put(researcher, pos, batch.source());
            put(novice, pos, batch.receiver());
            test.assertTrue(pot.product() == batch.product() && pot.due == 0, "A partial input granted " + batch.key());
            test.runAfterDelay(85, () -> {
                test.assertTrue(!pot.ready() && pot.water == 750 && pot.progress == 0, "Locked pot charged " + batch.key());
                test.assertTrue(touch(novice, pos).isEmpty() && pot.items.get(Apothecary.CRYSTAL).is(Pyrion.CRYSTAL.get())
                        && pot.journalPage().equals("material/" + (batch.key().equals("leather") ? "thread" : batch.key())),
                        "Could not inspect locked batch");
                novice.setShiftKeyDown(true);
                test.assertTrue(touch(novice, pos).is(Pyrion.CRYSTAL.get()) && touch(novice, pos).is(batch.receiver())
                        && touch(novice, pos).is(batch.source()), "Could not recover a locked batch");
                novice.setShiftKeyDown(false);
                put(researcher, pos, batch.receiver());
                put(researcher, pos, batch.source());
                put(novice, pos, Pyrion.CRYSTAL.get());
                test.assertTrue(pot.due == 0 && touch(researcher, pos).isEmpty() && pot.due > 0,
                        "Only the player starting the batch may authorize it");
            });
            test.runAfterDelay(175, () -> {
                var result = touch(novice, pos);
                test.assertTrue(result.is(batch.product()) && result.getCount() == 2 && pot.water == 500
                        && pot.items.get(Apothecary.CRYSTAL).isEmpty(), "Wrong hand yield or cost for " + batch.key());
                put(novice, pos, batch.source());
                put(novice, pos, batch.receiver());
                put(novice, pos, Pyrion.CRYSTAL.get());
                test.assertTrue(pot.due == 0 && !WorkshopKnowledge.known(novice).contains(WorkshopKnowledge.required(batch.product())),
                        "Collecting a product or using a shared kettle taught the next batch");
            });
        }
        test.runAfterDelay(180, test::succeed);
    }

    @GameTest(template = "kiln_test", timeoutTicks = 260)
    public static void heatAndBatchLimits(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos, Pyrion.BREW_POT.get().defaultBlockState());
        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        put(player, pos, Items.WATER_BUCKET);
        for (int i = 0; i < 3; i++) {
            put(player, pos, Pyrion.CRYSTAL.get());
            put(player, pos, Items.INK_SAC);
        }
        touch(player, pos);
        test.assertTrue(pot.due == 0 && pot.water == 750, "A cold pot started brewing");
        level.setBlockAndUpdate(pos.below(), Blocks.CAMPFIRE.defaultBlockState());
        touch(player, pos);
        test.assertTrue(pot.due > 0, "Three portions of ink failed to start");
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        test.runAfterDelay(44, () -> {
            test.assertTrue(pot.due == 0 && pot.items.get(Apothecary.CRYSTAL).getCount() == 3
                    && pot.items.get(Apothecary.SOURCE).getCount() == 3 && pot.water == 750, "Cold pot lost a batch");
            level.setBlockAndUpdate(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            touch(player, pos);
            pot.loadWithComponents(pot.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        });
        test.runAfterDelay(133, () -> {
            var ink = touch(player, pos);
            test.assertTrue(ink.is(AlchemyMaterials.INK.get()) && ink.getCount() == 12 && pot.water == 0
                    && !pot.hasIngredients(), "Three charges should produce twelve portions of ink");
            WorkshopKnowledge.learn(player, "thread");
            put(player, pos, Items.WATER_BUCKET);
            for (int i = 0; i < 3; i++) {
                put(player, pos, WorkshopTrees.REDHEART.planks.get());
                put(player, pos, Items.LEATHER);
            }
            put(player, pos, Pyrion.CRYSTAL.get());
            put(player, pos, Pyrion.CRYSTAL.get());
            test.assertTrue(pot.due == 0, "Loading materials should wait for an empty hand");
            touch(player, pos);
        });
        test.runAfterDelay(222, () -> {
            var leather = touch(player, pos);
            test.assertTrue(leather.is(AlchemyMaterials.LEATHER.get()) && leather.getCount() == 4 && pot.water == 250
                    && pot.items.get(Apothecary.SOURCE).getCount() == 1 && pot.items.get(Apothecary.RECEIVER).getCount() == 1
                    && pot.items.get(Apothecary.CRYSTAL).isEmpty(), "Excess planks or leather disappeared");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 145)
    public static void advancedBatchUsesBothFeedPorts(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var pot = machine(test, pos);
        level.setBlockAndUpdate(pos.west(2), Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.WEST));
        var crank = (DriveUnit) level.getBlockEntity(pos.west(2));
        var top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.west().above(), Direction.UP);
        var front = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.NORTH);
        var outlet = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.DOWN);
        var flux = AdvancedBrewing.find(new ItemStack(RegionalCraft.POWDER.get()),
                new ItemStack(HorizonMaterials.SULFUR.get()), new ItemStack(Items.SAND));
        var moon = new ItemStack(ForestFlora.MOON_CORAL.block.get());
        var focus = new ItemStack(Pyrion.FOCUS.get());
        var chain = AdvancedBrewing.find(new ItemStack(HorizonMaterials.REEF_WOOD.get()), moon, focus);
        test.assertTrue(chain != null && chain.product().get().asItem() == InlayCore.CHAIN.get()
                && chain.dose() == 500 && chain.key().equals("night")
                && AdvancedBrewing.find(new ItemStack(HorizonTrees.Species.BRINEWOOD.log.get()), moon, focus) == null,
                "Chain core must use submerged timber");
        test.assertTrue(flux != null && flux.product().get().asItem() == RegionalCraft.FLUX.get()
                && flux.dose() == 250 && flux.key().equals("ward"), "Red flux recipe or knowledge changed");
        var recipe = AdvancedBrewing.recipes().stream()
                .filter(batch -> batch.product().get().asItem() == InlayCore.AMPLIFY.get()).findFirst().orElseThrow();
        var first = new ItemStack(recipe.first().get());
        var second = new ItemStack(recipe.second().get());
        var base = new ItemStack(recipe.base().get());
        pot.water = Apothecary.WATER;
        pot.pyrion = Apothecary.CAPACITY;
        test.assertTrue(top.insertItem(1, first, false).isEmpty() && front.insertItem(0, second, false).isEmpty()
                && pot.product() == null && top.insertItem(1, base, true).isEmpty()
                && pot.items.get(Apothecary.BASE).isEmpty(), "Incomplete core started or simulation moved its base");
        test.assertTrue(front.insertItem(0, base, false).isEmpty() && !top.insertItem(1, base, false).isEmpty()
                && pot.product() == recipe.product().get().asItem() && pot.dose() == recipe.dose()
                && recipe.key().equals(pot.pendingResearch()), "Wrong carrier, recipe or permission");
        var operator = test.makeMockPlayer(GameType.SURVIVAL);
        touch(operator, pos);
        test.assertTrue(recipe.key().equals(pot.pendingResearch()), "Unresearched core was approved");
        var quill = new ItemStack(Pyrion.CRUCIBLE.get());
        for (var batch : AdvancedBrewing.recipes()) {
            var source = Alchemy.recipes().sources.stream().filter(s -> s.essence().key().equals(batch.key()))
                    .findFirst().orElseThrow();
            var product = batch.product().get().asItem();
            WorkshopKnowledge.study(operator, quill, new ItemStack(source.item()));
            test.assertTrue(WorkshopKnowledge.known(operator).contains(batch.key())
                    && batch.key().equals(WorkshopKnowledge.required(product)), "Unreachable research for " + product);
        }
        touch(operator, pos);
        for (int tick = 1; tick < 112; tick += 5) test.runAfterDelay(tick, () -> crank.turn(false));
        test.runAfterDelay(118, () -> {
            test.assertTrue(outlet.extractItem(0, 1, false).is(recipe.product().get().asItem()) && pot.water == 0
                    && pot.pyrion == Apothecary.CAPACITY - recipe.dose(), "Core production charged the wrong amount");
            if (first.getItem() instanceof SampleVial) {
                test.assertTrue(outlet.extractItem(0, 1, false).is(Pyrion.VIAL.get()), "Empty sample vial lost");
            }
            test.assertTrue(!pot.ready() && !pot.hasIngredients(), "Core recipe left a duplicate output or ingredient");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 260)
    public static void mechanicalApprovalSurvivesBlockedOutput(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var pot = machine(test, pos);
        level.setBlockAndUpdate(pos.west(2), Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.WEST));
        var crank = (DriveUnit) level.getBlockEntity(pos.west(2));
        var top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.west().above(), Direction.UP);
        var front = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.NORTH);
        var outlet = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.DOWN);
        var hopperPos = pos.east().below();
        level.setBlockAndUpdate(hopperPos, Blocks.HOPPER.defaultBlockState());
        var hopper = (Container) level.getBlockEntity(hopperPos);
        for (int slot = 0; slot < hopper.getContainerSize(); slot++) hopper.setItem(slot, new ItemStack(Items.DIRT, 64));
        var plank = new ItemStack(WorkshopTrees.JADEVEIN.planks.get());
        var clay = new ItemStack(Items.CLAY_BALL);
        var glue = WorkshopMaterials.GLUE.get();
        pot.water = 750;
        pot.pyrion = 750;
        test.assertTrue(top.insertItem(1, plank, false).isEmpty() && front.insertItem(0, clay, false).isEmpty(),
                "Locked machine rejected valid ingredients");
        for (int tick = 1; tick < 240; tick += 5) test.runAfterDelay(tick, () -> crank.turn(false));
        test.runAfterDelay(12, () -> {
            test.assertTrue(pot.product() == glue && !pot.working() && pot.progress == 0 && pot.water == 750
                    && pot.pyrion == 750 && outlet.extractItem(0, 2, false).isEmpty(), "Locked machine started or leaked");
            var researcher = test.makeMockPlayer(GameType.SURVIVAL);
            WorkshopKnowledge.learn(researcher, "glue");
            var note = ResearchNote.inscribe(new ItemStack(Pyrion.RESEARCH_NOTE.get()), "glue");
            researcher.setItemInHand(HAND, note);
            var shell = pos.south().east().above();
            level.getBlockState(shell).useItemOn(note, level, researcher, HAND, hit(shell));
            test.assertTrue(researcher.getMainHandItem().isEmpty() && !pot.items.get(Apothecary.NOTE).isEmpty(),
                    "Shell failed to mount a production note");
        });
        test.runAfterDelay(107, () -> {
            test.assertTrue(pot.ready() && pot.water == 500 && pot.pyrion == 625 && outlet.getStackInSlot(0).getCount() == 2
                    && !top.insertItem(1, plank, false).isEmpty(), "A full hopper lost output or accepted another batch");
            test.assertTrue(outlet.extractItem(0, 1, true).getCount() == 1 && outlet.getStackInSlot(0).getCount() == 2
                    && outlet.extractItem(0, 1, false).getCount() == 1 && outlet.getStackInSlot(0).getCount() == 1,
                    "Partial extraction moved the wrong number of items");
            pot.loadWithComponents(pot.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            hopper.clearContent();
        });
        test.runAfterDelay(123, () -> {
            test.assertTrue(hopper.getItem(0).is(glue) && hopper.getItem(0).getCount() == 1 && !pot.ready(),
                    "A saved partial batch failed to drain to the hopper");
            for (int slot = 0; slot < hopper.getContainerSize(); slot++) hopper.setItem(slot, new ItemStack(Items.DIRT, 64));
            test.assertTrue(front.insertItem(0, clay, false).isEmpty() && top.insertItem(1, plank, false).isEmpty(),
                    "Automatic refill failed");
        });
        test.runAfterDelay(217, () -> {
            var collector = test.makeMockPlayer(GameType.SURVIVAL);
            WorkshopKnowledge.learn(collector, "thread");
            var result = touch(collector, pos);
            test.assertTrue(result.is(glue) && result.getCount() == 2 && pot.water == 250 && pot.pyrion == 500
                    && !WorkshopKnowledge.known(collector).contains("glue"), "Offline approval lost or granted to collector");
            collector.setShiftKeyDown(true);
            test.assertTrue(ResearchNote.topic(touch(collector, pos)).equals("glue"), "Could not retrieve the note");
            collector.setShiftKeyDown(false);
            top.insertItem(1, new ItemStack(WorkshopTrees.REDHEART.planks.get()), false);
            front.insertItem(0, new ItemStack(Items.STRING), false);
        });
        test.runAfterDelay(235, () -> {
            test.assertTrue(pot.product() == WorkshopMaterials.THREAD.get() && !pot.working() && pot.progress == 0
                    && pot.water == 250 && pot.pyrion == 500, "Collecting a batch authorized another recipe");
            test.succeed();
        });
    }
}
