package dev.kansamu.pyrion;

import dev.kansamu.pyrion.WorkshopMaterials.Batch;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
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
    private static final RecipeType<ForgingPlan> ASSEMBLY = new RecipeType<>(Pyrion.id("assembly"), ForgingPlan.class);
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
        var basic = new ArrayList<>(WorkshopMaterials.batches());
        basic.add(new Batch("ink", Items.INK_SAC, Items.AIR, AlchemyMaterials.INK.get()));
        for (var source : Alchemy.recipes().sources) {
            var essence = source.essence();
            basic.add(new Batch(essence.key(), source.item(), Pyrion.VIAL.get(), essence.vial.get()));
        }
        registration.addRecipes(BREWING, basic);
        var powered = new ArrayList<>(basic);
        for (var recipe : AdvancedBrewing.recipes()) {
            powered.add(new Batch(recipe.key(), recipe.first().get().asItem(), recipe.second().get().asItem(),
                    recipe.product().get().asItem(), recipe.base().get().asItem(), recipe.dose()));
        }
        registration.addRecipes(MECHANICAL_BREWING, powered);
        if (level == null) return;
        var forging = new ArrayList<ForgingPlan>();
        var assembly = new ArrayList<ForgingPlan>();
        for (var holder : ForgingPlan.plans(level)) {
            var plan = holder.value();
            if (EquipmentAssembly.isEquipment(plan)) assembly.add(plan);
            else forging.add(plan);
        }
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

    private abstract static class WorkshopCategory<T> implements IRecipeCategory<T> {
        private final IDrawable icon;
        private final Block machine;

        WorkshopCategory(IGuiHelper gui, Block machine) {
            this.machine = machine;
            icon = gui.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(machine));
        }
        @Override public Component getTitle() { return machine.getName(); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 148; }
        @Override public int getHeight() { return 46; }
        void caption(GuiGraphics graphics, Component text) {
            caption(graphics, text, 31);
        }
        void caption(GuiGraphics graphics, Component text, int top) {
            var font = Minecraft.getInstance().font;
            float scale = Math.min(1, (getWidth() - 4f) / font.width(text));
            graphics.pose().pushPose();
            graphics.pose().translate(getWidth() / 2f, top, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, text, -font.width(text) / 2, 0, 0xff493744, false);
            graphics.pose().popPose();
        }
        void describe(GuiGraphics graphics, int ticks, int amount, String requirement) {
            int bronze = 0xff995733;
            graphics.fill(88, 10, 109, 12, bronze);
            for (int i = 0; i < 6; i++) graphics.fill(105 + i, 5 + i, 106 + i, 17 - i, bronze);
            String seconds = java.math.BigDecimal.valueOf(ticks * 5L, 2).stripTrailingZeros().toPlainString();
            String text = (amount == 0 ? "" : amount + " mB · ") + seconds + " s · " + Component.translatable(requirement).getString();
            var font = Minecraft.getInstance().font;
            graphics.pose().pushPose();
            graphics.pose().translate(23, 31, 0);
            float scale = Math.min(1, 123f / font.width(text));
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, text, 0, 0, 0xff493744, false);
            graphics.pose().popPose();
        }
    }

    private static final class HammerCategory extends WorkshopCategory<BenchAnvil.Job> {
        HammerCategory(IGuiHelper gui) { super(gui, Pyrion.ANVIL.get()); }
        @Override public RecipeType<BenchAnvil.Job> getRecipeType() { return HAMMERING; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, BenchAnvil.Job recipe, IFocusGroup focuses) {
            layout.addSlot(RecipeIngredientRole.INPUT, 14, 4).setStandardSlotBackground()
                    .addItemStacks(List.of(recipe.ingredient().getItems()));
            layout.addSlot(RecipeIngredientRole.CATALYST, 66, 4).addItemStack(new ItemStack(Pyrion.HAMMER.get()));
            layout.addSlot(RecipeIngredientRole.OUTPUT, 118, 4).setOutputSlotBackground().addItemStack(new ItemStack(recipe.result));
        }
        @Override public void draw(BenchAnvil.Job recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            caption(graphics, Component.translatable("jei.pyrion.hammering", recipe.hits));
        }
    }

    private static final class WashCategory extends WorkshopCategory<OreWash> {
        WashCategory(IGuiHelper gui) { super(gui, Blocks.CAULDRON); }
        @Override public RecipeType<OreWash> getRecipeType() { return WASHING; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, OreWash recipe, IFocusGroup focuses) {
            layout.addSlot(RecipeIngredientRole.INPUT, 14, 4).setStandardSlotBackground().addItemStack(new ItemStack(recipe.input()));
            layout.addSlot(RecipeIngredientRole.CATALYST, 66, 4).addItemStack(new ItemStack(Items.WATER_BUCKET));
            layout.addSlot(RecipeIngredientRole.OUTPUT, 118, 4).setOutputSlotBackground().addItemStack(new ItemStack(recipe.result()));
        }
        @Override public void draw(OreWash recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            caption(graphics, Component.translatable("jei.pyrion.hand_wash", recipe.bonusPercent() + "%"));
        }
    }

    private static final class MeltingCategory extends WorkshopCategory<Melting> {
        MeltingCategory(IGuiHelper gui) { super(gui, Pyrion.CORE.get()); }
        @Override public RecipeType<Melting> getRecipeType() { return MELTING; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, Melting recipe, IFocusGroup focuses) {
            layout.addSlot(RecipeIngredientRole.INPUT, 2, 3).setStandardSlotBackground().addItemStack(new ItemStack(Pyrion.CRYSTAL.get()));
            layout.addSlot(RecipeIngredientRole.INPUT, 2, 27).setStandardSlotBackground().addItemStacks(recipe.fuels());
            layout.addSlot(RecipeIngredientRole.OUTPUT, 126, 4).setOutputSlotBackground()
                    .setFluidRenderer(Kiln.BATCH, false, 16, 16).addFluidStack(Pyrion.SOURCE.get(), Kiln.BATCH);
        }
        @Override public void draw(Melting recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            describe(graphics, Kiln.DURATION, Kiln.BATCH, "jei.pyrion.fuel");
        }
    }

    private static final class SteelCategory extends WorkshopCategory<SteelFurnace.Recipe> {
        SteelCategory(IGuiHelper gui) { super(gui, Pyrion.STEEL_FURNACE.get()); }
        @Override public RecipeType<SteelFurnace.Recipe> getRecipeType() { return STEEL; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, SteelFurnace.Recipe recipe, IFocusGroup focuses) {
            layout.addSlot(RecipeIngredientRole.INPUT, 2, 3).setStandardSlotBackground().addItemStack(new ItemStack(recipe.metal()));
            layout.addSlot(RecipeIngredientRole.INPUT, 22, 3).setStandardSlotBackground().addItemStack(new ItemStack(recipe.additive()));
            layout.addSlot(RecipeIngredientRole.INPUT, 2, 27).setStandardSlotBackground()
                    .setFluidRenderer(SteelFurnace.FLUID_COST, false, 16, 16).addFluidStack(Pyrion.SOURCE.get(), SteelFurnace.FLUID_COST);
            layout.addSlot(RecipeIngredientRole.OUTPUT, 126, 4).setOutputSlotBackground().addItemStack(new ItemStack(recipe.product()));
        }
        @Override public void draw(SteelFurnace.Recipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            describe(graphics, SteelFurnace.TICKS, SteelFurnace.FLUID_COST, "jei.pyrion.power");
        }
    }

    private static final class MaterialCategory extends WorkshopCategory<Batch> {
        private final RecipeType<Batch> type;
        private final IDrawable arrow;

        MaterialCategory(IGuiHelper gui, RecipeType<Batch> type) {
            super(gui, type == BREWING ? Pyrion.BREW_POT.get() : Pyrion.MECHANICAL_POT.get());
            this.type = type;
            arrow = gui.getRecipeArrow();
        }

        @Override public RecipeType<Batch> getRecipeType() { return type; }
        @Override public int getWidth() { return 152; }
        @Override public int getHeight() { return 58; }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, Batch batch, IFocusGroup focuses) {
            layout.addInputSlot(3, 4).setStandardSlotBackground().addItemStack(new ItemStack(batch.source()));
            if (batch.receiver() != Items.AIR) {
                layout.addInputSlot(23, 4).setStandardSlotBackground().addItemStack(new ItemStack(batch.receiver()));
            }
            if (batch.base() != Items.AIR) {
                layout.addInputSlot(85, 4).setStandardSlotBackground().addItemStack(new ItemStack(batch.base()));
            } else if (batch.product() instanceof SampleVial vial && vial.essence != null && vial.essence.tool != null) {
                layout.addSlot(RecipeIngredientRole.CATALYST, 85, 4).setStandardSlotBackground()
                        .addItemStack(new ItemStack(vial.essence.tool.item.get()));
            }
            layout.addInputSlot(45, 4).setStandardSlotBackground()
                    .setFluidRenderer(Apothecary.WATER, false, 16, 16).addFluidStack(Fluids.WATER, Apothecary.WATER);
            var fuel = layout.addInputSlot(65, 4).setStandardSlotBackground();
            if (type == BREWING) fuel.addItemStack(new ItemStack(Pyrion.CRYSTAL.get()));
            else fuel.setFluidRenderer(batch.dose(), false, 16, 16).addFluidStack(Pyrion.SOURCE.get(), batch.dose());
            layout.addOutputSlot(132, 4).setOutputSlotBackground()
                    .addItemStack(new ItemStack(batch.product(), WorkshopMaterials.yieldCount(batch.product())));
        }

        @Override public void draw(Batch batch, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            arrow.draw(graphics, 105, 4);
            var cost = Component.literal(Apothecary.WATER + " mB");
            if (type == MECHANICAL_BREWING) {
                cost.append(" + " + batch.dose() + " mB · ").append(Component.translatable("jei.pyrion.power"));
            }
            caption(graphics, cost.append(" · " + Apothecary.BREW_TIME / 20 + " s"), 28);
            var node = WorkshopKnowledge.required(batch.product());
            if (node != null) caption(graphics, Alchemy.researchHint(node), 43);
        }
    }

    private static final class ForgingCategory extends WorkshopCategory<ForgingPlan> {
        ForgingCategory(IGuiHelper gui) { super(gui, Pyrion.FORGING_TABLE.get()); }
        @Override public RecipeType<ForgingPlan> getRecipeType() { return FORGING; }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, ForgingPlan plan, IFocusGroup focuses) {
            for (int i = 0; i < ForgingTable.OUTPUT; i++) {
                ItemStack ingredient = plan.ingredient(i);
                if (!ingredient.isEmpty()) layout.addSlot(RecipeIngredientRole.INPUT, 2 + 20 * i, 3)
                        .setStandardSlotBackground().addItemStacks(plan.alternatives(i));
            }
            if (plan.cost > 0) layout.addSlot(RecipeIngredientRole.INPUT, 2, 27).setStandardSlotBackground()
                    .setFluidRenderer(plan.cost, false, 16, 16).addFluidStack(Pyrion.SOURCE.get(), plan.cost);
            layout.addSlot(RecipeIngredientRole.OUTPUT, 126, 4).setOutputSlotBackground().addItemStack(plan.result());
        }
        @Override public void draw(ForgingPlan plan, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            describe(graphics, plan.ticks, plan.cost, "jei.pyrion.forge");
        }
    }

    private static final class AssemblyCategory extends WorkshopCategory<ForgingPlan> {
        private final IDrawable arrow;

        AssemblyCategory(IGuiHelper gui) {
            super(gui, Pyrion.ASSEMBLY_TABLE.get());
            arrow = gui.getRecipeArrow();
        }

        @Override public RecipeType<ForgingPlan> getRecipeType() { return ASSEMBLY; }
        @Override public int getHeight() { return 76; }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, ForgingPlan plan, IFocusGroup focuses) {
            layout.addInputSlot(4, 19).setStandardSlotBackground().addItemStacks(plan.alternatives(0));
            layout.setShapeless(127, 2);
            var grid = plan.assemblyGrid();
            for (int cell = 0; cell < 9; cell++) {
                var slot = layout.addInputSlot(30 + 18 * (cell % 3), 1 + 18 * (cell / 3)).setStandardSlotBackground();
                if (grid.get(cell).count() > 0) slot.addItemStacks(grid.get(cell).alternatives());
            }
            if (plan.cost > 0) layout.addInputSlot(4, 58).setStandardSlotBackground()
                    .setFluidRenderer(plan.cost, false, 16, 16).addFluidStack(Pyrion.SOURCE.get(), plan.cost);
            layout.addOutputSlot(125, 19).setOutputSlotBackground().addItemStack(plan.result());
        }

        @Override public void draw(ForgingPlan plan, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            arrow.draw(graphics, 90, 19);
            int rpm = MechanicalDrive.RPM;
            int seconds = EquipmentAssembly.WORK / (20 * rpm);
            String text = (plan.cost > 0 ? plan.cost + " mB · " : "") + rpm + " RPM · " + seconds + " s";
            graphics.drawString(Minecraft.getInstance().font, text, 27, 62, 0xff493744, false);
        }
    }
}
