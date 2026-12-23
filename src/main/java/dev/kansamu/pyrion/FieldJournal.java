package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import static dev.kansamu.pyrion.FieldStudy.*;

/** Discoveries belong to the player in this world, including after respawn. */
final class FieldJournal {
    private static final String KEY = "pyrion:field_journal";
    private static final String MILESTONES = "milestones";
    private static final String LAST = "last";
    private static final String EXPERIMENT = "last_experiment";
    private static final String UNREAD = "unread_experiment";

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> attach(event.getEntity()));
        bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> attach(event.getEntity()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getTo() == GroveTravel.WOODS && event.getEntity() instanceof ServerPlayer player) {
                remember(player, "woods");
            }
        });
        bus.addListener((ItemEntityPickupEvent.Post event) -> receive(event.getPlayer(), event.getOriginalStack()));
        bus.addListener((PlayerContainerEvent.Open event) -> {
            if (event.getEntity() instanceof ServerPlayer player && event.getContainer() != player.inventoryMenu) {
                event.getContainer().addSlotListener(new Reader(player));
            }
        });
        bus.addListener((PlayerEvent.ItemCraftedEvent event) -> receive(event.getEntity(), event.getCrafting()));
        bus.addListener((PlayerEvent.ItemSmeltedEvent event) -> receive(event.getEntity(), event.getSmelting()));
    }

    private static void attach(Player player) {
        if (player instanceof ServerPlayer server) {
            if (server.level().dimension() == GroveTravel.WOODS) remember(server, "woods");
            reviewInventory(server);
            server.inventoryMenu.addSlotListener(new Reader(server));
        }
    }

    // Ignore the crafting preview, machine inventories and the other side of a trade.
    private record Reader(ServerPlayer player) implements ContainerListener {
        @Override public void slotChanged(AbstractContainerMenu menu, int index, ItemStack stack) {
            if (!stack.isEmpty() && menu.getSlot(index).container == player.getInventory()) {
                receive(player, stack);
            }
        }

        @Override public void dataChanged(AbstractContainerMenu menu, int index, int value) {}
    }

    private record Finding(FieldStudy study, int stage) {}

    // Resolve block items only after registration.
    private static final class Catalog {
        static final Map<Item, Finding> CONTENTS = new HashMap<>();
        static final Map<Item, String> MILESTONE = new HashMap<>();
        static {
            mark("jade", WorkshopTrees.JADEVEIN.log.get(), WorkshopTrees.JADEVEIN.planks.get());
            mark("frame", Pyrion.FRAME.get());
            mark("study", Pyrion.RESEARCH_TABLE.get());
            mark("journal_crucible", Pyrion.CRUCIBLE.get());
            mark("journal_kettle", Pyrion.BREW_POT.get());
            mark("totem", Pyrion.TOTEM.get());
            mark("made_glue", WorkshopMaterials.GLUE.get());
            mark("made_thread", WorkshopMaterials.THREAD.get(), AlchemyMaterials.LEATHER.get());
            mark("handle", WorkshopTrees.GRIP.get());
            mark("power", Pyrion.WHEEL.get(), Pyrion.PIPE.get(), Pyrion.WRENCH.get());
            mark("kettle", Pyrion.MECHANICAL_POT.get());
            mark("assembly_table", Pyrion.ASSEMBLY_TABLE.get());
            mark("hammer", Pyrion.ANVIL.get(), Pyrion.HAMMER.get());
            mark("journal_copper", Pyrion.COPPER_PLATE.get(), Pyrion.COPPER_BAND.get());
            mark("journal_iron", Pyrion.IRON_PLATE.get());
            mark("tank", Pyrion.TANK.get());
            mark("kiln", Pyrion.CORE.get());
            mark("furnace", Pyrion.STEEL_FURNACE.get());
            mark("crank", Pyrion.CRANK.get());
            mark("journal_shaft", Pyrion.SHAFT.get());
            mark("bench", Pyrion.FORGING_TABLE.get());
            mark("tide_conch", Pyrion.TIDE_CONCH.get());
            mark("sail_hub", Pyrion.HUB.get(), Pyrion.PRECISION_HUB.get());
            mark("forest_wood", WorkshopTrees.BANNERFIG.log.get(), WorkshopTrees.SILVERWILLOW.log.get(),
                    WorkshopTrees.INKPLUME.log.get(), WorkshopTrees.CLOUDCROWN.log.get(), Pyrion.LOOM_SILK.get());
            mark("forest_stone", Pyrion.RING_BLOOM.get(), Pyrion.HANGING_SHOOT.get(), Pyrion.LANTERN_BED.get());
            mark("forest_fruit", Pyrion.DRIFTFRUIT.get(), Pyrion.STRANDED_FRUIT.get());
            add(ORE, SAMPLE, Pyrion.RAW.get(), Pyrion.CRUSHED.get());
            add(ORE, APPLICATION, Pyrion.CRYSTAL.get());
            add(WOOD, SAMPLE, WorkshopTrees.REDHEART.planks.get());
            add(WOOD, APPLICATION, WorkshopTrees.GRIP.get(), Pyrion.WIND_PENDANT.get());
            add(STEEL, SAMPLE, SteelGear.INGOT.get());
            add(STEEL, APPLICATION, SteelGear.HELMET.get(), SteelGear.CHEST.get(), SteelGear.LEGS.get(),
                    SteelGear.BOOTS.get(), SteelGear.PICKAXE.get(), SteelGear.SWORD.get(), SteelGear.AXE.get(),
                    SteelGear.SHOVEL.get(), SteelGear.HOE.get(), PyrionShield.STEEL.get(), Pyrion.STEEL_PLATE.get(),
                    HuntingGear.SPEAR.get(), HuntingGear.BOW.get(), HuntingGear.CROSSBOW.get());
            add(AIR, SAMPLE, Pyrion.CANVAS.get());
            add(RESIN, SAMPLE, Pyrion.RING_RESIN.get());
            add(RESIN, APPLICATION, Pyrion.DRIVE_CORE.get());
            add(IRON, SAMPLE, Pyrion.RAW_RING.get());
            add(IRON, APPLICATION, Pyrion.RING_INGOT.get(), Pyrion.RING_IRON_CUFF.get());
            add(APPARITION, OBSERVATION, Pyrion.RESEARCH_TABLE.get());
            add(ALCHEMY, OBSERVATION, Pyrion.BREW_POT.get(), Pyrion.MECHANICAL_POT.get(), Pyrion.VIAL_RACK.get(), Pyrion.CRUCIBLE.get(), Pyrion.VIAL.get());
            add(HUSK, SAMPLE, Pyrion.FRUIT_HUSK.get());
            add(HUSK, APPLICATION, Pyrion.HUSK_LAMP.get());
            add(AMBER, SAMPLE, Pyrion.GLOW_AMBER.get());
            add(AMBER, APPLICATION, DrivenTools.PICKAXE.get(), DrivenTools.AXE.get(), DrivenTools.SHOVEL.get(),
                    DrivenTools.HOE.get(), DrivenTools.SWORD.get(), PyrionShield.DRIVEN.get(), Pyrion.AMBER_BRACELET.get(),
                    HuntingGear.DRIVEN_SPEAR.get(), HuntingGear.DRIVEN_BOW.get(), HuntingGear.DRIVEN_CROSSBOW.get());
            add(LIGHT, SAMPLE, Pyrion.REED_SPRING.get());
            add(LIGHT, APPLICATION, Pyrion.CAVE_LAMP.get());
            add(CROWN, SAMPLE, Pyrion.SHED_CROWN.get());
            add(CROWN, APPLICATION, Pyrion.HUB.get(), Pyrion.PRECISION_HUB.get(), Pyrion.ANTLER_PENDANT.get());
            add(GOLEM, SAMPLE, Pyrion.GOLEM_CORE.get());
            add(GOLEM, APPLICATION, SteelGear.DRIVEN_HELMET.get(), SteelGear.DRIVEN_CHEST.get(),
                    SteelGear.DRIVEN_LEGS.get(), SteelGear.DRIVEN_BOOTS.get());
            for (var study : ALL) {
                var signature = study.infusion;
                if (signature == null) continue;
                add(study, OBSERVATION, signature.sample.get(), signature.vial.get(), signature.essence().vial.get());
                add(study, OBSERVATION | SAMPLE, signature.plate.get());
                add(study, OBSERVATION | APPLICATION, signature.module.get());
            }
            add(TIDE, OBSERVATION | APPLICATION, InlayCore.CHAIN.get());
            add(DRIFT, OBSERVATION | APPLICATION, InlayCore.SPREAD.get());
        }

        private static void add(FieldStudy study, int stage, ItemLike... items) {
            for (var item : items) CONTENTS.put(item.asItem(), new Finding(study, stage));
        }

        private static void mark(String key, ItemLike... items) {
            for (var item : items) MILESTONE.put(item.asItem(), key);
        }
    }

    static void remember(Player player, String key) {
        var journal = archive(player);
        if (!journal.contains(MILESTONES)) journal.put(MILESTONES, new CompoundTag());
        var milestones = journal.getCompound(MILESTONES);
        if (!milestones.contains(key)) milestones.putBoolean(key, true);
    }

    static void receive(Player player, ItemStack stack) {
        if (player.level().isClientSide || stack.isEmpty()) return;
        String milestone = Catalog.MILESTONE.get(stack.getItem());
        if (milestone != null) remember(player, milestone);
        var finding = Catalog.CONTENTS.get(stack.getItem());
        if (stack.is(SteelGear.INGOT.get()) && (STEEL.evidence(snapshot(player)) & SAMPLE) == 0
                && player instanceof net.minecraft.server.level.ServerPlayer smith)
            smith.playNotifySound(AudioBank.get("phrase.steel"), net.minecraft.sounds.SoundSource.MUSIC, .4f, 1);
        if (finding != null) record(player, finding.study(), finding.stage());
        if (finding != null && finding.study() == STEEL && finding.stage() == APPLICATION
                && !stack.is(Pyrion.STEEL_PLATE.get()) && !stack.is(PyrionShield.STEEL.get())) {
            remember(player, "steel_gear");
        }
        if (stack.getItem() instanceof GearModule) record(player, MODULE, SAMPLE);
        if (stack.getItem() instanceof SampleVial) record(player, ALCHEMY, OBSERVATION | SAMPLE);
        if (stack.is(Alchemy.THREAD.get().asItem()) || stack.is(Alchemy.SOIL.get().asItem())
                || stack.is(Alchemy.GLASS.get().asItem())) {
            record(player, ALCHEMY, OBSERVATION | APPLICATION);
            notes(player).putBoolean(stack.getItem().getDescriptionId(), true);
        }
        if (finding != null && finding.study().infusion != null && (finding.stage() & APPLICATION) != 0) {
            record(player, ALCHEMY, OBSERVATION | APPLICATION);
        }
        if (stack.has(Pyrion.MODULE.get()) && GearCharge.accepts(stack) && !GearModule.installed(stack).isEmpty()) {
            record(player, MODULE, APPLICATION);
        }
    }

    static void reviewInventory(Player player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) receive(player, inventory.getItem(i));
    }

    private static CompoundTag archive(Player player) {
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, persisted);
        var journal = persisted.getCompound(KEY);
        if (!persisted.contains(KEY)) persisted.put(KEY, journal);
        return journal;
    }

    static CompoundTag notes(Player player) {
        var journal = archive(player);
        if (!journal.contains("alchemy_notes")) journal.put("alchemy_notes", new CompoundTag());
        return journal.getCompound("alchemy_notes");
    }

    static void studySample(Player player, ItemStack instrument, ItemStack specimen) {
        WorkshopKnowledge.study(player, instrument, specimen);
    }

    static String topicPage(String key) {
        return switch (key) {
            case "glue", "thread", "sand" -> "material/" + key;
            case "leather" -> "material/thread";
            default -> "sample/" + key;
        };
    }

    static void bookmark(Player player, String key) {
        var journal = archive(player);
        journal.putString(EXPERIMENT, topicPage(key));
        journal.putBoolean(UNREAD, true);
    }

    // Empty means an ordinary opening. Only an explicit consultation or a new finding overrides the bookmark.
    static String openPage(Player player, String request) {
        var journal = archive(player);
        String recent = journal.getString(EXPERIMENT);
        String page = request;
        if (request.isEmpty() && journal.getBoolean(UNREAD)) page = recent;
        if (page.equals("desk")) page = recent.isEmpty() ? "study" : recent;
        if (page.equals(recent)) journal.remove(UNREAD);
        return page;
    }

    static List<String> discoveries(Player player) {
        var entries = new java.util.LinkedHashSet<>(WorkshopKnowledge.known(player));
        var journal = archive(player);
        entries.addAll(journal.getCompound(MILESTONES).getAllKeys());
        // The original archive kept a single shared flag for all four items.
        if (journal.getBoolean("workshop") || entries.contains("made_glue") || entries.contains("tank")
                || entries.contains("kiln") || entries.contains("furnace")) entries.add("workshop");
        for (var key : notes(player).getAllKeys()) {
            if (!WorkshopKnowledge.valid(key)) entries.add(key);
            else if (!entries.contains(key)) entries.add("pending/" + key);
        }
        return List.copyOf(entries);
    }

    static void observe(Player player, FieldStudy study) {
        if (study != null) record(player, study, OBSERVATION);
    }

    static void record(Player player, FieldStudy study, int stage) {
        if (player.level().isClientSide || player.isSpectator()) return;
        var journal = archive(player);
        int before = journal.getByte(study.key);
        if ((before & stage) == stage) return;
        journal.putByte(study.key, (byte) (before | stage));
        journal.putString(LAST, study.key);
    }

    static FieldStudy latest(Player player) {
        var key = archive(player).getString(LAST);
        for (var study : ALL) if (study.key.equals(key)) return study;
        return ORE;
    }

    // Stable keys on disk. Ordinals only cross the network between matching protocol versions.
    static long snapshot(Player player) {
        var journal = archive(player);
        long bits = 0;
        for (var study : ALL) bits |= (long) (journal.getByte(study.key) & 7) << (study.ordinal() * 3);
        return bits;
    }
}
