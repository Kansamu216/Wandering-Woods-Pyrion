package dev.kansamu.pyrion;

import dev.kansamu.pyrion.ForgingPlan.Material;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/** A reading order for the current world's recipes. Only non-recipe machine operations are defined here. */
final class JournalRecipes {
    enum Layout { GRID, MIX, COOK, HAMMER, STEEL, FORGE, EQUIP, CRUSH, WASH, TABLE, EXTRACT }

    record Page(Layout layout, ItemStack station, List<Material> cells, ItemStack result, int fluid, Component note) {
        Page(Layout layout, ItemStack station, List<Material> cells, ItemStack result, int fluid) {
            this(layout, station, cells, result, fluid, Component.empty());
        }
    }

    private final Map<String, Page> pages = new LinkedHashMap<>();
    private final Map<Item, List<Page>> sources = new HashMap<>();

    JournalRecipes(Level level, List<GuideRoute> routes) {
        this(level, routes, null);
    }

    JournalRecipes(Level level, WorkshopGuide.Progress reader) {
        this(level, GuideRoute.archive(reader), reader);
    }

    private JournalRecipes(Level level, List<GuideRoute> routes, WorkshopGuide.Progress reader) {
        for (var job : BenchAnvil.Job.values()) {
            add(BuiltInRegistries.ITEM.getKey(job.result).getPath(), new Page(Layout.HAMMER,
                    new ItemStack(Pyrion.ANVIL.get()), List.of(new Material(job.ingredient(), 1),
                    single(Pyrion.HAMMER.get())), new ItemStack(job.result), 0));
        }
        var wash = OreWash.PYRION;
        add("hand_wash", new Page(Layout.WASH, new ItemStack(Items.CAULDRON), List.of(single(wash.input())),
                new ItemStack(wash.result()), 0, Component.translatable("journal.pyrion.wash")
                .append(" · " + wash.bonusPercent() + "% +1")));
        steel("steel_ingot", SteelFurnace.Recipe.STEEL);
        steel("streak_steel_ingot", SteelFurnace.Recipe.RED);
        for (var route : routes) {
            for (var node : route.nodes()) {
                if (node.study() != null || node.essence() != null || node.material()) continue;
                for (String name : names(node.key())) {
                    if (!pages.containsKey(name)) read(level, Pyrion.id(name));
                }
            }
        }
        for (String name : List.of("research_table", "research_note", "crucible", "brew_pot", "sealed_vial", "vial_rack",
                "pyrion_totem", "jadevein_planks", "wooden_frame", "drive_shaft", "unfired_brick", "firebrick",
                "alchemy_prism", "root_sieve", "alembic", "mechanical_brew_pot", "research/grove_page", "research/moth_page")) {
            if (!pages.containsKey(name)) read(level, Pyrion.id(name));
        }
        for (var batch : WorkshopMaterials.commonRecipes()) {
            brew(batch);
        }
        for (var study : FieldStudy.ALL) {
            if (study.infusion == null) continue;
            read(level, Pyrion.id("research/infuse_" + study.key));
            read(level, Pyrion.id("research/transfer_" + study.key));
            read(level, Pyrion.id("forging/horizon_" + study.key + "_batch"));
        }
        for (var recipe : AdvancedBrewing.recipes()) {
            var result = new ItemStack(recipe.product().get());
            add("advanced/" + BuiltInRegistries.ITEM.getKey(result.getItem()).getPath(),
                    new Page(Layout.TABLE, new ItemStack(Pyrion.MECHANICAL_POT.get()),
                            List.of(single(recipe.first().get().asItem()), single(recipe.second().get().asItem()),
                                    single(recipe.base().get().asItem())), result, recipe.dose(),
                            Component.translatable("journal.pyrion.brew_fluids", Apothecary.WATER, recipe.dose())));
        }
        for (String name : List.of("furnace", "blast_furnace", "cauldron", "smooth_stone", "crafting_table", "stick",
                "brick", "glass", "bucket")) {
            read(level, ResourceLocation.withDefaultNamespace(name));
        }
        if (reader != null) {
            // The return gate has no coordinates back in the Overworld. Keep discoveries on the trip home.
            boolean early = !GuideRoute.hasSteel(reader) && reader.flags() == 0 && !reader.enteredWoods();
            pages.values().removeIf(page -> {
                // Batch bottling requires the same discovery as brewing its drink.
                boolean powered = page.station().is(Pyrion.MECHANICAL_POT.get().asItem())
                        || page.layout() == Layout.FORGE && page.result().getItem() instanceof SampleVial;
                if (powered && early) return true;
                if (!powered && !page.station().is(Pyrion.BREW_POT.get().asItem())) return false;
                String key = WorkshopKnowledge.required(page.result().getItem());
                return key != null && !reader.discoveries().contains(key);
            });
        }
        for (var page : pages.values()) {
            sources.computeIfAbsent(page.result().getItem(), ignored -> new ArrayList<>()).add(page);
        }
    }

    private void brew(WorkshopMaterials.Batch batch) {
        var result = new ItemStack(batch.product(), WorkshopMaterials.yieldCount(batch.product()));
        var layout = batch.tool() == null ? Layout.TABLE : Layout.EXTRACT;
        var inputs = new ArrayList<Material>();
        inputs.add(single(batch.source()));
        if (batch.receiver() != Items.AIR) inputs.add(single(batch.receiver()));
        var manual = new ArrayList<>(inputs);
        manual.addFirst(single(Pyrion.CRYSTAL.get()));
        add("brew/" + batch.key(), new Page(layout, new ItemStack(Pyrion.BREW_POT.get()),
                List.copyOf(manual), result, 0, Component.translatable("journal.pyrion.brew_water", Apothecary.WATER)));
        add("mix/" + batch.key(), new Page(layout, new ItemStack(Pyrion.MECHANICAL_POT.get()),
                List.copyOf(inputs), result.copy(), batch.dose(),
                Component.translatable("journal.pyrion.brew_fluids", Apothecary.WATER, batch.dose())));
    }

    private void steel(String key, SteelFurnace.Recipe recipe) {
        add(key, new Page(Layout.STEEL, new ItemStack(Pyrion.STEEL_FURNACE.get()),
                List.of(single(recipe.metal()), single(recipe.additive())), new ItemStack(recipe.product()),
                SteelFurnace.FLUID_COST));
    }

    private static List<String> names(String chapter) {
        return switch (chapter) {
            case "jade" -> List.of("jadevein_planks");
            case "frame" -> List.of("wooden_frame");
            case "totem" -> List.of("pyrion_totem");
            case "study" -> List.of("research_table", "crucible");
            case "material/glue" -> List.of("brew_pot", "brew/glue");
            case "ingot" -> List.of("steel_ingot");
            case "ore" -> List.of("crystal_smelting", "crystal_blasting", "crushed_raw_pyrion", "hand_wash",
                    "crushing/raw_pyrion", "splashing/crushed_raw_pyrion");
            case "hammer" -> List.of("simple_anvil", "smithing_hammer", "copper_plate", "iron_plate", "crushed_raw_pyrion");
            case "stock" -> List.of("wooden_frame", "unfired_brick", "firebrick", "copper_band", "jadevein_planks", "redheart_planks");
            case "kiln" -> List.of("kiln_core", "crystal_smelting", "crystal_blasting");
            case "ports", "supply" -> List.of("pyrion_pipe", "wrench", "stock_board");
            case "tank" -> List.of("pyrion_tank", "copper_band");
            case "steel" -> List.of("pyrion_blast_furnace", "steel_ingot", "hand_crank");
            case "gear" -> List.of("redheart_grip", "pyrion_steel_pickaxe", "pyrion_steel_axe", "pyrion_steel_sword",
                    "pyrion_steel_shovel", "pyrion_steel_hoe", "pyrion_steel_shield", "pyrion_steel_helmet",
                    "pyrion_steel_chestplate", "pyrion_steel_leggings", "pyrion_steel_boots",
                    "pyrion_steel_spear", "pyrion_steel_bow", "pyrion_steel_crossbow");
            case "curios" -> List.of("wind_pendant", "amber_bracelet", "antler_pendant", "ring_iron_cuff",
                    "jade_pendant", "tide_bracelet", "feather_belt", "ice_pendant", "garnet_bracer");
            case "automation", "create_drive" -> List.of("hand_crank", "drive_shaft", "gearbox", "water_wheel");
            case "trouble" -> List.of("water_wheel", "wheel_hub", "wrench");
            case "lantern" -> List.of("pyrion_lantern");
            case "compass" -> List.of("pyrion_compass");
            case "gate" -> List.of("grove_sill", "jadevein_planks", "pyrion_totem");
            case "walk", "canopy" -> List.of("pyrion_totem");
            case "gather" -> List.of("forging/ring_spring", "ring_iron_smelting", "ring_iron_blasting",
                    "forging/horizon_springs");
            case "grotto" -> List.of("ring_iron_smelting", "ring_iron_blasting");
            case "home", "bench" -> List.of("forging_table", "forging/core");
            case "assembly", "tower", "horizontal" -> List.of("sail_hub", "sail_spar", "sail_canvas",
                    "gearbox", "hand_crank", "wrench", "mist_duct", "mist_still", "pyrion_tank");
            case "forest_spar" -> List.of("laminated_sail_spar", "sail_spar", "silverwillow_planks", "inkplume_planks");
            case "wildlife" -> List.of("silk_canvas", "sail_canvas", "silk_from_palm");
            case "enricher" -> List.of("mist_still", "mist_duct", "pyrion_pipe");
            case "drift_shore" -> List.of("husk_lamp", "fruit_husk", "peel_driftfruit");
            case "cave_lamp" -> List.of("forging/ring_spring", "forging/cave_lamp");
            case "prepare" -> List.of("pyrion_totem", "pyrion_steel_shield", "resonant_fruit", "glowfruit", "glowfruit_from_pond_star");
            case "undergrove" -> List.of("glowfruit", "glowfruit_from_pond_star", "pyrion_steel_shield");
            case "parts" -> List.of("forging/plate", "forging/focus", "forging/tidal_focus");
            case "kettle" -> List.of("mechanical_brew_pot", "mix/glow", "pyrion_pipe", "drive_shaft");
            case "drive" -> List.of("forging/core", "forging/plate", "forging/focus", "forging/tidal_focus");
            case "upgrade" -> List.of("forging/upgrade", "forging/core", "sail_hub");
            case "tools" -> List.of("forging/driven_pickaxe", "forging/driven_axe", "forging/driven_shovel", "forging/driven_hoe",
                    "streak_powder", "crushing/streak_heart", "advanced/streak_flux", "streak_steel_ingot");
            case "wave" -> List.of("forging/driven_sword");
            case "hunt" -> List.of("pyrion_steel_spear", "pyrion_steel_bow", "pyrion_steel_crossbow",
                    "forging/driven_spear", "forging/driven_bow", "forging/driven_crossbow");
            case "stag" -> List.of("resonant_fruit", "pyrion_totem", "glowfruit_from_pond_star", "glowfruit", "sail_hub");
            case "lossa" -> List.of("pyrion_totem", "brew/tide", "mix/tide", "forging/tide_conch",
                    "forging/breath_garden", "stock_board");
            case "seal_guard", "seal_eel", "seal_duet" -> List.of("pyrion_totem", "brew/tide", "forging/tide_conch");
            case "bearing" -> List.of("sail_hub", "antler_pendant", "forging/upgrade",
                    "forging/woodland_glowfruit_batch", "forging/woodland_resonant_batch");
            case "armor" -> List.of("forging/driven_helmet", "forging/driven_chestplate",
                    "forging/driven_leggings", "forging/driven_boots");
            case "outfitting" -> List.of("assembly_table", "forging/driven_helmet", "forging/driven_chestplate",
                    "forging/driven_leggings", "forging/driven_boots", "forging/focus",
                    "forging/ring_spring", "forging/horizon_springs", "forging/woodland_spare_springs",
                    "forging/horizon_core", "forging/tidal_focus");
            case "golem" -> List.of("pyrion_totem", "pyrion_steel_shield", "assembly_table", "forging/horizon_core",
                    "forging/driven_helmet", "forging/woodland_spare_springs");
            case "refill", "flask" -> List.of("forging/field_flask");
            case "parry" -> List.of("pyrion_steel_shield");
            case "recoil" -> List.of("forging/driven_shield");
            default -> List.of();
        };
    }

    List<Page> pagesFor(GuideRoute.Node node) {
        var study = node.study();
        if (study == null) {
            if (node.material()) {
                var result = new ArrayList<>(making(new ItemStack(node.icon())));
                if (node.key().equals("material/thread")) result.addAll(making(new ItemStack(AlchemyMaterials.LEATHER.get())));
                for (var name : List.of("research_table", "crucible", "brew_pot", "research_note")) {
                    if (pages.containsKey(name)) result.add(pages.get(name));
                }
                return result;
            }
            if (node.essence() != null) {
                var vial = new ItemStack(node.essence().vial.get());
                var result = new ArrayList<>(making(vial));
                if (result.isEmpty()) {
                    for (var name : List.of("research_table", "brew_pot", "sealed_vial")) {
                        if (pages.containsKey(name)) result.add(pages.get(name));
                    }
                } else {
                    for (var region : Infusion.values()) {
                        if (region.essence() == node.essence()) addRegionalRecipes(result, region);
                    }
                }
                for (var receiver : WorkshopMaterials.CARRIERS) {
                    var product = Alchemy.recipes().product(vial, new ItemStack(receiver), null);
                    if (product != null) result.addAll(making(new ItemStack(product)));
                }
                return result;
            }
            return chapter(node.key());
        }
        if (!study.tabletop()) return List.of();
        if (study.infusion != null) {
            // The unfiltered draught cannot substitute for an extract in a core.
            var region = study.infusion;
            var result = new ArrayList<>(making(new ItemStack(region.essence().vial.get())));
            result.addAll(making(new ItemStack(region.module.get())));
            if (!result.isEmpty()) {
                var tool = region.essence().tool.item.get();
                result.addAll(making(new ItemStack(tool)));
                result.addAll(making(new ItemStack(Pyrion.VIAL.get())));
            }
            addRegionalRecipes(result, region);
            // Raw-material jobs do not depend on learning the region's draught.
            var sample = new ItemStack(region.sample.get());
            for (String key : List.of("forging/horizon_springs", "forging/tidal_focus")) {
                var job = pages.get(key);
                if (job != null && job.cells().stream().anyMatch(cell -> cell.ingredient().test(sample))) {
                    result.add(job);
                }
            }
            for (String key : List.of("crucible", "research_table")) {
                if (pages.containsKey(key)) result.add(pages.get(key));
            }
            return result;
        }
        var names = switch (study) {
            case APPARITION -> List.of("research_table", "brew/ink", "mix/ink", "research_note", "research/grove_page", "research/moth_page");
            case RESONANCE -> List.of("research_table", "forging/ring_spring", "ring_iron_smelting", "forging/horizon_springs");
            case ALCHEMY -> List.of("brew_pot", "sealed_vial", "brew/glow", "research_table", "crucible",
                    "alchemy_prism", "root_sieve", "alembic", "vial_rack", "mechanical_brew_pot", "mix/glow");
            default -> List.<String>of();
        };
        return names.stream().filter(pages::containsKey).map(pages::get).toList();
    }

    private void addRegionalRecipes(List<Page> result, Infusion region) {
        result.addAll(making(new ItemStack(region.plate.get())));
        result.addAll(making(new ItemStack(region.vial.get())));
    }

    List<Page> chapter(String key) {
        if (key.equals("outfitting")) {
            var result = new ArrayList<Page>();
            names(key).stream().filter(pages::containsKey).map(pages::get).forEach(result::add);
            for (var core : InlayCore.values()) result.addAll(making(new ItemStack(core.get())));
            return result;
        }
        return names(key).stream().filter(pages::containsKey).map(pages::get).toList();
    }

    List<Page> opening(String key) {
        var names = switch (key) {
            case "ore" -> List.of("crystal_smelting");
            case "hammer" -> List.of("simple_anvil", "smithing_hammer", "copper_plate", "iron_plate");
            case "kiln" -> List.of("kiln_core", "unfired_brick", "firebrick");
            case "tank" -> List.of("pyrion_tank", "copper_band", "pyrion_pipe");
            case "steel" -> List.of("pyrion_blast_furnace", "minecraft:blast_furnace", "steel_ingot");
            case "crank" -> List.of("drive_shaft", "hand_crank", "steel_ingot");
            default -> names(key);
        };
        return names.stream().filter(pages::containsKey).map(pages::get).toList();
    }

    List<Page> making(ItemStack stack) { return sources.getOrDefault(stack.getItem(), List.of()); }

    private void add(String name, Page page) {
        pages.put(name, page);
    }

    private static Material single(Item item) { return new Material(Ingredient.of(item), 1); }

    private void read(Level level, ResourceLocation id) {
        var holder = level.getRecipeManager().byKey(id).orElse(null);
        if (holder == null) return;
        var recipe = holder.value();
        var result = recipe.getResultItem(level.registryAccess());
        if (result.isEmpty()) return;
        String key = id.toString();
        if (id.getNamespace().equals(Pyrion.ID)) key = id.getPath();
        if (recipe instanceof ResearchPlan plan) {
            var cells = plan.cells().stream().map(cell -> new Material(cell.ingredient(), 1)).toList();
            int amount = plan.cells().stream().mapToInt(ResearchPlan.Cell::pyrion).sum();
            add(key, new Page(Layout.TABLE, new ItemStack(Pyrion.RESEARCH_TABLE.get()), cells, result, amount));
        } else if (recipe instanceof ForgingPlan plan) {
            if (EquipmentAssembly.isEquipment(plan)) {
                var cells = new ArrayList<Material>();
                cells.add(plan.inputs.getFirst());
                cells.addAll(plan.assemblyGrid());
                add(key, new Page(Layout.EQUIP, new ItemStack(Pyrion.ASSEMBLY_TABLE.get()), cells, result, plan.cost));
            } else {
                add(key, new Page(Layout.FORGE, new ItemStack(Pyrion.FORGING_TABLE.get()), plan.inputs, result, plan.cost));
            }
        } else if (recipe instanceof AbstractCookingRecipe) {
            var station = recipe.getType() == RecipeType.BLASTING ? Items.BLAST_FURNACE : Items.FURNACE;
            add(key, new Page(Layout.COOK, new ItemStack(station),
                    List.of(new Material(recipe.getIngredients().getFirst(), 1)), result, 0));
        } else if (Pyrion.withCreate() && (key.equals("crushing/raw_pyrion") || key.equals("crushing/streak_heart")
                || key.equals("splashing/crushed_raw_pyrion"))) {
            var page = CreateProcessing.page(recipe, result, key.startsWith("splashing/"));
            if (page != null) add(key, page);
        } else if (recipe instanceof CraftingRecipe) {
            var input = recipe.getIngredients();
            int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
            int height = recipe instanceof ShapedRecipe shaped ? shaped.getHeight() : (input.size() + 2) / 3;
            if (width < 1 || width > 3 || height < 1 || height > 3) return;
            var grid = NonNullList.withSize(9, Material.EMPTY);
            for (int i = 0; i < input.size(); i++) {
                if (input.get(i).isEmpty()) continue;
                int x = i % width + (3 - width) / 2;
                int y = i / width + (3 - height) / 2;
                grid.set(y * 3 + x, new Material(input.get(i), 1));
            }
            var layout = recipe instanceof ShapedRecipe ? Layout.GRID : Layout.MIX;
            add(key, new Page(layout, new ItemStack(Items.CRAFTING_TABLE), grid, result, 0));
        }
    }

    // Keep Create's recipe classes out of the standalone journal's class loader.
    private static final class CreateProcessing {
        static Page page(net.minecraft.world.item.crafting.Recipe<?> recipe, ItemStack result, boolean wash) {
            if (!(recipe instanceof com.simibubi.create.content.processing.recipe.ProcessingRecipe<?, ?> process)
                    || process.getIngredients().size() != 1) return null;
            var station = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create",
                    wash ? "encased_fan" : "crushing_wheel"));
            var cells = List.of(new Material(process.getIngredients().getFirst(), 1));
            if (!wash) return new Page(Layout.CRUSH, new ItemStack(station), cells, result, 0,
                    Component.translatable("journal.pyrion.crusher"));
            var outputs = process.getRollableResults();
            var note = Component.translatable("journal.pyrion.wash");
            if (outputs.size() == 2 && ItemStack.isSameItemSameComponents(result, outputs.get(1).getStack())) {
                var bonus = outputs.get(1);
                note.append(" · " + Math.round(bonus.getChance() * 100) + "% +" + bonus.getStack().getCount());
            }
            return new Page(Layout.WASH, new ItemStack(station), cells, result, 0, note);
        }
    }
}
