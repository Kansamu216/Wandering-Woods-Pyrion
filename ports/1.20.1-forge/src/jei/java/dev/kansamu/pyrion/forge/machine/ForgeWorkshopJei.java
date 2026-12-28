package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.anvil.WorkshopJeiHammering;
import dev.kansamu.pyrion.forge.client.PyrionWorkshopMachineScreen;
import dev.kansamu.pyrion.forge.machine.WorkshopJeiPlans.Plan;
import dev.kansamu.pyrion.shared.PyrionIds;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.ForgeHooks;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.*;

@JeiPlugin
public final class ForgeWorkshopJei implements IModPlugin {
    private static final RecipeType<Plan> FORGING = type("forging");
    private static final RecipeType<Plan> ASSEMBLY = type("assembly");
    private static final RecipeType<Plan> HAMMERING = type("hammering");
    private static final RecipeType<Plan> STEEL = type("steelmaking");
    private static final RecipeType<Plan> MELTING = type("melting");
    private static final RecipeType<Plan> BREW = type("brew_pot");

    private static RecipeType<Plan> type(String name) {
        return RecipeType.create(PyrionIds.MOD_ID, name, Plan.class);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, path);
    }

    @Override public ResourceLocation getPluginUid() { return id("workshop"); }

    private static boolean recipesLoaded;

    @Override public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime) {
        recipesLoaded = List.of(FORGING, ASSEMBLY, HAMMERING, STEEL, MELTING, BREW).stream()
                .allMatch(type -> runtime.getRecipeManager().createRecipeLookup(type).get().findAny().isPresent());
    }

    @Override public void onRuntimeUnavailable() { recipesLoaded = false; }

    public static boolean readyForSmokeTest() { return recipesLoaded; }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new Category(gui, FORGING, FORGING_TABLE),
                new Category(gui, ASSEMBLY, ASSEMBLY_TABLE), new Category(gui, HAMMERING, SIMPLE_ANVIL.get()),
                new Category(gui, STEEL, PYRION_BLAST_FURNACE), new Category(gui, MELTING, KILN_CORE),
                new Category(gui, BREW, BREW_POT));
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(FORGING_TABLE), FORGING);
        registration.addRecipeCatalyst(new ItemStack(ASSEMBLY_TABLE), ASSEMBLY);
        registration.addRecipeCatalyst(new ItemStack(SIMPLE_ANVIL.get()), HAMMERING);
        registration.addRecipeCatalyst(new ItemStack(SMITHING_HAMMER.get()), HAMMERING);
        registration.addRecipeCatalyst(new ItemStack(PYRION_BLAST_FURNACE), STEEL);
        registration.addRecipeCatalyst(new ItemStack(KILN_CORE), MELTING);
        registration.addRecipeCatalyst(new ItemStack(KILN), MELTING);
        registration.addRecipeCatalyst(new ItemStack(BREW_POT), BREW);
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var tables = WorkshopJeiPlans.tables(level);
        registration.addRecipes(FORGING, tables.stream().filter(plan -> !plan.assembly()).toList());
        registration.addRecipes(ASSEMBLY, tables.stream().filter(Plan::assembly).toList());
        registration.addRecipes(HAMMERING, WorkshopJeiHammering.jobs().stream().map(job ->
                new Plan(id("jei/hammer/" + job.name()), false, List.of(job.inputs()), job.result(),
                        0, 0, "hits_" + job.hits())).toList());
        registration.addRecipes(STEEL, List.of(steel(Items.IRON_INGOT, Items.COAL, PYRION_STEEL_INGOT),
                steel(PYRION_STEEL_INGOT, STREAK_FLUX.get(), STREAK_STEEL_INGOT.get())));
        var fuels = BuiltInRegistries.ITEM.stream().map(Item::getDefaultInstance)
                .filter(s -> !s.isEmpty() && ForgeHooks.getBurnTime(s,
                        net.minecraft.world.item.crafting.RecipeType.SMELTING) > 0).toList();
        registration.addRecipes(MELTING, List.of(new Plan(id("jei/melting"), false,
                List.of(slot(PYRION_CRYSTAL.get()), fuels), ItemStack.EMPTY, 100, 250, "outlet")));
        Item vial = SEALED_VIAL.get();
        registration.addRecipes(BREW, List.of(
                brew(JADEVEIN_PLANKS.get().asItem(), Items.CLAY_BALL, AMBER_GLUE.get(), "heat"),
                brew(REDHEART_PLANKS.get().asItem(), Items.STRING, TOUGH_THREAD.get(), "heat"),
                brew(Items.AMETHYST_SHARD, Items.REDSTONE, CHIME_SAND.get(), "heat"),
                brew(PYRION_CRYSTAL.get(), Items.GLOWSTONE_DUST, PYRION_INK, "ink"),
                brew(TIDE_PEARL.get(), vial, TIDE_VIAL, "heat"),
                brew(Items.GLOW_BERRIES, vial, GLOW_VIAL, "heat"),
                brew(TIDE_PEARL.get(), vial, ESSENCE_TIDE.get(), "alembic"),
                brew(dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.FRUIT_HUSK.get().asItem(),
                        vial, ESSENCE_FLOAT.get(), "alembic"),
                brew(ESSENCE_TIDE.get(), ESSENCE_FLOAT.get(), ESSENCE_BUBBLE.get(), "mix")));
    }

    private static List<ItemStack> slot(Item item) { return List.of(new ItemStack(item)); }

    private static Plan steel(Item metal, Item additive, Item output) {
        return new Plan(id("jei/steel/" + BuiltInRegistries.ITEM.getKey(output).getPath()), false,
                List.of(slot(metal), slot(additive)), new ItemStack(output), SteelFurnaceBlockEntity.TICKS,
                SteelFurnaceBlockEntity.FLUID_COST, "power");
    }

    private static Plan brew(Item first, Item second, Item output, String hint) {
        var inputs = output == PYRION_INK ? List.of(slot(first), slot(second))
                : List.of(slot(first), slot(second), slot(PYRION_CRYSTAL.get()));
        return new Plan(id("jei/brew/" + BuiltInRegistries.ITEM.getKey(output).getPath()), false,
                inputs, new ItemStack(output, dev.kansamu.pyrion.forge.alchemy.WorkshopMaterials.yieldCount(output)),
                BrewPotBlockEntity.BREW_TIME, BrewPotBlockEntity.WATER_PER_BATCH, hint);
    }

    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(PyrionWorkshopMachineScreen.class, new IGuiContainerHandler<>() {
            @Override public Collection<IGuiClickableArea> getGuiClickableAreas(
                    PyrionWorkshopMachineScreen screen, double x, double y) {
                var level = Minecraft.getInstance().level;
                if (level == null) return List.of();
                var menu = screen.getMenu();
                var block = level.getBlockState(menu.getMachinePos()).getBlock();
                var type = block == FORGING_TABLE ? FORGING : block == ASSEMBLY_TABLE ? ASSEMBLY
                        : block == PYRION_BLAST_FURNACE ? STEEL : block == BREW_POT ? BREW
                        : block == KILN_CORE || block == KILN ? MELTING : null;
                if (type == null) return List.of();
                return List.of(IGuiClickableArea.createBasic(8, 46 + menu.inventoryOffset(), 94, 8, type));
            }
        });
    }

    private static final class Category implements IRecipeCategory<Plan> {
        private final RecipeType<Plan> type;
        private final IDrawable icon;
        private final IDrawable arrow;

        Category(IGuiHelper gui, RecipeType<Plan> type, ItemLike station) {
            this.type = type;
            icon = gui.createDrawableItemStack(new ItemStack(station));
            arrow = gui.createAnimatedRecipeArrow(60);
        }

        @Override public RecipeType<Plan> getRecipeType() { return type; }
        @Override public Component getTitle() { return Component.translatable("jei.pyrion.process." + type.getUid().getPath()); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 174; }
        @Override public int getHeight() { return 78; }
        @Override public ResourceLocation getRegistryName(Plan plan) { return plan.id(); }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, Plan plan, IFocusGroup focuses) {
            var slots = plan.slots();
            if (type == ASSEMBLY) {
                layout.addInputSlot(5, 13).setStandardSlotBackground().addItemStacks(slots.get(0));
                layout.setShapeless(151, 3);
                for (int i = 0; i < 9; i++) {
                    var cell = layout.addInputSlot(30 + 18 * (i % 3), 4 + 18 * (i / 3)).setStandardSlotBackground();
                    if (i + 1 < slots.size()) cell.addItemStacks(slots.get(i + 1));
                }
            } else {
                int start = 38 - 10 * (slots.size() - 1);
                for (int i = 0; i < slots.size(); i++) {
                    layout.addInputSlot(start + 20 * i, plan.fluid() > 0 && type != MELTING ? 11 : 22)
                            .setStandardSlotBackground().addItemStacks(slots.get(i));
                }
            }
            if (type == HAMMERING || plan.hint().equals("alembic")) {
                layout.addSlot(RecipeIngredientRole.CATALYST, 61, type == HAMMERING ? 22 : 34)
                        .setStandardSlotBackground().addItemStack(new ItemStack(
                                type == HAMMERING ? SMITHING_HAMMER.get() : ALEMBIC.get()));
            }
            if (type == MELTING) {
                layout.addOutputSlot(146, 22).setOutputSlotBackground().setFluidRenderer(plan.fluid(), false, 16, 16)
                        .addFluidStack(PyrionForgeFluidRegistries.PYRION.get(), plan.fluid());
                return;
            }
            if (plan.fluid() > 0) {
                layout.addInputSlot(type == ASSEMBLY ? 5 : 38, type == ASSEMBLY ? 38 : 34)
                        .setStandardSlotBackground().setFluidRenderer(plan.fluid(), false, 16, 16)
                        .addFluidStack(type == BREW ? Fluids.WATER : PyrionForgeFluidRegistries.PYRION.get(), plan.fluid());
            }
            boolean returnsVial = plan.hint().equals("mix");
            layout.addOutputSlot(146, returnsVial ? 10 : 22).setOutputSlotBackground().addItemStack(plan.result());
            if (returnsVial) layout.addOutputSlot(146, 36).setStandardSlotBackground().addItemStack(new ItemStack(SEALED_VIAL.get()));
        }

        @Override public void draw(Plan plan, IRecipeSlotsView view, GuiGraphics graphics, double x, double y) {
            arrow.draw(graphics, 103, 22);
            var font = Minecraft.getInstance().font;
            var text = Component.translatable("jei.pyrion.port." + plan.hint());
            if (plan.fluid() > 0) text.append(" · " + plan.fluid() + " mB");
            if (plan.ticks() > 0) text.append(" · " + BigDecimal.valueOf(plan.ticks() * 5L, 2).stripTrailingZeros().toPlainString() + " s");
            int width = font.width(text);
            float scale = Math.min(1, 170f / Math.max(1, width));
            graphics.pose().pushPose();
            graphics.pose().translate(87, 64, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, text, -width / 2, 0, 0xff493744, false);
            graphics.pose().popPose();
        }
    }
}
