package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SteelGameTest {
    @GameTest(template = "kiln_test")
    public static void oreByHand(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        var anvil = new BlockPos(3, 2, 3);
        var cauldron = anvil.east();
        test.setBlock(anvil, Pyrion.ANVIL.get());
        test.setBlock(cauldron, Blocks.WATER_CAULDRON);
        var pos = test.absolutePos(anvil);
        var work = (BenchAnvil.Work) level.getBlockEntity(pos);
        player.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        player.setXRot(90);
        player.setItemInHand(hand, new ItemStack(Pyrion.RAW.get()));
        test.useBlock(anvil, player);
        test.assertTrue(player.getMainHandItem().isEmpty() && work.piece().is(Pyrion.RAW.get()), "Raw ore insertion");
        var hammer = new ItemStack(Pyrion.HAMMER.get());
        player.setItemInHand(hand, hammer);
        test.useBlock(anvil, player);
        int impact = hammer.getUseDuration(player) - SmithingHammer.IMPACT;
        hammer.getItem().onUseTick(level, player, hammer, impact);
        test.assertTrue(work.fraction() == .5f, "First blow must crack the ore");
        test.runAfterDelay(SmithingHammer.CYCLE, () -> {
            hammer.getItem().onUseTick(level, player, hammer, impact - SmithingHammer.CYCLE);
            player.stopUsingItem();
            test.assertTrue(hammer.getDamageValue() == 2 && !work.workable(), "Hammer cost or repeated crushing");
            player.setItemInHand(hand, ItemStack.EMPTY);
            test.useBlock(anvil, player);
            var crushed = player.getMainHandItem();
            test.assertTrue(crushed.is(Pyrion.CRUSHED.get()) && crushed.getCount() == 1 && work.piece().isEmpty(),
                    "Collect one crushed ore with an empty hand");
            test.useBlock(cauldron, player);
            var crystals = player.getMainHandItem();
            test.assertTrue(crystals.is(Pyrion.CRYSTAL.get()) && crystals.getCount() >= 1 && crystals.getCount() <= 2
                    && test.getBlockState(cauldron).is(Blocks.CAULDRON), "Last water level should wash one ore");
            var stack = new ItemStack(Pyrion.CRUSHED.get(), 3);
            player.setItemInHand(hand, stack);
            test.useBlock(cauldron, player);
            test.assertTrue(stack.getCount() == 3 && player.getInventory().countItem(Pyrion.CRYSTAL.get()) == 0,
                    "An empty cauldron cannot process ore");
            test.setBlock(cauldron, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            test.useBlock(cauldron, player);
            int stored = player.getInventory().countItem(Pyrion.CRYSTAL.get());
            test.assertTrue(stack.getCount() == 2 && stored >= 1 && stored <= 2
                    && test.getBlockState(cauldron).getValue(LayeredCauldronBlock.LEVEL) == 2,
                    "A stack should consume one crushed ore and one water level per wash");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 1800)
    public static void optionalOreProcessing(GameTestHelper test) {
        var recipes = test.getLevel().getRecipeManager();
        var crush = recipes.byKey(Pyrion.id("crushing/raw_pyrion"));
        var wash = recipes.byKey(Pyrion.id("splashing/crushed_raw_pyrion"));
        test.assertTrue(crush.isPresent() == Pyrion.withCreate() && wash.isPresent() == Pyrion.withCreate(),
                "Create ore processing must follow the installed mods");
        var raw = new ItemStack(Pyrion.RAW.get());
        var crushed = new ItemStack(Pyrion.CRUSHED.get());
        for (var name : java.util.List.of("crystal_blasting", "crystal_smelting")) {
            var recipe = recipes.byKey(Pyrion.id(name)).orElseThrow().value();
            var input = recipe.getIngredients().getFirst();
            test.assertTrue(input.test(raw) && input.test(crushed)
                    && recipe.getResultItem(test.getLevel().registryAccess()).is(Pyrion.CRYSTAL.get()),
                    "Raw and crushed ore must both cook into crystals");
        }
        if (Pyrion.withCreate()) {
            var crusher = crush.orElseThrow().value();
            var washer = wash.orElseThrow().value();
            test.assertTrue(crusher.getIngredients().getFirst().test(raw)
                    && !crusher.getIngredients().getFirst().test(crushed)
                    && crusher.getResultItem(test.getLevel().registryAccess()).is(Pyrion.CRUSHED.get())
                    && washer.getIngredients().getFirst().test(crushed)
                    && washer.getResultItem(test.getLevel().registryAccess()).is(Pyrion.CRYSTAL.get()),
                    "Crushing and washing must connect without feeding back into the crusher");
            CreateSteelLine.washAndMelt(test);
            return;
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void interruptedInjectionRetainsCoating(GameTestHelper test) {
        float previous = 0;
        for (int i = 0; i <= SteelFurnace.TICKS; i++) {
            float phase = i / (float) SteelFurnace.TICKS;
            float width = WorkshopMotion.infusedWidth(phase);
            float flow = WorkshopMotion.injection(phase, true);
            test.assertTrue(width >= previous && width <= 3 && flow >= 0 && flow <= 1, "Inconsistent injection");
            test.assertTrue(WorkshopMotion.injection(phase, false) == 0, "Paused furnace kept pouring");
            if (phase < .32f || phase > .74f) test.assertTrue(flow == 0, "Stream exposed outside seated bell");
            previous = width;
        }
        test.assertTrue(WorkshopMotion.injection(.5f, true) == 1 && previous == 3, "Missing coating or flow");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void cachedHatchRequiresMatchingController(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(8, 3, 8));
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE)
                .setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        var input = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.above(2), Direction.UP);
        var iron = new ItemStack(Items.IRON_INGOT);
        test.assertTrue(input != null && input.insertItem(0, iron, false).isEmpty(), "Initial hatch rejected iron");
        level.setBlockAndUpdate(pos, state.setValue(SteelFurnaceBlock.FACING, Direction.SOUTH));
        test.assertTrue(!input.isItemValid(0, iron) && input.getStackInSlot(0).isEmpty()
                && input.insertItem(0, iron, true).getCount() == 1 && input.insertItem(0, iron, false).getCount() == 1,
                "A detached hatch could still access the controller");
        level.setBlockAndUpdate(pos, state.setValue(SteelFurnaceBlock.LIT, true));
        test.assertTrue(input.getStackInSlot(0).getCount() == 1 && input.insertItem(0, iron, false).isEmpty()
                && input.getStackInSlot(0).getCount() == 2, "Hatch failed to reconnect with lit furnace");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 240)
    public static void mismatchedInletSuspendsSteelBatch(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(8, 3, 8));
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE)
                .setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnace) level.getBlockEntity(pos);
        var inlet = SteelFurnaceBlock.location(pos, Direction.NORTH, SteelFurnaceBlock.PORT);
        var correct = level.getBlockState(inlet);
        var wrong = correct.setValue(SteelFurnaceBlock.FACING, Direction.SOUTH);
        var cached = level.getCapability(Capabilities.FluidHandler.BLOCK, inlet, Direction.EAST);
        var sample = new FluidStack(Pyrion.SOURCE.get(), 50);
        test.assertTrue(cached != null && cached.fill(sample, FluidAction.SIMULATE) == 50, "Missing initial inlet");
        var reservoir = inlet.east();
        level.setBlockAndUpdate(reservoir, Pyrion.TANK.get().defaultBlockState());
        var tank = ((Tank) level.getBlockEntity(reservoir)).port();
        tank.fill(new FluidStack(Pyrion.SOURCE.get(), 500), FluidAction.EXECUTE);
        furnace.inventory.setItem(0, new ItemStack(Items.IRON_INGOT));
        furnace.inventory.setItem(1, new ItemStack(Items.COAL));
        level.setBlockAndUpdate(inlet, wrong);
        int offered = cached.fill(sample, FluidAction.SIMULATE);
        int accepted = cached.fill(sample, FluidAction.EXECUTE);
        test.assertTrue(offered == 0 && accepted == 0 && !cached.isFluidValid(0, sample) && furnace.data.get(1) == 0,
                "Disconnected cached inlet simulated " + offered + " mB and accepted " + accepted + " mB");
        if (Pyrion.withCreate()) CreateSteelLine.connect(level, pos);
        else DriveGameTest.holdCrank(test, pos.west(2));
        test.runAfterDelay(16, () -> {
            test.assertTrue(furnace.data.get(2) == SteelFurnace.WAITING_FOR_FRAME && furnace.data.get(0) == 0
                    && tank.getFluidInTank(0).getAmount() == 500, "Pulled through an unrelated inlet");
            level.setBlockAndUpdate(inlet, correct);
        });
        test.runAfterDelay(45, () -> {
            int work = furnace.data.get(0);
            test.assertTrue(work > 0 && furnace.data.get(1) == SteelFurnace.FLUID_COST, "Furnace failed to resume");
            var running = level.getCapability(Capabilities.FluidHandler.BLOCK, inlet, Direction.EAST);
            test.assertTrue(running != null && running.getFluidInTank(0).getAmount() == SteelFurnace.FLUID_COST
                    && cached.fill(sample, FluidAction.SIMULATE) == 50, "Lost running inlet after ignition");
            level.setBlockAndUpdate(inlet, wrong);
            test.assertTrue(running.getFluidInTank(0).isEmpty() && running.fill(sample, FluidAction.EXECUTE) == 0,
                    "Disconnected inlet still exposes the running batch");
            test.runAfterDelay(12, () -> {
                test.assertTrue(furnace.data.get(0) == work && furnace.data.get(1) == SteelFurnace.FLUID_COST
                        && !level.getBlockState(pos).getValue(SteelFurnaceBlock.LIT), "Paused batch changed");
                level.setBlockAndUpdate(inlet, correct);
                if (!Pyrion.withCreate()) ((DriveUnit) level.getBlockEntity(pos.west(2))).turn(false);
            });
        });
        test.runAfterDelay(185, () -> {
            var output = furnace.inventory.getItem(SteelFurnace.OUTPUT);
            test.assertTrue(output.is(SteelGear.INGOT.get()) && output.getCount() == 1
                    && furnace.inventory.getItem(0).isEmpty() && furnace.inventory.getItem(1).isEmpty()
                    && furnace.data.get(1) == 0 && tank.getFluidInTank(0).getAmount() == 500 - SteelFurnace.FLUID_COST, "Incorrect batch after reconnect");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 285)
    public static void interruptedSteelBatch(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(10, 4, 10));
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE)
                .setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnace) level.getBlockEntity(pos);
        var input = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.above(2), Direction.UP);
        var tray = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN);
        var port = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.east().south(), Direction.EAST);
        test.assertTrue(input != null && tray != null && port != null, "Missing furnace ports");
        test.assertTrue(input.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty()
                && input.insertItem(1, new ItemStack(Items.COAL), false).isEmpty()
                && port.fill(new FluidStack(Pyrion.SOURCE.get(), 375), FluidAction.EXECUTE) == 375, "Feed rejected");
        Runnable power = () -> {
            if (Pyrion.withCreate()) CreateSteelLine.connect(level, pos);
            else DriveGameTest.holdCrank(test, pos.west(2));
        };
        power.run();
        test.runAfterDelay(48, () -> level.removeBlock(pos.west(2), false));
        test.runAfterDelay(55, () -> {
            int work = furnace.data.get(0);
            test.assertTrue(work > 25 && work < 55 && furnace.data.get(2) == 4, "Expected paused work " + work);
            var registry = level.registryAccess();
            var snapshot = furnace.saveWithoutMetadata(registry);
            furnace.loadWithComponents(snapshot, registry);
            test.runAfterDelay(15, () -> {
                test.assertTrue(furnace.data.get(0) == work && furnace.data.get(1) == 375, "Lost paused batch");
                furnace.inventory.setItem(SteelFurnace.OUTPUT, new ItemStack(SteelGear.INGOT.get(), 64));
                power.run();
            });
            test.runAfterDelay(35, () -> {
                test.assertTrue(furnace.data.get(0) == work && furnace.data.get(2) == 2
                        && tray.extractItem(2, 64, false).getCount() == 64, "Full tray advanced work");
                var named = new ItemStack(SteelGear.INGOT.get());
                named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Reserved"));
                furnace.inventory.setItem(SteelFurnace.OUTPUT, named);
            });
            test.runAfterDelay(55, () -> {
                test.assertTrue(furnace.data.get(0) == work && furnace.data.get(1) == 375 && furnace.data.get(2) == 2
                        && input.getStackInSlot(0).is(Items.IRON_INGOT) && input.getStackInSlot(1).is(Items.COAL),
                        "Incompatible tray consumed work or materials");
                var reserved = tray.extractItem(2, 64, false);
                test.assertTrue(reserved.getCount() == 1 && reserved.getHoverName().getString().equals("Reserved"), "Changed old ingot");
            });
            test.runAfterDelay(55 + SteelFurnace.TICKS - work + 4, () -> {
                var steel = tray.extractItem(2, 64, false);
                test.assertTrue(steel.getCount() == 1 && ItemStack.isSameItemSameComponents(steel, new ItemStack(SteelGear.INGOT.get()))
                        && furnace.inventory.isEmpty() && furnace.data.get(0) == 0 && furnace.data.get(1) == 375 - SteelFurnace.FLUID_COST,
                        "Wrong batch after reconnect: " + steel + " remaining mB " + furnace.data.get(1));
                test.succeed();
            });
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 300)
    public static void smeltSteelFromTank(GameTestHelper test) {
        var pos = new BlockPos(5, 2, 5);
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
        test.setBlock(pos, state);
        block.setPlacedBy(test.getLevel(), test.absolutePos(pos), state, null, ItemStack.EMPTY);
        var inlet = SteelFurnaceBlock.location(pos, Direction.NORTH, SteelFurnaceBlock.PORT);
        test.setBlock(inlet.east(), Pyrion.TANK.get());
        var furnace = (SteelFurnace) test.getBlockEntity(pos);
        DriveGameTest.holdCrank(test, test.absolutePos(pos).west(2));
        var tank = (Tank) test.getBlockEntity(inlet.east());
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 1000), FluidAction.EXECUTE);
        furnace.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL, 2));
        var port = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(inlet), Direction.EAST);
        test.assertTrue(port != null, "Inlet face must expose a fluid inlet");
        test.assertTrue(port.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), FluidAction.EXECUTE) == 0,
                "High furnace must reject water");
        test.runAfterDelay(15, () -> {
            test.assertTrue(furnace.data.get(0) == 0 && tank.port().getFluidInTank(0).getAmount() == 1000,
                    "Idle furnace must not pull from storage");
            furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, 1));
        });
        test.runAfterDelay(50, () -> pauseForMissingInput(test, furnace, SteelFurnace.IRON));
        test.runAfterDelay(90, () -> pauseForMissingInput(test, furnace, SteelFurnace.COAL));
        test.runAfterDelay(165, () -> {
            var output = furnace.inventory.getItem(SteelFurnace.OUTPUT);
            test.assertTrue(output.is(SteelGear.INGOT.get()) && output.getCount() == 1, "Produce one steel ingot");
            test.assertTrue(furnace.inventory.getItem(SteelFurnace.IRON).isEmpty()
                    && furnace.inventory.getItem(SteelFurnace.COAL).getCount() == 1, "Consume one iron and one coal");
            test.assertTrue(furnace.data.get(1) == 0 && tank.port().getFluidInTank(0).getAmount() == 1000 - SteelFurnace.FLUID_COST,
                    "Draw from tank and consume exactly one batch of liquid Pyrion");
            test.succeed();
        });
    }

    private static void pauseForMissingInput(GameTestHelper test, SteelFurnace furnace, int slot) {
        int work = furnace.data.get(0);
        test.assertTrue(work > 0 && furnace.working(), "Expected an active steel batch");
        var stack = furnace.inventory.removeItem(slot, 64);
        test.runAfterDelay(6, () -> {
            test.assertTrue(!furnace.working() && furnace.data.get(0) == work
                    && furnace.data.get(1) == SteelFurnace.FLUID_COST && furnace.inventory.getItem(SteelFurnace.OUTPUT).isEmpty(),
                    "Removing input " + slot + " changed the paused batch");
            furnace.inventory.setItem(slot, stack);
        });
    }

    @GameTest(template = "kiln_test")
    public static void craftAllSteelGear(GameTestHelper test) {
        expectRecipe(test, "pyrion_steel_helmet", SteelGear.INGOT.get(), 'I', "III", "ILI");
        expectRecipe(test, "pyrion_steel_chestplate", SteelGear.INGOT.get(), 'I', "ILI", "III", "III");
        expectRecipe(test, "pyrion_steel_leggings", SteelGear.INGOT.get(), 'I', "III", "ILI", "I I");
        expectRecipe(test, "pyrion_steel_boots", SteelGear.INGOT.get(), 'I', "I I", "ILI");
        expectRecipe(test, "pyrion_steel_sword", SteelGear.INGOT.get(), 'I', "I", "I", "S");
        expectRecipe(test, "pyrion_steel_pickaxe", SteelGear.INGOT.get(), 'I', "III", " S ");
        expectRecipe(test, "pyrion_steel_axe", SteelGear.INGOT.get(), 'I', "II", "IS");
        expectRecipe(test, "pyrion_steel_shovel", SteelGear.INGOT.get(), 'I', "I", "S");
        expectRecipe(test, "pyrion_steel_hoe", SteelGear.INGOT.get(), 'I', "II", " S");
        expectRecipe(test, "pyrion_steel_shield", SteelGear.INGOT.get(), 'I', "PIP", "IGI", " P ");
        expectRecipe(test, "pyrion_steel_spear", SteelGear.INGOT.get(), 'I', "  I", " I ", "S  ");
        expectRecipe(test, "pyrion_steel_bow", SteelGear.INGOT.get(), 'I', " I ", "S T", " I ");
        expectRecipe(test, "pyrion_steel_crossbow", SteelGear.INGOT.get(), 'I', "SIS", " H ", " IT");
        test.assertTrue(new ItemStack(SteelGear.PICKAXE.get()).getMaxDamage() == 650
                && SteelGear.PICKAXE.get().getTier().getSpeed() == 7.5f
                && DrivenTools.PICKAXE.get().getTier().getSpeed() == 8.5f, "Steel tool balance");
        test.assertTrue(new ItemStack(PyrionShield.STEEL.get()).getMaxDamage() == 600
                && new ItemStack(PyrionShield.DRIVEN.get()).getMaxDamage() == 896, "Shield durability");
        var armor = java.util.List.of(SteelGear.HELMET.get(), SteelGear.CHEST.get(), SteelGear.LEGS.get(), SteelGear.BOOTS.get());
        test.assertTrue(armor.stream().mapToInt(piece -> piece.getDefense()).sum() == 18
                && armor.stream().allMatch(piece -> SteelGear.isSteelArmor(piece) && piece.getToughness() == 0.75f
                    && new ItemStack(piece).getMaxDamage() == piece.getType().getDurability(20)
                    && piece.getMaterial().value().enchantmentValue() == 16), "Steel armor balance");
        var driven = java.util.List.of(SteelGear.DRIVEN_HELMET.get(), SteelGear.DRIVEN_CHEST.get(),
                SteelGear.DRIVEN_LEGS.get(), SteelGear.DRIVEN_BOOTS.get());
        test.assertTrue(driven.stream().mapToInt(piece -> piece.getDefense()).sum() == 20
                && driven.stream().allMatch(piece -> SteelGear.isSteelArmor(piece) && piece.getToughness() == 2
                    && new ItemStack(piece).getMaxDamage() == piece.getType().getDurability(28)), "Driven armor balance");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void firstSteelReading(GameTestHelper test) {
        var studied = new WorkshopGuide.Progress(0, 0L, "", "", true, java.util.List.of("glue"));
        var topics = GuideRoute.book(studied).getFirst().nodes().stream().map(GuideRoute.Node::key).toList();
        test.assertTrue(topics.contains("material/glue") && !topics.contains("tank") && !topics.contains("steel"),
                "Studying Lamplimb reveals the glue recipe before building the workshop");
        var ready = new WorkshopGuide.Progress(0, (long) FieldStudy.APPLICATION << (FieldStudy.ORE.ordinal() * 3),
                "", "", true, List.of());
        var book = new JournalRecipes(test.getLevel(), ready);
        var opening = GuideRoute.book(ready).getFirst().nodes();
        test.assertTrue(opening.stream().map(GuideRoute.Node::key).toList()
                        .equals(List.of("ore", "jade", "totem", "kiln", "steel", "crank")),
                "Crystal alone must reveal both furnaces, the crank and the optional totem");
        for (var node : opening) {
            test.assertFalse(book.opening(node.key()).isEmpty(), "Missing opening recipes for " + node.key());
        }
        var earlyResearch = new JournalRecipes(test.getLevel(), studied);
        var glue = earlyResearch.opening("material/glue");
        test.assertTrue(glue.size() == 2 && glue.getFirst().result().is(Pyrion.BREW_POT.get().asItem())
                && glue.getLast().result().is(WorkshopMaterials.GLUE.get()) && glue.getLast().result().getCount() == 2
                && earlyResearch.making(glue.getLast().result()).size() == 1, "Show the kettle and hand recipe for two glue");
        test.assertTrue(book.opening("study").size() == 2 && book.opening("hammer").size() == 4
                && book.opening("tank").size() == 3 && book.opening("kiln").size() == 3
                && book.opening("steel").size() == 3 && book.opening("crank").size() == 3
                && book.opening("crank").getFirst().result().is(Pyrion.SHAFT.get().asItem())
                && book.opening("crank").get(1).result().is(Pyrion.CRANK.get().asItem())
                && book.opening("crank").getLast().fluid() == 125, "First steel route missing a recipe");
        var completed = new WorkshopGuide.Progress(0, (long) FieldStudy.SAMPLE << (FieldStudy.STEEL.ordinal() * 3),
                "", "", true, ready.discoveries());
        var finished = GuideRoute.book(completed);
        test.assertTrue(finished.getFirst().nodes().getLast().key().equals("ingot")
                && finished.stream().noneMatch(section -> section.title().equals("forest")),
                "Picking up steel should finish the route without requiring an advancement");
        assertJournalLayout(test, finished);
        test.succeed();
    }

    // Build the seven-by-three footprint shown in the journal, looking south.
    @GameTest(template = "root_walk_test", timeoutTicks = 450)
    public static void firstSteelLayout(GameTestHelper test) {
        var level = test.getLevel();
        var kilnPos = test.absolutePos(new BlockPos(7, 2, 5));
        var furnacePos = kilnPos.west(3).north();
        var crank = furnacePos.west(2);
        var kilnState = Pyrion.CORE.get().defaultBlockState().setValue(KilnBlock.FACING, Direction.NORTH);
        var furnaceState = Pyrion.STEEL_FURNACE.get().defaultBlockState().setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(kilnPos, kilnState);
        Pyrion.CORE.get().setPlacedBy(level, kilnPos, kilnState, null, ItemStack.EMPTY);
        level.setBlockAndUpdate(furnacePos, furnaceState);
        Pyrion.STEEL_FURNACE.get().setPlacedBy(level, furnacePos, furnaceState, null, ItemStack.EMPTY);
        var kiln = (Kiln) level.getBlockEntity(kilnPos);
        var furnace = (SteelFurnace) level.getBlockEntity(furnacePos);
        test.assertTrue(kiln.directSide() == Direction.WEST, "Missing short pipe between facing ports");
        // A corner landing in a separate chunk cannot be borrowed from a rotated shell.
        for (var origin : java.util.List.of(kilnPos, furnacePos)) {
            var corner = SteelFurnaceBlock.location(origin, Direction.NORTH, 3);
            var intact = level.getBlockState(corner);
            level.setBlock(corner, intact.setValue(SteelFurnaceBlock.FACING, Direction.EAST), 2);
            test.assertTrue(kiln.directSide() == null, "Mismatched rear corner accepted fuel at " + origin);
            level.setBlock(corner, intact, 2);
            test.assertTrue(kiln.directSide() == Direction.WEST, "Rejoined furnaces did not reconnect");
        }
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get()));
        kiln.setItem(1, new ItemStack(Items.COAL));
        Runnable feed = () -> {
            furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT));
            furnace.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL));
        };
        feed.run();
        test.runAfterDelay(110, () -> DriveGameTest.crank(level, crank));
        test.runAfterDelay(130, () -> {
            int paused = furnace.data.get(0);
            test.assertTrue(paused > 0 && !furnace.working() && furnace.data.get(1) == 250
                    && kiln.isEmpty() && kiln.menuValue(2) == 0, "Expected one crystal batch and a stopped crank");
            test.runAfterDelay(10, () -> {
                test.assertTrue(furnace.data.get(0) == paused, "Releasing the crank lost progress");
                DriveGameTest.holdCrank(test, crank);
            });
        });
        test.runAfterDelay(270, () -> {
            var first = furnace.inventory.removeItem(SteelFurnace.OUTPUT, 64);
            test.assertTrue(first.is(SteelGear.INGOT.get()) && first.getCount() == 1
                    && furnace.inventory.isEmpty() && furnace.data.get(1) == 125, "Incorrect first ingot or remaining dose");
            feed.run();
        });
        test.runAfterDelay(400, () -> {
            var second = furnace.inventory.removeItem(SteelFurnace.OUTPUT, 64);
            test.assertTrue(second.is(SteelGear.INGOT.get()) && second.getCount() == 1
                    && furnace.inventory.isEmpty() && furnace.data.get(1) == 0 && kiln.isEmpty() && kiln.menuValue(2) == 0,
                    "The second ingot must use exactly the remaining half of one crystal");
            level.removeBlock(furnacePos, false);
            test.assertTrue(kiln.directSide() == null, "Short pipe survived removing the furnace");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 230)
    public static void switchSteelRecipe(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(7, 2, 5));
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnace) level.getBlockEntity(pos);
        var input = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.above(2), Direction.UP);
        var tray = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN);
        test.assertTrue(input != null && tray != null && input.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty()
                && !input.insertItem(1, new ItemStack(RegionalCraft.FLUX.get()), false).isEmpty()
                && input.insertItem(1, new ItemStack(Items.COAL), false).isEmpty(), "Ordinary steel feed mismatch");
        furnace.inlet().fill(new FluidStack(Pyrion.SOURCE.get(), 250), FluidAction.EXECUTE);
        DriveGameTest.holdCrank(test, pos.west(2));
        test.runAfterDelay(35, () -> {
            test.assertTrue(furnace.data.get(0) > 0, "Ordinary steel never started");
            furnace.inventory.clearContent();
            test.assertTrue(input.insertItem(1, new ItemStack(RegionalCraft.FLUX.get()), false).isEmpty()
                    && !input.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty()
                    && input.insertItem(0, new ItemStack(SteelGear.INGOT.get()), false).isEmpty(), "Red steel feed mismatch");
            furnace.inventory.setItem(SteelFurnace.OUTPUT, new ItemStack(SteelGear.INGOT.get()));
        });
        test.runAfterDelay(45, () -> {
            test.assertTrue(furnace.data.get(0) == 0 && furnace.data.get(1) == 250 && furnace.data.get(2) == 2
                    && tray.extractItem(2, 64, false).is(SteelGear.INGOT.get()), "Recipe switch reused work or overwrote steel");
        });
        test.runAfterDelay(95, () -> {
            var registries = level.registryAccess();
            furnace.loadWithComponents(furnace.saveWithoutMetadata(registries), registries);
        });
        test.runAfterDelay(175, () -> {
            test.assertTrue(furnace.hasFinishedIngot() && furnace.redOutput(), "Missing red steel on tray after reload");
            var red = tray.extractItem(2, 64, false);
            test.assertTrue(red.is(RegionalCraft.STEEL.get()) && red.getCount() == 1 && furnace.inventory.isEmpty()
                    && furnace.data.get(1) == 125 && !furnace.hasFinishedIngot(), "Wrong red steel output or dose");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void guideContainsChapters(GameTestHelper test) {
        var routes = GuideRoute.routes();
        var keys = java.util.List.of("ore", "lantern", "compass", "stock", "hammer", "kiln", "ports", "tank", "steel", "gear", "enricher", "assembly",
                "automation", "supply", "trouble", "horizontal", "tower", "gate", "walk", "gather", "understory", "wildlife", "cache",
                "forest_spar", "driftfruit", "drift_shore", "cave_lamp", "canopy", "undergrove", "grotto",
                "bench", "parts", "drive", "upgrade",
                "create_drive", "create_pump", "create_arm", "home", "tools", "wave",
                "prepare", "stag", "bearing", "golem", "armor", "refill", "flask", "outfitting", "parry", "recoil");
        for (int i = 0; i < keys.size(); i++) {
            int index = i < 17 ? 0 : i < 30 ? 1 : i < 40 ? 2 : 3;
            var route = routes.get(index);
            String chapter = keys.get(i);
            test.assertTrue(route.nodes().stream().anyMatch(node -> node.key().equals(chapter)
                    && !new ItemStack(node.icon()).isEmpty()), "Missing illustrated guide node " + chapter);
        }
        var fresh = new WorkshopGuide.Progress(0, 0L, "", "", true, java.util.List.of());
        var opening = GuideRoute.book(fresh);
        test.assertTrue(opening.size() == 1 && !GuideRoute.knowsSmelting(fresh)
                && opening.getFirst().nodes().stream().map(GuideRoute.Node::key).toList()
                .equals(java.util.List.of("ore", "jade")), "Opening reveals future topics");
        assertJournalLayout(test, opening);
        var discoveries = new ArrayList<>(List.of("woods", "glue", "thread"));
        for (var essence : Alchemy.ESSENCES) discoveries.add(essence.key());
        var complete = new WorkshopGuide.Progress(0, -1L, "", "", true, discoveries);
        assertJournalLayout(test, GuideRoute.book(complete));
        var sections = GuideRoute.archive(fresh);
        var desk = sections.stream().filter(section -> section.title().equals("desk")).findFirst().orElseThrow();
        test.assertTrue(desk.notebook() && desk.nodes().getFirst().key().equals("material/glue"),
                "Research must open on the illustrated first batch");
        var topics = sections.stream().flatMap(section -> section.nodes().stream()).toList();
        var book = new JournalRecipes(test.getLevel(), sections);
        test.assertTrue(book.chapter("kettle").size() == 4, "Missing mechanical pot instructions");
        var locked = new JournalRecipes(test.getLevel(), fresh);
        for (var study : FieldStudy.ALL) {
            var notes = topics.stream().filter(node -> node.study() == study).toList();
            test.assertTrue(notes.size() == 1, "Expected one journal entry for " + study);
            if (study.tabletop()) test.assertFalse(book.pagesFor(notes.getFirst()).isEmpty(), "Missing recipes for " + study);
            if (study.infusion != null) {
                var region = study.infusion;
                var pages = book.pagesFor(notes.getFirst());
                var sample = region.essence().vial.get();
                test.assertTrue(study.illustration(1).is(sample) && pages.getFirst().result().is(sample)
                        && pages.getFirst().layout() == JournalRecipes.Layout.EXTRACT
                        && pages.stream().anyMatch(page -> page.result().is(region.module.get())
                                && page.cells().getFirst().ingredient().test(new ItemStack(sample))),
                        "Regional study must lead from extract to core for " + study);
                test.assertTrue(locked.making(new ItemStack(sample)).isEmpty()
                        && locked.making(new ItemStack(region.module.get())).isEmpty(),
                        "Fresh journal revealed an unlearned reaction for " + study);
            }
            test.assertTrue(keys.contains(study.reference), "Missing chapter for " + study);
            for (int i = 0; i < 3; i++) test.assertFalse(study.illustration(i).isEmpty(), "Missing specimen for " + study);
        }
        for (var essence : Alchemy.ESSENCES) {
            var notes = topics.stream().filter(node -> node.essence() == essence).toList();
            test.assertTrue(notes.size() == 1, "Expected one alchemy entry for " + essence);
            var pages = book.pagesFor(notes.getFirst());
            long variants = essence.first != null ? 1 : Alchemy.recipes().sources.stream()
                    .filter(source -> source.essence() == essence).count();
            for (var pot : java.util.List.of(Pyrion.BREW_POT.get(), Pyrion.MECHANICAL_POT.get())) {
                long matches = pages.stream().filter(page -> page.result().is(essence.vial.get())
                        && page.station().is(pot.asItem())).count();
                test.assertTrue(matches == variants && matches > 0, "Wrong page count for " + essence + " at " + pot);
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void journalUsesWorkshopRecipes(GameTestHelper test) {
        var book = new JournalRecipes(test.getLevel(), GuideRoute.routes());
        var start = book.chapter("ore");
        test.assertTrue(start.size() == (Pyrion.withCreate() ? 6 : 4)
                && start.stream().limit(2).allMatch(page -> page.layout() == JournalRecipes.Layout.COOK
                && page.result().is(Pyrion.CRYSTAL.get())), "Base ore recipes must lead to crystals");
        var hand = start.get(2);
        test.assertTrue(hand.layout() == JournalRecipes.Layout.HAMMER && hand.station().is(Pyrion.ANVIL.get().asItem())
                && start.get(3).station().is(Items.CAULDRON) && book.chapter("hammer").contains(hand)
                && !book.making(start.get(3).station()).isEmpty(), "Missing hand processing stations");
        for (int i = 2; i < start.size(); i += 2) {
            var crush = start.get(i);
            var wash = start.get(i + 1);
            test.assertTrue((i == 2 || crush.layout() == JournalRecipes.Layout.CRUSH) && wash.layout() == JournalRecipes.Layout.WASH
                    && !crush.station().isEmpty() && !wash.station().isEmpty() && crush.result().is(Pyrion.CRUSHED.get())
                    && crush.cells().getFirst().ingredient().test(new ItemStack(Pyrion.RAW.get()))
                    && wash.cells().getFirst().ingredient().test(crush.result())
                    && book.making(crush.result()).contains(crush)
                    && wash.result().is(Pyrion.CRYSTAL.get()) && wash.result().getCount() == 1
                    && wash.note().getString().endsWith("25% +1"), "Missing ore processing link or wash bonus");
        }
        test.assertTrue(book.chapter("steel").stream().anyMatch(page -> page.result().is(SteelGear.INGOT.get())
                && page.fluid() == SteelFurnace.FLUID_COST), "Missing steel recipe or incorrect fluid cost");
        var tools = book.chapter("tools");
        for (var material : List.of(RegionalCraft.POWDER.get(), RegionalCraft.FLUX.get(), RegionalCraft.STEEL.get())) {
            test.assertTrue(tools.stream().anyMatch(page -> page.result().is(material)),
                    "Missing reinforcement step for " + material);
        }
        for (var gem : RegionalCraft.Gem.values()) {
            var stone = new ItemStack(gem.item.get());
            test.assertTrue(book.chapter("curios").stream().anyMatch(page -> page.cells().stream()
                    .anyMatch(cell -> cell.ingredient().test(stone))), "Missing jewelry for " + gem);
        }
        var kiln = book.chapter("kiln").getFirst();
        test.assertTrue(kiln.cells().size() == 9 && kiln.cells().get(4).ingredient().test(new ItemStack(Items.FURNACE))
                && kiln.cells().get(7).ingredient().test(new ItemStack(Items.COPPER_INGOT)),
                "Kiln recipe diagram lost its shape");
        var furnace = book.chapter("steel").getFirst();
        test.assertTrue(furnace.cells().get(4).ingredient().test(new ItemStack(Items.BLAST_FURNACE))
                && furnace.cells().get(1).ingredient().test(new ItemStack(Items.IRON_INGOT))
                && furnace.cells().get(3).ingredient().test(new ItemStack(Pyrion.CRYSTAL.get())),
                "Blast furnace should use iron above and a crystal to the left");
        test.assertTrue(book.making(new ItemStack(Pyrion.IRON_PLATE.get())).getFirst().layout() == JournalRecipes.Layout.HAMMER,
                "Iron plate must lead back to the anvil");
        var armor = book.chapter("armor");
        test.assertTrue(armor.size() == 4, "Missing armor examples");
        for (var page : armor) {
            var cells = page.cells();
            test.assertTrue(page.layout() == JournalRecipes.Layout.EQUIP && cells.size() == 10
                    && cells.get(5).ingredient().test(new ItemStack(Pyrion.GOLEM_CORE.get()))
                    && cells.get(4).count() == 1 && cells.get(6).count() == 1
                    && cells.get(4).ingredient().test(new ItemStack(Pyrion.STEEL_PLATE.get()))
                    && cells.get(6).ingredient().test(new ItemStack(Pyrion.STEEL_PLATE.get())),
                    "Assembly diagram must show the separate base and split plates");
        }
        var drive = book.chapter("drive").getFirst();
        test.assertTrue(drive.layout() == JournalRecipes.Layout.FORGE && drive.cells().getFirst().count() == 4
                && drive.result().is(Pyrion.DRIVE_CORE.get()), "Forging stack count lost");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void journalFromOreToForest(GameTestHelper test) {
        var gardener = test.makeMockPlayer(GameType.SURVIVAL);
        FieldJournal.receive(gardener, new ItemStack(WorkshopTrees.JADEVEIN.sapling.get()));
        var sapling = guideProgress(gardener);
        test.assertTrue(!sapling.discoveries().contains("jade") && GuideRoute.book(sapling).getFirst().nodes().size() == 2,
                "A Lamplimb sapling alone should not open the workshop");
        for (var timber : List.of(WorkshopTrees.JADEVEIN.log.get(), WorkshopTrees.JADEVEIN.planks.get())) {
            var builder = test.makeMockPlayer(GameType.SURVIVAL);
            FieldJournal.receive(builder, new ItemStack(timber));
            var wood = guideProgress(builder);
            var route = new JournalChapters(GuideRoute.book(wood));
            var frame = route.article("frame");
            test.assertTrue(wood.discoveries().contains("jade") && frame != null
                    && route.chapter(frame) == JournalChapters.BASICS && route.article("study") == null
                    && "frame".equals(JournalOpening.from(wood).next("jade"))
                    && new JournalRecipes(test.getLevel(), wood).opening(route.id(frame)).stream()
                            .anyMatch(page -> page.result().is(Pyrion.FRAME.get().asItem())),
                    "Timber should link to the frame recipe before research " + timber);
        }

        var player = test.makeMockPlayer(GameType.SURVIVAL);
        FieldJournal.observe(player, FieldStudy.ORE);
        var seen = guideProgress(player);
        test.assertFalse(GuideRoute.knowsSmelting(seen), "A sighting should not explain how to smelt ore");
        FieldJournal.receive(player, new ItemStack(Pyrion.RAW.get()));
        var raw = guideProgress(player);
        test.assertTrue(GuideRoute.knowsSmelting(raw) && GuideRoute.book(raw).equals(GuideRoute.book(seen))
                && GuideRoute.book(raw).getFirst().nodes().size() == 2,
                "Raw ore should only add smelting to the existing ore page");
        FieldJournal.receive(player, new ItemStack(Pyrion.CRYSTAL.get()));
        var crystal = GuideRoute.book(guideProgress(player));
        var chapters = new JournalChapters(crystal);
        test.assertTrue(chapters.chapter(chapters.article("totem")) == JournalChapters.BASICS
                && chapters.entries(JournalChapters.EXPLORATION).isEmpty()
                && "totem".equals(JournalOpening.from(guideProgress(player)).lead(JournalChapters.EXPLORATION, chapters)),
                "A crystal hints at exploration from Basics without opening the forest");
        FieldJournal.receive(player, new ItemStack(WorkshopTrees.JADEVEIN.log.get()));
        checkSuggestion(test, player, "kiln");
        FieldJournal.receive(player, new ItemStack(Pyrion.FRAME.get()));
        checkSuggestion(test, player, "kiln");
        FieldJournal.studySample(player, new ItemStack(Pyrion.CRUCIBLE.get()), new ItemStack(WorkshopTrees.JADEVEIN.log.get()));
        checkSuggestion(test, player, "kiln");
        test.assertTrue(crystal.size() == 1 && crystal.getFirst().nodes().stream().map(GuideRoute.Node::key).toList()
                .equals(List.of("ore", "jade", "totem", "kiln", "steel", "crank")), "Crystal should reveal the totem before the gate");

        var traveler = test.makeMockPlayer(GameType.SURVIVAL);
        FieldJournal.receive(traveler, new ItemStack(Pyrion.TOTEM.get()));
        var totem = guideProgress(traveler);
        var gate = GuideRoute.book(totem);
        var unlocked = new JournalChapters(gate);
        test.assertTrue(unlocked.chapter(unlocked.article(JournalOpening.from(totem).next("totem"))) == JournalChapters.EXPLORATION,
                "The totem should lead straight to the gate in Exploration");
        test.assertTrue(GuideRoute.knowsSmelting(totem) && gate.size() == 2 && gate.getLast().title().equals("forest")
                && gate.getLast().nodes().stream().map(GuideRoute.Node::key).toList().equals(java.util.List.of("gate")),
                "A totem obtained directly should unlock only the gate in the forest chapter");
        var arrival = new WorkshopGuide.Progress(0, 0L, "", "", true, java.util.List.of("woods"));
        var forest = GuideRoute.book(arrival);
        test.assertTrue(GuideRoute.knowsSmelting(arrival) && forest.size() == 2 && forest.getLast().title().equals("forest")
                && forest.getLast().nodes().stream().map(GuideRoute.Node::key).toList().equals(java.util.List.of(
                        "gate", "trail_home", "trail_trees", "trail_stone", "trail_ruins", "trail_beyond",
                        "trail_elan", "trail_sova", "trail_canyon", "trail_lossa")),
                "First arrival should include regional directions independently of steelmaking");
        assertJournalLayout(test, forest);
        FieldJournal.receive(traveler, new ItemStack(Pyrion.TIDE_PEARL.get()));
        var coastal = guideProgress(traveler);
        var dive = GuideRoute.book(coastal);
        var atlas = new JournalChapters(dive);
        var seals = atlas.article("lossa");
        test.assertTrue(seals != null && atlas.chapter(seals) == JournalChapters.EXPLORATION
                && atlas.article(FieldStudy.TIDE.article()) != null && "lossa".equals(FieldStudy.TIDE.nextArticle(coastal.journal()))
                && atlas.article("stag") == null, "Tide pearl should point to the seals without revealing woodland trials");
        assertJournalLayout(test, dive);
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void journalAfterWorkshopReturn(GameTestHelper test) {
        var p = test.makeMockPlayer(GameType.SURVIVAL);
        for (String key : List.of("woods", "lossa", "seal_guard", "seal_eel", "seal_duet",
                "glue", "made_glue", "steel_gear", "study", "bench")) FieldJournal.remember(p, key);
        for (var item : List.of(Pyrion.TIDE_CONCH.get(), Pyrion.HUB.get(), SteelGear.INGOT.get())) {
            FieldJournal.receive(p, new ItemStack(item));
        }
        // Root, stag and golem were earned. Item results may arrive before their advancements.
        var back = new WorkshopGuide.Progress(322, FieldJournal.snapshot(p), "", "", true, FieldJournal.discoveries(p));
        var book = new JournalChapters(GuideRoute.book(back));
        var leads = new JournalIndex(back, book).leads();
        test.assertTrue(book.article("bearing") != null && back.discoveries().containsAll(List.of("sail_hub", "tide_conch"))
                && leads.stream().noneMatch(l -> l.id().equals("bearing") || l.hint().equals("conch"))
                && leads.stream().anyMatch(l -> l.id().equals("armor")),
                "After crafting, retain the articles and recommend the remaining equipment " + leads);
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void journalIndexOnlyOpensDiscoveredSubjects(GameTestHelper test) {
        var fresh = guideProgress(test.makeMockPlayer(GameType.SURVIVAL));
        var start = new JournalChapters(GuideRoute.book(fresh));
        var index = new JournalIndex(fresh, start);
        test.assertTrue(index.search(" ").stream().map(start::id).toList().equals(List.of("ore", "jade"))
                && index.leads().stream().map(JournalIndex.Lead::id).toList().equals(List.of("ore", "jade")),
                "The first two leads must be available without spoilers");
        var progress = new WorkshopGuide.Progress(0, 0, "", "1, 2, 3", true, List.of("woods", "lossa", "seal_guard"));
        var routes = GuideRoute.book(progress);
        assertJournalLayout(test, routes);
        var coast = new JournalChapters(routes);
        var dive = new JournalIndex(progress, coast);
        dive.includeRecipes(new JournalRecipes(test.getLevel(), progress), JournalOpening.from(progress));
        test.assertTrue(dive.leads().stream().map(JournalIndex.Lead::id).toList()
                .equals(List.of("seal_eel", "trail_home", "trail_elan")) && coast.article("stag") == null
                && coast.article("seal_guard") != null, "Seals recommended twice or unrelated trials revealed");
        for (var entry : dive.search("")) {
            test.assertTrue(dive.search(coast.node(entry).title().getString()).contains(entry),
                    "Visible subject missing from index " + coast.id(entry));
        }
        var complete = new WorkshopGuide.Progress(0, 0, "", "", true,
                List.of("woods", "lossa", "seal_eel", "seal_duet", "seal_guard"));
        var home = new JournalIndex(complete, new JournalChapters(GuideRoute.book(complete)));
        test.assertTrue(home.leads().getFirst().hint().equals("conch"), "Missing post-trial forge lead");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void journalFirstSmeltAndReturn(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var fresh = guideProgress(player);
        test.assertTrue(new JournalChapters(GuideRoute.book(fresh)).entries(0).size() == 2,
                "The first spread must offer just wood and ore");
        FieldJournal.receive(player, new ItemStack(WorkshopTrees.JADEVEIN.log.get()));
        checkSuggestion(test, player, "ore");
        FieldJournal.receive(player, new ItemStack(Pyrion.FRAME.get()));
        checkSuggestion(test, player, "ore");
        FieldJournal.receive(player, new ItemStack(Pyrion.RESEARCH_TABLE.get()));
        var desk = JournalOpening.from(guideProgress(player));
        test.assertTrue(desk.recipe("study") == 0 && "study".equals(desk.hint("study")),
                "An unstudied log needs only the built-in quill");
        FieldJournal.receive(player, new ItemStack(Pyrion.CRUCIBLE.get()));
        FieldJournal.studySample(player, new ItemStack(Pyrion.CRUCIBLE.get()), new ItemStack(WorkshopTrees.JADEVEIN.log.get()));
        checkSuggestion(test, player, "ore");
        var researched = JournalOpening.from(guideProgress(player));
        test.assertTrue(!desk.sameRoute(researched) && "ore".equals(researched.next("study")),
                "Research before mining must lead back to the missing crystal");
        FieldJournal.receive(player, new ItemStack(Pyrion.RAW.get()));
        var mined = JournalOpening.from(guideProgress(player));
        test.assertTrue(!mined.sameRoute(researched) && mined.hint("ore").equals("smelting"),
                "The same ore article must show the new furnace instruction");
        FieldJournal.receive(player, new ItemStack(Pyrion.CRYSTAL.get()));
        checkSuggestion(test, player, "kiln");
        FieldJournal.receive(player, new ItemStack(Pyrion.BREW_POT.get()));
        test.assertTrue(JournalOpening.from(guideProgress(player)).recipe("material/glue") == 1,
                "A ready kettle must show the glue recipe");
        FieldJournal.receive(player, new ItemStack(WorkshopMaterials.GLUE.get()));
        checkSuggestion(test, player, "kiln");
        FieldJournal.receive(player, new ItemStack(Pyrion.CORE.get()));
        checkSuggestion(test, player, "steel");
        FieldJournal.receive(player, new ItemStack(Pyrion.STEEL_FURNACE.get()));
        checkSuggestion(test, player, "crank");
        FieldJournal.receive(player, new ItemStack(Pyrion.SHAFT.get()));
        test.assertTrue(JournalOpening.from(guideProgress(player)).recipe("crank") == 1, "Show crank after shaft");
        FieldJournal.receive(player, new ItemStack(Pyrion.CRANK.get()));
        checkSuggestion(test, player, "steel");
        FieldJournal.receive(player, new ItemStack(SteelGear.INGOT.get()));
        checkSuggestion(test, player, "ingot");
        var earlyBook = new JournalChapters(GuideRoute.book(guideProgress(player)));
        test.assertTrue(earlyBook.chapter(earlyBook.article("material/glue")) == JournalChapters.ALCHEMY,
                "Early research must remain available after the first ingot");

        var smith = test.makeMockPlayer(GameType.SURVIVAL);
        FieldJournal.receive(smith, new ItemStack(Pyrion.CRYSTAL.get()));
        checkSuggestion(test, smith, "kiln");
        FieldJournal.receive(smith, new ItemStack(SteelGear.INGOT.get()));
        checkSuggestion(test, smith, "study");

        var history = new JournalNavigation();
        var map = new JournalNavigation.Bookmark("beginning", "material/glue", null, 0, 0, 0, -46, 1, false, JournalChapters.ALCHEMY);
        var recipe = new JournalNavigation.Bookmark("beginning", "tank", null, 1, 12, 32, 0, 0, true, JournalChapters.MECHANICS);
        var plate = new JournalNavigation.Bookmark("beginning", "tank", Pyrion.COPPER_PLATE.get(), 0, 0, 0, 0, 0, true, JournalChapters.MECHANICS);
        history.visit(map, recipe);
        history.visit(recipe, plate);
        test.assertTrue(recipe.equals(history.back()) && map.equals(history.back()) && history.back() == null,
                "Restore the recipe tab and scroll offsets first, then the original atlas position");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void journalBeyondTheForest(GameTestHelper test) {
        var traveler = test.makeMockPlayer(GameType.SURVIVAL);
        FieldJournal.remember(traveler, "woods");
        var arrival = new JournalChapters(GuideRoute.book(guideProgress(traveler)));
        var bearings = arrival.article("trail_beyond");
        test.assertTrue(bearings != null && arrival.chapter(bearings) == JournalChapters.EXPLORATION
                && arrival.article("lossa") == null && WorkshopKnowledge.known(traveler).isEmpty(),
                "Show directions on arrival without unlocking trials or research");
        for (var study : List.of(FieldStudy.DRIFT, FieldStudy.RIME, FieldStudy.CINDER)) {
            test.assertTrue(arrival.article(study.article()) == null, "Directions granted study " + study);
        }
        FieldJournal.receive(traveler, new ItemStack(WorkshopTrees.BANNERFIG.log.get()));
        var atlas = new JournalChapters(GuideRoute.book(guideProgress(traveler)));
        var clue = atlas.article("trail_beyond");
        test.assertTrue(clue != null && atlas.chapter(clue) == JournalChapters.EXPLORATION
                && atlas.article("lossa") == null && WorkshopKnowledge.known(traveler).isEmpty(),
                "A forest find should give bearings without unlocking recipes or seals");
        assertJournalLayout(test, GuideRoute.book(guideProgress(traveler)));
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void journalRegionalResearch(GameTestHelper test) {
        for (var study : List.of(FieldStudy.ECHO, FieldStudy.TIDE, FieldStudy.DRIFT, FieldStudy.RIME, FieldStudy.CINDER)) {
            // Start each trip separately so a prior discovery cannot mask a missing unlock.
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            FieldJournal.remember(player, "woods");
            var region = study.infusion;
            var sample = new ItemStack(region.sample.get());
            var key = region.essence().key();
            var extract = new ItemStack(region.essence().vial.get());
            var core = new ItemStack(region.module.get());
            FieldJournal.receive(player, sample);
            var field = guideProgress(player);
            var guide = new JournalChapters(GuideRoute.book(field));
            var locked = new JournalRecipes(test.getLevel(), field);
            test.assertTrue(guide.article("trail_beyond") != null && guide.article(study.article()) != null
                    && locked.making(extract).isEmpty() && locked.making(core).isEmpty()
                    && guide.article("sample/" + key) == null && !WorkshopKnowledge.known(player).contains(key),
                    "Finding " + sample + " should give a lead, not the recipe");
            test.assertTrue(WorkshopKnowledge.study(player, new ItemStack(Pyrion.CRUCIBLE.get()), sample),
                    "Research failed for " + sample);
            var learned = guideProgress(player);
            var book = new JournalChapters(GuideRoute.book(learned));
            var recipes = new JournalRecipes(test.getLevel(), learned);
            var pages = recipes.pagesFor(book.node(book.article(study.article())));
            test.assertTrue(WorkshopKnowledge.known(player).contains(key) && book.article("sample/" + key) != null
                    && pages.stream().anyMatch(p -> p.result().is(extract.getItem())), "Missing extract for " + key);
            test.assertTrue(pages.stream().anyMatch(p -> p.result().is(core.getItem())), "Missing core for " + key);
            var novice = new WorkshopGuide.Progress(0, learned.journal(), "", "", true, List.of(key));
            test.assertTrue(new JournalRecipes(test.getLevel(), novice).making(core).isEmpty(),
                    "Research alone must not reveal powered recipes before steel or exploration");
            FieldJournal.receive(player, core);
            var result = guideProgress(player);
            test.assertTrue((study.evidence(result.journal()) & FieldStudy.APPLICATION) != 0
                    && new JournalChapters(GuideRoute.book(result)).article("outfitting") != null,
                    "Missing equipment instructions for " + key);
            assertJournalLayout(test, GuideRoute.book(result));
        }
        test.succeed();
    }

    private static void checkSuggestion(GameTestHelper test, Player player, String expected) {
        var progress = guideProgress(player);
        var routes = GuideRoute.book(progress);
        var guide = JournalOpening.from(progress);
        var book = new JournalChapters(routes);
        var target = book.article(expected);
        int subject = switch (expected) {
            case "ore", "frame", "jade" -> JournalChapters.BASICS;
            case "study", "material/glue" -> JournalChapters.ALCHEMY;
            default -> JournalChapters.MECHANICS;
        };
        test.assertTrue(guide.focus().equals(expected) && target != null && book.chapter(target) == subject,
                "Expected " + expected + " in chapter " + subject + ", got " + guide.focus());
        for (int i = 0; i <= JournalChapters.MECHANICS; i++) {
            String lead = guide.lead(i, book);
            test.assertTrue(lead == null ? !book.entries(i).isEmpty() : book.article(lead) != null,
                    "Missing cross-chapter destination " + lead + " from " + i);
        }
        if (expected.equals("study")) {
            test.assertTrue(guide.next("frame").equals("study") && guide.lead(0, book).equals("study"),
                    "The first ingot should introduce research under Alchemy");
        }
        if (book.article("steel") != null) {
            var furnace = book.article("steel");
            var machines = book.entries(JournalChapters.MECHANICS);
            test.assertTrue(machines.get(furnace.parent()).equals(book.article("kiln"))
                    && machines.get(furnace.secondParent()).equals(book.article("crank")), "The furnace uses the kiln and crank");
        }
        assertJournalLayout(test, routes);
    }

    @GameTest(template = "kiln_test")
    public static void journalGearRoute(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        FieldJournal.receive(player, new ItemStack(SteelGear.INGOT.get()));
        var initial = guideProgress(player);
        var first = new JournalChapters(GuideRoute.book(initial));
        test.assertTrue(first.entries(JournalChapters.MECHANICS).size() == 4
                && first.article("gear") == null && first.article("create_arm") == null
                && "study".equals(JournalOpening.from(initial).next("ingot")), "First ingot opened the workshop catalog");

        WorkshopKnowledge.learn(player, "glue");
        var glue = guideProgress(player);
        var routes = GuideRoute.book(glue);
        assertJournalLayout(test, routes);
        var chapters = new JournalChapters(routes);
        var page = chapters.article(JournalOpening.from(glue).next("ingot"));
        test.assertTrue(page != null && chapters.id(page).equals("material/thread") && chapters.article("gear") == null,
                "The grip needs a Windeye clue before it can be made");
        var thread = new ItemStack(WorkshopMaterials.THREAD.get());
        var leather = new ItemStack(AlchemyMaterials.LEATHER.get());
        var locked = new JournalRecipes(test.getLevel(), glue);
        test.assertTrue(locked.making(thread).isEmpty() && locked.making(leather).isEmpty(),
                "The clue revealed an unlearned recipe");
        WorkshopKnowledge.study(player, new ItemStack(Pyrion.CRUCIBLE.get()), new ItemStack(WorkshopTrees.REDHEART.log.get()));
        var learned = guideProgress(player);
        var catalog = new JournalRecipes(test.getLevel(), learned);
        test.assertTrue(!catalog.making(thread).isEmpty() && !catalog.making(leather).isEmpty()
                && "gear".equals(JournalOpening.from(learned).next("material/thread")), "Windeye study lost a recipe");
        FieldJournal.receive(player, thread);
        var ready = guideProgress(player);
        var gear = new JournalChapters(GuideRoute.book(ready));
        test.assertTrue("gear".equals(JournalOpening.from(ready).lead(JournalChapters.MECHANICS, gear))
                && catalog.pagesFor(gear.node(gear.article("gear"))).getFirst().result().is(WorkshopTrees.GRIP.get()),
                "Windwoven thread should lead back to the grip");
        FieldJournal.receive(player, new ItemStack(Pyrion.FORGING_TABLE.get()));
        var forging = GuideRoute.book(guideProgress(player));
        assertJournalLayout(test, forging);
        var iron = new JournalChapters(forging);
        for (String id : List.of("create_arm", "create_drive", "create_pump")) {
            test.assertTrue((iron.article(id) != null) == Pyrion.withCreate(), "Incorrect integration page " + id);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void journalConsultationTargets(GameTestHelper test) {
        for (var study : List.of(FieldStudy.APPARITION, FieldStudy.RESONANCE, FieldStudy.ALCHEMY)) {
            var request = new WorkshopGuide.Progress(0, 0L, study.article(), "", true, List.of("study"));
            var book = new JournalChapters(GuideRoute.book(request));
            var target = book.article(request.page());
            test.assertTrue(target != null && book.node(target).study() == study, "Desk opened the wrong article for " + study);
        }
        var pending = new WorkshopGuide.Progress(0, 0L, "", "", true, List.of("pending/guide"));
        var index = new JournalChapters(GuideRoute.book(pending));
        test.assertTrue(index.article("sample/guide") != null && index.article("sample/light") == null
                && new JournalRecipes(test.getLevel(), pending).making(new ItemStack(Alchemy.Essence.GUIDE.vial.get())).isEmpty(),
                "Pending notes should show the clue without granting the recipe");
        test.succeed();
    }

    private static void assertJournalLayout(GameTestHelper test, List<GuideRoute> routes) {
        record Cell(int column, int row) {}
        var chapters = new JournalChapters(routes);
        var unique = new HashSet<String>();
        for (int chapter = 0; chapter <= JournalChapters.MECHANICS; chapter++) {
            var entries = chapters.entries(chapter);
            var occupied = new HashSet<Cell>();
            for (int i = 0; i < entries.size(); i++) {
                var entry = entries.get(i);
                var node = routes.get(entry.route()).nodes().get(entry.index());
                String id = chapters.id(entry);
                test.assertTrue(unique.add(id) && chapters.article(id).equals(entry) && chapters.chapter(entry) == chapter,
                        "Duplicated or unreachable article " + id);
                var cell = new Cell(entry.column(), entry.row());
                test.assertTrue(occupied.add(cell), "Overlapping page " + node.key() + " in chapter " + chapter + " at " + cell);
                test.assertTrue(entry.secondParent() >= -1 && entry.secondParent() < entries.size() && entry.secondParent() != i,
                        "Invalid second parent for " + node.key());
                test.assertTrue(entry.parent() >= -1 && entry.parent() < entries.size() && entry.parent() != i,
                        "Invalid parent " + entry.parent() + " for " + node.key() + " in chapter " + chapter);
            }
        }
    }

    private static WorkshopGuide.Progress guideProgress(Player player) {
        return new WorkshopGuide.Progress(0, FieldJournal.snapshot(player), "", "", true, FieldJournal.discoveries(player));
    }

    @GameTest(template = "kiln_test")
    public static void journalKeepsIndependentEvidence(GameTestHelper test) {
        var first = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var second = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        FieldJournal.receive(first, new ItemStack(Pyrion.CRYSTAL.get()));
        test.assertTrue(FieldStudy.ORE.evidence(FieldJournal.snapshot(first)) == FieldStudy.APPLICATION,
                "A finished item should allow inference without claiming an observation or a sample");
        FieldJournal.observe(first, FieldStudy.at(Pyrion.RICH.get().defaultBlockState()));
        first.getInventory().add(new ItemStack(Pyrion.RAW.get()));
        FieldJournal.reviewInventory(first);
        var fitted = GearModule.with(new ItemStack(SteelGear.DRIVEN_CHEST.get()), new ItemStack(InlayCore.AMPLIFY.get()));
        FieldJournal.receive(first, fitted);
        long saved = FieldJournal.snapshot(first);
        test.assertTrue(FieldStudy.ORE.evidence(saved) == 7 && FieldStudy.MODULE.evidence(saved) == FieldStudy.APPLICATION
                && FieldJournal.latest(first) == FieldStudy.MODULE && FieldJournal.snapshot(second) == 0,
                "Independent journal and last study, including the highest bit");
        var key = net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG;
        second.getPersistentData().put(key, first.getPersistentData().getCompound(key).copy());
        test.assertTrue(FieldJournal.snapshot(second) == saved, "Discovery archive must survive respawn");
        var packet = new WorkshopGuide.Progress(1025, saved, "sample/guide", "0, 76, -3", true,
                java.util.List.of("light", "light/minecraft:glow_berries"));
        var buffer = io.netty.buffer.Unpooled.buffer();
        try {
            WorkshopGuide.Progress.CODEC.encode(buffer, packet);
            test.assertTrue(WorkshopGuide.Progress.CODEC.decode(buffer).equals(packet), "Progress packet lost data");
        } finally {
            buffer.release();
        }
        test.succeed();
    }

    private static void expectRecipe(GameTestHelper test, String result, Item material, char symbol, String... rows) {
        var stacks = new ArrayList<ItemStack>();
        for (String row : rows) {
            for (char cell : row.toCharArray()) {
                if (cell == symbol) stacks.add(new ItemStack(material));
                else if (cell == 'S') stacks.add(new ItemStack(WorkshopTrees.GRIP.get()));
                else if (cell == 'P') stacks.add(new ItemStack(WorkshopTrees.REDHEART.planks.get()));
                else if (cell == 'T') stacks.add(new ItemStack(WorkshopMaterials.THREAD.get()));
                else if (cell == 'G') stacks.add(new ItemStack(WorkshopMaterials.GLUE.get()));
                else if (cell == 'L') stacks.add(new ItemStack(AlchemyMaterials.LEATHER.get()));
                else if (cell == 'H') stacks.add(new ItemStack(Items.TRIPWIRE_HOOK));
                else stacks.add(ItemStack.EMPTY);
            }
        }
        var input = CraftingInput.of(rows[0].length(), rows.length, stacks);
        var level = test.getLevel();
        var match = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        test.assertTrue(match.isPresent() && match.get().value().assemble(input, level.registryAccess())
                .is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Pyrion.id(result))), "Crafting output mismatch for " + result);
    }
}
