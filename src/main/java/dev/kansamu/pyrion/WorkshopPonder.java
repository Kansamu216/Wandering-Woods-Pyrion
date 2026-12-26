package dev.kansamu.pyrion;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ObjIntConsumer;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.StoryBoardEntry;
import net.createmod.ponder.api.scene.PonderStoryBoard;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** Loaded on the client only if Create supplies Ponder. Ponder owns the tooltip and key binding. */
public final class WorkshopPonder implements PonderPlugin {
    static void register() {
        PonderIndex.addPlugin(new WorkshopPonder());
    }

    static int previewTime(net.minecraft.world.level.Level level) {
        return level instanceof net.createmod.ponder.api.level.PonderLevel preview && preview.scene != null
                ? preview.scene.getCurrentTime() : -1;
    }

    // Rebuilt on Ponder reload. Keep registration metadata only, never scenes with a live level.
    private record Lesson(ItemLike item, List<StoryBoardEntry> entries) {}
    private static volatile Map<String, Lesson> lessons = Map.of();

    private static Lesson lesson(GuideRoute.Node article) {
        if (article == null) return null;
        var key = article.study() == null ? article.key() : article.study().article();
        var lesson = lessons.get(key);
        if (lesson == null) return null;
        return PonderIndex.getSceneAccess().doScenesExistForId(lesson.entries().getFirst().getComponent())
                ? lesson : null;
    }

    static boolean supports(GuideRoute.Node article) {
        return lesson(article) != null;
    }

    static ItemStack subject(GuideRoute.Node article) {
        var lesson = lesson(article);
        return lesson == null ? ItemStack.EMPTY : new ItemStack(lesson.item());
    }

    static void open(Screen guide, GuideRoute.Node article) {
        var lesson = lesson(article);
        if (lesson == null) return;
        var scenes = PonderIndex.getSceneAccess().compile(lesson.entries());
        if (scenes.isEmpty()) return;
        Minecraft.getInstance().setScreen(new PonderUI(scenes) {
            @Override public void onClose() {
                super.onClose();
                Minecraft.getInstance().setScreen(guide);
            }
        });
    }

    @Override public String getModId() { return Pyrion.ID; }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        var hand = scene(helper, FieldPonder::ore, Pyrion.ANVIL.get(), Pyrion.HAMMER.get(), Pyrion.RAW.get(),
                Pyrion.CRUSHED.get(), Pyrion.ORE.get(), Pyrion.RICH.get(), Pyrion.CRYSTAL.get(),
                Pyrion.COPPER_PLATE.get(), Pyrion.IRON_PLATE.get());
        var kiln = scene(helper, WorkshopPonder::smelt, Pyrion.CORE.get(), Pyrion.CRYSTAL.get(), Pyrion.PIPE.get(),
                Pyrion.TANK.get(), Pyrion.BUCKET.get());
        var drive = scene(helper, WorkshopPonder::drive, Pyrion.WHEEL.get(), Pyrion.SHAFT.get(),
                Pyrion.GEARBOX.get(), Pyrion.CRANK.get(), Pyrion.WRENCH.get());
        var steel = scene(helper, WorkshopPonder::steel, Pyrion.STEEL_FURNACE.get(), SteelGear.INGOT.get(),
                Pyrion.PIPE.get(), Pyrion.TANK.get(), Pyrion.WHEEL.get());
        var forge = scene(helper, WorkshopPonder::forge, Pyrion.FORGING_TABLE.get(), Pyrion.STEEL_PLATE.get(),
                SteelGear.INGOT.get(), Pyrion.DRIVE_CORE.get(), Pyrion.FOCUS.get(), Pyrion.RING_INGOT.get(),
                Pyrion.RING_RESIN.get(), Pyrion.WHEEL.get());
        ItemLike[] collector = {Pyrion.HUB.get(), Pyrion.PRECISION_HUB.get(), Pyrion.SPAR.get(), Pyrion.CANVAS.get(),
                Pyrion.MIST.get(), Pyrion.STILL.get(), Pyrion.WRENCH.get(), Pyrion.CRANK.get(), Pyrion.GEARBOX.get()};
        var collection = scene(helper, CollectorPonder::collection, Pyrion.HUB.get(), Pyrion.PRECISION_HUB.get(),
                Pyrion.STILL.get(), Pyrion.MIST.get(), Pyrion.COMPASS.get(), Pyrion.SHED_CROWN.get(),
                Pyrion.WHEEL.get(), Pyrion.TANK.get(), Pyrion.PIPE.get(), Pyrion.BUCKET.get(), Pyrion.TOTEM.get(),
                Pyrion.WRENCH.get(), Pyrion.SHAFT.get(), Pyrion.GEARBOX.get(), Pyrion.SPAR.get(), Pyrion.CANVAS.get());
        var sails = scene(helper, CollectorPonder::horizontal, collector);
        var tower = scene(helper, CollectorPonder::tower, collector);
        var washing = scene(helper, ProcessingPonder::ore, Pyrion.RAW.get(), Pyrion.CRUSHED.get(),
                Pyrion.CRYSTAL.get(), Pyrion.ORE.get(), Pyrion.RICH.get(), Pyrion.WHEEL.get());

        ItemLike[] driven = {SteelGear.DRIVEN_CHEST.get(), SteelGear.DRIVEN_HELMET.get(), SteelGear.DRIVEN_LEGS.get(),
                SteelGear.DRIVEN_BOOTS.get(), DrivenTools.SWORD.get(), DrivenTools.PICKAXE.get(),
                DrivenTools.AXE.get(), DrivenTools.SHOVEL.get(), DrivenTools.HOE.get(), PyrionShield.DRIVEN.get(),
                HuntingGear.DRIVEN_SPEAR.get(), HuntingGear.DRIVEN_BOW.get(), HuntingGear.DRIVEN_CROSSBOW.get()};
        var equipment = groups(helper, ProcessingPonder::equipment, driven, new ItemLike[] {
                Pyrion.ASSEMBLY_TABLE.get(), Pyrion.GOLEM_CORE.get(), Pyrion.FOCUS.get(), Pyrion.STEEL_PLATE.get(),
                Pyrion.DRIVE_CORE.get(), Pyrion.GLOW_AMBER.get(), Pyrion.RING_RESIN.get(), SteelGear.CHEST.get(),
                SteelGear.HELMET.get(), SteelGear.LEGS.get(), SteelGear.BOOTS.get(), SteelGear.PICKAXE.get(),
                SteelGear.SWORD.get(), SteelGear.AXE.get(), SteelGear.SHOVEL.get(), SteelGear.HOE.get(),
                HuntingGear.SPEAR.get(), HuntingGear.BOW.get(), HuntingGear.CROSSBOW.get(), PyrionShield.STEEL.get()});
        var modules = groups(helper, ProcessingPonder::modules, driven, new ItemLike[] {Pyrion.ASSEMBLY_TABLE.get()},
                Arrays.stream(InlayCore.values()).map(InlayCore::get).toArray(ItemLike[]::new));
        var gate = scene(helper, FieldPonder::gate, Pyrion.GROVE_SILL.get(), WorkshopTrees.REDHEART.log.get(),
                WorkshopTrees.JADEVEIN.log.get(), WorkshopTrees.JADEVEIN.planks.get(), Pyrion.TOTEM.get());
        var refill = groups(helper, FieldPonder::refill, driven,
                new ItemLike[] {Pyrion.FIELD_FLASK.get(), Pyrion.TANK.get()});

        // Explicit subjects keep shared icons (especially the totem and samples) from unlocking unrelated pages.
        var pages = new HashMap<String, Lesson>();
        link(pages, Pyrion.RAW.get(), List.of(hand, washing), "ore", "field/ore");
        link(pages, Pyrion.ANVIL.get(), List.of(hand), "hammer");
        link(pages, Pyrion.CORE.get(), List.of(kiln), "kiln");
        link(pages, Pyrion.PIPE.get(), List.of(kiln, steel), "ports");
        link(pages, Pyrion.TANK.get(), List.of(kiln, steel), "tank");
        link(pages, Pyrion.STEEL_FURNACE.get(), List.of(steel), "steel", "field/steel", "supply");
        link(pages, SteelGear.INGOT.get(), List.of(steel), "ingot");
        link(pages, Pyrion.CRANK.get(), List.of(drive), "crank");
        link(pages, Pyrion.WHEEL.get(), List.of(drive), "automation", "trouble");
        link(pages, Pyrion.WHEEL.get(), List.of(forge, steel), "create_drive");
        link(pages, Pyrion.FORGING_TABLE.get(), List.of(forge), "bench", "parts");
        link(pages, Pyrion.DRIVE_CORE.get(), List.of(forge, equipment), "drive", "field/resin");
        link(pages, Pyrion.GROVE_SILL.get(), List.of(gate), "gate", "walk", "trail_home");
        link(pages, Pyrion.TOTEM.get(), List.of(gate, collection), "totem");
        link(pages, Pyrion.HUB.get(), List.of(sails, tower, collection), "assembly");
        link(pages, Pyrion.HUB.get(), List.of(collection, sails), "bearing", "field/crown", "field/air");
        link(pages, Pyrion.COMPASS.get(), List.of(collection), "compass");
        link(pages, Pyrion.STILL.get(), List.of(collection), "enricher");
        link(pages, Pyrion.CANVAS.get(), List.of(sails), "horizontal");
        link(pages, Pyrion.SPAR.get(), List.of(sails, tower), "forest_spar");
        link(pages, Pyrion.PRECISION_HUB.get(), List.of(tower), "tower", "upgrade");
        link(pages, Pyrion.ASSEMBLY_TABLE.get(), List.of(equipment, modules), "outfitting");
        link(pages, Pyrion.GOLEM_CORE.get(), List.of(equipment), "armor", "golem", "field/golem");
        link(pages, DrivenTools.PICKAXE.get(), List.of(equipment), "tools", "field/amber");
        link(pages, Pyrion.ASSEMBLY_TABLE.get(), List.of(modules), "field/module");
        link(pages, SteelGear.DRIVEN_CHEST.get(), List.of(refill), "refill");
        link(pages, Pyrion.FIELD_FLASK.get(), List.of(refill), "flask");
        lessons = Map.copyOf(pages);
    }

    private record Board(Map<ItemLike, StoryBoardEntry> entries) {}

    private static void link(Map<String, Lesson> pages, ItemLike item, List<Board> boards, String... keys) {
        var entries = boards.stream().map(board -> board.entries().get(item)).toList();
        if (entries.stream().anyMatch(java.util.Objects::isNull)) return;
        var lesson = new Lesson(item, entries);
        for (var key : keys) pages.put(key, lesson);
    }

    private static Board scene(PonderSceneRegistrationHelper<ResourceLocation> helper, PonderStoryBoard story,
                               ItemLike... items) {
        return groups(helper, story, items);
    }

    private static Board groups(PonderSceneRegistrationHelper<ResourceLocation> helper, PonderStoryBoard story,
                                ItemLike[]... groups) {
        var entries = new HashMap<ItemLike, StoryBoardEntry>();
        for (var group : groups) {
            for (var item : group) {
                var id = BuiltInRegistries.ITEM.getKey(item.asItem());
                entries.put(item, helper.addStoryBoard(id, "workshop", story));
            }
        }
        helper.addStoryBoard(BuiltInRegistries.ITEM.getKey(Pyrion.JOURNAL.get()), "workshop", story);
        return new Board(entries);
    }

    static void begin(SceneBuilder scene, String key, String title) {
        scene.title(key, title);
        // The shared 9 x 8 x 9 template stores only the floor. Ponder clips setBlock
        // to the occupied bounds, so restore the work volume on each playback.
        scene.addInstruction(frame -> {
            frame.getWorld().setBounds(new BoundingBox(0, 0, 0, 8, 7, 8));
            frame.getTransform().yRotation.startWithValue(-30);
            frame.getTransform().xRotation.startWithValue(-28);
        });
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(.84f);
        scene.showBasePlate();
        scene.idle(8);
    }

    static void explain(SceneBuilder scene, BlockPos point, String text) {
        scene.idle(8);
        scene.overlay().showText(74).text(text).pointAt(Vec3.atCenterOf(point)).attachKeyFrame();
        scene.idle(80);
    }

    static void click(SceneBuilder scene, BlockPos point, ItemLike item) {
        var input = scene.overlay().showControls(Vec3.atCenterOf(point).add(0, .6, 0), Pointing.DOWN, 24).rightClick();
        if (item != Items.AIR) input.withItem(new ItemStack(item));
        scene.idle(25);
    }

    static void focus(SceneBuilder scene, BlockPos pos, PonderPalette color, int duration) {
        var selection = scene.getScene().getSceneBuildingUtil().select().position(pos);
        scene.overlay().showOutline(color, pos, selection, duration);
    }

    static void transfer(SceneBuilder scene, BlockPos from, BlockPos to, PonderPalette color) {
        var delta = to.getCenter().subtract(from.getCenter());
        int steps = (int) Math.ceil(delta.length() * 2);
        for (int i = 0; i < steps; i++) {
            var start = from.getCenter().add(delta.scale((double) i / steps));
            scene.overlay().showLine(color, start, start.add(delta.scale(1.0 / steps)), 12);
            scene.idle(3);
        }
    }

    static void place(SceneBuilder scene, SceneBuildingUtil util, BlockPos pos, BlockState state) {
        scene.world().setBlock(pos, state, false);
        scene.world().showSection(util.select().position(pos), Direction.DOWN);
    }

    // Use the actual placement transform. South faces the near edge of the board.
    static Selection machine(SceneBuilder scene, SceneBuildingUtil util, BlockPos root, Block block) {
        var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.SOUTH);
        var frame = block instanceof WorkshopFrame workshop ? workshop : null;
        var cellProperty = frame != null ? frame.cellProperty() : SteelFurnaceBlock.CELL;
        int cells = frame != null ? frame.count() : SteelFurnaceBlock.CELLS;
        for (int cell = 0; cell < cells; cell++) {
            var pos = frame != null ? frame.location(root, Direction.SOUTH, cell)
                    : SteelFurnaceBlock.location(root, Direction.SOUTH, cell);
            scene.world().setBlock(pos, state.setValue(cellProperty, cell), false);
        }
        var shell = frame != null
                ? util.select().fromTo(frame.location(root, Direction.SOUTH, 0), frame.location(root, Direction.SOUTH, cells-1))
                : util.select().fromTo(root.west().north(), root.east().above(2));
        scene.world().showSection(shell, Direction.DOWN);
        return shell;
    }

    static void pipe(SceneBuilder scene, SceneBuildingUtil util, BlockPos pos) {
        place(scene, util, pos, Pyrion.PIPE.get().defaultBlockState()
                .setValue(BlockStateProperties.WEST, true).setValue(BlockStateProperties.EAST, true));
    }

    static void fill(SceneBuilder scene, BlockPos tank, int amount) {
        scene.world().modifyBlockEntityNBT(scene.getScene().getSceneBuildingUtil().select().position(tank), Tank.class,
                tag -> tag.put("Fluid", new FluidStack(Pyrion.SOURCE.get(), amount).save(scene.world().getHolderLookupProvider())));
    }

    private static void smelt(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "kiln", "Melting Pyrion crystals");
        var root = new BlockPos(5, 1, 5);
        var tank = root.west(4);
        var shell = machine(scene, util, root, Pyrion.CORE.get());
        explain(scene, root.above(), "Leave three blocks across, two deep and three high. Place the kiln once.");
        place(scene, util, tank, Pyrion.TANK.get().defaultBlockState());
        pipe(scene, util, root.west(3));
        pipe(scene, util, root.west(2));
        scene.overlay().showOutline(PonderPalette.OUTPUT, "out", util.select().position(root.west()), 80);
        explain(scene, root.west(), "Connect a tank to either side or the back before lighting the kiln.");
        click(scene, root.above(2), Pyrion.CRYSTAL.get());
        click(scene, root.above(), Items.COAL);
        scene.world().modifyBlocks(shell, state -> state.cycle(WorkshopFrame.LIT), false);
        animate(scene, Kiln.DURATION, (frame, tick) -> {
            if (!(frame.getWorld().getBlockEntity(root) instanceof Kiln kiln)) return;
            var tag = new WorkView(1, tick, Kiln.DURATION, 1, kiln.getLevel().getGameTime()).save();
            tag.putBoolean("CrystalPresent", true);
            kiln.handleUpdateTag(tag, kiln.getLevel().registryAccess());
        });
        explain(scene, root.above(2), "Heat a crystal with furnace fuel. The kiln needs no rotating shaft.");
        scene.idle(12);
        scene.world().modifyBlocks(shell, state -> state.cycle(WorkshopFrame.LIT), false);
        fill(scene, tank, Kiln.BATCH);
        scene.effects().indicateSuccess(tank);
        explain(scene, tank, "One crystal yields 250 mB. Check the receiving tank if production stops.");
        scene.markAsFinished();
    }

    static BlockState createBlock(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id)).defaultBlockState();
    }

    static void pedestal(SceneBuilder scene, SceneBuildingUtil util, BlockPos left, BlockPos right) {
        var base = util.select().fromTo(left.below(), right.below());
        scene.world().setBlocks(base, Blocks.STONE_BRICKS.defaultBlockState(), false);
        scene.world().showSection(base, Direction.DOWN);
        scene.idle(6);
    }

    static void stream(SceneBuilder scene, SceneBuildingUtil util, BlockPos at) {
        for (int y = 1; y >= -1; y--) {
            place(scene, util, at.above(y), Blocks.WATER.defaultBlockState()
                    .setValue(BlockStateProperties.LEVEL, y == 1 ? 0 : 8));
            scene.idle(4);
        }
    }

    static void turn(SceneBuilder scene, Selection parts, int rpm, int duration) {
        animate(scene, duration, (frame, tick) -> {
            var motion = new AxleMotion(frame.getWorld().getGameTime(), tick * rpm * .3f, rpm, rpm);
            for (var pos : parts) {
                if (frame.getWorld().getBlockEntity(pos) instanceof DriveRotor unit) unit.rotation().motion = motion;
            }
        });
    }

    static void createInput(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos root, int duration) {
        var shaft = root.east(2);
        var wheel = shaft.east();
        focus(scene, root.east(), PonderPalette.INPUT, 55);
        place(scene, util, shaft, createBlock("shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        scene.idle(10);
        place(scene, util, wheel, Pyrion.WHEEL.get().defaultBlockState());
        scene.idle(10);
        stream(scene, util, wheel.north());
        scene.world().setKineticSpeed(util.select().fromTo(shaft, wheel), -MechanicalDrive.RPM);
        turn(scene, util.select().position(wheel), -MechanicalDrive.RPM, duration);
        scene.effects().rotationSpeedIndicator(shaft);
        transfer(scene, wheel, root.east(), PonderPalette.INPUT);
    }

    private static void steel(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        begin(scene, "steel", "Making the first Pyrion steel ingot");
        var root = new BlockPos(4, 2, 5);
        var tank = root.north().west(3);
        pedestal(scene, util, tank, root.east());
        var shell = machine(scene, util, root, Pyrion.STEEL_FURNACE.get());
        createInput(scene, util, root, 540);
        explain(scene, root.east(), "Connect the water wheel to the front right socket with a Create shaft.");
        scene.rotateCameraY(155);
        scene.idle(33);
        place(scene, util, tank, Pyrion.TANK.get().defaultBlockState());
        fill(scene, tank, 1000);
        pipe(scene, util, tank.east());
        scene.overlay().showOutline(PonderPalette.INPUT, "in", util.select().position(tank.east(2)), 80);
        explain(scene, tank.east(2), "Feed liquid Pyrion into the lower left side at the back. Each ingot needs 125 mB.");
        transfer(scene, tank, tank.east(2), PonderPalette.BLUE);
        scene.rotateCameraY(-155);
        scene.idle(33);
        click(scene, root.above(2), Items.IRON_INGOT);
        click(scene, root.above(2), Items.COAL);
        scene.world().modifyBlocks(shell, state -> state.cycle(WorkshopFrame.LIT), false);
        animate(scene, SteelFurnace.TICKS, (frame, tick) -> {
            if (!(frame.getWorld().getBlockEntity(root) instanceof SteelFurnace furnace)) return;
            var tag = new WorkView(1, tick, SteelFurnace.TICKS, 1, furnace.getLevel().getGameTime()).save();
            tag.putBoolean("IronPresent", true);
            furnace.handleUpdateTag(tag, furnace.getLevel().registryAccess());
        });
        fill(scene, tank, 1000 - SteelFurnace.FLUID_COST);
        explain(scene, root.above(), "Supply one iron ingot and one coal per cycle. The shaft drives the furnace.");
        scene.idle(32);
        scene.world().modifyBlocks(shell, state -> state.cycle(WorkshopFrame.LIT), false);
        scene.world().modifyBlockEntity(root, SteelFurnace.class, furnace -> {
            var tag = WorkView.IDLE.save();
            tag.putInt("TrayLayers", 1);
            furnace.handleUpdateTag(tag, furnace.getLevel().registryAccess());
        });
        scene.effects().indicateSuccess(root);
        scene.overlay().showControls(root.south().getCenter(), Pointing.DOWN, 54).withItem(new ItemStack(SteelGear.INGOT.get()));
        explain(scene, root, "Collect the steel from the front tray. The furnace takes six seconds per ingot at any working speed.");
        scene.markAsFinished();
    }

    private static void forge(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        begin(scene, "forge", "Driving the forging table with Create");
        var root = new BlockPos(4, 2, 5);
        pedestal(scene, util, root.north().west(), root.east());
        var shell = machine(scene, util, root, Pyrion.FORGING_TABLE.get());
        createInput(scene, util, root, 800);
        explain(scene, root.east(), "Connect the water wheel to the front right socket with a Create shaft.");
        var anvil = root.west().above();
        for (int count = 1; count <= 2; count++) {
            click(scene, anvil, SteelGear.INGOT.get());
            var input = new ItemStack(SteelGear.INGOT.get(), count);
            scene.world().modifyBlockEntity(root, ForgingTable.class, table -> {
                var tag = WorkView.IDLE.save();
                tag.put("Sample0", input.save(table.getLevel().registryAccess()));
                table.handleUpdateTag(tag, table.getLevel().registryAccess());
            });
        }
        explain(scene, anvil, "Right-click the main anvil with two Pyrion steel ingots to make two plates.");
        scene.world().modifyBlocks(shell, state -> state.cycle(WorkshopFrame.LIT), false);
        scene.overlay().showText(74).text("The wheel turns at 32 RPM. The table draws 128 SU.")
                .pointAt(root.east(2).getCenter()).attachKeyFrame();
        press(scene, root, MechanicalDrive.RPM);
        scene.idle(26);
        scene.world().modifyBlocks(shell, state -> state.cycle(WorkshopFrame.LIT), false);
        scene.world().modifyBlockEntity(root, ForgingTable.class, table -> {
            var tag = WorkView.IDLE.save();
            var registry = table.getLevel().registryAccess();
            tag.put("Sample" + ForgingTable.OUTPUT, new ItemStack(Pyrion.STEEL_PLATE.get(), 2).save(registry));
            table.handleUpdateTag(tag, registry);
        });
        focus(scene, anvil, PonderPalette.OUTPUT, 80);
        explain(scene, anvil, "Faster shafts raise the hammer faster up to 20 RPM. Gravity sets the drop.");
        click(scene, anvil, Items.AIR);
        scene.world().modifyBlockEntity(root, ForgingTable.class, table ->
                table.handleUpdateTag(WorkView.IDLE.save(), table.getLevel().registryAccess()));
        scene.effects().indicateSuccess(anvil);
        scene.overlay().showControls(anvil.above().getCenter(), Pointing.DOWN, 46)
                .withItem(new ItemStack(Pyrion.STEEL_PLATE.get(), 2));
        explain(scene, anvil, "Right-click with an empty hand to collect the result. Recipes using liquid draw it from the rear.");
        var tank = root.north(2);
        pedestal(scene, util, tank, tank);
        place(scene, util, tank, Pyrion.TANK.get().defaultBlockState());
        fill(scene, tank, 1000);
        scene.rotateCameraY(145);
        scene.idle(32);
        focus(scene, root.north(), PonderPalette.INPUT, 80);
        scene.overlay().showControls(root.above(3).getCenter(), Pointing.DOWN, 80)
                .withItem(new ItemStack(Pyrion.DRIVE_CORE.get()));
        explain(scene, tank, "For a drive core, supply 1,000 mB here. Add four plates, two focuses, two Ringing Iron ingots and one Ringing Resin.");
        scene.markAsFinished();
    }

    // Index by scene time so rewinding or skipping a lesson restores the same machine pose.
    static void animate(SceneBuilder scene, int duration, ObjIntConsumer<PonderScene> update) {
        scene.addInstruction(new TickingInstruction(false, duration) {
            @Override public void tick(PonderScene frame) {
                super.tick(frame);
                update.accept(frame, totalTicks - remainingTicks - 1);
            }
        });
    }

    private static void press(SceneBuilder scene, BlockPos pos, int rpm) {
        int duration = 80;
        int[] progress = new int[duration + 1];
        int ticks = 0;
        while (progress[ticks] < duration) {
            int work = progress[ticks];
            int step = WorkshopMotion.step(work, 0, duration, rpm) / WorkshopMotion.UNIT;
            progress[++ticks] = work + step;
        }
        animate(scene, ticks, (frame, tick) -> {
            if (!(frame.getWorld().getBlockEntity(pos) instanceof ForgingTable table)) return;
            int rate = progress[tick + 1] - progress[tick];
            var tag = new WorkView(rpm, progress[tick], duration, rate, frame.getWorld().getGameTime()).save();
            tag.putInt("Operation", ForgingPlan.Operation.ROLLING.ordinal());
            table.handleUpdateTag(tag, table.getLevel().registryAccess());
        });
        scene.idle(ticks + 1);
    }

    private static void drive(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "drive", "Turning a workshop shaft");
        var wheel = new BlockPos(2, 2, 4);
        place(scene, util, wheel, Pyrion.WHEEL.get().defaultBlockState());
        explain(scene, wheel, "Leave the eight spaces around the wheel clear for the paddles.");
        stream(scene, util, wheel.south());
        var train = util.select().fromTo(wheel, wheel.east(3)).add(util.select().position(wheel.east(3).above()));
        turn(scene, train, MechanicalDrive.RPM, 289);
        explain(scene, wheel.south(), "Run water down one side for 16 units of capacity at 32 RPM.");
        place(scene, util, wheel.east(), Pyrion.SHAFT.get().defaultBlockState());
        place(scene, util, wheel.east(2), Pyrion.SHAFT.get().defaultBlockState());
        var box = wheel.east(3);
        place(scene, util, box, Pyrion.GEARBOX.get().defaultBlockState());
        place(scene, util, box.above(), DriveBlock.verticalShaft());
        explain(scene, box, "Use a gearbox to turn the shaft upwards. Workshop gears keep the same speed.");
        click(scene, wheel.east(2), Items.AIR);
        explain(scene, box, "Right-click a shaft, then hover over the wrench or journal to read the load.");
        var supply = util.select().position(wheel).add(util.select().fromTo(wheel.south().below(), wheel.south().above()));
        scene.world().hideSection(supply, Direction.UP);
        scene.idle(18);
        scene.world().setBlocks(supply, Blocks.AIR.defaultBlockState(), false);
        place(scene, util, wheel, Pyrion.CRANK.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.WEST));
        scene.overlay().showControls(wheel.above().getCenter(), Pointing.DOWN, 35).rightClick();
        turn(scene, train, MechanicalDrive.RPM, 35);
        scene.idle(36);
        scene.overlay().showControls(wheel.above().getCenter(), Pointing.DOWN, 50).rightClick().whileSneaking();
        turn(scene, train, -MechanicalDrive.RPM, 85);
        explain(scene, box.east(), "Hold use on the crank for four units of power. Sneak to reverse.");
        scene.markAsFinished();
    }
}
