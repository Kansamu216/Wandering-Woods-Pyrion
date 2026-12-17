package dev.kansamu.pyrion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The first ingredient starts the study. Cell coordinates illustrate one arrangement in the journal. */
record ResearchPlan(FieldStudy study, Finding finding, List<Cell> cells, List<Beat> beats, Optional<ItemStack> result)
        implements Recipe<ResearchPlan.Input> {
    enum Finding implements StringRepresentable {
        OBSERVATION(FieldStudy.OBSERVATION), CONTROL(FieldStudy.SAMPLE), RESPONSE(FieldStudy.APPLICATION);

        final int bit;
        Finding(int bit) { this.bit = bit; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    enum Motion implements StringRepresentable {
        REST, PLUCK, WAVE, BLOOM, PULSE, INSCRIBE, TREE, VEIN, TRACE, INFUSE;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    record Cell(int forward, int right, Ingredient ingredient, boolean consume, int pyrion) {
        static final Codec<Cell> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                Codec.intRange(-8, 8).fieldOf("forward").forGetter(Cell::forward),
                Codec.intRange(-8, 8).optionalFieldOf("right", 0).forGetter(Cell::right),
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Cell::ingredient),
                Codec.BOOL.optionalFieldOf("consume", false).forGetter(Cell::consume),
                Codec.intRange(0, 1000).optionalFieldOf("pyrion", 0).forGetter(Cell::pyrion)
        ).apply(builder, Cell::new));

        boolean accepts(ItemStack stack) {
            if (!ingredient.test(stack)) return false;
            if (pyrion == 0) return true;
            if (!stack.is(Pyrion.FIELD_FLASK.get())) return false;
            var contents = new FieldFlask.Reservoir(stack).getFluidInTank(0);
            return contents.getFluid() == Pyrion.SOURCE.get() && contents.getAmount() >= pyrion;
        }
    }

    record Beat(int tick, int cell, Motion motion, int duration, Optional<SoundEvent> sound, float volume, float pitch) {
        static final Codec<Beat> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                Codec.intRange(0, 400).fieldOf("tick").forGetter(Beat::tick),
                Codec.intRange(0, 31).fieldOf("cell").forGetter(Beat::cell),
                StringRepresentable.fromEnum(Motion::values).fieldOf("motion").forGetter(Beat::motion),
                Codec.intRange(1, 63).fieldOf("duration").forGetter(Beat::duration),
                BuiltInRegistries.SOUND_EVENT.byNameCodec().optionalFieldOf("sound").forGetter(Beat::sound),
                Codec.floatRange(0, 1).optionalFieldOf("volume", .55f).forGetter(Beat::volume),
                Codec.floatRange(.5f, 2).optionalFieldOf("pitch", 1f).forGetter(Beat::pitch)
        ).apply(builder, Beat::new));
    }

    private static final Codec<FieldStudy> STUDY = Codec.STRING.comapFlatMap(key -> FieldStudy.ALL.stream()
            .filter(study -> study.key.equals(key)).findFirst().map(DataResult::success)
            .orElseGet(() -> DataResult.error(() -> "Unknown field study " + key)), study -> study.key);

    private static final MapCodec<ResearchPlan> CODEC = RecordCodecBuilder.<ResearchPlan>mapCodec(builder -> builder.group(
            STUDY.fieldOf("study").forGetter(ResearchPlan::study),
            StringRepresentable.fromEnum(Finding::values).fieldOf("finding").forGetter(ResearchPlan::finding),
            Cell.CODEC.listOf(1, 32).fieldOf("cells").forGetter(ResearchPlan::cells),
            Beat.CODEC.listOf(1, 64).fieldOf("beats").forGetter(ResearchPlan::beats),
            ItemStack.SINGLE_ITEM_CODEC.optionalFieldOf("result").forGetter(ResearchPlan::result)
    ).apply(builder, ResearchPlan::new)).validate(ResearchPlan::validate);

    private DataResult<ResearchPlan> validate() {
        if (cells.getFirst().forward != 0 || cells.getFirst().right != 0 || beats.getFirst().tick != 0) {
            return DataResult.error(() -> "Start at (0,0) on tick zero");
        }
        for (int i = 0; i < cells.size(); i++) {
            Cell cell = cells.get(i);
            if ((cell.consume || cell.pyrion > 0) && (i == 0 || result.isEmpty() || cell.consume && cell.pyrion > 0)) {
                return DataResult.error(() -> "Only a secondary sample in a transformation may be spent or drained");
            }
            if (i == 0) continue;
            boolean attached = false;
            for (Cell existing : cells.subList(0, i)) {
                int distance = Math.abs(cell.forward - existing.forward) + Math.abs(cell.right - existing.right);
                if (distance == 0) return DataResult.error(() -> "Duplicate research cell " + cell);
                if (distance == 1) attached = true;
            }
            if (!attached) return DataResult.error(() -> "Each cell must touch a previous cell " + cell);
        }
        int lastTick = -1;
        int[] busyUntil = new int[cells.size()];
        for (Beat beat : beats) {
            if (beat.cell >= cells.size() || beat.tick < lastTick || beat.tick < busyUntil[beat.cell]) {
                return DataResult.error(() -> "Invalid cell, out-of-order or overlapping research beat " + beat);
            }
            lastTick = beat.tick;
            busyUntil[beat.cell] = beat.tick + beat.duration;
        }
        return DataResult.success(this);
    }

    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Pyrion.ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Pyrion.ID);
    static final Supplier<RecipeType<ResearchPlan>> TYPE = TYPES.register("research", () -> new RecipeType<ResearchPlan>() {
        @Override public String toString() { return "pyrion:research"; }
    });
    private static final Supplier<RecipeSerializer<ResearchPlan>> SERIALIZER = SERIALIZERS.register("research",
            () -> new RecipeSerializer<ResearchPlan>() {
                private final StreamCodec<RegistryFriendlyByteBuf, ResearchPlan> stream =
                        ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());
                @Override public MapCodec<ResearchPlan> codec() { return CODEC; }
                @Override public StreamCodec<RegistryFriendlyByteBuf, ResearchPlan> streamCodec() { return stream; }
            });

    static void register(IEventBus bus) {
        TYPES.register(bus);
        SERIALIZERS.register(bus);
    }

    record Input(List<ItemStack> pieces) implements RecipeInput {
        @Override public ItemStack getItem(int index) { return pieces.get(index); }
        @Override public int size() { return pieces.size(); }
    }

    @Override public boolean matches(Input input, Level level) {
        if (input.size() != cells.size()) return false;
        for (int i = 0; i < cells.size(); i++) {
            if (!cells.get(i).accepts(input.getItem(i))) return false;
        }
        return true;
    }

    // Only the research table can transmute the touched sample into a result.
    @Override public boolean isSpecial() { return true; }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result.map(ItemStack::copy).orElse(ItemStack.EMPTY);
    }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return ItemStack.EMPTY; }
    @Override public RecipeType<?> getType() { return TYPE.get(); }
    @Override public RecipeSerializer<?> getSerializer() { return SERIALIZER.get(); }
}
