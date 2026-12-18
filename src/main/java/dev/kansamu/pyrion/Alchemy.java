package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** One reaction table for both kettles. Inventory state and costs belong to the kettle. */
final class Alchemy {
    enum Tool {
        PRISM("alchemy_prism"), ROOT("root_sieve"), STILL("alembic");

        final Supplier<Item> item;

        Tool(String id) {
            item = Pyrion.ITEMS.registerSimpleItem(id);
        }

        Essence example() {
            return switch (this) {
                case PRISM -> Essence.LIGHT;
                case ROOT -> Essence.GROWTH;
                case STILL -> Essence.ECHO;
            };
        }

        static Tool of(ItemStack stack) {
            if (!stack.isEmpty()) {
                for (var tool : ALL_TOOLS) if (stack.is(tool.item.get())) return tool;
            }
            return null;
        }
    }

    enum Essence {
        LIGHT(0xf0d863, Tool.PRISM),
        GROWTH(0x85cf52, Tool.ROOT),
        CRYSTAL(0xbd91f3, Tool.PRISM),
        BOND(0xe79c39, Tool.ROOT),
        KINDLE(0xfe7931, Tool.STILL),
        CONDUCT(0xe08c67, Tool.PRISM),
        ECHO(0xf2b051, Tool.STILL),
        IMPRINT(0xce79bd, Tool.PRISM),
        FLOAT(0xf2db9d, Tool.STILL),
        NIGHT(0x8781e7, Tool.PRISM),
        LURE(0xffd5ad, Tool.ROOT),
        DEW(0x5aace5, Tool.ROOT),
        TIDE(0x69c8df, Tool.STILL),
        FILTER(0x79b19d, Tool.ROOT),
        WIND(0xabd690, Tool.STILL),
        FEATHER(0xcee6ef, Tool.STILL),
        WARMTH(0xf38f92, Tool.STILL),
        PRESERVE(0x9fbef5, Tool.ROOT),
        WARD(0xe35538, Tool.ROOT),
        HEAT(0xfc684d, Tool.STILL),
        GUIDE(0xfec054, LIGHT, ECHO),
        DREAM(0xba88ea, IMPRINT, NIGHT),
        BUBBLE(0x92daf3, TIDE, FLOAT),
        EMBER(0xff935e, PRESERVE, HEAT);

        final int tint;
        final Tool tool;
        final Essence first;
        final Essence second;
        final Supplier<SampleVial> vial;

        Essence(int tint, Tool tool) {
            this(tint, tool, null, null);
        }

        Essence(int tint, Essence first, Essence second) {
            this(tint, null, first, second);
        }

        Essence(int tint, Tool tool, Essence first, Essence second) {
            this.tint = tint;
            this.tool = tool;
            this.first = first;
            this.second = second;
            vial = Pyrion.ITEMS.register("essence_" + key(), () -> new SampleVial(this));
        }

        String key() { return name().toLowerCase(Locale.ROOT); }

        static Essence of(ItemStack stack) {
            return stack.getItem() instanceof SampleVial sample ? sample.essence : null;
        }
    }

    static final List<Tool> ALL_TOOLS = List.of(Tool.values());
    static final List<Essence> ESSENCES = List.of(Essence.values());
    static final DeferredBlock<GlowThread> THREAD = Pyrion.BLOCKS.register("glow_thread", GlowThread::new);
    static final DeferredBlock<TransparentBlock> GLASS = Pyrion.BLOCKS.register("glow_glass", () ->
            new TransparentBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).lightLevel(state -> 11)));
    static final DeferredBlock<NurserySoil> SOIL = Pyrion.BLOCKS.register("nursery_soil", NurserySoil::new);

    static void register() {
        Pyrion.ITEMS.registerSimpleBlockItem(THREAD);
        Pyrion.ITEMS.registerSimpleBlockItem(GLASS);
        Pyrion.ITEMS.registerSimpleBlockItem(SOIL);
    }

    static void display(CreativeModeTab.Output output) {
        for (var tool : ALL_TOOLS) output.accept(tool.item.get());
        for (var essence : ESSENCES) output.accept(essence.vial.get());
        output.accept(THREAD.get());
        output.accept(GLASS.get());
        output.accept(SOIL.get());
    }

    record Source(Item item, Essence essence) {
        String key() {
            return essence.key() + "/" + BuiltInRegistries.ITEM.getKey(item);
        }
    }

    private final Map<Item, Map<Tool, Essence>> raw = new IdentityHashMap<>();
    private final Map<Item, ItemStack> materialSubstitutes = Map.of(
            Essence.BOND.vial.get(), new ItemStack(Items.CLAY_BALL),
            Essence.CRYSTAL.vial.get(), new ItemStack(Items.AMETHYST_SHARD),
            Essence.CONDUCT.vial.get(), new ItemStack(Items.REDSTONE));
    final List<Source> sources = new ArrayList<>();
    private final List<Reaction> reactions = new ArrayList<>();

    // Resolve block items only after both registries are populated.
    private static final class Holder {
        static final Alchemy RECIPES = new Alchemy();
    }

    static Alchemy recipes() { return Holder.RECIPES; }

    static Component researchHint(String node) {
        var hint = Component.translatable(Pyrion.RESEARCH_TABLE.get().getDescriptionId())
                .append(" · ").append(WorkshopKnowledge.title(node));
        if (node.equals("glue") || node.equals("thread")) {
            var tree = node.equals("glue") ? WorkshopTrees.JADEVEIN : WorkshopTrees.REDHEART;
            return hint.append(" · ").append(tree.sapling.get().asItem().getDescription());
        }
        for (var source : recipes().sources) {
            if (source.essence().key().equals(node)) return hint.append(" · ").append(source.item().getDescription());
        }
        for (var fusion : ESSENCES) {
            if (fusion.first != null && fusion.key().equals(node)) {
                return hint.append(" · ").append(WorkshopKnowledge.title(fusion.first.key()))
                        .append(" + ").append(WorkshopKnowledge.title(fusion.second.key()));
            }
        }
        return hint;
    }

    private Alchemy() {
        source(Items.GLOW_BERRIES, Essence.LIGHT);
        source(Items.GLOW_BERRIES, Essence.GROWTH);
        source(Items.AMETHYST_SHARD, Essence.CRYSTAL);
        source(Items.HONEYCOMB, Essence.BOND);
        source(Items.BLAZE_POWDER, Essence.KINDLE);
        source(Items.COPPER_INGOT, Essence.CONDUCT);
        source(Pyrion.RING_BLOOM.get(), Essence.ECHO);
        source(Pyrion.GLOW_AMBER.get(), Essence.IMPRINT);
        source(Pyrion.FRUIT_HUSK.get(), Essence.FLOAT);
        source(ForestFlora.MOON_CORAL.block.get(), Essence.NIGHT);
        source(ForestFlora.MOTH_LILY.block.get(), Essence.LURE);
        source(ForestFlora.RAIN_CUP.block.get(), Essence.DEW);
        source(Pyrion.TIDE_PEARL.get(), Essence.TIDE);
        source(Pyrion.PEARL_REEF.get(), Essence.FILTER);
        source(Pyrion.WIND_FLOSS.get(), Essence.WIND);
        source(HorizonMaterials.CLOUD_BLOOM.get(), Essence.FEATHER);
        source(Pyrion.WIND_TUFF.get(), Essence.FEATHER);
        source(Pyrion.FROST_RESIN.get(), Essence.WARMTH);
        source(Pyrion.RESIN_ICE.get(), Essence.PRESERVE);
        source(HorizonMaterials.SULFUR.get(), Essence.WARD);
        source(HorizonMaterials.SINTER.get(), Essence.HEAT);
        source(Items.GLOW_INK_SAC, Essence.LIGHT);
        source(Pyrion.RING_BLOOM.get(), Essence.IMPRINT);
        indexReactions();
    }

    private record Reaction(Item source, Item receiver, Tool tool, Item result) {}

    // Probe the same product function used at completion once, including substitutes and both fusion orders.
    private void indexReactions() {
        var ingredients = new LinkedHashSet<>(raw.keySet());
        ingredients.add(Items.INK_SAC);
        ingredients.add(Pyrion.VIAL.get());
        ingredients.addAll(WorkshopMaterials.CARRIERS);
        for (var batch : WorkshopMaterials.batches()) {
            ingredients.add(batch.source());
            ingredients.add(batch.receiver());
        }
        for (var essence : ESSENCES) if (essence.tool != null) ingredients.add(essence.vial.get());
        var stacks = ingredients.stream().map(ItemStack::new).toList();
        var vial = new ItemStack(Pyrion.VIAL.get());
        for (var input : stacks) {
            if (!source(input)) continue;
            indexReaction(input, ItemStack.EMPTY, null);
            for (var other : stacks) {
                if (receiver(other)) indexReaction(input, other, null);
            }
            for (var tool : ALL_TOOLS) indexReaction(input, vial, tool);
        }
    }

    private void indexReaction(ItemStack source, ItemStack receiver, Tool tool) {
        var result = product(source, receiver, tool);
        if (result != null) reactions.add(new Reaction(source.getItem(), receiver.getItem(), tool, result));
    }

    // Keep sample substitutions separate from loose materials because their empty-vial outputs differ.
    List<WorkshopMaterials.Batch> bottledMaterials() {
        var batches = new ArrayList<WorkshopMaterials.Batch>();
        for (var reaction : reactions) {
            var key = WorkshopMaterials.key(reaction.result());
            if (key == null || WorkshopMaterials.returnedVials(reaction.source(), reaction.receiver(), reaction.result()) == 0) {
                continue;
            }
            batches.add(new WorkshopMaterials.Batch(key, reaction.source(), reaction.receiver(), reaction.result()));
        }
        return batches;
    }

    boolean canComplete(ItemStack source, ItemStack receiver, Tool tool, Predicate<Item> allowed) {
        for (var reaction : reactions) {
            if (!source.isEmpty() && !source.is(reaction.source())) continue;
            if (!receiver.isEmpty() && !receiver.is(reaction.receiver())) continue;
            if (reaction.receiver() == Pyrion.VIAL.get() && reaction.tool() != tool) {
                // An empty rim can still take a tool before the second ingredient is added.
                if (tool != null || !source.isEmpty() && !receiver.isEmpty()) continue;
            }
            if (allowed.test(reaction.result())) return true;
        }
        return false;
    }

    private void source(ItemLike material, Essence essence) {
        var item = material.asItem();
        var byTool = raw.computeIfAbsent(item, ignored -> new EnumMap<>(Tool.class));
        if (item == Items.AIR || byTool.putIfAbsent(essence.tool, essence) != null) {
            throw new IllegalStateException("Invalid extraction for " + item + " with " + essence.tool);
        }
        sources.add(new Source(item, essence));
    }

    boolean source(ItemStack stack) {
        var bottled = Essence.of(stack);
        return stack.is(Items.INK_SAC) || raw.containsKey(stack.getItem()) || bottled != null && bottled.tool != null
                || WorkshopMaterials.source(stack);
    }

    static boolean receiver(ItemStack stack) {
        var bottled = Essence.of(stack);
        return WorkshopMaterials.receiver(stack) || stack.is(Pyrion.VIAL.get()) || stack.is(Items.GLASS)
                || stack.is(Items.STRING) || stack.is(Items.DIRT) || bottled != null && bottled.tool != null;
    }

    Essence extract(ItemStack input, Tool tool) {
        var properties = raw.get(input.getItem());
        return properties == null || tool == null ? null : properties.get(tool);
    }

    private boolean provides(ItemStack input, Essence property) {
        return Essence.of(input) == property || extract(input, property.tool) == property;
    }

    ItemStack materialIngredient(ItemStack stack) {
        return materialSubstitutes.getOrDefault(stack.getItem(), stack);
    }

    Item product(ItemStack input, ItemStack receiver, Tool tool) {
        if (input.is(Items.INK_SAC) && receiver.isEmpty()) return AlchemyMaterials.INK.get();
        if (input.isEmpty() || receiver.isEmpty()) return null;
        if (receiver.is(Pyrion.VIAL.get())) {
            if (tool == null) return SampleVial.from(input);
            var extracted = extract(input, tool);
            return extracted == null ? null : extracted.vial.get();
        }
        var material = WorkshopMaterials.product(materialIngredient(input), materialIngredient(receiver));
        if (material != null) return material;
        var other = Essence.of(receiver);
        if (other != null) {
            var first = Essence.of(input);
            if (first == null) return null;
            for (var fusion : ESSENCES) {
                if (fusion.first == first && fusion.second == other || fusion.second == first && fusion.first == other) {
                    return fusion.vial.get();
                }
            }
            return null;
        }
        if (receiver.is(Items.STRING) && provides(input, Essence.LIGHT)) return THREAD.get().asItem();
        if (receiver.is(Items.GLASS) && provides(input, Essence.LIGHT)) return GLASS.get().asItem();
        if (receiver.is(Items.DIRT) && provides(input, Essence.GROWTH)) return SOIL.get().asItem();
        return null;
    }
}
