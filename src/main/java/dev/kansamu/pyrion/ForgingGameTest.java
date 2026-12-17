package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ForgingGameTest {
    private static final BlockPos POS = new BlockPos(2, 2, 2);

    @GameTest(template = "kiln_test")
    public static void drivenToolFeeds(GameTestHelper test) {
        var table = place(test);
        var bases = java.util.List.of(SteelGear.SWORD, SteelGear.PICKAXE, SteelGear.AXE, SteelGear.SHOVEL, SteelGear.HOE);
        var outputs = java.util.List.of(DrivenTools.SWORD, DrivenTools.PICKAXE, DrivenTools.AXE, DrivenTools.SHOVEL, DrivenTools.HOE);
        var unbreaking = test.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING);
        for (int i = 0; i < bases.size(); i++) {
            var product = outputs.get(i).get();
            var steel = bases.get(i).get();
            var input = new ItemStack(steel);
            input.enchant(unbreaking, 2);
            input.setDamageValue(21);
            input.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Grove"));
            var inputs = new ItemStack[]{input, new ItemStack(Pyrion.DRIVE_CORE.get()),
                    new ItemStack(Pyrion.GLOW_AMBER.get()), new ItemStack(Pyrion.RING_RESIN.get())};
            assertForgeRejectsEquipment(test, table, inputs);
            var assembly = new EquipmentAssembly();
            assembly.fill(750, false);
            var tool = AssemblyGameTest.assemble(test, assembly, 750, inputs);
            test.assertTrue(tool.is(product) && tool.getMaxDamage() == 1600 && tool.getDamageValue() == 21
                    && tool.getEnchantments().getLevel(unbreaking) == 2 && tool.getHoverName().getString().equals("Grove")
                    && GearCharge.stored(tool) == 0, "Tool upgrade lost components " + product);
            for (int slot = 0; slot < inputs.length; slot++) {
                test.assertTrue(assembly.item(slot).isEmpty(), "Tool material left in slot " + slot);
            }
        }
        test.succeed();
    }

    private static void assertForgeRejectsEquipment(GameTestHelper test, ForgingTable table, ItemStack[] inputs) {
        var level = test.getLevel();
        test.assertTrue(!table.inventory.canPlaceItem(0, inputs[0])
                && !table.automation.insertItem(0, inputs[0], false).isEmpty() && table.inventory.isEmpty(),
                "Forge accepted equipment via automation");
        // Simulate a world saved with an upgrade already loaded into the old forge.
        for (int slot = 1; slot < inputs.length; slot++) table.inventory.setItem(slot, inputs[slot].copy());
        test.assertTrue(ForgingPlan.find(level, table.inventory) == null
                && !ForgingPlan.canFeed(level, table.inventory, 0, inputs[0]), "Forge previewed an upgrade");
        table.inventory.setItem(0, inputs[0].copy());
        var recipeInput = new ForgingPlan.Input(table.inventory);
        test.assertTrue(ForgingPlan.find(level, table.inventory) == null
                && level.getRecipeManager().getRecipeFor(ForgingPlan.TYPE.get(), recipeInput, level).isEmpty(),
                "Forge matched an equipment upgrade");
        table.inventory.clearContent();
    }

    @GameTest(template = "kiln_test")
    public static void woodlandForgeFeeds(GameTestHelper test) {
        var table = place(test);
        verifyWoodlandFeed(test, table, Pyrion.REED_SPRING.get(), 2, 250,
                Pyrion.FRUIT_HUSK.get().asItem(), WorkshopMaterials.SAND.get(), Pyrion.RING_INGOT.get());
        verifyWoodlandFeed(test, table, Pyrion.CAVE_LAMP.get().asItem(), 1, 250,
                Pyrion.REED_SPRING.get(), Pyrion.HUSK_LAMP.get().asItem(), Pyrion.RING_INGOT.get());
        verifyWoodlandFeed(test, table, Pyrion.FIELD_FLASK.get(), 1, 250,
                Pyrion.CLAY_SHELL.get().asItem(), Pyrion.RING_BLOOM.get().asItem(), Pyrion.RING_INGOT.get(), Pyrion.LOOM_SILK.get());
        for (var signature : Infusion.values()) {
            var recipe = ForgingPlan.plans(test.getLevel()).stream().map(holder -> holder.value())
                    .filter(plan -> plan.result().is(signature.module.get())).findFirst().orElseThrow();
            var materials = recipe.inputs.stream().map(part -> part.alternatives().getFirst().getItem())
                    .toArray(net.minecraft.world.item.Item[]::new);
            verifyWoodlandFeed(test, table, signature.module.get(), 1, 100, materials);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void fieldFlaskRoundTrip(GameTestHelper test) {
        var table = place(test);
        var level = test.getLevel();
        table.inventory.setItem(0, new ItemStack(Pyrion.CLAY_SHELL.get()));
        table.inventory.setItem(1, new ItemStack(Pyrion.RING_BLOOM.get()));
        table.inventory.setItem(2, new ItemStack(Pyrion.RING_INGOT.get()));
        table.inventory.setItem(3, new ItemStack(Pyrion.LOOM_SILK.get()));
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 250), FluidAction.EXECUTE);
        run(table, 120);
        var flask = table.inventory.removeItem(ForgingTable.OUTPUT, 1);
        test.assertTrue(flask.is(Pyrion.FIELD_FLASK.get()) && table.inventory.isEmpty() && table.data.get(0) == 0,
                "Flask must consume exactly one set and 250 mB");
        var handler = flask.getCapability(Capabilities.FluidHandler.ITEM);
        var water = new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000);
        test.assertTrue(handler != null && !handler.isFluidValid(0, water) && handler.fill(water, FluidAction.EXECUTE) == 0
                && handler.fill(new FluidStack(Pyrion.SOURCE.get(), 1250), FluidAction.SIMULATE) == 1000
                && FieldFlask.amount(flask) == 0, "Wrong fluid or simulated transfer changed the flask");

        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var pos = test.absolutePos(POS.south(2));
        level.setBlockAndUpdate(pos, Pyrion.TANK.get().defaultBlockState());
        var tank = (Tank) level.getBlockEntity(pos);
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 1750), FluidAction.EXECUTE);
        var boots = new ItemStack(SteelGear.DRIVEN_BOOTS.get());
        var helmet = new ItemStack(SteelGear.DRIVEN_HELMET.get());
        GearCharge.refill(boots, tank.port());
        GearCharge.refill(helmet, tank.port());
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, helmet);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, boots);
        GearCharge.spend(boots, 500, level.getGameTime());
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 1200), FluidAction.EXECUTE);
        player.setItemInHand(hand, flask);
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var fill = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, hand, pos, hit);
        TankBlock.useContainerOnTank(fill);
        test.assertTrue(fill.isCanceled() && FieldFlask.amount(flask) == 1000 && tank.stored().getAmount() == 200, "Tank to flask");
        flask.use(level, player, hand);
        flask.use(level, player, hand);
        test.assertTrue(GearCharge.stored(boots) == 1000 && GearCharge.stored(helmet) == 750
                && FieldFlask.amount(flask) == 500, "Top up only the lowest piece, respecting cooldown");
        var restored = ItemStack.parse(level.registryAccess(), flask.save(level.registryAccess())).orElseThrow();
        player.setItemInHand(hand, restored);
        player.setShiftKeyDown(true);
        TankBlock.useContainerOnTank(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, hand, pos, hit));
        test.assertTrue(FieldFlask.amount(restored) == 0 && tank.stored().getAmount() == 700, "Saved remainder must return to tank");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void totemFollowsRipeVisibleKnots(GameTestHelper test) {
        var world = test.getLevel();
        var clue = test.absolutePos(new BlockPos(2, 3, 2));
        var target = clue.east(4);
        var knot = Pyrion.SAP_KNOT.get();
        var ripe = knot.defaultBlockState().setValue(SapKnot.FACE, Direction.NORTH);
        world.setBlockAndUpdate(clue, WorkshopTrees.BANNERFIG.log.get().defaultBlockState());
        world.setBlockAndUpdate(target.south(), WorkshopTrees.BANNERFIG.log.get().defaultBlockState());
        world.setBlockAndUpdate(target, ripe);
        var start = clue.getCenter().relative(Direction.EAST, .6);
        test.assertTrue(target.getCenter().equals(TotemTrace.trace(world, clue, start, knot)), "Missed visible resin");
        world.setBlockAndUpdate(clue.east(2), Blocks.STONE.defaultBlockState());
        test.assertTrue(TotemTrace.trace(world, clue, start, knot) == null, "Moth flew through stone");
        world.setBlockAndUpdate(clue.east(2), Blocks.AIR.defaultBlockState());
        SapKnot.harvest(world, target);
        test.assertTrue(TotemTrace.trace(world, clue, start, knot) == null, "Moth followed harvested resin");
        test.succeed();
    }

    private static void verifyWoodlandFeed(GameTestHelper test, ForgingTable table,
            net.minecraft.world.item.Item product, int count, int cost, net.minecraft.world.item.Item... items) {
        for (int i = items.length - 1; i >= 0; i--) {
            var rest = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(
                    table.automation, new ItemStack(items[i]), false);
            test.assertTrue(rest.isEmpty(), "Reverse woodland feed rejected " + items[i]);
        }
        var recipe = ForgingPlan.find(test.getLevel(), table.inventory);
        test.assertTrue(recipe != null && recipe.value().ready(table.inventory) && recipe.value().cost == cost
                && recipe.value().result().is(product) && recipe.value().result().getCount() == count,
                "Ambiguous woodland recipe for " + product);
        table.inventory.clearContent();
    }

    @GameTest(template = "kiln_test")
    public static void pressImpactFollowsFront(GameTestHelper test) {
        var root = new BlockPos(-12, 71, 32);
        for (Direction front : Direction.Plane.HORIZONTAL) {
            var expected = root.getCenter().relative(front.getClockWise(), 8.5 / 16)
                    .relative(front.getOpposite(), .5).add(0, 11.75 / 16, 0);
            test.assertTrue(expected.distanceToSqr(WorkshopMotion.impact(root, front)) < 1e-10,
                    "Sound and sparks missed the anvil facing " + front);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void quickMoveRespectsPartiallyFedPress(GameTestHelper test) {
        var table = place(test);
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var bag = player.getInventory();
        var menu = new ForgingMenu(1, bag, table.inventory, table.data);
        int firstBackpackSlot = ForgingTable.OUTPUT + 1;
        var resin = new ItemStack(Pyrion.RING_RESIN.get());
        var sand = new ItemStack(WorkshopMaterials.SAND.get(), 3);
        var handler = test.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, table.getBlockPos().east(), Direction.UP);
        test.assertTrue(handler != null && handler.insertItem(3, resin, false).isEmpty(), "Feed port refused resin");
        bag.setItem(9, sand);
        test.assertTrue(menu.quickMoveStack(player, firstBackpackSlot).isEmpty()
                && bag.getItem(9).getCount() == 3 && table.inventory.getItem(1).isEmpty(),
                "Quick move mixed a focus ingredient into a resin recipe");
        bag.setItem(10, new ItemStack(Pyrion.STEEL_PLATE.get(), 4));
        menu.quickMoveStack(player, firstBackpackSlot + 1);
        test.assertTrue(table.inventory.getItem(0).getCount() == 4 && bag.getItem(10).isEmpty(),
                "Compatible plates could not follow resin");
        menu.quickMoveStack(player, 0);
        menu.quickMoveStack(player, 3);
        test.assertTrue(table.inventory.isEmpty() && bag.countItem(Pyrion.STEEL_PLATE.get()) == 4
                && bag.countItem(Pyrion.RING_RESIN.get()) == 1, "Player could not recover a partial recipe");
        menu.quickMoveStack(player, firstBackpackSlot);
        test.assertTrue(table.inventory.getItem(1).is(WorkshopMaterials.SAND.get())
                && table.inventory.getItem(1).getCount() == 3 && bag.getItem(9).isEmpty(),
                "Changing plans left an obsolete slot restriction");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 2100)
    public static void pressChangesRecipeAfterUnloading(GameTestHelper test) {
        if (Pyrion.withCreate()) {
            CreateSteelLine.switchPressRecipe(test);
            return;
        }
        var table = place(test);
        var level = test.getLevel();
        var root = table.getBlockPos();
        var tank = connectPressTank(test, root);
        var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, root.east(), Direction.UP);
        var take = level.getCapability(Capabilities.ItemHandler.BLOCK, root, Direction.NORTH);
        test.assertTrue(feed != null && take != null, "Missing anvil ports");
        test.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, root.south(), Direction.SOUTH) == null,
                "The liquid port accepted items");
        test.assertTrue(!take.insertItem(0, new ItemStack(SteelGear.INGOT.get()), false).isEmpty(),
                "Inserted into the product port");
        test.assertTrue(feed.insertItem(0, new ItemStack(SteelGear.INGOT.get(), 2), false).isEmpty(), "Steel refused");
        test.runAfterDelay(90, () -> {
            test.assertTrue(feed.insertItem(1, new ItemStack(WorkshopMaterials.SAND.get()), false).isEmpty()
                    && feed.insertItem(0, new ItemStack(Pyrion.CRYSTAL.get()), false).isEmpty(), "Focus feed refused");
        });
        test.runAfterDelay(123, () -> {
            checkBlockedPress(test, table, tank);
            test.assertTrue(feed.extractItem(ForgingTable.OUTPUT, 64, false).isEmpty(), "Extracted through the input");
            var plates = take.extractItem(ForgingTable.OUTPUT, 64, false);
            test.assertTrue(plates.is(Pyrion.STEEL_PLATE.get()) && plates.getCount() == 2, "Lost steel plates");
            DriveGameTest.holdCrank(test, root.west(2));
        });
        test.runAfterDelay(246, () -> {
            var focus = take.extractItem(ForgingTable.OUTPUT, 64, false);
            test.assertTrue(focus.is(Pyrion.FOCUS.get()) && focus.getCount() == 1, "Lost focus after unloading");
            checkFinishedPress(test, table, tank);
            test.succeed();
        });
    }

    static Tank connectPressTank(GameTestHelper test, BlockPos root) {
        var level = test.getLevel();
        level.setBlockAndUpdate(root.south(3), Pyrion.TANK.get().defaultBlockState());
        level.setBlockAndUpdate(root.south(2), Pyrion.PIPE.get().defaultBlockState());
        var tank = (Tank) level.getBlockEntity(root.south(3));
        int filled = tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 600), FluidAction.EXECUTE);
        test.assertTrue(filled == 600, "Press test needs 600 mB");
        return tank;
    }

    static void checkBlockedPress(GameTestHelper test, ForgingTable table, Tank tank) {
        var waiting = table.inventory.getItem(ForgingTable.OUTPUT);
        test.assertTrue(waiting.is(Pyrion.STEEL_PLATE.get()) && waiting.getCount() == 2
                && table.inventory.getItem(0).is(Pyrion.CRYSTAL.get()) && table.inventory.getItem(1).is(WorkshopMaterials.SAND.get())
                && table.data.get(1) == 0 && table.data.get(0) == 0 && tank.port().getFluidInTank(0).getAmount() == 600,
                "Blocked press advanced or drew liquid " + table.inventory.getItems());
    }

    static void checkFinishedPress(GameTestHelper test, ForgingTable table, Tank tank) {
        test.assertTrue(table.inventory.isEmpty() && table.data.get(0) == 0
                && tank.port().getFluidInTank(0).getAmount() == 350, "Unexpected ingredients or liquid after recipe change");
    }

    @GameTest(template = "kiln_test")
    public static void pressGuidesOutOfOrderClicks(GameTestHelper test) {
        var table = place(test);
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var menu = new ForgingMenu(1, player.getInventory(), table.inventory, table.data);
        var click = net.minecraft.world.inventory.ClickType.PICKUP;
        var level = test.getLevel();
        menu.setCarried(new ItemStack(Pyrion.RING_RESIN.get()));
        menu.clicked(3, 0, click, player);
        run(table, 1);
        test.assertTrue(menu.getCarried().isEmpty() && menu.preview(level) == null && menu.reading(4) == 7,
                "Resin alone must leave core and upgrade available");
        menu.setCarried(new ItemStack(WorkshopMaterials.SAND.get()));
        menu.clicked(1, 0, click, player);
        test.assertTrue(menu.getCarried().is(WorkshopMaterials.SAND.get()) && table.inventory.getItem(1).isEmpty(),
                "Manual click mixed incompatible ingredients");
        menu.setCarried(new ItemStack(Items.DIAMOND));
        menu.clicked(2, 0, click, player);
        run(table, 1);
        var preview = menu.preview(level);
        test.assertTrue(preview != null && preview.upgrade && menu.reading(3) == 500 && menu.reading(1) == 0,
                "Resin and diamond should preview the upgrade without starting work");
        menu.setCarried(new ItemStack(Pyrion.RING_INGOT.get(), 2));
        menu.clicked(2, 0, click, player);
        run(table, 1);
        preview = menu.preview(level);
        test.assertTrue(menu.getCarried().is(Items.DIAMOND) && preview != null && preview.result().is(Pyrion.DRIVE_CORE.get())
                && menu.reading(3) == 1000 && menu.reading(1) == 0, "A valid swap must change the preview");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void forgeByHand(GameTestHelper test) {
        var table = place(test);
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var level = test.getLevel();
        var pos = table.getBlockPos().above().east();
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var steel = new ItemStack(SteelGear.INGOT.get(), 3);
        player.setItemInHand(hand, steel);
        for (int i = 1; i <= 2; i++) {
            var action = level.getBlockState(pos).useItemOn(steel, level, player, hand, hit);
            test.assertTrue(action.consumesAction() && steel.getCount() == 3 - i && table.inventory.getItem(0).getCount() == i,
                    "Insert exactly one ingot at a time");
        }
        run(table, 80);
        player.setItemInHand(hand, ItemStack.EMPTY);
        level.getBlockState(pos).useWithoutItem(level, player, hit);
        test.assertTrue(table.inventory.isEmpty() && player.getInventory().countItem(Pyrion.STEEL_PLATE.get()) == 2,
                "Hand pickup lost plates");
        for (var item : java.util.List.of(WorkshopMaterials.SAND.get(), Pyrion.CRYSTAL.get(), Pyrion.CRYSTAL.get())) {
            var stack = new ItemStack(item);
            player.setItemInHand(hand, stack);
            level.getBlockState(pos).useItemOn(stack, level, player, hand, hit);
            test.assertTrue(stack.isEmpty(), "Rejected valid material " + item);
        }
        test.assertTrue(table.inventory.getItem(1).is(WorkshopMaterials.SAND.get()) && table.inventory.getItem(0).getCount() == 2,
                "Failed to sort hand-fed ingredients");
        test.succeed();
    }

    private static ForgingTable place(GameTestHelper test) {
        var frame = Pyrion.FORGING_TABLE.get();
        test.setBlock(POS, frame.defaultBlockState());
        frame.setPlacedBy(test.getLevel(), test.absolutePos(POS), frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.holdCrank(test, test.absolutePos(POS).west(2));
        return (ForgingTable) test.getLevel().getBlockEntity(test.absolutePos(POS));
    }

    @GameTest(template = "kiln_test")
    public static void partialForgeRecipeRejectsMixedFeed(GameTestHelper test) {
        var table = place(test);
        var handler = test.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, table.getBlockPos().east(), Direction.UP);
        test.assertTrue(handler != null, "No feed port");
        var resin = new ItemStack(Pyrion.RING_RESIN.get());
        var sand = new ItemStack(WorkshopMaterials.SAND.get());
        test.assertTrue(handler.insertItem(3, resin, false).isEmpty(), "Resin must be accepted first");
        for (boolean simulate : new boolean[]{true, false}) {
            test.assertTrue(handler.insertItem(1, sand, simulate).getCount() == 1 && handler.getStackInSlot(1).isEmpty(),
                    "Mixed focus ingredient blocked the press");
            test.assertTrue(handler.insertItem(0, new ItemStack(SteelGear.INGOT.get()), simulate).getCount() == 1,
                    "Incompatible first slot accepted");
        }
        test.assertTrue(handler.insertItem(2, new ItemStack(Items.DIAMOND), true).isEmpty()
                && handler.insertItem(2, new ItemStack(Pyrion.RING_INGOT.get(), 2), true).isEmpty()
                && handler.getStackInSlot(2).isEmpty(), "Shared resin prematurely chose a plan");
        handler.insertItem(0, new ItemStack(Pyrion.STEEL_PLATE.get(), 4), false);
        test.assertTrue(!handler.insertItem(2, new ItemStack(Items.DIAMOND), false).isEmpty(), "Slot zero ignored");
        test.assertTrue(handler.insertItem(2, new ItemStack(Pyrion.RING_INGOT.get(), 2), false).isEmpty()
                && handler.insertItem(1, new ItemStack(Pyrion.FOCUS.get(), 2), false).isEmpty(), "Compatible inputs blocked");
        test.assertTrue(ForgingPlan.find(test.getLevel(), table.inventory).value().ready(table.inventory), "Core incomplete");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void forgeAnvilSync(GameTestHelper test) {
        var table = place(test);
        var registry = test.getLevel().registryAccess();
        var client = new ForgingTable(table.getBlockPos(), table.getBlockState());
        var ingots = new ItemStack(SteelGear.INGOT.get(), 4);
        table.automation.insertItem(0, ingots, true);
        test.assertTrue(table.displayInput().isEmpty(), "Simulated feed rendered a sample");
        table.automation.insertItem(0, ingots, false);
        run(table, 80);
        client.handleUpdateTag(table.getUpdateTag(registry), registry);
        test.assertTrue(client.displayInput().is(SteelGear.INGOT.get()) && client.displayOutput().is(Pyrion.STEEL_PLATE.get())
                && client.displayInput().getCount() == 1 && client.inventory.isEmpty(), "Anvil samples were not isolated");
        var restored = new ForgingTable(table.getBlockPos(), table.getBlockState());
        restored.loadWithComponents(table.saveWithoutMetadata(registry), registry);
        test.assertTrue(restored.displayInput().is(SteelGear.INGOT.get()) && restored.displayOutput().is(Pyrion.STEEL_PLATE.get()),
                "Missing samples after reload");
        table.automation.extractItem(ForgingTable.OUTPUT, 1, false);
        test.assertTrue(!table.displayOutput().isEmpty(), "Partial collection cleared anvil");
        table.automation.extractItem(ForgingTable.OUTPUT, 1, false);
        client.handleUpdateTag(table.getUpdateTag(registry), registry);
        test.assertTrue(client.displayOutput().isEmpty() && !client.displayInput().isEmpty(), "Stale product after collection");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void workClockSurvivesPauseAndContinuousBatches(GameTestHelper test) {
        var table = place(test);
        table.inventory.setItem(0, new ItemStack(SteelGear.INGOT.get(), 4));
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 500), FluidAction.EXECUTE);
        var registry = test.getLevel().registryAccess();
        run(table, 7);
        var old = table.saveWithoutMetadata(registry);
        old.remove("Definition");
        old.putString("Plan", "PLATE");
        table.loadWithComponents(old, registry);
        run(table, 1);
        var snapshot = WorkView.read(table.getUpdateTag(registry));
        test.assertTrue(snapshot.work() == 15 && snapshot.goal() == 80, "Clock must track actual work");
        test.assertTrue(snapshot.fraction(snapshot.sampledAt() + 5, 0) == .25f, "Interpolate from machine start");
        table.inventory.setItem(4, new ItemStack(Items.DIRT));
        run(table, 1);
        var paused = WorkView.read(table.getUpdateTag(registry));
        test.assertTrue(paused.fraction(paused.sampledAt() + 500, 0) == 15f / 80, "Blocked press drifted");
        table.inventory.setItem(4, ItemStack.EMPTY);
        run(table, 145);
        var done = WorkView.read(table.getUpdateTag(registry));
        test.assertTrue(done.batch() == 2 && done.work() == 0 && table.inventory.getItem(4).getCount() == 4,
                "Both batches need independent settlement and synchronization");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void forgeContactMatchesRecipeClock(GameTestHelper test) {
        for (int duration : new int[]{40, 41, 42, 43, 80, 91, 100, 159, 241, 32767}) {
            for (int strike = 1; strike <= 4; strike++) {
                int impact = Math.ceilDiv(strike * duration, 4);
                int release = impact - 5;
                test.assertTrue(WorkshopMotion.strikesAfter(impact - 1, duration)
                        && WorkshopMotion.released(release, duration)
                        && !WorkshopMotion.released(release - 1, duration), "Bad latch at " + impact);
                test.assertTrue(WorkshopMotion.strikes((impact - .5f) / duration, duration) == strike - 1
                        && WorkshopMotion.strikes(impact / (float) duration, duration) == strike,
                        "Billet changed shape before contact or missed a strike");
                var before = WorkshopMotion.billet(strike - 1);
                var after = WorkshopMotion.billet(strike);
                test.assertTrue(before.height() - after.height() > .5f && after.width() > before.width()
                        && after.depth() > before.depth(), "Lost deformation at strike " + strike);
                float angle = WorkshopMotion.forgingAngle(impact / (float) duration, duration, after.height());
                double die = 19 + 18 * Math.sin(Math.toRadians(angle));
                test.assertTrue(Math.abs(die - (WorkshopMotion.ANVIL_Y + after.height())) < .0001
                        && Math.abs(angle + WorkshopMotion.wristCorrection(angle)) < .001, "Die missed steel at " + strike);
                float top = WorkshopMotion.lift(release / (float) duration, duration);
                float falling = WorkshopMotion.lift((impact - .5f) / duration, duration);
                float bottom = WorkshopMotion.lift(impact / (float) duration, duration);
                test.assertTrue(top == 1 && falling > 0 && falling < .5f && bottom == 0,
                        "Wrong contact for " + duration + " ticks at " + impact + ": " + top + "/" + falling + "/" + bottom);
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void adjacentBoardsHideOnlyCompleteFaces(GameTestHelper test) {
        var base = new WorkshopParts.Part("wood", 0, 0, 0, 4, 4, 4);
        for (var side : net.minecraft.core.Direction.values()) {
            int x = 4 * side.getStepX(), y = 4 * side.getStepY(), z = 4 * side.getStepZ();
            int splitX = side.getStepX() == 0 ? 2 : 0;
            int splitZ = splitX == 0 ? 2 : 0;
            var left = new WorkshopParts.Part("wood", x, y, z, x + 4 - splitX, y + 4, z + 4 - splitZ);
            var right = new WorkshopParts.Part("wood", x + splitX, y, z + splitZ, x + 4, y + 4, z + 4);
            int[] partial = WorkshopFaces.bake(new WorkshopParts.Part[]{base, left});
            int[] full = WorkshopFaces.bake(new WorkshopParts.Part[]{base, left, right});
            test.assertTrue(Integer.bitCount(partial[0]) == 6 && Integer.bitCount(full[0]) == 5
                    && (full[0] & WorkshopFaces.bit(side)) == 0, "Incorrect face coverage on " + side);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void movingAssembliesStayInTheirFootprints(GameTestHelper test) {
        for (int sample = 0; sample <= 405; sample++) {
            var link = WorkshopMotion.linkage(sample * .1f);
            double length = Math.hypot(link.heelX() - link.crankX(), link.heelY() - link.crankY());
            double radius = Math.hypot(link.crankX() - WorkshopMotion.HUB_X, link.crankY() - WorkshopMotion.HUB_Y);
            test.assertTrue(Math.abs(length - WorkshopMotion.ROD_LENGTH) < .0001
                    && Math.abs(radius - WorkshopMotion.THROW) < .0001 && link.crankX() > .9f
                    && link.crankX() < 4 && link.heelX() < 5, "Binding press linkage at sample " + sample);
        }
        for (int duration : new int[]{80, 91, 100, 160, 240}) {
            int hits = 0;
            for (int tick = 0; tick < duration; tick++) {
                if (WorkshopMotion.strikesAfter(tick, duration)) hits++;
            }
            test.assertTrue(hits == 4 && WorkshopMotion.strikesAfter(duration - 1, duration),
                    "One impact per stroke including the final settlement tick");
        }
        float high = WorkshopMotion.lift(.75f / 4, 80);
        float half = WorkshopMotion.lift(.875f / 4, 80);
        test.assertTrue(high == 1 && half > .5f && WorkshopMotion.lift(.25f, 80) == 0, "Gravity stroke lost");
        test.assertTrue(WorkshopMotion.lift(.8f / 80, 80) == 0
                && WorkshopMotion.lift(2f / 80, 80) > 0
                && WorkshopMotion.lift(3.2f / 80, 80) < .001f, "Contact or rebound lost");
        double peak = Math.toRadians(WorkshopMotion.PEAK);
        double height = 23.5 * Math.sin(peak) + 5 * (1 - Math.cos(peak));
        test.assertTrue(height > 16, "Lost full hammer stroke");
        for (int frame = 0; frame <= 360; frame++) {
            float angle = WorkshopMotion.forgingAngle(frame / 360f, 80, WorkshopMotion.BILLET_Y - WorkshopMotion.ANVIL_Y);
            double radians = Math.toRadians(angle);
            double c = Math.cos(radians), s = Math.sin(radians);
            for (var group : java.util.List.of(WorkshopParts.RAM, WorkshopParts.HAMMER)) {
                boolean die = group == WorkshopParts.RAM;
                double tilt = die ? Math.toRadians(angle + WorkshopMotion.wristCorrection(angle)) : radians;
                int joint = die ? WorkshopMotion.WRIST_X : WorkshopMotion.PIN_X;
                double wristX = 9 + (joint - 9) * c;
                double wristY = 24 + (joint - 9) * s;
                for (var part : group) {
                    for (int x : new int[] {part.x(), part.maxX()}) {
                        for (int y : new int[] {part.y(), part.maxY()}) {
                            double px = wristX + (x - joint) * Math.cos(tilt) - (y - 24) * Math.sin(tilt);
                            double py = wristY + (x - joint) * Math.sin(tilt) + (y - 24) * Math.cos(tilt);
                            test.assertTrue(px >= 0 && px <= 48 && py >= 10 && py <= 48,
                                    "Hammer sweep exceeded its frame");
                            if (die) test.assertTrue(py >= 19.74999, "Hammer hit through billet");
                            if (die && angle == WorkshopMotion.CONTACT && y == 19) {
                                test.assertTrue(Math.abs(py - 19.75) < .00001, "Uneven die contact");
                            }
                        }
                    }
                }
            }
        }
        test.succeed();
    }

    private static void checkOperation(GameTestHelper test, ForgingTable table, ForgingPlan.Operation expected) {
        var client = new ForgingTable(table.getBlockPos(), table.getBlockState());
        var registry = table.getLevel().registryAccess();
        client.handleUpdateTag(table.getUpdateTag(registry), registry);
        test.assertTrue(client.operation(100) == expected && table.progress > 0, "Unexpected workpiece for " + expected);
        for (int i = 0; i < ForgingTable.OUTPUT; i++) {
            test.assertTrue(client.sample(i).getItem() == table.inventory.getItem(i).getItem()
                    && client.sample(i).getCount() <= 1, "Incorrect ingredient preview at slot " + i);
        }
    }

    private static void run(ForgingTable table, int ticks) {
        for (int i = 0; i < ticks; i++) {
            ForgingTable.tick(table.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }

    @GameTest(template = "kiln_test")
    public static void forgeFromSurvivalIngredients(GameTestHelper test) {
        var level = test.getLevel();
        var steel = SteelGear.INGOT.get();
        var plank = WorkshopTrees.REDHEART.planks.get();
        var iron = Pyrion.RING_INGOT.get();
        var grid = CraftingInput.of(3, 3, java.util.stream.Stream.of(steel, steel, steel, iron,
                Pyrion.PIPE.get(), iron, plank, Pyrion.RING_RESIN.get(), plank).map(ItemStack::new).toList());
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
        test.assertTrue(recipe.value().assemble(grid, level.registryAccess()).is(Pyrion.FORGING_TABLE.get().asItem()), "Table recipe");
        var table = place(test);
        var port = level.getCapability(Capabilities.FluidHandler.BLOCK, table.getBlockPos().south(), Direction.SOUTH);
        test.assertTrue(port != null && level.getCapability(Capabilities.FluidHandler.BLOCK, table.getBlockPos(), Direction.NORTH) == null, "Rear port");
        var fluid = new FluidStack(Pyrion.SOURCE.get(), 2000);
        test.assertTrue(port.fill(fluid, FluidAction.SIMULATE) == 2000 && table.data.get(0) == 0, "Simulation changed liquid");
        port.fill(fluid, FluidAction.EXECUTE);
        var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, table.getBlockPos().above(), Direction.UP);
        test.assertTrue(feed.insertItem(0, new ItemStack(steel, 4), false).isEmpty(), "Feed steel");
        test.assertTrue(feed.extractItem(0, 1, false).isEmpty() && !feed.insertItem(4, new ItemStack(steel), false).isEmpty(), "Automation bypass");
        run(table, 1);
        checkOperation(test, table, ForgingPlan.Operation.ROLLING);
        run(table, 159);
        var plates = feed.extractItem(4, 64, false);
        test.assertTrue(plates.is(Pyrion.STEEL_PLATE.get()) && plates.getCount() == 4, "Plates");
        var assembly = CraftingInput.of(3, 3, java.util.stream.Stream.of(
                plates.getItem(), Pyrion.PRECISION_TRANSMISSION.get(), plates.getItem(),
                iron, Blocks.CRAFTING_TABLE, iron, Pyrion.FRAME.get(), Pyrion.TANK.get(), Pyrion.FRAME.get())
                .map(ItemStack::new).toList());
        var station = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, assembly, level).orElseThrow();
        test.assertTrue(station.value().assemble(assembly, level.registryAccess()).is(Pyrion.ASSEMBLY_TABLE.get().asItem()),
                "First golem transmission must unlock the assembly table without spending a core");
        feed.insertItem(0, new ItemStack(Pyrion.CRYSTAL.get(), 2), false);
        feed.insertItem(1, new ItemStack(WorkshopMaterials.SAND.get(), 2), false);
        run(table, 1);
        checkOperation(test, table, ForgingPlan.Operation.INLAY);
        run(table, 199);
        var foci = feed.extractItem(4, 64, false);
        test.assertTrue(foci.is(Pyrion.FOCUS.get()) && foci.getCount() == 2, "Foci");
        feed.insertItem(0, plates, false);
        feed.insertItem(1, foci, false);
        feed.insertItem(2, new ItemStack(Pyrion.RING_INGOT.get(), 2), false);
        feed.insertItem(3, new ItemStack(Pyrion.RING_RESIN.get()), false);
        run(table, 111);
        checkOperation(test, table, ForgingPlan.Operation.ASSEMBLY);
        var saved = table.saveWithoutMetadata(level.registryAccess());
        table.loadWithComponents(saved, level.registryAccess());
        run(table, 20);
        test.assertTrue(feed.getStackInSlot(4).isEmpty() && table.data.get(0) == 1500, "Consumed before completion");
        run(table, 2);
        var core = feed.extractItem(4, 64, false);
        test.assertTrue(core.is(Pyrion.DRIVE_CORE.get()) && core.getCount() == 1 && table.inventory.isEmpty()
                && table.data.get(0) == 500, "Steel plates must not consume liquid");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void upgradeSailBearing(GameTestHelper test) {
        var level = test.getLevel();
        var table = place(test);
        var old = new ItemStack(Pyrion.HUB.get());
        table.inventory.setItem(0, old);
        table.inventory.setItem(1, new ItemStack(Pyrion.DRIVE_CORE.get()));
        table.inventory.setItem(2, new ItemStack(Items.DIAMOND));
        table.inventory.setItem(3, new ItemStack(Pyrion.RING_RESIN.get()));
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 499), FluidAction.EXECUTE);
        run(table, 161);
        test.assertTrue(table.data.get(1) == 0 && !table.inventory.getItem(1).isEmpty(), "Short of fluid");
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
        table.inventory.setItem(4, new ItemStack(Pyrion.PRECISION_HUB.get()));
        run(table, 161);
        test.assertTrue(table.data.get(0) == 500 && !table.inventory.getItem(1).isEmpty(), "Blocked output");
        table.inventory.removeItem(4, 1);
        run(table, 1);
        checkOperation(test, table, ForgingPlan.Operation.FITTING);
        run(table, 159);
        var upgraded = table.inventory.removeItem(4, 1);
        test.assertTrue(upgraded.is(Pyrion.PRECISION_HUB.get().asItem()) && table.inventory.isEmpty() && table.data.get(0) == 0, "Upgrade failed");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void interruptedForgeKeepsLiquidAndDropsNoExtraMaterial(GameTestHelper test) {
        var table = place(test);
        var level = test.getLevel();
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new ItemStack(Pyrion.BUCKET.get()));
        player.setShiftKeyDown(true);
        var pos = table.getBlockPos();
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false);
        var event = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, hand, pos, hit);
        ForgingTableBlock.fillBucket(event);
        test.assertTrue(event.isCanceled() && player.getMainHandItem().is(Items.BUCKET) && table.data.get(0) == 1000, "Fill via bucket");
        table.inventory.setItem(0, new ItemStack(SteelGear.INGOT.get(), 2));
        run(table, 51);
        table.inventory.setItem(0, new ItemStack(Pyrion.CRYSTAL.get()));
        table.inventory.setItem(1, new ItemStack(WorkshopMaterials.SAND.get()));
        run(table, 11);
        test.assertTrue(table.data.get(1) == 21 && table.inventory.getItem(4).isEmpty(), "Recipe retained old progress");
        run(table, 79);
        var drops = net.minecraft.world.level.block.Block.getDrops(table.getBlockState(), level, pos, table);
        test.assertTrue(drops.size() == 1 && table.inventory.getItem(4).is(Pyrion.FOCUS.get()), "Missing drop");
        test.setBlock(POS, Blocks.AIR);
        test.assertTrue(table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 200), FluidAction.EXECUTE) == 0, "Stale inlet");
        var rebuilt = place(test);
        net.minecraft.world.item.BlockItem.updateCustomBlockEntityTag(level, null, pos, drops.getFirst());
        test.assertTrue(rebuilt.data.get(0) == 750 && rebuilt.inventory.isEmpty(), "Lost liquid or duplicated item");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 170)
    public static void pipePullsOneBatch(GameTestHelper test) {
        var table = place(test);
        var rear = test.absolutePos(POS.south());
        var level = test.getLevel();
        var original = level.getBlockState(rear);
        var cached = level.getCapability(Capabilities.FluidHandler.BLOCK, rear, net.minecraft.core.Direction.SOUTH);
        test.assertTrue(cached != null, "Missing press inlet");
        level.setBlockAndUpdate(rear, original.setValue(WorkshopFrame.FACING, net.minecraft.core.Direction.NORTH.getOpposite()));
        var pipe = POS.south(2);
        test.setBlock(pipe.south(), Pyrion.TANK.get().defaultBlockState());
        var tank = (Tank) test.getLevel().getBlockEntity(test.absolutePos(pipe.south()));
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 1000), FluidAction.EXECUTE);
        test.setBlock(pipe, Pyrion.PIPE.get().defaultBlockState());
        table.inventory.setItem(0, new ItemStack(Pyrion.CRYSTAL.get()));
        table.inventory.setItem(1, new ItemStack(WorkshopMaterials.SAND.get()));
        test.runAfterDelay(15, () -> {
            var offer = new FluidStack(Pyrion.SOURCE.get(), 250);
            test.assertTrue(cached.fill(offer, FluidAction.SIMULATE) == 0 && cached.fill(offer, FluidAction.EXECUTE) == 0
                    && table.data.get(0) == 0 && table.data.get(1) == 0 && tank.port().getFluidInTank(0).getAmount() == 1000,
                    "Press pulled through a detached rear port");
            level.setBlockAndUpdate(rear, original);
        });
        test.runAfterDelay(130, () -> {
            test.assertTrue(table.inventory.getItem(4).is(Pyrion.FOCUS.get()) && table.data.get(0) == 0
                    && tank.port().getFluidInTank(0).getAmount() == 750, "Rear pipe must pull only the batch cost");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void bossEquipmentProgression(GameTestHelper test) {
        var level = test.getLevel();
        var registry = level.registryAccess();
        var table = place(test);
        var bases = java.util.List.of(SteelGear.HELMET, SteelGear.CHEST, SteelGear.LEGS, SteelGear.BOOTS);
        var products = java.util.List.of(SteelGear.DRIVEN_HELMET, SteelGear.DRIVEN_CHEST, SteelGear.DRIVEN_LEGS, SteelGear.DRIVEN_BOOTS);
        var supply = new net.neoforged.neoforge.fluids.capability.templates.FluidTank(4000);
        supply.fill(new FluidStack(Pyrion.SOURCE.get(), 4000), FluidAction.EXECUTE);
        var protection = registry.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION);
        for (int i = 0; i < bases.size(); i++) {
            var base = new ItemStack(bases.get(i).get());
            base.enchant(protection, 2);
            base.setDamageValue(12);
            var inputs = new ItemStack[]{base, new ItemStack(Pyrion.GOLEM_CORE.get(), 2),
                    new ItemStack(Pyrion.STEEL_PLATE.get(), 2), new ItemStack(Pyrion.FOCUS.get())};
            assertForgeRejectsEquipment(test, table, inputs);
            var assembly = new EquipmentAssembly();
            assembly.fill(1000, false);
            assembly.setInput(0, base);
            assembly.setInput(1, new ItemStack(Pyrion.DRIVE_CORE.get()));
            assembly.setInput(2, inputs[2]);
            assembly.setInput(3, inputs[3]);
            test.assertTrue(!assembly.start(level), "Workshop core bypassed the golem");
            assembly.setInput(1, inputs[1]);
            var result = AssemblyGameTest.assemble(test, assembly, 1000);
            test.assertTrue(result.is(products.get(i).get()) && result.getCount() == 1
                    && assembly.item(1).getCount() == 1 && assembly.item(0).isEmpty()
                    && assembly.item(2).isEmpty() && assembly.item(3).isEmpty(), "Wrong armour consumption");
            test.assertTrue(result.getDamageValue() == 12 && result.getEnchantments().getLevel(protection) == 2,
                    "Assembly lost damage or Protection");
            test.assertTrue(!GearCharge.spend(result, 10, 50) && !Float.isFinite(GearCharge.state(result, 50, 0).age()),
                    "Empty armour activated");
            GearCharge.refill(result, supply);
            GearCharge.refill(result, supply);
            test.assertTrue(GearCharge.stored(result.copy()) == 1000 && GearCharge.spend(result, 25, 100)
                    && GearCharge.stored(result) == 975 && !GearCharge.spend(result, 976, 101)
                    && GearCharge.state(result.copy(), 102, .5f).age() == 2.5f
                    && supply.getFluidAmount() == 3000 - 1000*i, "Reservoir accounting");
        }
        var stacks = new java.util.ArrayList<ItemStack>();
        for (var item : java.util.List.of(Items.COPPER_INGOT, Items.OAK_PLANKS, Items.COPPER_INGOT,
                Items.STICK, Pyrion.SHED_CROWN.get().asItem(), Items.STICK,
                Items.COPPER_INGOT, Items.OAK_PLANKS, Items.COPPER_INGOT)) stacks.add(new ItemStack(item));
        var bearing = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3,3,stacks), level);
        test.assertTrue(bearing.isPresent() && bearing.get().value().getResultItem(registry).is(Pyrion.HUB.get().asItem()), "Crown bearing");
        stacks.set(4, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Pyrion.id("pyrion_crystal"))));
        test.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3,3,stacks), level)
                .filter(r -> r.value().getResultItem(registry).is(Pyrion.HUB.get().asItem())).isEmpty(), "Crystal bypass");
        test.succeed();
    }
}
