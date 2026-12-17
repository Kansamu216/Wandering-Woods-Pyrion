package dev.kansamu.pyrion;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Knowledge is personal. Field sightings and possession of a product never grant a recipe. */
final class WorkshopKnowledge {
    private WorkshopKnowledge() {}

    static boolean valid(String key) {
        return "glue".equals(key) || "thread".equals(key)
                || Alchemy.ESSENCES.stream().anyMatch(property -> property.key().equals(key));
    }

    static Component title(String key) {
        return Component.translatable("journal.pyrion.topic." + key);
    }

    private static String region(Infusion signature) {
        return switch (signature) {
            case ECHO -> "echo";
            case TIDE -> "tide";
            case DRIFT -> "wind";
            case RIME -> "warmth";
            case CINDER -> "ward";
        };
    }

    static String required(Item result) {
        if (result == null) return null;
        if (result instanceof SampleVial vial && vial.essence != null) return vial.essence.key();
        if (result == Pyrion.GLOW_VIAL.get() || result == Alchemy.THREAD.get().asItem()
                || result == Alchemy.GLASS.get().asItem()) return "light";
        if (result == Alchemy.SOIL.get().asItem()) return "growth";
        for (var signature : Infusion.values()) {
            if (result == signature.vial.get()) return region(signature);
        }
        if (result == WorkshopMaterials.SAND.get()) return "echo";
        if (result == AlchemyMaterials.LEATHER.get()) return "thread";
        for (var recipe : AdvancedBrewing.recipes()) {
            if (recipe.product().get().asItem() == result) return recipe.key();
        }
        return WorkshopMaterials.key(result);
    }

    static Set<String> known(Player player) {
        var notes = FieldJournal.notes(player);
        var keys = new LinkedHashSet<String>();
        if (notes.getBoolean("glue")) keys.add("glue");
        if (notes.getBoolean("thread")) keys.add("thread");
        for (var property : Alchemy.ESSENCES) {
            if (property.first == null && notes.getBoolean(property.key())) keys.add(property.key());
        }
        // Ordinary blends follow their two ingredients. Guide light also has a desk experiment.
        for (var property : Alchemy.ESSENCES) {
            if (property.first == null) continue;
            if (property == Alchemy.Essence.GUIDE && !notes.getBoolean(property.key())) continue;
            if (keys.contains(property.first.key()) && keys.contains(property.second.key())) keys.add(property.key());
        }
        return keys;
    }

    static boolean canStudyGuide(Player player) {
        var notes = FieldJournal.notes(player);
        return notes.getBoolean("light") && notes.getBoolean("echo");
    }

    static boolean learn(Player player, String key) {
        if (player.level().isClientSide || player.isSpectator() || !valid(key)) return false;
        var notes = FieldJournal.notes(player);
        notes.putBoolean(key, true);
        for (var study : FieldStudy.ALL) {
            if (study.infusion != null && region(study.infusion).equals(key)) {
                FieldJournal.record(player, study, FieldStudy.OBSERVATION | FieldStudy.SAMPLE);
            }
        }
        FieldJournal.bookmark(player, key);
        return known(player).contains(key);
    }

    static String topic(ItemStack instrument, ItemStack specimen) {
        var essence = Alchemy.Essence.of(specimen);
        if (essence != null) return essence.first == null ? essence.key() : null;
        var found = Alchemy.recipes().extract(specimen, Alchemy.Tool.of(instrument));
        if (found != null) return found.key();
        if (!instrument.is(Pyrion.CRUCIBLE.get())) return null;
        if (specimen.is(WorkshopTrees.JADEVEIN.log.get().asItem()) || specimen.is(WorkshopTrees.JADEVEIN.sapling.get().asItem())
                || specimen.is(WorkshopTrees.JADEVEIN.planks.get().asItem())) {
            return "glue";
        } else if (specimen.is(WorkshopTrees.REDHEART.log.get().asItem()) || specimen.is(WorkshopTrees.REDHEART.sapling.get().asItem())
                || specimen.is(WorkshopTrees.REDHEART.planks.get().asItem())) {
            return "thread";
        } else if (specimen.is(Items.GLOW_BERRIES) || specimen.is(Pyrion.GLOW_VIAL.get())) {
            return "light";
        }
        for (var signature : Infusion.values()) {
            if (specimen.is(signature.sample.get().asItem()) || specimen.is(signature.vial.get())) return region(signature);
        }
        for (var source : Alchemy.recipes().sources) {
            if (specimen.is(source.item())) return source.essence().key();
        }
        return null;
    }

    static boolean study(Player player, ItemStack instrument, ItemStack specimen) {
        if (player.level().isClientSide || player.isSpectator()) return false;
        var primary = topic(instrument, specimen);
        var notes = FieldJournal.notes(player);
        boolean added = false;
        for (var source : Alchemy.recipes().sources) {
            if (!specimen.is(source.item())) continue;
            var key = source.essence().key();
            if (!notes.getBoolean(source.key()) || !notes.getBoolean(key)) {
                notes.putBoolean(source.key(), true);
                learn(player, key);
                added = true;
            }
        }
        if (primary != null && !notes.getBoolean(primary)) {
            learn(player, primary);
            added = true;
        }
        if (added && primary != null) FieldJournal.bookmark(player, primary);
        return added;
    }

    static boolean consumeSpecimen(ItemStack stack) {
        return !(stack.getItem() instanceof SampleVial) && !stack.is(Pyrion.SHED_CROWN.get().asItem())
                && !stack.is(Pyrion.GOLEM_CORE.get()) && !stack.is(Pyrion.PRECISION_TRANSMISSION.get())
                && !stack.is(Pyrion.GLOW_AMBER.get().asItem()) && !stack.is(Pyrion.TIDE_PEARL.get());
    }
}
