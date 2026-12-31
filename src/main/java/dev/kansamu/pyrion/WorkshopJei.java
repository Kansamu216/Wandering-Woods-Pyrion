package dev.kansamu.pyrion;

import dev.kansamu.pyrion.WorkshopMaterials.Batch;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

@JeiPlugin
public final class WorkshopJei implements IModPlugin {
    private static final RecipeType<ForgingPlan> FORGING = new RecipeType<>(Pyrion.id("forging"), ForgingPlan.class);
    private static final RecipeType<AssemblyDisplay> ASSEMBLY = new RecipeType<>(Pyrion.id("assembly"), AssemblyDisplay.class);
    private record Melting(List<ItemStack> fuels) {}
    private static final RecipeType<BenchAnvil.Job> HAMMERING = new RecipeType<>(Pyrion.id("hammering"), BenchAnvil.Job.class);
    private static final RecipeType<OreWash> WASHING = new RecipeType<>(Pyrion.id("hand_wash"), OreWash.class);
    private static final RecipeType<Melting> MELTING = new RecipeType<>(Pyrion.id("melting"), Melting.class);
    private static final RecipeType<SteelFurnace.Recipe> STEEL = new RecipeType<>(Pyrion.id("steelmaking"), SteelFurnace.Recipe.class);
    private static final RecipeType<Batch> BREWING = new RecipeType<>(Pyrion.id("brew_pot"), Batch.class);
    private static final RecipeType<Batch> MECHANICAL_BREWING = new RecipeType<>(Pyrion.id("mechanical_brew_pot"), Batch.class);

    @Override public ResourceLocation getPluginUid() { return Pyrion.id("workshop"); }
    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new HammerCategory(gui), new WashCategory(gui), new MeltingCategory(gui),
                new SteelCategory(gui), new MaterialCategory(gui, BREWING), new MaterialCategory(gui, MECHANICAL_BREWING),
                new ForgingCategory(gui), new AssemblyCategory(gui));
    }
    @Override public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        var fuels = BuiltInRegistries.ITEM.stream().map(item -> item.getDefaultInstance())
                .filter(stack -> !stack.isEmpty() && Kiln.burnTime(stack) > 0).toList();
        registration.addRecipes(HAMMERING, List.of(BenchAnvil.Job.values()));
        registration.addRecipes(WASHING, List.of(OreWash.PYRION));
        registration.addRecipes(MELTING, List.of(new Melting(fuels)));
        registration.addRecipes(STEEL, List.of(SteelFurnace.Recipe.STEEL, SteelFurnace.Recipe.RED));
        var basic = new ArrayList<>(WorkshopMaterials.commonRecipes());
        basic.addAll(Alchemy.recipes().bottledMaterials());
        registration.addRecipes(BREWING, basic);
        var powered = new ArrayList<>(basic);
        for (var recipe : AdvancedBrewing.recipes()) {
            powered.add(new Batch(recipe.key(), recipe.first().get().asItem(), recipe.second().get().asItem(),
                    recipe.product().get().asItem(), recipe.base().get().asItem(), recipe.dose()));
        }
        registration.addRecipes(MECHANICAL_BREWING, powered);
        if (level == null) return;
        var seasoning = SeasoningDisplay.recipes(level);
        if (!seasoning.isEmpty()) registration.addRecipes(RecipeTypes.CRAFTING, seasoning);
        var forging = new ArrayList<ForgingPlan>();
        var assembly = new ArrayList<AssemblyDisplay>();
        for (var holder : ForgingPlan.plans(level)) {
            var plan = holder.value();
            if (EquipmentAssembly.isEquipment(plan)) assembly.add(AssemblyDisplay.assembly(plan));
            else forging.add(plan);
        }
        assembly.addAll(AssemblyDisplay.modifications(level));
        assembly.addAll(AssemblyDisplay.repairs(level));
        registration.addRecipes(FORGING, forging);
        registration.addRecipes(ASSEMBLY, assembly);
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(Pyrion.ANVIL.get()), HAMMERING);
        registration.addRecipeCatalyst(new ItemStack(Pyrion.HAMMER.get()), HAMMERING);
        registration.addRecipeCatalyst(new ItemStack(Items.CAULDRON), WASHING);
        registration.addRecipeCatalyst(new ItemStack(Pyrion.FORGING_TABLE.get()), FORGING);
        registration.addRecipeCatalyst(new ItemStack(Pyrion.ASSEMBLY_TABLE.get()), ASSEMBLY);
        registration.addRecipeCatalyst(new ItemStack(Pyrion.CORE.get()), MELTING);
        registration.addRecipeCatalyst(new ItemStack(Pyrion.STEEL_FURNACE.get()), STEEL);
        registration.addRecipeCatalyst(new ItemStack(Pyrion.BREW_POT.get()), BREWING);
        registration.addRecipeCatalyst(new ItemStack(Pyrion.MECHANICAL_POT.get()), MECHANICAL_BREWING);
    }

    // JEI owns the ingredients, hover areas and focus links. Only their backgrounds change.
    private enum Slot implements IDrawable {
        INPUT(0xff958567, 0xffe8dab9),
        EMPTY(0xffc4bca6, 0xfff7ecd3),
        TOOL(0xff64819b, 0xffdbe9ef),
        RESULT(0xffaa673f, 0xffffdda0),
        RETURN(0xff45786b, 0xffd3e9d4);

        private final int edge, fill;

        Slot(int edge, int fill) {
            this.edge = edge;
            this.fill = fill;
        }

        @Override public int getWidth() { return this == RESULT ? 24 : 18; }
        @Override public int getHeight() { return getWidth(); }

        @Override public void draw(GuiGraphics g, int x, int y) {
            if (this == RESULT) {
                Folio.cut(g, x, y, 24, 24, 2, edge);
                Folio.cut(g, x + 1, y + 1, 22, 22, 1, fill);
                return;
            }
            g.fill(x, y, x + 18, y + 18, edge);
            g.fill(x + 1, y + 1, x + 17, y + 17, fill);
            if (this == RETURN) {
                g.fill(x - 11, y + 4, x - 9, y + 10, edge);
                g.fill(x - 11, y + 9, x - 4, y + 11, edge);
                for (int i = 0; i < 4; i++) g.fill(x - 7 + i, y + 6 + i, x - 5 + i, y + 14 - i, edge);
            }
        }
    }

    private abstract static class WorkshopCategory<T> implements IRecipeCategory<T> {
        private final IDrawable icon;
        private final WorkshopJeiScene scene;

        WorkshopCategory(IGuiHelper gui, Block machine) {
            icon = gui.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(machine));
            scene = new WorkshopJeiScene(machine);
        }
        @Override public Component getTitle() {
            return Component.translatable("jei.pyrion.process." + getRecipeType().getUid().getPath());
        }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 174; }
        @Override public int getHeight() { return 76; }

        ItemStack displayed(IRecipeSlotsView slots, String name) {
            return slots.findSlotByName(name).flatMap(slot -> slot.getDisplayedItemStack()).orElse(ItemStack.EMPTY);
        }

        void page(GuiGraphics graphics, int cycleMillis, Consumer<WorkshopJeiScene.Frame> animation) {
            graphics.fill(0, 0, getWidth(), 60, 0xfffff5de);
            graphics.fill(0, 60, getWidth(), 76, 0xff24423e);
            scene.draw(graphics, cycleMillis, animation);
        }

        void caption(GuiGraphics graphics, Component text) {
            String[] fields = text.getString().split(" · ");
            var font = Minecraft.getInstance().font;
            int width = (fields.length - 1) * 10;
            for (String field : fields) width += font.width(field);
            float scale = Math.min(1, (getWidth() - 6f) / Math.max(1, width));
            var pose = graphics.pose();
            pose.pushPose();
            try {
                pose.translate(Math.round((getWidth() - width * scale) * .5f), 64, 0);
                pose.scale(scale, scale, 1);
                int x = 0;
                for (String field : fields) {
                    if (x > 0) {
                        graphics.fill(x + 4, 1, x + 5, 8, 0xff64827a);
                        x += 10;
                    }
                    int color = 0xfffff0d1;
                    if (field.endsWith(" RPM")) color = 0xffb6e4c0;
                    if (field.endsWith(" mB")) color = x == 0 && this instanceof MaterialCategory ? 0xffabddf7 : 0xffffbb86;
                    graphics.drawString(font, field, x, 0, color, false);
                    x += font.width(field);
                }
            } finally {
                pose.popPose();
            }
        }

        void describe(GuiGraphics graphics, int ticks, int amount, String requirement) {
            String seconds = java.math.BigDecimal.valueOf(ticks * 5L, 2).stripTrailingZeros().toPlainString();
            String text = (amount == 0 ? "" : amount + " mB · ") + seconds + " s · ";
            caption(graphics, Component.literal(text).append(Component.translatable(requirement)));
        }
    }

    private static final class HammerCategory extends WorkshopCategory<BenchAnvil.Job> {
        HammerCategory(IGuiHelper gui) { super(gui, Pyrion.ANVIL.get()); }
        @Override public RecipeType<BenchAnvil.Job> getRecipeType() { return HAMMERING; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, BenchAnvil.Job recipe, IFocusGroup focuses) {
            layout.addInputSlot(13, 22).setSlotName("workpiece").setBackground(Slot.INPUT, -1, -1)
                    .addItemStacks(List.of(recipe.ingredient().getItems()));
            layout.addSlot(RecipeIngredientRole.CATALYST, 36, 22).setBackground(Slot.TOOL, -1, -1).setSlotName("hammer")
                    .addItemStack(new ItemStack(Pyrion.HAMMER.get()));
            layout.addOutputSlot(150, 22).setBackground(Slot.RESULT, -4, -4).addItemStack(new ItemStack(recipe.result));
        }
        @Override public void draw(BenchAnvil.Job recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            page(graphics, recipe.hits * 760, frame ->
                    frame.hammer(displayed(slots, "workpiece"), displayed(slots, "hammer"), recipe.hits));
            caption(graphics, Component.translatable("jei.pyrion.hammering", recipe.hits));
        }
    }

    private static final class WashCategory extends WorkshopCategory<OreWash> {
        WashCategory(IGuiHelper gui) { super(gui, Blocks.CAULDRON); }
        @Override public RecipeType<OreWash> getRecipeType() { return WASHING; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, OreWash recipe, IFocusGroup focuses) {
            layout.addInputSlot(13, 22).setSlotName("workpiece").setBackground(Slot.INPUT, -1, -1)
                    .addItemStack(new ItemStack(recipe.input()));
            layout.addSlot(RecipeIngredientRole.CATALYST, 36, 22).setBackground(Slot.TOOL, -1, -1)
                    .addItemStack(new ItemStack(Items.WATER_BUCKET));
            layout.addOutputSlot(150, 22).setSlotName("crystal").setBackground(Slot.RESULT, -4, -4)
                    .addItemStack(new ItemStack(recipe.result()));
        }
        @Override public void draw(OreWash recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            page(graphics, 2200, frame -> frame.wash(displayed(slots, "workpiece"), displayed(slots, "crystal")));
            caption(graphics, Component.translatable("jei.pyrion.hand_wash", recipe.bonusPercent() + "%"));
        }
    }

    private static final class MeltingCategory extends WorkshopCategory<Melting> {
        MeltingCategory(IGuiHelper gui) { super(gui, Pyrion.CORE.get()); }
        @Override public RecipeType<Melting> getRecipeType() { return MELTING; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, Melting recipe, IFocusGroup focuses) {
            layout.addInputSlot(25, 11).setBackground(Slot.INPUT, -1, -1).addItemStack(new ItemStack(Pyrion.CRYSTAL.get()));
            layout.addInputSlot(25, 33).setBackground(Slot.INPUT, -1, -1).addItemStacks(recipe.fuels());
            layout.addOutputSlot(150, 22).setBackground(Slot.RESULT, -4, -4)
                    .setFluidRenderer(Kiln.BATCH, false, 16, 16).addFluidStack(Pyrion.SOURCE.get(), Kiln.BATCH);
        }
        @Override public void draw(Melting recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            page(graphics, 3000, WorkshopJeiScene.Frame::melt);
            describe(graphics, Kiln.DURATION, Kiln.BATCH, "jei.pyrion.fuel");
        }
    }

    private static final class SteelCategory extends WorkshopCategory<SteelFurnace.Recipe> {
        SteelCategory(IGuiHelper gui) { super(gui, Pyrion.STEEL_FURNACE.get()); }
        @Override public RecipeType<SteelFurnace.Recipe> getRecipeType() { return STEEL; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, SteelFurnace.Recipe recipe, IFocusGroup focuses) {
            layout.addInputSlot(14, 12).setBackground(Slot.INPUT, -1, -1).addItemStack(new ItemStack(recipe.metal()));
            layout.addInputSlot(34, 12).setBackground(Slot.INPUT, -1, -1).addItemStack(new ItemStack(recipe.additive()));
            layout.addInputSlot(24, 32).setBackground(Slot.INPUT, -1, -1)
                    .setFluidRenderer(SteelFurnace.FLUID_COST, false, 16, 16).addFluidStack(Pyrion.SOURCE.get(), SteelFurnace.FLUID_COST);
            layout.addOutputSlot(150, 22).setBackground(Slot.RESULT, -4, -4).addItemStack(new ItemStack(recipe.product()));
        }
        @Override public void draw(SteelFurnace.Recipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            page(graphics, 3200, frame -> frame.steel(recipe == SteelFurnace.Recipe.RED));
            describe(graphics, SteelFurnace.TICKS, SteelFurnace.FLUID_COST, "jei.pyrion.power");
        }
    }

    private static final class MaterialCategory extends WorkshopCategory<Batch> {
        private final RecipeType<Batch> type;
        // One detached render state per category. Never attach it to a level or tick it.
        private final Apothecary.Contents pot;

        MaterialCategory(IGuiHelper gui, RecipeType<Batch> type) {
            this(gui, type, type == BREWING ? Pyrion.BREW_POT.get() : Pyrion.MECHANICAL_POT.get());
        }

        private MaterialCategory(IGuiHelper gui, RecipeType<Batch> type, Block station) {
            super(gui, station);
            this.type = type;
            pot = new Apothecary.Contents(BlockPos.ZERO, station.defaultBlockState());
        }

        @Override public RecipeType<Batch> getRecipeType() { return type; }
        @Override public int getHeight() { return 89; }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, Batch batch, IFocusGroup focuses) {
            boolean receiver = batch.receiver() != Items.AIR;
            boolean third = batch.base() != Items.AIR || batch.tool() != null;
            int start = 24 - (receiver ? 10 : 0) - (third ? 10 : 0);
            layout.addInputSlot(start, 12).setSlotName("workpiece").setBackground(Slot.INPUT, -1, -1)
                    .addItemStack(new ItemStack(batch.source()));
            if (receiver) {
                layout.addInputSlot(start + 20, 12).setSlotName("receiver").setBackground(Slot.INPUT, -1, -1)
                        .addItemStack(new ItemStack(batch.receiver()));
            }
            if (batch.base() != Items.AIR) {
                layout.addInputSlot(48 - start, 12).setSlotName("base").setBackground(Slot.INPUT, -1, -1)
                        .addItemStack(new ItemStack(batch.base()));
            } else if (batch.tool() != null) {
                layout.addSlot(RecipeIngredientRole.CATALYST, 48 - start, 12).setSlotName("tool")
                        .setBackground(Slot.TOOL, -1, -1)
                        .addItemStack(new ItemStack(batch.tool().item.get()));
            }
            layout.addInputSlot(14, 32).setBackground(Slot.INPUT, -1, -1)
                    .setFluidRenderer(Apothecary.WATER, false, 16, 16).addFluidStack(Fluids.WATER, Apothecary.WATER);
            var fuel = layout.addInputSlot(34, 32).setBackground(Slot.INPUT, -1, -1);
            if (type == BREWING) fuel.setSlotName("crystal").addItemStack(new ItemStack(Pyrion.CRYSTAL.get()));
            else fuel.setFluidRenderer(batch.dose(), false, 16, 16).addFluidStack(Pyrion.SOURCE.get(), batch.dose());
            int bottles = WorkshopMaterials.returnedVials(batch.source(), batch.receiver(), batch.product());
            layout.addOutputSlot(150, bottles > 0 ? 12 : 22).setBackground(Slot.RESULT, -4, -4)
                    .addItemStack(new ItemStack(batch.product(), WorkshopMaterials.yieldCount(batch.product())));
            if (bottles > 0) {
                layout.addOutputSlot(150, 39).setBackground(Slot.RETURN, -1, -1)
                        .addItemStack(new ItemStack(Pyrion.VIAL.get(), bottles));
            }
        }

        @Override public void draw(Batch batch, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            boolean mechanical = type == MECHANICAL_BREWING;
            pot.water = Apothecary.WATER;
            pot.pyrion = mechanical ? batch.dose() : 0;
            pot.items.set(Apothecary.SOURCE, displayed(slots, "workpiece"));
            pot.items.set(Apothecary.RECEIVER, displayed(slots, "receiver"));
            pot.items.set(Apothecary.CRYSTAL, displayed(slots, "crystal"));
            pot.items.set(Apothecary.TOOL, displayed(slots, "tool"));
            pot.items.set(Apothecary.BASE, displayed(slots, "base"));
            try {
                page(graphics, 3000, frame -> frame.brew(pot));
            } finally {
                pot.items.clear();
            }
            var cost = Component.translatable("block.minecraft.water").append(" " + Apothecary.WATER + " mB");
            if (mechanical) {
                cost.append(" · ").append(Component.translatable("fluid_type.pyrion.pyrion"))
                        .append(" " + batch.dose() + " mB · ").append(Component.translatable("jei.pyrion.power"));
            }
            caption(graphics, cost.append(" · " + Apothecary.BREW_TIME / 20 + " s"));
            var node = WorkshopKnowledge.required(batch.product());
            graphics.fill(0, 76, getWidth(), getHeight(), node == null ? 0xfffff5de : 0xffe8dfeb);
            if (node != null) JournalButton.label(graphics, Minecraft.getInstance().font,
                    Alchemy.researchHint(node), 2, 78, getWidth() - 4, 0xff634564);
        }
    }

    private static final class ForgingCategory extends WorkshopCategory<ForgingPlan> {
        ForgingCategory(IGuiHelper gui) { super(gui, Pyrion.FORGING_TABLE.get()); }
        @Override public RecipeType<ForgingPlan> getRecipeType() { return FORGING; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, ForgingPlan plan, IFocusGroup focuses) {
            int count = plan.inputs.size();
            int top = 22 - (count > 2 ? 10 : 0) - (plan.cost > 0 ? 10 : 0);
            for (int i = 0; i < count; i++) {
                int column = i % 2;
                int row = i / 2;
                int width = Math.min(count - row * 2, 2);
                var slot = layout.addInputSlot(24 + 20 * column - 10 * (width - 1), top + 20 * row)
                        .setBackground(Slot.INPUT, -1, -1).addItemStacks(plan.alternatives(i));
                if (i == 0) slot.setSlotName("workpiece");
            }
            if (plan.cost > 0) layout.addInputSlot(24, count > 2 ? 42 : 32).setBackground(Slot.INPUT, -1, -1)
                    .setFluidRenderer(plan.cost, false, 16, 16).addFluidStack(Pyrion.SOURCE.get(), plan.cost);
            layout.addOutputSlot(150, 22).setBackground(Slot.RESULT, -4, -4).addItemStack(plan.result());
        }
        @Override public void draw(ForgingPlan plan, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            page(graphics, 4450, frame -> frame.forge(plan, displayed(slots, "workpiece")));
            describe(graphics, plan.ticks, plan.cost, "jei.pyrion.forge");
        }
    }

    private static final class AssemblyCategory extends WorkshopCategory<AssemblyDisplay> {
        AssemblyCategory(IGuiHelper gui) { super(gui, Pyrion.ASSEMBLY_TABLE.get()); }
        @Override public RecipeType<AssemblyDisplay> getRecipeType() { return ASSEMBLY; }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, AssemblyDisplay display, IFocusGroup focuses) {
            var plan = display.plan();
            if (display.cost() > 0) layout.addInputSlot(plan == null ? 30 : 3, plan == null ? 32 : 41)
                    .setBackground(Slot.INPUT, -1, -1).setFluidRenderer(display.cost(), false, 16, 16)
                    .addFluidStack(Pyrion.SOURCE.get(), display.cost());
            if (plan == null) {
                modifications(layout, display.examples(), display.cost() > 0 ? 12 : 22);
                return;
            }
            layout.addInputSlot(3, 12).setSlotName("workpiece").setBackground(Slot.INPUT, -1, -1)
                    .addItemStacks(plan.alternatives(0));
            layout.setShapeless(151, 3);
            var grid = plan.assemblyGrid();
            for (int cell = 0; cell < 9; cell++) {
                var ingredient = grid.get(cell);
                var slot = layout.addInputSlot(23 + 18 * (cell % 3), 4 + 18 * (cell / 3))
                        .setBackground(ingredient.count() > 0 ? Slot.INPUT : Slot.EMPTY, -1, -1);
                if (ingredient.count() > 0) slot.addItemStacks(ingredient.alternatives());
            }
            layout.addOutputSlot(150, 22).setBackground(Slot.RESULT, -4, -4).addItemStack(plan.result());
        }

        private void modifications(IRecipeLayoutBuilder layout, List<AssemblyDisplay.Example> examples, int top) {
            var linked = new ArrayList<IRecipeSlotBuilder>();
            boolean hasMaterial = !examples.getFirst().material().isEmpty();
            boolean hasGem = !examples.getFirst().gem().isEmpty();
            int left = hasGem ? 10 : hasMaterial ? 20 : 30;
            linked.add(layout.addInputSlot(left, top).setSlotName("workpiece").setBackground(Slot.INPUT, -1, -1)
                    .addItemStacks(examples.stream().map(AssemblyDisplay.Example::gear).toList()));
            if (hasMaterial) {
                linked.add(layout.addInputSlot(left + 20, top).setSlotName("incoming").setBackground(Slot.INPUT, -1, -1)
                        .addItemStacks(examples.stream().map(AssemblyDisplay.Example::material).toList()));
            }
            if (hasGem) {
                linked.add(layout.addInputSlot(left + 40, top).setSlotName("gem").setBackground(Slot.INPUT, -1, -1)
                        .addItemStacks(examples.stream().map(AssemblyDisplay.Example::gem).toList()));
            }
            boolean returnsCore = !examples.getFirst().returned().isEmpty();
            linked.add(layout.addOutputSlot(150, returnsCore ? 12 : 22).setSlotName("result").setBackground(Slot.RESULT, -4, -4)
                    .addItemStacks(examples.stream().map(AssemblyDisplay.Example::result).toList()));
            if (returnsCore) {
                linked.add(layout.addOutputSlot(150, 39).setSlotName("returned").setBackground(Slot.RETURN, -1, -1)
                        .addItemStacks(examples.stream().map(AssemblyDisplay.Example::returned).toList()));
            }
            // Keep every slot on the same example even when searching by a particular core or piece of gear.
            layout.createFocusLink(linked);
        }

        @Override public void draw(AssemblyDisplay display, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            var gear = displayed(slots, "workpiece");
            page(graphics, 3600, frame -> frame.assemble(gear, display.operation(),
                    displayed(slots, "incoming"), displayed(slots, "returned")));
            var operation = Component.empty();
            if (display.repair()) {
                var result = displayed(slots, "result");
                if (!gear.isEmpty() && !result.isEmpty()) {
                    int before = gear.getMaxDamage() - gear.getDamageValue();
                    int after = result.getMaxDamage() - result.getDamageValue();
                    operation.append(Component.translatable("item.durability", before + " → " + after, result.getMaxDamage()))
                            .append(" · ");
                }
            } else if (display.plan() == null) {
                var key = switch (display.operation()) {
                    case ASSEMBLE -> "pyrion.gear.reinforced";
                    case INSTALL -> "screen.pyrion.assembly.install";
                    case SWAP -> "screen.pyrion.assembly.swap";
                    case REMOVE -> "screen.pyrion.assembly.remove";
                };
                operation.append(Component.translatable(key)).append(" · ");
            }
            int rpm = MechanicalDrive.RPM;
            int ticks = EquipmentAssembly.duration(display.operation(), display.plan());
            String seconds = java.math.BigDecimal.valueOf(ticks * 5L, 2).stripTrailingZeros().toPlainString();
            String text = (display.cost() > 0 ? display.cost() + " mB · " : "") + rpm + " RPM · " + seconds + " s";
            caption(graphics, operation.append(text));
        }
    }
}
