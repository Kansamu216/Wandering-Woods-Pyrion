package dev.kansamu.pyrion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** Ordered slots. Every consumer queries the active world's data-pack recipes. */
final class ForgingPlan implements Recipe<ForgingPlan.Input> {
    record Input(Container slots) implements RecipeInput {
        @Override public ItemStack getItem(int i) { return slots.getItem(i); }
        @Override public int size() { return ForgingTable.OUTPUT; }
    }

    record Material(Ingredient ingredient, int count) {
        static final Material EMPTY = new Material(Ingredient.EMPTY, 0);

        List<ItemStack> alternatives() {
            return java.util.Arrays.stream(ingredient.getItems()).map(stack -> stack.copyWithCount(count)).toList();
        }

        static final Codec<Material> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Material::ingredient),
                Codec.intRange(1, 99).optionalFieldOf("count", 1).forGetter(Material::count)
        ).apply(builder, Material::new));
    }

    enum Operation implements net.minecraft.util.StringRepresentable {
        GENERIC, ROLLING, INLAY, ASSEMBLY, FITTING;

        private static final Operation[] TYPES = values();

        static Operation fromId(int id) { return id < 0 || id >= TYPES.length ? GENERIC : TYPES[id]; }
        int strikeEvent(int strike) { return (ordinal() << 3) | strike; }
        static Operation fromEvent(int event) { return fromId(event >> 3); }
        static int strikeNumber(int event) { return event & 7; }

        static final Codec<Operation> CODEC = net.minecraft.util.StringRepresentable.fromEnum(Operation::values);
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    private static final class Format {
        private static final MapCodec<ForgingPlan> CODEC = RecordCodecBuilder.mapCodec(builder -> builder.group(
                Material.CODEC.listOf(1, ForgingTable.OUTPUT).fieldOf("inputs").forGetter(plan -> plan.inputs),
                Codec.intRange(0, ForgingTable.CAPACITY).fieldOf("pyrion").forGetter(plan -> plan.cost),
                Codec.intRange(1, 32767).fieldOf("ticks").forGetter(plan -> plan.ticks),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(plan -> plan.output),
                Codec.BOOL.optionalFieldOf("upgrade", false).forGetter(plan -> plan.upgrade),
                Operation.CODEC.optionalFieldOf("operation", Operation.GENERIC).forGetter(plan -> plan.operation)
        ).apply(builder, ForgingPlan::new));
        static final StreamCodec<RegistryFriendlyByteBuf, ForgingPlan> STREAM = ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());
    }

    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Pyrion.ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Pyrion.ID);
    static final Supplier<RecipeType<ForgingPlan>> TYPE = TYPES.register("forging", () -> new RecipeType<ForgingPlan>() {
        @Override public String toString() { return "pyrion:forging"; }
    });
    private static final Supplier<RecipeSerializer<ForgingPlan>> SERIALIZER = SERIALIZERS.register("forging", () -> new RecipeSerializer<ForgingPlan>() {
        @Override public MapCodec<ForgingPlan> codec() { return Format.CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ForgingPlan> streamCodec() { return Format.STREAM; }
    });

    static void register(IEventBus bus) {
        TYPES.register(bus);
        SERIALIZERS.register(bus);
    }

    final int cost, ticks;
    final boolean upgrade;
    final Operation operation;
    private final ItemStack output;
    private final boolean equipment;
    final List<Material> inputs;

    ForgingPlan(List<Material> inputs, int cost, int ticks, ItemStack output, boolean upgrade, Operation operation) {
        this.operation = operation;
        this.inputs = List.copyOf(inputs);
        this.cost = cost;
        this.ticks = ticks;
        this.output = output;
        this.upgrade = upgrade;
        this.equipment = EquipmentAssembly.isEquipment(this);
    }

    static List<RecipeHolder<ForgingPlan>> plans(Level level) {
        return level.getRecipeManager().getAllRecipesFor(TYPE.get());
    }

    static boolean accepts(Level level, int slot, ItemStack stack) {
        if (level == null || slot < 0 || slot >= ForgingTable.OUTPUT) return false;
        for (var holder : plans(level)) if (holder.value().forgeAllows(slot, stack)) return true;
        return false;
    }

    // Permit partial recipes in any delivery order, including a shared last ingredient.
    static boolean canFeed(Level level, Container inventory, int slot, ItemStack incoming) {
        if (level == null || slot < 0 || slot >= ForgingTable.OUTPUT || incoming.isEmpty()) return false;
        for (var holder : plans(level)) {
            var plan = holder.value();
            if (plan.forgeAllows(slot, incoming) && plan.compatibleExcept(inventory, slot)) return true;
        }
        return false;
    }

    // Assembly shares the ingredients. Only the forge applies its station filter here.
    private boolean forgeAllows(int slot, ItemStack stack) {
        return !equipment && allows(slot, stack);
    }

    boolean allows(int slot, ItemStack stack) {
        if (slot >= inputs.size()) return false;
        if (upgrade && slot == 0 && !stack.is(Pyrion.HUB.get().asItem())) return false;
        return inputs.get(slot).ingredient().test(stack);
    }

    static RecipeHolder<ForgingPlan> find(Level level, Container inventory) {
        if (level == null) return null;
        if (inventory.getItem(0).isEmpty()) {
            if (!hasInputs(inventory)) return null;
            // A shared ingredient must not select an arbitrary product.
            RecipeHolder<ForgingPlan> candidate = null;
            for (var holder : plans(level)) {
                if (!holder.value().compatibleExcept(inventory, -1)) continue;
                if (candidate != null) return null;
                candidate = holder;
            }
            return candidate;
        }
        RecipeHolder<ForgingPlan> best = null;
        int bestScore = -1;
        for (var holder : plans(level)) {
            var plan = holder.value();
            if (!plan.forgeAllows(0, inventory.getItem(0))) continue;
            int score = plan.ready(inventory) ? 2 : plan.compatibleExcept(inventory, -1) ? 1 : 0;
            if (score > bestScore || (score == bestScore && holder.id().compareTo(best.id()) < 0)) {
                best = holder;
                bestScore = score;
            }
        }
        return best;
    }

    static boolean hasInputs(Container inventory) {
        for (int i = 0; i < ForgingTable.OUTPUT; i++) {
            if (!inventory.getItem(i).isEmpty()) return true;
        }
        return false;
    }

    // A manual swap replaces the destination stack. Only the other slots constrain it.
    private boolean compatibleExcept(Container inventory, int replacedSlot) {
        for (int i = 0; i < ForgingTable.OUTPUT; i++) {
            if (i == replacedSlot) continue;
            var stack = inventory.getItem(i);
            if (!stack.isEmpty() && !forgeAllows(i, stack)) return false;
        }
        return true;
    }

    boolean ready(Container inventory) { return ready(new Input(inventory)); }

    @Override public boolean matches(Input input, Level level) { return ready(input); }

    private boolean ready(Input input) {
        if (upgrade && (!output.is(Pyrion.PRECISION_HUB.get().asItem()) || output.getCount() != 1)) return false;
        for (int i = 0; i < input.size(); i++) {
            var stack = input.getItem(i);
            if (i >= inputs.size()) {
                if (!stack.isEmpty()) return false;
            } else if (!forgeAllows(i, stack) || stack.getCount() < inputs.get(i).count()) return false;
        }
        return true;
    }

    // Both the journal and JEI show the equipment separately, to the left of this example grid.
    List<Material> assemblyGrid() {
        boolean split = output.getItem() instanceof PyrionArmor && inputs.size() == 4
                && inputs.get(2).count() == 2 && inputs.get(2).ingredient().test(new ItemStack(Pyrion.STEEL_PLATE.get()));
        var grid = NonNullList.withSize(9, Material.EMPTY);
        if (split) {
            var plate = new Material(inputs.get(2).ingredient(), 1);
            grid.set(1, inputs.get(3));
            grid.set(3, plate);
            grid.set(4, inputs.get(1));
            grid.set(5, plate);
        } else {
            for (int i = 1; i < inputs.size(); i++) grid.set(i + 2, inputs.get(i));
        }
        return grid;
    }

    List<ItemStack> alternatives(int slot) {
        if (slot >= inputs.size()) return List.of();
        return inputs.get(slot).alternatives();
    }

    ItemStack ingredient(int slot) {
        var choices = alternatives(slot);
        return choices.isEmpty() ? ItemStack.EMPTY : choices.getFirst();
    }

    @Override public NonNullList<Ingredient> getIngredients() {
        var list = NonNullList.<Ingredient>create();
        for (var material : inputs) list.add(material.ingredient());
        return list;
    }

    @Override public boolean isSpecial() { return true; }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result(); }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return assemble(input.getItem(0)); }
    @Override public RecipeType<?> getType() { return TYPE.get(); }
    @Override public RecipeSerializer<?> getSerializer() { return SERIALIZER.get(); }

    CompoundTag definition(HolderLookup.Provider registries) {
        var tag = (CompoundTag) Format.CODEC.codec().encodeStart(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), this).getOrThrow();
        // Presentation changes must not invalidate saved work.
        tag.remove("operation");
        return tag;
    }

    ItemStack result() { return output.copy(); }

    ItemStack assemble(ItemStack input) {
        var product = result();
        if ((product.getItem() instanceof PyrionArmor && input.getItem() instanceof net.minecraft.world.item.ArmorItem)
                || (DrivenTools.isTool(product) && input.getItem() instanceof net.minecraft.world.item.TieredItem)
                || (HuntingGear.driven(product) && product.getItem().getClass() == input.getItem().getClass())
                || (product.is(PyrionShield.DRIVEN.get()) && input.is(PyrionShield.STEEL.get()))) {
            GearCharge.inherit(input, product);
        }
        return product;
    }

    void consume(Container inventory) {
        for (int i = 0; i < inputs.size(); i++) inventory.removeItem(i, inputs.get(i).count());
    }
}
