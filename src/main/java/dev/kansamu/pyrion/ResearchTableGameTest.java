package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ResearchTableGameTest {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
    }

    private static ResearchTable.Top table(ServerLevel level, Player player, BlockPos pos) {
        var block = Pyrion.RESEARCH_TABLE.get();
        var placement = new BlockPlaceContext(level, player, HAND, new ItemStack(block), hit(pos));
        level.setBlockAndUpdate(pos, block.getStateForPlacement(placement));
        return (ResearchTable.Top) level.getBlockEntity(pos);
    }

    private static void put(Player player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(HAND, stack);
        var level = player.level();
        level.getBlockState(pos).useItemOn(stack, level, player, HAND, hit(pos));
    }

    private static void pluck(Player player, BlockPos pos) {
        player.setItemInHand(HAND, ItemStack.EMPTY);
        player.level().getBlockState(pos).useWithoutItem(player.level(), player, hit(pos));
    }

    private static BlockHitResult at(BlockPos pos, int x, int z) {
        return new BlockHitResult(pos.getCenter().add(x / 16.0 - .5, .5, z / 16.0 - .5), Direction.UP, pos, false);
    }

    private static ItemStack placeAt(Player player, BlockPos pos, int x, int z, ItemLike item) {
        var stack = new ItemStack(item);
        player.setItemInHand(HAND, stack);
        var level = player.level();
        level.getBlockState(pos).useItemOn(stack, level, player, HAND, at(pos, x, z));
        return stack;
    }

    @GameTest(template = "kiln_test")
    public static void researchFullPackVialExchange(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        put(player, pos, new ItemStack(Pyrion.VIAL.get()));
        var empty = desk.pieces.getFirst();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.items.size(); i++) inventory.setItem(i, new ItemStack(Items.DIRT, 64));
        var doses = new ItemStack(Infusion.TIDE.vial.get(), 2);
        put(player, pos, doses);
        test.assertTrue(desk.pieces.getFirst() == empty && doses.getCount() == 2, "Full pack spent a dose");
        player.setShiftKeyDown(true);
        var event = new PlayerInteractEvent.RightClickBlock(player, HAND, pos, hit(pos));
        ResearchTable.takeSample(event);
        test.assertTrue(event.isCanceled() && desk.pieces.getFirst() == empty, "Full pack ejected the vial");
        player.setShiftKeyDown(false);
        inventory.setItem(9, new ItemStack(Pyrion.VIAL.get(), 63));
        put(player, pos, doses);
        test.assertTrue(inventory.getItem(9).getCount() == 64 && doses.getCount() == 1
                && ItemStack.matches(desk.pieces.getFirst().sample, doses), "Vial did not merge exactly once");
        put(player, pos, doses);
        test.assertTrue(doses.getCount() == 1, "Repeated tap spent another dose");
        put(player, pos, new ItemStack(Pyrion.VIAL.get()));
        test.assertTrue(ItemStack.matches(player.getMainHandItem(), doses)
                && desk.pieces.getFirst().sample.is(Pyrion.VIAL.get()), "Last item did not exchange in hand");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void researchLiftEmptyVialOnlyOnDirectTap(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        var vial = new ItemStack(Pyrion.VIAL.get());
        vial.set(DataComponents.CUSTOM_NAME, Component.literal("Tide"));
        var expected = vial.copy();
        put(player, pos, vial);
        desk.getBlockState().useWithoutItem(level, player, at(pos, 1, 1));
        test.assertTrue(desk.pieces.size() == 1 && player.getMainHandItem().isEmpty(), "Near miss took vial");
        desk.getBlockState().useWithoutItem(level, player, hit(pos));
        test.assertTrue(desk.pieces.isEmpty() && ItemStack.matches(player.getMainHandItem(), expected),
                "Direct tap lost the empty vial or its components");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void tabletopFourCornersAndJoint(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        var east = table(level, player, pos.east());
        placeAt(player, pos, 4, 4, Items.IRON_INGOT);
        placeAt(player, pos, 12, 4, Items.IRON_INGOT);
        placeAt(player, pos, 4, 12, Items.FEATHER);
        placeAt(player, pos, 12, 12, Items.AMETHYST_SHARD);
        test.assertTrue(desk.pieces.size() == 4 && !placeAt(player, pos, 8, 8, Items.BOOK).isEmpty(),
                "Overlapping placement should keep the held book");
        var restored = new ResearchTable.Top(pos, desk.getBlockState());
        restored.loadWithComponents(desk.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        test.assertTrue(restored.pieces.size() == 4 && restored.pieces.getLast().x == 12
                && restored.pieces.getLast().z == 12 && restored.pieces.getLast().sample.is(Items.AMETHYST_SHARD),
                "Lost a tabletop position during save");
        player.setShiftKeyDown(true);
        player.setItemInHand(HAND, ItemStack.EMPTY);
        ResearchTable.takeSample(new PlayerInteractEvent.RightClickBlock(player, HAND, pos, at(pos, 12, 12)));
        test.assertTrue(player.getMainHandItem().is(Items.AMETHYST_SHARD) && desk.pieces.size() == 3,
                "Picked up a neighbouring sample");
        player.setShiftKeyDown(false);
        placeAt(player, pos, 15, 12, Items.REDSTONE);
        test.assertTrue(east.target(at(pos.east(), 1, 12)) == desk.pieces.getLast()
                && !placeAt(player, pos.east(), 5, 12, Items.GOLD_INGOT).isEmpty(), "Joint missed the overhanging sample");
        level.destroyBlock(pos, true);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(.9));
        int count = drops.stream().filter(e -> !e.getItem().is(Pyrion.RESEARCH_TABLE.get().asItem()))
                .mapToInt(e -> e.getItem().getCount()).sum();
        test.assertTrue(count == 4 && east.pieces.isEmpty(), "Split lost or duplicated tabletop contents");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void researchFollowsCornersAndNearestSample(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        var desk = table(level, player, pos);
        table(level, player, pos.east());
        table(level, player, pos.east(2));
        var corner = pos.east(2).south();
        var samples = table(level, player, corner);
        put(player, pos, new ItemStack(Pyrion.CRYSTAL.get()));
        placeAt(player, corner, 4, 4, Pyrion.RING_BLOOM.get());
        placeAt(player, corner, 12, 12, WorkshopTrees.JADEVEIN.sapling.get());
        pluck(player, pos);
        test.assertTrue(samples.pieces.getFirst().session != null && samples.pieces.getLast().session == null,
                "Closest matching sample should win across a bend");
        placeAt(player, corner, 12, 12, Items.BOOK);
        test.runAfterDelay(65, () -> {
            test.assertTrue(desk.pieces.getFirst().sample.is(Pyrion.MOTH_PAGE.get())
                    && samples.pieces.getLast().sample.is(Items.BOOK), "Changing an unrelated sample cancelled the research");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void researchNeedsAConnectedSurface(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        var other = table(level, player, pos.east().south());
        put(player, pos, new ItemStack(Pyrion.CRYSTAL.get()));
        put(player, other.getBlockPos(), new ItemStack(Pyrion.RING_BLOOM.get()));
        pluck(player, pos);
        test.assertTrue(desk.pieces.getFirst().session == null, "Diagonal contact joined two desks");
        table(level, player, pos.east());
        pluck(player, pos);
        table(level, player, pos.south());
        level.removeBlock(pos.east(), false);
        test.runAfterDelay(6, () -> {
            test.assertTrue(desk.pieces.getFirst().session != null, "Lost a valid alternate route");
            level.removeBlock(pos.south(), false);
        });
        test.runAfterDelay(65, () -> {
            test.assertTrue(desk.pieces.getFirst().sample.is(Pyrion.CRYSTAL.get()) && other.pieces.getFirst().session == null
                    && FieldStudy.APPARITION.evidence(FieldJournal.snapshot(player)) == 1, "Detached sample finished research");
            test.succeed();
        });
    }

    private static void row(ServerLevel level, Player player, BlockPos pos, Direction side, ItemLike metal) {
        for (int i = 0; i < 3; i++) table(level, player, pos.relative(side, i));
        put(player, pos, new ItemStack(Pyrion.REED_SPRING.get()));
        put(player, pos.relative(side), new ItemStack(metal));
        put(player, pos.relative(side, 2), new ItemStack(Pyrion.RING_BLOOM.get()));
    }

    @GameTest(template = "kiln_test", timeoutTicks = 250)
    public static void brewDisplayStudyAndTransfer(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        WorkshopKnowledge.learn(player, "echo");
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var shelf = pos.west();
        level.setBlockAndUpdate(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(pos, Pyrion.BREW_POT.get().defaultBlockState());
        level.setBlockAndUpdate(shelf, Pyrion.VIAL_RACK.get().defaultBlockState());
        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        var rack = (Apothecary.Contents) level.getBlockEntity(shelf);
        var vessel = table(level, player, pos.east());
        var specimen = table(level, player, pos.east().south());
        var plate = table(level, player, pos.south());
        put(player, pos, new ItemStack(Pyrion.RING_BLOOM.get()));
        put(player, pos, new ItemStack(Pyrion.VIAL.get()));
        put(player, pos, new ItemStack(Pyrion.CRYSTAL.get()));
        test.assertTrue(pot.due == 0 && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP) == null,
                "Dry kettle started or exposed a hopper port");
        put(player, pos, new ItemStack(Items.WATER_BUCKET));
        test.assertTrue(pot.water == 750 && player.getMainHandItem().is(Items.BUCKET) && pot.due == 0, "Bucket lost");
        pluck(player, pos);
        test.runAfterDelay(10, () -> {
            long due = pot.due;
            pluck(player, pos);
            test.assertTrue(player.getMainHandItem().isEmpty() && pot.due == due && due > 0, "A tap interrupted brewing");
            player.setShiftKeyDown(true);
            pluck(player, pos);
            player.setShiftKeyDown(false);
            test.assertTrue(player.getMainHandItem().is(Pyrion.CRYSTAL.get()) && pot.due == 0, "Cancel brew");
            put(player, pos, player.getMainHandItem());
            pluck(player, pos);
        });
        test.runAfterDelay(84, () -> test.assertFalse(pot.ready(), "Old tick finished a newer batch"));
        test.runAfterDelay(95, () -> {
            test.assertTrue(pot.ready() && pot.water == 500, "Echo vial or water charge lost");
            pluck(player, pos);
            var vial = player.getMainHandItem();
            vial.set(DataComponents.CUSTOM_NAME, Component.literal("Hollow"));
            put(player, shelf, vial);
            var saved = new Apothecary.Contents(shelf, rack.getBlockState());
            saved.loadWithComponents(rack.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            test.assertTrue(saved.items.get(4).is(Infusion.ECHO.vial.get())
                    && saved.items.get(4).getHoverName().getString().equals("Hollow"), "Shelf lost label or slot");
            pluck(player, shelf);
            put(player, specimen.getBlockPos(), player.getMainHandItem());
            put(player, vessel.getBlockPos(), new ItemStack(Pyrion.CRUCIBLE.get()));
            pluck(player, vessel.getBlockPos());
        });
        test.runAfterDelay(145, () -> {
            test.assertTrue(FieldStudy.ECHO.evidence(FieldJournal.snapshot(player)) == 3
                    && specimen.pieces.getFirst().sample.getHoverName().getString().equals("Hollow"), "Study consumed vial");
            put(player, plate.getBlockPos(), new ItemStack(Pyrion.STEEL_PLATE.get()));
            pluck(player, plate.getBlockPos());
        });
        test.runAfterDelay(207, () -> {
            test.assertTrue(FieldStudy.ECHO.evidence(FieldJournal.snapshot(player)) == 3
                    && plate.pieces.getFirst().sample.is(Infusion.ECHO.plate.get())
                    && specimen.pieces.getFirst().sample.is(Pyrion.VIAL.get())
                    && vessel.pieces.getFirst().sample.is(Pyrion.CRUCIBLE.get()), "Plate transfer or vial return");
            FieldJournal.receive(player, new ItemStack(InlayCore.AMPLIFY.get()));
            test.assertTrue(FieldStudy.ECHO.evidence(FieldJournal.snapshot(player)) == 7,
                    "Only the finished core completes the regional application");
            test.succeed();
        });
    }

    private static ItemStack craft(ServerLevel level, ItemStack... stacks) {
        var input = CraftingInput.of(3, stacks.length / 3, java.util.List.of(stacks));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        return recipe.value().assemble(input, level.registryAccess());
    }

    @GameTest(template = "kiln_test", timeoutTicks = 160)
    public static void firstBatchSealsTankAndPipes(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        placeAt(player, pos, 4, 4, Pyrion.CRUCIBLE.get());
        placeAt(player, pos, 12, 4, WorkshopTrees.JADEVEIN.log.get());
        player.setItemInHand(HAND, ItemStack.EMPTY);
        desk.getBlockState().useWithoutItem(level, player, at(pos, 4, 4));
        test.assertTrue(WorkshopKnowledge.known(player).isEmpty(), "Unfinished study granted a recipe");
        var vessel = pos.east();
        level.setBlockAndUpdate(vessel.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(vessel, Pyrion.BREW_POT.get().defaultBlockState());
        var pot = (Apothecary.Contents) level.getBlockEntity(vessel);
        test.runAfterDelay(50, () -> {
            test.assertTrue(WorkshopKnowledge.known(player).equals(java.util.Set.of("glue")),
                    "Jadevein should unlock just the sealant");
            put(player, vessel, new ItemStack(Items.WATER_BUCKET));
            put(player, vessel, new ItemStack(Pyrion.CRYSTAL.get()));
            put(player, vessel, new ItemStack(WorkshopTrees.JADEVEIN.planks.get()));
            put(player, vessel, new ItemStack(Items.CLAY_BALL));
            pluck(player, vessel);
        });
        test.runAfterDelay(140, () -> {
            pluck(player, vessel);
            var glue = player.getMainHandItem();
            test.assertTrue(glue.is(WorkshopMaterials.GLUE.get()) && glue.getCount() == 2 && pot.water == 500,
                    "One batch should leave two portions of glue and two charges of water");
            var frame = new ItemStack(Pyrion.FRAME.get());
            var band = new ItemStack(Pyrion.COPPER_BAND.get());
            var glass = new ItemStack(Items.GLASS);
            var tank = craft(level, frame, band, frame.copy(), glass, glue.split(1), glass.copy(),
                    ItemStack.EMPTY, band.copy(), ItemStack.EMPTY);
            var copper = new ItemStack(Items.COPPER_INGOT);
            var pipes = craft(level, copper, glue.split(1), copper.copy());
            test.assertTrue(tank.is(Pyrion.TANK.get().asItem()) && tank.getCount() == 1
                    && pipes.is(Pyrion.PIPE.get().asItem()) && pipes.getCount() == 6 && glue.isEmpty(),
                    "One batch no longer covers a tank and six pipes");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 85)
    public static void quillStudiesLooseSpecimens(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        var quill = at(pos, 14, 2);
        placeAt(player, pos, 4, 12, WorkshopTrees.REDHEART.log.get());
        player.setItemInHand(HAND, ItemStack.EMPTY);
        desk.getBlockState().useWithoutItem(level, player, quill);
        test.assertTrue(desk.pieces.isEmpty() && WorkshopKnowledge.known(player).contains("thread")
                && "thread".equals(WorkshopKnowledge.required(AlchemyMaterials.LEATHER.get())),
                "Studying Windplum should spend one log and unlock both products");
        placeAt(player, pos, 4, 12, Pyrion.GLOW_AMBER.get());
        player.setItemInHand(HAND, ItemStack.EMPTY);
        desk.getBlockState().useWithoutItem(level, player, quill);
        test.assertTrue(desk.pieces.size() == 1 && WorkshopKnowledge.known(player).contains("imprint"),
                "A precious specimen should remain on the table");
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 85)
    public static void starterDeskMakesRoomAndBookmarksTheStudy(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        test.assertTrue(FieldJournal.openPage(player, "desk").equals("study"), "Missing first study");
        put(player, pos, new ItemStack(Pyrion.CRUCIBLE.get()));
        put(player, pos, new ItemStack(WorkshopTrees.REDHEART.log.get()));
        test.assertTrue(desk.pieces.size() == 2 && player.getMainHandItem().isEmpty(), "Centred tool displaced by log");
        var log = desk.pieces.getLast();
        var aim = at(pos, log.x, log.z);
        var journal = placeAt(player, pos, log.x, log.z, Pyrion.JOURNAL.get());
        test.assertTrue(!journal.isEmpty() && desk.pieces.size() == 2 && desk.target(aim) == log
                && ResearchSession.page(level, desk, log, player).equals("material/thread"), "Book replaced the specimen");
        player.setItemInHand(HAND, ItemStack.EMPTY);
        desk.getBlockState().useWithoutItem(level, player, aim);
        test.assertTrue(log.session != null && WorkshopKnowledge.known(player).isEmpty(), "Specimen tap should start a study");
        test.runAfterDelay(62, () -> {
            FieldJournal.receive(player, new ItemStack(Pyrion.CRYSTAL.get()));
            test.assertTrue(WorkshopKnowledge.known(player).contains("thread") && desk.pieces.size() == 1
                    && FieldJournal.openPage(player, "").equals("material/thread")
                    && FieldJournal.openPage(player, "").isEmpty(), "Study not bookmarked exactly once");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 85)
    public static void guideNeedsBothSamplesOnTheDesk(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        WorkshopKnowledge.learn(player, "light");
        WorkshopKnowledge.learn(player, "echo");
        WorkshopKnowledge.study(player, new ItemStack(Pyrion.CRUCIBLE.get()), new ItemStack(Alchemy.Essence.GUIDE.vial.get()));
        test.assertFalse(WorkshopKnowledge.known(player).contains("guide"), "Finished blend bypassed desk study");
        placeAt(player, pos, 4, 4, Pyrion.CRUCIBLE.get());
        placeAt(player, pos, 4, 12, Alchemy.Essence.ECHO.vial.get());
        placeAt(player, pos, 12, 4, Alchemy.Essence.LIGHT.vial.get());
        player.setItemInHand(HAND, ItemStack.EMPTY);
        desk.getBlockState().useWithoutItem(level, player, at(pos, 4, 4));
        test.runAfterDelay(71, () -> {
            test.assertTrue(WorkshopKnowledge.known(player).contains("guide") && desk.pieces.size() == 3,
                    "Guide study must finish without consuming samples");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 125)
    public static void firstOverworldBrew(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        WorkshopKnowledge.learn(player, "light");
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos, Pyrion.BREW_POT.get().defaultBlockState());
        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        var bottle = new ItemStack(Items.POTION);
        level.setBlockAndUpdate(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        bottle.set(DataComponents.POTION_CONTENTS, new net.minecraft.world.item.alchemy.PotionContents(
                net.minecraft.world.item.alchemy.Potions.WATER));
        put(player, pos, bottle);
        test.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "Missing water bottle remainder");
        put(player, pos, new ItemStack(Pyrion.VIAL.get()));
        put(player, pos, new ItemStack(Pyrion.CRYSTAL.get()));
        put(player, pos, new ItemStack(Items.GLOW_BERRIES));
        pluck(player, pos);
        test.runAfterDelay(85, () -> {
            pluck(player, pos);
            test.assertTrue(pot.water == 0 && player.getMainHandItem().is(Pyrion.GLOW_VIAL.get()), "Starter brew missing");
            player.getMainHandItem().use(level, player, HAND);
            test.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)
                    && player.getMainHandItem().is(Pyrion.VIAL.get()), "Night vision or reusable vial missing");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 280)
    public static void separateStudyAndReuse(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos, Pyrion.BREW_POT.get().defaultBlockState());
        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        var desk = table(level, player, pos.east());
        var prism = Alchemy.Tool.PRISM.item.get();
        level.setBlockAndUpdate(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        var light = Alchemy.Essence.LIGHT.vial.get();
        put(player, pos, new ItemStack(prism));
        put(player, pos, new ItemStack(Items.WATER_BUCKET));
        put(player, pos, new ItemStack(Pyrion.CRYSTAL.get()));
        put(player, pos, new ItemStack(Items.GLOW_BERRIES));
        placeAt(player, desk.getBlockPos(), 4, 4, prism);
        placeAt(player, desk.getBlockPos(), 12, 4, Items.GLOW_BERRIES);
        player.setItemInHand(HAND, ItemStack.EMPTY);
        desk.getBlockState().useWithoutItem(level, player, at(desk.getBlockPos(), 4, 4));
        test.runAfterDelay(57, () -> {
            var notes = FieldJournal.discoveries(player);
            test.assertTrue(notes.contains("light/minecraft:glow_berries") && notes.contains("growth")
                    && desk.pieces.size() == 1, "One study should record both properties and spend one specimen");
            test.assertTrue(pot.due == 0 && pot.progress == 0 && pot.water == 750, "Incomplete input started brewing");
            put(player, pos, new ItemStack(Pyrion.VIAL.get()));
            pluck(player, pos);
        });
        test.runAfterDelay(146, () -> {
            pluck(player, pos);
            test.assertTrue(player.getMainHandItem().is(light) && pot.water == 500
                    && pot.tool() == Alchemy.Tool.PRISM, "Missed prism or spent the tool");
            pluck(player, pos);
            test.assertTrue(player.getMainHandItem().is(prism), "Tool not removable");
            put(player, pos, new ItemStack(light));
            put(player, pos, new ItemStack(Items.DIRT));
            test.assertTrue(player.getMainHandItem().is(Items.DIRT) && !pot.ready(), "Incompatible carrier consumed");
            put(player, pos, new ItemStack(Items.GLASS));
            put(player, pos, new ItemStack(Pyrion.CRYSTAL.get()));
            pluck(player, pos);
        });
        test.runAfterDelay(235, () -> {
            pluck(player, pos);
            test.assertTrue(player.getMainHandItem().is(Alchemy.GLASS.get().asItem()) && pot.water == 250,
                    "Bottled property was not transferred to glass");
            pluck(player, pos);
            test.assertTrue(player.getMainHandItem().is(Pyrion.VIAL.get()) && !pot.ready(), "Bottle not recovered once");
            test.succeed();
        });
    }

    private static void placePot(ServerLevel level, BlockPos pos) {
        var block = Pyrion.MECHANICAL_POT.get();
        var state = block.defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }

    @GameTest(template = "root_walk_test")
    public static void turnAndDismantlePot(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(5, 2, 5));
        var block = Pyrion.MECHANICAL_POT.get();
        var placement = new BlockPlaceContext(level, player, HAND, new ItemStack(block), hit(pos));
        level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        test.assertTrue(block.getStateForPlacement(placement) == null, "Pot placed through ceiling");
        level.removeBlock(pos.above(), false);
        placePot(level, pos);
        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        var tool = Alchemy.Tool.STILL.item.get();
        put(player, pos.south().east().above(), new ItemStack(tool));
        test.assertTrue(pot.tool() == Alchemy.Tool.STILL, "Rear shell did not direct item to pot");
        for (int turn = 0; turn < 4; turn++) {
            Direction front = pot.getBlockState().getValue(WorkshopFrame.FACING);
            for (int i = 0; i < block.count(); i++) {
                var part = block.location(pos, front, i);
                test.assertTrue(WorkshopFrame.machine(level, part) == pot
                        && !level.getBlockState(part).getShape(level, part).isEmpty(), "Detached section " + i);
            }
            Direction left = front.getClockWise();
            var water = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.relative(left), left);
            var input = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(left.getOpposite()).above(), Direction.UP);
            test.assertTrue(water != null && input != null
                    && level.getCapability(Capabilities.FluidHandler.BLOCK, pos, left) == null
                    && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP) == null, "Misplaced inlet");
            test.assertTrue(MachineTurn.apply(level, pos.above(), player,
                    net.minecraft.world.level.block.Rotation.CLOCKWISE_90) == MachineTurn.Result.OK, "Turn failed");
            test.assertTrue(water.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 250), FluidAction.EXECUTE) == 0
                    && !input.insertItem(1, new ItemStack(Items.GLOW_BERRIES), false).isEmpty(), "Stale ports accepted input");
        }
        level.destroyBlock(pos.south().east().above(), true);
        for (int i = 0; i < block.count(); i++) {
            test.assertTrue(!level.getBlockState(block.location(pos, Direction.NORTH, i)).is(block), "Orphaned pot section");
        }
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
        for (ItemLike item : java.util.List.of(block.asItem(), tool)) {
            test.assertTrue(drops.stream().map(ItemEntity::getItem).filter(stack -> stack.is(item.asItem()))
                    .mapToInt(ItemStack::getCount).sum() == 1, "Missing or doubled drop " + item);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 145)
    public static void essenceLineAndReturns(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        placePot(level, pos);
        level.setBlockAndUpdate(pos.west(2), Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.WEST));
        var crank = (DriveUnit) level.getBlockEntity(pos.west(2));
        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        var top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.west().above(), Direction.UP);
        var front = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.NORTH);
        var bottom = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.DOWN);
        var empty = new ItemStack(Pyrion.VIAL.get());
        var recipes = Alchemy.recipes();
        for (var source : recipes.sources) {
            var property = source.essence();
            test.assertTrue(recipes.product(new ItemStack(source.item()), empty, property.tool) == property.vial.get(),
                    "Missing extraction " + source);
        }
        for (var fusion : Alchemy.ESSENCES) {
            if (fusion.tool != null) continue;
            var left = new ItemStack(fusion.first.vial.get());
            var right = new ItemStack(fusion.second.vial.get());
            test.assertTrue(recipes.product(left, right, null) == fusion.vial.get()
                    && recipes.product(right, left, null) == fusion.vial.get(), "Asymmetric fusion " + fusion);
        }
        pot.water = 500;
        pot.pyrion = 500;
        var echo = new ItemStack(Alchemy.Essence.ECHO.vial.get());
        var light = new ItemStack(Alchemy.Essence.LIGHT.vial.get());
        test.assertTrue(front.insertItem(0, echo, false).isEmpty() && !top.insertItem(1, echo, false).isEmpty()
                && top.insertItem(1, light, true).isEmpty() && top.getStackInSlot(1).isEmpty()
                && top.insertItem(1, light, false).isEmpty(), "Feed order or input simulation changed the batch");
        var operator = test.makeMockPlayer(GameType.SURVIVAL);
        WorkshopKnowledge.learn(operator, "light");
        WorkshopKnowledge.learn(operator, "echo");
        WorkshopKnowledge.learn(operator, "guide");
        pluck(operator, pos);
        // Refresh before the ten-tick impulse expires, as with a held crank.
        for (int tick = 1; tick < 105; tick += 5) test.runAfterDelay(tick, () -> crank.turn(false));
        test.runAfterDelay(111, () -> {
            test.assertTrue(pot.ready(), "Fusion did not finish. Work " + pot.progress + ", fluids " + pot.water + "/" + pot.pyrion);
            test.assertTrue(bottom.extractItem(0, 1, true).is(Alchemy.Essence.GUIDE.vial.get())
                    && bottom.extractItem(0, 1, false).is(Alchemy.Essence.GUIDE.vial.get()), "Wrong or duplicated fusion");
            var copy = new Apothecary.Contents(pos, pot.getBlockState());
            copy.loadWithComponents(pot.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            test.assertTrue(copy.ready() && copy.items.getFirst().is(Pyrion.VIAL.get())
                    && !top.insertItem(1, light, false).isEmpty(), "Pending bottle lost or next batch accepted too soon");
            test.assertTrue(bottom.extractItem(0, 1, false).is(Pyrion.VIAL.get()) && bottom.extractItem(0, 1, false).isEmpty()
                    && pot.water == 250 && pot.pyrion == 375 && !pot.ready(), "Invalid bottle or fluid balance");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 65)
    public static void lanternSampleAndBranch(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var lamp = test.absolutePos(new BlockPos(1, 2, 2));
        var middle = lamp.east();
        var start = middle.east();
        var branch = middle.south();
        for (var pos : java.util.List.of(lamp, middle, start, branch)) {
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos, Alchemy.THREAD.get().defaultBlockState());
        }
        level.setBlockAndUpdate(lamp, Pyrion.LANTERN.get().defaultBlockState());
        var guide = Alchemy.Essence.GUIDE.vial.get();
        put(player, lamp, new ItemStack(guide));
        test.assertTrue(level.getBlockState(lamp).getValue(PyrionLantern.MEMORY) == PyrionLantern.GUIDE
                && player.getMainHandItem().is(Pyrion.VIAL.get()), "Lantern did not accept guide sample");
        var visitor = test.makeMockPlayer(GameType.SURVIVAL);
        var bag = visitor.getInventory();
        for (int i = 0; i < bag.items.size(); i++) bag.items.set(i, new ItemStack(Items.STONE, 64));
        put(visitor, lamp, new ItemStack(Pyrion.VIAL.get(), 2));
        test.assertTrue(level.getBlockState(lamp).getValue(PyrionLantern.MEMORY) == PyrionLantern.GUIDE
                && visitor.getMainHandItem().getCount() == 2, "Full inventory ejected a stored guide sample");
        pluck(player, start);
        var lit = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
        test.runAfterDelay(8, () -> test.assertTrue(level.getBlockState(start).getValue(lit)
                && level.getBlockState(middle).getValue(lit) && !level.getBlockState(branch).getValue(lit),
                "Light spread outside the route"));
        test.runAfterDelay(28, () -> {
            test.assertFalse(level.getBlockState(middle).getValue(lit), "Light never faded");
            put(player, lamp, new ItemStack(Pyrion.VIAL.get()));
            test.assertTrue(player.getMainHandItem().is(guide)
                    && level.getBlockState(lamp).getValue(PyrionLantern.MEMORY) == PyrionLantern.PLAIN, "Lost guide sample");
            put(player, lamp, new ItemStack(Alchemy.Essence.DREAM.vial.get()));
            test.assertTrue(level.getBlockState(lamp).getValue(PyrionLantern.MEMORY) == PyrionLantern.DREAM,
                    "Lantern could not change infusions");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 255)
    public static void mechanicalBrewingLine(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 1));
        placePot(level, pos);
        level.setBlockAndUpdate(pos.west(2), Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.WEST));
        level.setBlockAndUpdate(pos.south(2), Pyrion.PIPE.get().defaultBlockState());
        level.setBlockAndUpdate(pos.south(3), Pyrion.TANK.get().defaultBlockState());
        var tank = (Tank) level.getBlockEntity(pos.south(3));
        var pot = (Apothecary.Contents) level.getBlockEntity(pos);
        var crank = (DriveUnit) level.getBlockEntity(pos.west(2));
        var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.west().above(), Direction.UP);
        var output = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.DOWN);
        var water = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.east(), Direction.EAST);
        var pyrion = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.south(), Direction.SOUTH);
        var vial = new ItemStack(Pyrion.VIAL.get(), 3);
        var sample = new ItemStack(Pyrion.RING_BLOOM.get());
        var liquid = new FluidStack(Pyrion.SOURCE.get(), 2 * Apothecary.DOSE);
        var fresh = new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 250);
        test.assertTrue(water.fill(liquid, FluidAction.EXECUTE) == 0 && pyrion.fill(fresh, FluidAction.EXECUTE) == 0
                && water.fill(fresh, FluidAction.SIMULATE) == 250 && pot.water == 0, "Water and Pyrion crossed");
        test.assertTrue(feed.insertItem(0, vial, true).getCount() == 2 && pot.items.getFirst().isEmpty(), "Input simulation mutated pot");
        test.assertTrue(feed.insertItem(0, vial, false).getCount() == 2 && feed.insertItem(1, sample, false).isEmpty()
                && output.extractItem(0, 1, false).isEmpty(), "Empty bottle escaped before brewing");
        var operator = test.makeMockPlayer(GameType.SURVIVAL);
        WorkshopKnowledge.learn(operator, "echo");
        WorkshopKnowledge.learn(operator, "light");
        pluck(operator, pos);
        tank.port().fill(liquid, FluidAction.EXECUTE);
        test.runAfterDelay(8, () -> {
            water.fill(fresh, FluidAction.EXECUTE);
            test.assertTrue(!pot.working() && pot.progress == 0 && pot.pyrion == Apothecary.DOSE, "Dry batch or wrong pipe dose");
            crank.turn(false);
        });
        test.runAfterDelay(31, () -> {
            test.assertTrue(pot.progress > 0 && !pot.working() && pot.water == 250 && pot.pyrion == Apothecary.DOSE, "Stopped crank lost the batch");
            var copy = new Apothecary.Contents(pos, pot.getBlockState());
            copy.loadWithComponents(pot.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            test.assertTrue(copy.progress == pot.progress && copy.pyrion == Apothecary.DOSE && copy.water == 250, "Paused pot lost on save");
        });
        for (int tick = 35; tick < 235; tick += 5) test.runAfterDelay(tick, () -> crank.turn(false));
        test.runAfterDelay(127, () -> {
            test.assertTrue(output.extractItem(0, 1, true).is(Infusion.ECHO.vial.get()) && pot.ready()
                    && output.extractItem(0, 1, false).is(Infusion.ECHO.vial.get())
                    && output.extractItem(0, 1, false).isEmpty(), "Output extraction must yield exactly one vial");
            test.assertTrue(pot.water == 0 && pot.pyrion == 0 && tank.stored().getAmount() == Apothecary.DOSE, "Double debit");
            level.setBlockAndUpdate(pos.east(2), Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(pos.east().below(), Blocks.HOPPER.defaultBlockState());
            feed.insertItem(1, new ItemStack(Items.GLOW_BERRIES), false);
            feed.insertItem(0, vial, false);
            pluck(operator, pos);
        });
        test.runAfterDelay(232, () -> {
            var hopper = (net.minecraft.world.Container) level.getBlockEntity(pos.east().below());
            test.assertTrue(hopper.getItem(0).is(Pyrion.GLOW_VIAL.get()) && pot.items.getFirst().isEmpty()
                    && tank.stored().isEmpty() && pot.pyrion == 0, "Second batch failed to reach hopper");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 130)
    public static void alchemySingleDeskFluidDebit(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos.below(), Pyrion.TANK.get().defaultBlockState());
        var tank = (Tank) level.getBlockEntity(pos.below());
        tank.port().fill(new net.neoforged.neoforge.fluids.FluidStack(Pyrion.SOURCE.get(), 300),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        var desk = table(level, player, pos);
        placeAt(player, pos, 4, 4, Pyrion.STEEL_PLATE.get());
        placeAt(player, pos, 12, 4, Pyrion.CRUCIBLE.get());
        placeAt(player, pos, 4, 12, Pyrion.FIELD_FLASK.get());
        placeAt(player, pos, 12, 12, Pyrion.WIND_FLOSS.get());
        player.setItemInHand(HAND, ItemStack.EMPTY);
        var state = level.getBlockState(pos);
        state.useWithoutItem(level, player, at(pos, 4, 4));
        test.assertTrue(desk.pieces.getFirst().session == null, "Empty flask accepted");
        state.useWithoutItem(level, player, at(pos, 4, 12));
        state.useWithoutItem(level, player, at(pos, 4, 4));
        test.runAfterDelay(21, () -> {
            placeAt(player, pos, 12, 12, Pyrion.TIDE_PEARL.get());
            test.assertTrue(FieldFlask.amount(desk.pieces.get(2).sample) == 300 && desk.pieces.getFirst().session == null,
                    "Cancelled mixture charged the flask");
            player.setItemInHand(HAND, ItemStack.EMPTY);
            state.useWithoutItem(level, player, at(pos, 4, 4));
        });
        test.runAfterDelay(97, () -> {
            test.assertTrue(desk.pieces.size() == 3 && desk.pieces.getFirst().sample.is(Infusion.TIDE.plate.get())
                    && FieldFlask.amount(desk.pieces.get(2).sample) == 50 && tank.stored().isEmpty(),
                    "An infusion costs one specimen and 250 mB");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void regionalModulesFitTheirHosts(GameTestHelper test) {
        var level = test.getLevel();
        var book = new JournalRecipes(level, GuideRoute.routes());
        for (var signature : Infusion.values()) {
            var plates = book.making(new ItemStack(signature.plate.get()));
            var drinks = book.making(new ItemStack(signature.vial.get()));
            test.assertTrue(plates.size() == 2 && plates.stream().allMatch(page -> page.station().is(Pyrion.RESEARCH_TABLE.get().asItem()))
                    && plates.stream().anyMatch(page -> page.cells().size() == 4 && page.fluid() == 250)
                    && plates.stream().anyMatch(page -> page.cells().size() == 3 && page.fluid() == 0),
                    "Missing bottled or loose specimen route for " + signature);
            test.assertTrue(drinks.size() == 3
                    && drinks.stream().anyMatch(page -> page.station().is(Pyrion.FORGING_TABLE.get().asItem())
                            && page.layout() == JournalRecipes.Layout.FORGE)
                    && drinks.stream().anyMatch(page -> page.station().is(Pyrion.BREW_POT.get().asItem()))
                    && drinks.stream().anyMatch(page -> page.station().is(Pyrion.MECHANICAL_POT.get().asItem())),
                    "Wrong drink sources for " + signature);
        }
        for (var core : InlayCore.values()) {
            var fitting = new ItemStack(core.get());
            var brew = AdvancedBrewing.recipes().stream().filter(recipe -> recipe.product().get().asItem() == core.get())
                    .findFirst().orElseThrow();
            int dose = switch (core) {
                case AMPLIFY, SPREAD, CHAIN -> 500;
                default -> 750;
            };
            var first = new ItemStack(brew.first().get());
            var second = new ItemStack(brew.second().get());
            test.assertTrue(brew.dose() == dose && brew.base().get().asItem() == Pyrion.FOCUS.get()
                    && AdvancedBrewing.find(first, second, new ItemStack(Pyrion.FOCUS.get())) == brew
                    && !book.making(fitting).isEmpty(), "Missing mechanical kettle route for " + core);
            var table = new EquipmentAssembly();
            table.setInput(0, new ItemStack(SteelGear.AXE.get()));
            table.setInput(2, fitting);
            table.fill(100, false);
            test.assertFalse(table.start(level, EquipmentAssembly.Operation.INSTALL), "Non-driven host accepted " + core);
            table.setInput(0, new ItemStack(DrivenTools.AXE.get()));
            if (core.host != null) {
                test.assertFalse(table.start(level, EquipmentAssembly.Operation.INSTALL), "Wrong slot accepted " + core);
                table.setInput(0, new ItemStack(core.host.get()));
            }
            test.assertTrue(table.start(level, EquipmentAssembly.Operation.INSTALL), "Failed to fit " + core);
            for (int tick = 0; tick < 40; tick++) table.tick(level, 32, false);
            test.assertTrue(core.active(table.removeItem(10, 1)) && table.stored() == 0, "Missing fitting " + core);
        }
        test.succeed();
    }

    private static int notes(Player player) {
        return FieldStudy.RESONANCE.evidence(FieldJournal.snapshot(player));
    }

    @GameTest(template = "kiln_test")
    public static void quillWritesOnlyOnCompletion(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        var side = table(level, player, pos.east());
        put(player, pos, new ItemStack(Pyrion.CRYSTAL.get()));
        put(player, pos.east(), new ItemStack(Pyrion.RING_BLOOM.get()));
        pluck(player, pos);
        test.runAfterDelay(13, () -> {
            put(player, pos.east(), new ItemStack(WorkshopTrees.JADEVEIN.sapling.get()));
            test.assertTrue(desk.pieces.getFirst().session == null && desk.pieces.getFirst().sample.is(Pyrion.CRYSTAL.get())
                    && FieldStudy.APPARITION.evidence(FieldJournal.snapshot(player)) == 1, "Interrupted page completed");
            pluck(player, pos);
        });
        test.runAfterDelay(78, () -> {
            test.assertTrue(desk.pieces.getFirst().sample.is(Pyrion.GROVE_PAGE.get()) && side.pieces.getFirst().sample.is(WorkshopTrees.JADEVEIN.sapling.get().asItem())
                    && FieldStudy.APPARITION.evidence(FieldJournal.snapshot(player)) == 3, "Expected a page and an intact cutting");
            player.setShiftKeyDown(true);
            ResearchTable.takeSample(new PlayerInteractEvent.RightClickBlock(player, HAND, pos, hit(pos)));
            var page = player.getMainHandItem();
            test.assertTrue(desk.pieces.isEmpty() && page.is(Pyrion.GROVE_PAGE.get()), "Could not take page");
            var soil = pos.above(5);
            level.setBlockAndUpdate(soil, Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(soil.above(3), Blocks.STONE.defaultBlockState());
            var cast = new UseOnContext(player, HAND, hit(soil));
            page.getItem().useOn(cast);
            test.assertTrue(page.getCount() == 1 && level.isEmptyBlock(soil.above()), "Blocked growth spent a page");
            level.removeBlock(soil.above(3), false);
            page.getItem().useOn(cast);
            test.assertTrue(page.isEmpty() && level.getBlockState(soil.above()).is(WorkshopTrees.JADEVEIN.log.get()),
                    "The page should grow one real tree");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void mothPageNeedsRealOre(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var desk = table(level, player, pos);
        table(level, player, pos.south());
        put(player, pos, new ItemStack(Pyrion.CRYSTAL.get()));
        put(player, pos.south(), new ItemStack(Pyrion.RING_BLOOM.get()));
        pluck(player, pos);
        test.runAfterDelay(65, () -> {
            test.assertTrue(desk.pieces.getFirst().sample.is(Pyrion.MOTH_PAGE.get())
                    && FieldStudy.APPARITION.evidence(FieldJournal.snapshot(player)) == 5, "First discovery may be moths");
            var page = desk.remove(desk.pieces.getFirst());
            player.setItemInHand(HAND, page);
            var rock = pos.above(12);
            level.setBlockAndUpdate(rock, Blocks.STONE.defaultBlockState());
            var cast = new UseOnContext(player, HAND, hit(rock));
            page.getItem().useOn(cast);
            test.assertTrue(page.getCount() == 1, "Seeking without ore must keep the page");
            level.setBlockAndUpdate(rock.above(3), Pyrion.RING_ORE.get().defaultBlockState());
            page.getItem().useOn(cast);
            test.assertTrue(page.isEmpty() && level.getBlockState(rock.above(3)).is(Pyrion.RING_ORE.get()), "Moths should only reveal ore");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void researchTableRetainsSamplesAcrossJoins(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var center = table(level, player, pos);
        var specimen = new ItemStack(Items.AMETHYST_SHARD, 3);
        specimen.set(DataComponents.CUSTOM_NAME, Component.literal("Specimen"));
        put(player, pos, specimen);
        var west = table(level, player, pos.west());
        var south = table(level, player, pos.south());
        table(level, player, pos.south().west());
        test.assertTrue(center.getBlockState().getValue(WEST) && center.getBlockState().getValue(SOUTH)
                && !center.getBlockState().getValue(EAST) && !center.getBlockState().getValue(NORTH)
                && west.getBlockState().getValue(EAST) && south.getBlockState().getValue(NORTH), "Missing 2x2 joints");
        var restored = new ResearchTable.Top(pos, center.getBlockState());
        restored.loadWithComponents(center.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        test.assertTrue(specimen.getCount() == 2 && restored.pieces.getFirst().sample.getCount() == 1
                && ItemStack.isSameItemSameComponents(specimen, restored.pieces.getFirst().sample), "Named sample changed");
        put(player, pos.west(), new ItemStack(Items.DIAMOND));
        level.destroyBlock(pos, true);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1));
        test.assertTrue(drops.stream().filter(e -> ItemStack.matches(e.getItem(), restored.pieces.getFirst().sample)).count() == 1
                && drops.stream().anyMatch(e -> e.getItem().is(Pyrion.RESEARCH_TABLE.get().asItem()))
                && !west.getBlockState().getValue(EAST) && !south.getBlockState().getValue(NORTH)
                && west.pieces.getFirst().sample.is(Items.DIAMOND), "Split must drop only the broken cell and its contents");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.setShiftKeyDown(true);
        var event = new PlayerInteractEvent.RightClickBlock(player, HAND, pos.west(), hit(pos.west()));
        ResearchTable.takeSample(event);
        test.assertTrue(event.isCanceled() && west.pieces.isEmpty() && player.getMainHandItem().is(Items.DIAMOND),
                "Could not take sample with occupied offhand");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void parallelResearchCancelsOnlyTouchedRow(GameTestHelper test) {
        var level = test.getLevel();
        var p = test.makeMockPlayer(GameType.SURVIVAL);
        var other = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(1, 2, 2));
        row(level, p, pos, Direction.EAST, Pyrion.RING_INGOT.get());
        row(level, other, pos.south(), Direction.EAST, Items.IRON_INGOT);
        pluck(p, pos);
        pluck(other, pos.south());
        test.runAfterDelay(6, () -> {
            var middle = (ResearchTable.Top) level.getBlockEntity(pos.east());
            test.assertTrue(middle.pieces.getFirst().phase(ResearchPlan.Motion.WAVE, 0) > 0, "No travelling wave");
            level.destroyBlock(pos.east(), true);
            test.assertTrue(((ResearchTable.Top) level.getBlockEntity(pos)).pieces.getFirst().session == null, "Broken row still running");
        });
        test.runAfterDelay(38, () -> {
            test.assertTrue(notes(other) == 3 && notes(p) == 1, "Cancelled run or cross-row evidence");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void researchSwapInterruptsAndRestarts(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(3, 2, 2));
        row(level, player, pos, Direction.WEST, Pyrion.RING_INGOT.get());
        pluck(player, pos);
        test.runAfterDelay(4, () -> {
            put(player, pos.west(), new ItemStack(Items.IRON_INGOT));
            pluck(player, pos);
        });
        test.runAfterDelay(23, () -> {
            test.assertTrue(notes(player) == 3, "A fresh control must finish on time after swapping the metal");
            put(player, pos.west(), new ItemStack(Pyrion.RING_INGOT.get()));
            pluck(player, pos);
        });
        test.runAfterDelay(60, () -> {
            test.assertTrue(notes(player) == 7, "Response after control did not reach the journal");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void researchResponseThenControl(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 3));
        row(level, player, pos, Direction.NORTH, Pyrion.RING_INGOT.get());
        pluck(player, pos);
        test.runAfterDelay(18, () -> {
            var flower = (ResearchTable.Top) level.getBlockEntity(pos.north(2));
            test.assertTrue(flower.pieces.getFirst().phase(ResearchPlan.Motion.BLOOM, 0) > 0 && notes(player) == 1,
                    "Bloom should answer before the note is written");
        });
        test.runAfterDelay(36, () -> {
            test.assertTrue(notes(player) == 5, "Response was gated on the control");
            put(player, pos.north(), new ItemStack(Items.IRON_INGOT, 2));
            test.assertTrue(player.getMainHandItem().getCount() == 1 && player.getInventory().contains(
                    new ItemStack(Pyrion.RING_INGOT.get())), "Exchanging metal lost the old ingot");
            pluck(player, pos);
        });
        test.runAfterDelay(56, () -> {
            test.assertTrue(notes(player) == 7 && FieldJournal.latest(player) == FieldStudy.RESONANCE,
                    "Both experiments should complete the same journal page");
            test.succeed();
        });
    }
}
