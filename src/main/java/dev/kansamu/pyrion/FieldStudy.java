package dev.kansamu.pyrion;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.state.BlockState;

/** The three illustrations also identify the field clue, sample and practical result. */
enum FieldStudy {
    ORE("ore", Pyrion.ORE, Pyrion.RAW, Pyrion.CRYSTAL),
    WOOD("gear", WorkshopTrees.REDHEART.log, WorkshopTrees.REDHEART.planks, WorkshopTrees.GRIP),
    STEEL("steel", Pyrion.STEEL_FURNACE, SteelGear.INGOT, SteelGear.PICKAXE),
    AIR("assembly", Pyrion.TOTEM, Pyrion.CANVAS, Pyrion.STILL),
    RESIN("gather", Pyrion.CICADA_SHELL, Pyrion.RING_RESIN, Pyrion.DRIVE_CORE),
    IRON("gather", Pyrion.CHIME_STONE, Pyrion.RAW_RING, Pyrion.RING_INGOT),
    HUSK("drift_shore", Pyrion.BENT_REED, Pyrion.FRUIT_HUSK, Pyrion.HUSK_LAMP),
    AMBER("tools", Pyrion.LANTERN_BED, Pyrion.GLOW_AMBER, DrivenTools.PICKAXE),
    LIGHT("cave_lamp", Pyrion.APRICOT_BRACKET, Pyrion.REED_SPRING, Pyrion.CAVE_LAMP),
    CROWN("stag", () -> Items.SWEET_BERRIES, Pyrion.SHED_CROWN, Pyrion.HUB),
    GOLEM("golem", () -> Items.ANVIL, Pyrion.GOLEM_CORE, SteelGear.DRIVEN_CHEST),
    MODULE("outfitting", Pyrion.ASSEMBLY_TABLE, InlayCore.AMPLIFY, SteelGear.DRIVEN_HELMET),
    APPARITION("gather", Pyrion.RESEARCH_TABLE, Pyrion.GROVE_PAGE, Pyrion.MOTH_PAGE),
    RESONANCE("gather", Pyrion.REED_SPRING, () -> Items.IRON_INGOT, Pyrion.RING_BLOOM),
    ALCHEMY("gather", Pyrion.BREW_POT, Pyrion.VIAL_RACK, Pyrion.STEEL_PLATE),
    ECHO(Infusion.ECHO), TIDE(Infusion.TIDE), DRIFT(Infusion.DRIFT), RIME(Infusion.RIME), CINDER(Infusion.CINDER);

    static final List<FieldStudy> ALL = List.of(values());
    static final int OBSERVATION = 1, SAMPLE = 2, APPLICATION = 4;
    final String key = name().toLowerCase(Locale.ROOT);
    final String reference;
    private final List<Supplier<? extends ItemLike>> illustrations;
    final Infusion infusion;

    FieldStudy(String reference, Supplier<? extends ItemLike> clue, Supplier<? extends ItemLike> sample,
               Supplier<? extends ItemLike> result) {
        this.reference = reference;
        infusion = null;
        illustrations = List.of(clue, sample, result);
    }

    FieldStudy(Infusion infusion) {
        this.infusion = infusion;
        reference = "gather";
        illustrations = List.of(infusion.sample, () -> infusion.essence().vial.get(), infusion.module);
    }

    int tint() { return infusion == null ? 0xffcb73 : infusion.tint; }

    Component label() { return Component.translatable("journal.pyrion." + key); }

    boolean tabletop() { return this == APPARITION || this == RESONANCE || this == ALCHEMY || infusion != null; }
    String article() { return (tabletop() ? "desk/" : "field/") + key; }

    ItemStack illustration(int stage) {
        return new ItemStack(illustrations.get(stage).get());
    }

    int evidence(long snapshot) {
        return (int) (snapshot >>> (ordinal() * 3)) & 7;
    }

    String nextArticle(long journal) {
        int seen = evidence(journal);
        boolean sampled = (seen & SAMPLE) != 0;
        boolean used = (seen & APPLICATION) != 0;
        if (this == TIDE && seen != 0 && !used) return "lossa";
        if (infusion != null) return used ? "outfitting" : null;
        return switch (this) {
            case APPARITION, RESONANCE -> null;
            case ALCHEMY -> used ? "kettle" : null;
            case ORE -> used ? "kiln" : reference;
            case WOOD -> sampled || used ? "gear" : "stock";
            case STEEL -> sampled || used ? "gear" : reference;
            case AIR -> used ? "enricher" : reference;
            case RESIN -> sampled || used ? "drive" : reference;
            case AMBER -> sampled || used ? "tools" : "grotto";
            case CROWN -> used ? "assembly" : sampled ? "bearing" : reference;
            case GOLEM -> {
                if (used) yield "refill";
                if (!sampled) yield reference;
                yield (MODULE.evidence(journal) & OBSERVATION) == 0 ? "outfitting" : "armor";
            }
            default -> reference;
        };
    }

    static FieldStudy at(BlockState state) {
        if (state.is(Pyrion.ORE.get()) || state.is(Pyrion.RICH.get())) return ORE;
        if (state.is(WorkshopTrees.REDHEART.log.get()) || state.is(WorkshopTrees.JADEVEIN.log.get())) return WOOD;
        if (state.is(Pyrion.CORE.get()) || state.is(Pyrion.STEEL_FURNACE.get())) return STEEL;
        if (state.is(Pyrion.HUB.get()) || state.is(Pyrion.PRECISION_HUB.get()) || state.is(Pyrion.STILL.get())) return AIR;
        if (state.is(Pyrion.SAP_KNOT.get()) || TotemTrace.resource(state) == Pyrion.SAP_KNOT.get()) return RESIN;
        if (state.is(Pyrion.CHIME_STONE.get()) || state.is(Pyrion.RING_ORE.get()) || state.is(Pyrion.RING_BLOOM.get())) return IRON;
        if (state.is(Pyrion.BENT_REED.get()) || state.is(Pyrion.STRANDED_FRUIT.get())
                || state.is(Pyrion.DRIFTFRUIT.get()) || Driftfruit.host(state)) return HUSK;
        if (state.is(Pyrion.LANTERN_BED.get()) || state.is(Pyrion.GLOW_AMBER.get())) return AMBER;
        if (state.is(Pyrion.CAVE_LAMP.get()) || state.is(Pyrion.APRICOT_BRACKET.get())
                || state.is(ForestFlora.HONEY_CAP.block.get())) return LIGHT;
        if (state.is(Pyrion.CROWN_STONE.get())) return CROWN;
        if (state.is(Pyrion.FORGE_SEAL.get())) return GOLEM;
        if (state.is(Pyrion.ASSEMBLY_TABLE.get())) return MODULE;
        if (state.is(Pyrion.RESEARCH_TABLE.get())) return APPARITION;
        if (state.getBlock() instanceof Apothecary || state.is(Pyrion.MECHANICAL_POT.get())) return ALCHEMY;
        if (state.is(Pyrion.PEARL_REEF.get())) return TIDE;
        if (state.is(Pyrion.WIND_FLAX.get())) return DRIFT;
        if (state.is(Pyrion.RESIN_ICE.get())) return RIME;
        if (state.is(HorizonMaterials.SULFUR_CRUST.get())) return CINDER;
        return null;
    }
}
