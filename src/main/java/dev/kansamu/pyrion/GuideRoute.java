package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** The recipe index includes every chapter. The atlas only draws the reader's current branches. */
record GuideRoute(String title, List<Node> nodes) {
    boolean opening() { return title.equals("beginning"); }

    boolean notebook() {
        var first = nodes.getFirst();
        return first.study() != null || first.essence() != null || first.material();
    }

    record Node(String key, int column, int row, int parent, ItemLike icon, ItemLike demonstration,
                FieldStudy study, Alchemy.Essence essence) {
        Node(String key, int column, int row, int parent, ItemLike icon, ItemLike demonstration) {
            this(key, column, row, parent, icon, demonstration, null, null);
        }

        Component title() {
            if (material()) return icon.asItem().getDescription();
            if (study != null) return study.label();
            if (essence != null) return Component.translatable("journal.pyrion.topic." + essence.key());
            return Component.translatable("manual.pyrion." + key);
        }

        Component body() { return Component.translatable("manual.pyrion." + key + ".body"); }
        boolean material() { return key.startsWith("material/"); }
        Component label() {
            return study != null || essence != null || material() ? title() : Component.translatable("guide.pyrion.node." + key);
        }
    }

    static boolean hasSteel(WorkshopGuide.Progress progress) {
        return progress.earned("steel")
                || (FieldStudy.STEEL.evidence(progress.journal()) & FieldStudy.SAMPLE) != 0;
    }

    static boolean hasCrystal(WorkshopGuide.Progress progress) {
        return (FieldStudy.ORE.evidence(progress.journal()) & FieldStudy.APPLICATION) != 0
                || hasSteel(progress) || progress.discoveries().contains("furnace");
    }

    static boolean knowsSmelting(WorkshopGuide.Progress progress) {
        return (FieldStudy.ORE.evidence(progress.journal()) & FieldStudy.SAMPLE) != 0 || hasCrystal(progress)
                || progress.discoveries().contains("totem") || progress.enteredWoods();
    }

    static List<GuideRoute> book(WorkshopGuide.Progress progress) {
        var known = progress.discoveries();
        long journal = progress.journal();
        boolean steel = hasSteel(progress);
        boolean metalwork = steel || known.contains("bench")
                || (FieldStudy.STEEL.evidence(journal) & FieldStudy.APPLICATION) != 0;
        boolean visited = progress.enteredWoods();
        boolean gate = visited || known.contains("totem");
        boolean advanced = progress.earned("home") || progress.earned("drive") || progress.earned("upgrade")
                || progress.earned("stag") || progress.earned("golem") || progress.earned("armor")
                || progress.earned("enricher") || FieldStudy.CROWN.evidence(journal) != 0
                || FieldStudy.GOLEM.evidence(journal) != 0;
        boolean trees = advanced || known.contains("forest_wood") || progress.earned("gather")
                || FieldStudy.RESIN.evidence(journal) != 0;
        boolean stone = advanced || known.contains("forest_stone") || progress.earned("walk")
                || FieldStudy.IRON.evidence(journal) != 0 || FieldStudy.AMBER.evidence(journal) != 0
                || FieldStudy.LIGHT.evidence(journal) != 0;
        boolean fruit = advanced || known.contains("forest_fruit") || FieldStudy.HUSK.evidence(journal) != 0;
        boolean bearing = progress.earned("stag") || progress.earned("upgrade") || progress.earned("enricher")
                || (FieldStudy.CROWN.evidence(journal) & (FieldStudy.SAMPLE | FieldStudy.APPLICATION)) != 0
                || FieldStudy.AIR.evidence(journal) != 0;
        boolean armor = progress.earned("golem") || progress.earned("armor")
                || (FieldStudy.GOLEM.evidence(journal) & (FieldStudy.SAMPLE | FieldStudy.APPLICATION)) != 0;
        boolean drive = progress.earned("drive") || progress.earned("upgrade") || known.contains("assembly_table")
                || (FieldStudy.RESIN.evidence(journal) & FieldStudy.APPLICATION) != 0
                || (FieldStudy.AMBER.evidence(journal) & FieldStudy.APPLICATION) != 0;
        boolean forge = known.contains("bench") || known.contains("kettle") || drive || armor || bearing
                || FieldStudy.RESIN.evidence(journal) != 0 || FieldStudy.IRON.evidence(journal) != 0;
        boolean plumbing = known.contains("made_glue") || known.contains("tank") || known.contains("power") || forge;
        var visible = new ArrayList<GuideRoute>();
        visible.add(beginning(progress, gate, metalwork));
        for (var section : archive(progress)) {
            switch (section.title()) {
                case "forest" -> {
                    if (gate) visible.add(section.forest(visited, trees, stone, fruit));
                }
                case "index", "forging" -> {
                    if (!metalwork && !forge) continue;
                    var pages = section.select(node -> switch (node.key()) {
                        case "ore", "kiln", "steel" -> metalwork && plumbing;
                        case "stock" -> known.contains("glue") || known.contains("thread") || plumbing;
                        case "gear" -> known.contains("thread") || known.contains("steel_gear") || drive;
                        case "ports", "tank", "supply", "automation", "trouble", "hammer" -> plumbing;
                        case "lantern", "compass" -> known.contains("glue") || visited;
                        case "assembly", "enricher", "horizontal", "tower" -> bearing;
                        case "bench", "home" -> forge || visited;
                        case "parts", "drive", "kettle" -> forge;
                        case "upgrade" -> bearing && forge;
                        case "create_drive", "create_pump", "create_arm" -> forge && Pyrion.withCreate();
                        case "tools", "wave", "hunt" -> drive;
                        default -> false;
                    });
                    if (!pages.nodes().isEmpty()) visible.add(pages);
                }
                case "trials" -> {
                    boolean outfitting = armor || drive || FieldStudy.MODULE.evidence(journal) != 0;
                    boolean woodland = advanced || visited && (trees || stone || fruit) || outfitting;
                    boolean lossa = known.contains("lossa") || FieldStudy.TIDE.evidence(journal) != 0;
                    if (woodland || lossa) {
                        visible.add(section.select(node -> switch (node.key()) {
                            case "lossa", "seal_guard", "seal_eel", "seal_duet" -> lossa;
                            case "bearing" -> bearing;
                            case "armor" -> armor;
                            case "outfitting", "refill", "flask", "recoil" -> outfitting;
                            default -> woodland;
                        }));
                    }
                }
                default -> {
                    var found = section.notebookPages(progress, metalwork);
                    if (!found.nodes().isEmpty()) visible.add(found);
                }
            }
        }
        return List.copyOf(visible);
    }

    private static GuideRoute beginning(WorkshopGuide.Progress progress, boolean gate, boolean metalwork) {
        var known = progress.discoveries();
        boolean crystal = hasCrystal(progress);
        boolean glue = known.contains("glue");
        boolean study = glue || metalwork || known.contains("frame") || known.contains("study") || known.contains("journal_crucible")
                || known.contains("thread") || known.contains("echo")
                || FieldStudy.APPARITION.evidence(progress.journal()) != 0;
        var start = new ArrayList<Node>();
        start.add(new Node("ore", 0, 1, -1, Pyrion.RAW.get(), Pyrion.RAW.get()));
        start.add(new Node("jade", 2, 0, -1, WorkshopTrees.JADEVEIN.sapling.get(), null));
        if (gate || crystal) {
            start.add(new Node("totem", 0, 0, 0, Pyrion.TOTEM.get(), null));
        }
        if (study || known.contains("jade")) {
            start.add(new Node("frame", 3, 0, 1, Pyrion.FRAME.get(), null));
        }
        if (study) start.add(new Node("study", 2, 1, start.size() - 1, Pyrion.RESEARCH_TABLE.get(), null));
        if (glue) start.add(new Node("material/glue", 2, 2, start.size() - 1, WorkshopMaterials.GLUE.get(), null));
        if (known.contains("hammer") || known.contains("journal_copper") || known.contains("journal_iron")) {
            start.add(new Node("hammer", 0, 2, -1, Pyrion.ANVIL.get(), Pyrion.ANVIL.get()));
        }
        if (known.contains("tank") || known.contains("made_glue")) {
            start.add(new Node("tank", 3, 2, -1, Pyrion.TANK.get(), Pyrion.CORE.get()));
        }
        if (crystal || known.contains("kiln") || metalwork) {
            start.add(new Node("kiln", 1, 2, 0, Pyrion.CORE.get(), Pyrion.CORE.get()));
            start.add(new Node("steel", 3, 1, start.size() - 1, Pyrion.STEEL_FURNACE.get(), Pyrion.STEEL_FURNACE.get()));
            start.add(new Node("crank", 2, 2, -1, Pyrion.CRANK.get(), null));
            if (hasSteel(progress)) start.add(new Node("ingot", 4, 1, start.size() - 2, SteelGear.INGOT.get(), null));
        }
        return new GuideRoute("beginning", List.copyOf(start));
    }

    private GuideRoute forest(boolean visited, boolean trees, boolean stone, boolean fruit) {
        var found = new ArrayList<Node>();
        found.add(nodes.getFirst()); // The gate stays available on either side of the crossing.
        if (visited) {
            found.add(new Node("trail_home", 0, 0, 0, Items.COMPASS, null));
            found.add(new Node("trail_trees", 1, 0, 0, WorkshopTrees.BANNERFIG.sapling.get(), null));
            found.add(new Node("trail_stone", 1, 2, 0, Items.STONE_PICKAXE, null));
            found.add(new Node("trail_ruins", 0, 2, 0, Items.MOSSY_STONE_BRICKS, null));
            int beyond = found.size();
            found.add(new Node("trail_beyond", 2, 1, 2, Items.MAP, null));
            found.add(new Node("trail_elan", 2, 0, beyond, Pyrion.WIND_FLOSS.get(), null));
            found.add(new Node("trail_sova", 3, 1, beyond, Pyrion.FROST_RESIN.get(), null));
            found.add(new Node("trail_canyon", 3, 2, beyond, HorizonMaterials.SULFUR.get(), null));
            found.add(new Node("trail_lossa", 2, 2, beyond, Pyrion.TIDE_PEARL.get(), null));
            var indices = new java.util.HashMap<Integer, Integer>();
            for (int i = 1; i < nodes.size(); i++) {
                var node = nodes.get(i);
                int trail = switch (node.key()) {
                    case "walk" -> trees || stone || fruit ? 1 : -1;
                    case "cache" -> trees || stone || fruit ? 4 : -1;
                    case "gather" -> trees ? 2 : stone ? 3 : -1;
                    case "understory", "wildlife", "forest_spar" -> trees ? 2 : -1;
                    case "cave_lamp", "undergrove", "grotto" -> stone ? 3 : -1;
                    case "driftfruit", "drift_shore", "canopy" -> fruit ? 2 : -1;
                    default -> -1;
                };
                if (trail < 0) continue;
                int parent = node.parent() == 1 ? trail : indices.getOrDefault(node.parent(), trail);
                indices.put(i, found.size());
                // Walk fits between the forest trails. Reserve columns 2 and 3 for the four destinations.
                int column = node.key().equals("walk") ? 1 : node.column() + 2;
                found.add(new Node(node.key(), column, node.row(), parent, node.icon(), node.demonstration()));
            }
        }
        return new GuideRoute(title, List.copyOf(found));
    }

    private GuideRoute select(Predicate<Node> include) {
        // Resolve edges after filtering. Some entries, such as armor, refer to a later page.
        var indices = new int[nodes.size()];
        int count = 0;
        for (int i = 0; i < nodes.size(); i++) {
            indices[i] = include.test(nodes.get(i)) ? count++ : -1;
        }
        var found = new ArrayList<Node>();
        for (int i = 0; i < nodes.size(); i++) {
            if (indices[i] < 0) continue;
            var node = nodes.get(i);
            int parent = node.parent() < 0 ? -1 : indices[node.parent()];
            found.add(new Node(node.key(), node.column(), node.row(), parent, node.icon(), node.demonstration(),
                    node.study(), node.essence()));
        }
        return new GuideRoute(title, List.copyOf(found));
    }

    private GuideRoute notebookPages(WorkshopGuide.Progress progress, boolean metalwork) {
        var known = progress.discoveries();
        return select(node -> {
            if (node.study() != null) {
                var study = node.study();
                if (progress.page().equals(study.article())) return true;
                int evidence = study.evidence(progress.journal());
                return switch (study) {
                    case ORE, STEEL -> metalwork && evidence != 0;
                    case ALCHEMY, APPARITION -> metalwork || evidence > FieldStudy.OBSERVATION;
                    default -> evidence != 0;
                };
            }
            if (node.material()) {
                if (node.key().equals("material/glue")) return false;
                if (node.key().equals("material/thread") && metalwork
                        && (known.contains("glue") || known.contains("steel_gear"))) return true;
                return progress.page().equals(node.key()) || known.contains(WorkshopKnowledge.required(node.icon().asItem()));
            }
            String key = node.essence().key();
            return progress.page().equals(node.key()) || known.contains(key) || known.contains("pending/" + key);
        });
    }

    // Page order is independent of the ordinals used by the player's discovery snapshot.
    static List<GuideRoute> archive(WorkshopGuide.Progress progress) {
        var book = new ArrayList<GuideRoute>();
        long journal = progress.journal();
        book.add(new GuideRoute("field", List.of(
                note(FieldStudy.ORE, 0, 0, -1, journal),
                note(FieldStudy.STEEL, 1, 0, 0, journal),
                note(FieldStudy.WOOD, 0, 1, -1, journal),
                note(FieldStudy.RESIN, 1, 1, -1, journal),
                note(FieldStudy.IRON, 0, 2, -1, journal),
                note(FieldStudy.HUSK, 1, 2, -1, journal),
                note(FieldStudy.LIGHT, 2, 2, 5, journal),
                note(FieldStudy.AMBER, 3, 2, -1, journal),
                note(FieldStudy.CROWN, 2, 0, -1, journal),
                note(FieldStudy.AIR, 3, 0, 8, journal),
                note(FieldStudy.GOLEM, 2, 1, -1, journal),
                note(FieldStudy.MODULE, 3, 1, 10, journal))));
        book.add(new GuideRoute("desk", List.of(
                new Node("material/glue", 0, 0, -1, WorkshopMaterials.GLUE.get(), null),
                new Node("material/thread", 1, 0, 0, WorkshopMaterials.THREAD.get(), null),
                note(FieldStudy.ALCHEMY, 0, 1, 0, journal),
                note(FieldStudy.ECHO, 1, 1, 2, journal),
                note(FieldStudy.TIDE, 2, 0, -1, journal),
                note(FieldStudy.DRIFT, 3, 1, -1, journal),
                note(FieldStudy.RIME, 1, 2, -1, journal),
                note(FieldStudy.CINDER, 2, 2, -1, journal),
                note(FieldStudy.APPARITION, 0, 2, -1, journal),
                note(FieldStudy.RESONANCE, 3, 0, -1, journal),
                new Node("material/sand", 2, 1, 3, WorkshopMaterials.SAND.get(), null))));
        book.add(new GuideRoute("samples", samples()));
        book.addAll(routes());
        return List.copyOf(book);
    }

    private static Node note(FieldStudy study, int column, int row, int parent, long journal) {
        int stage = !study.tabletop() && (study.evidence(journal) & FieldStudy.SAMPLE) != 0 ? 1 : 0;
        return new Node(study.key, column, row, parent, study.illustration(stage).getItem(), null, study, null);
    }

    private static List<Node> samples() {
        var nodes = new ArrayList<Node>();
        var ingredients = EnumSet.noneOf(Alchemy.Essence.class);
        for (var result : Alchemy.ESSENCES) {
            if (result.first == null) continue;
            int column = nodes.size() / 3;
            nodes.add(sample(result.first, column, 0));
            nodes.add(sample(result, column, 1));
            nodes.add(sample(result.second, column, 2));
            ingredients.add(result.first);
            ingredients.add(result.second);
        }
        for (var property : Alchemy.ESSENCES) {
            if (property.tool != null && !ingredients.contains(property)) {
                nodes.add(sample(property, nodes.size() / 3, nodes.size() % 3));
            }
        }
        return List.copyOf(nodes);
    }

    private static Node sample(Alchemy.Essence property, int column, int row) {
        ItemLike icon = property.vial.get();
        if (property.tool != null) {
            for (var source : Alchemy.recipes().sources) {
                if (source.essence() == property) {
                    icon = source.item();
                    break;
                }
            }
        }
        return new Node("sample/" + property.key(), column, row, -1, icon, null, null, property);
    }

    static List<GuideRoute> routes() {
        var kiln = Pyrion.CORE.get();
        var steel = Pyrion.STEEL_FURNACE.get();
        var forge = Pyrion.FORGING_TABLE.get();
        var table = Pyrion.ASSEMBLY_TABLE.get();
        var wheel = Pyrion.WHEEL.get();
        var hub = Pyrion.HUB.get();
        var spar = Pyrion.SPAR.get();
        return List.of(
                new GuideRoute("index", List.of(
                        new Node("ore", 0, 1, -1, Pyrion.RAW.get(), Pyrion.RAW.get()),
                        new Node("kiln", 1, 1, 0, kiln, kiln),
                        new Node("ports", 2, 1, 1, Pyrion.PIPE.get(), kiln),
                        new Node("tank", 2, 0, 1, Pyrion.TANK.get(), kiln),
                        new Node("steel", 3, 1, 2, steel, steel),
                        new Node("gear", 4, 1, 4, SteelGear.CHEST.get(), null),
                        new Node("supply", 3, 0, 2, Pyrion.BUCKET.get(), steel),
                        new Node("automation", 1, 2, 0, wheel, wheel),
                        new Node("trouble", 2, 2, 7, Pyrion.WRENCH.get(), wheel),
                        new Node("assembly", 3, 2, 8, hub, hub),
                        new Node("enricher", 4, 2, 9, Pyrion.STILL.get(), Pyrion.STILL.get()),
                        new Node("horizontal", 5, 1, 10, Pyrion.CANVAS.get(), hub),
                        new Node("tower", 5, 2, 10, spar, Pyrion.PRECISION_HUB.get()),
                        new Node("hammer", 1, 0, 0, Pyrion.ANVIL.get(), Pyrion.ANVIL.get()),
                        new Node("lantern", 0, 0, 0, Pyrion.LANTERN.get(), null),
                        new Node("stock", 0, 2, 0, Pyrion.FRAME.get(), null),
                        new Node("compass", 4, 0, 6, Pyrion.COMPASS.get(), Pyrion.COMPASS.get()))),
                new GuideRoute("forest", List.of(
                        new Node("gate", 0, 1, -1, Pyrion.GROVE_SILL.get(), Pyrion.GROVE_SILL.get()),
                        new Node("walk", 1, 1, 0, Pyrion.TOTEM.get(), Pyrion.GROVE_SILL.get()),
                        new Node("gather", 2, 1, 1, Pyrion.RING_RESIN.get(), null),
                        new Node("understory", 2, 0, 1, Pyrion.CICADA_SHELL.get(), null),
                        new Node("wildlife", 3, 0, 3, Pyrion.LOOM_SILK.get(), hub),
                        new Node("cache", 2, 2, 1, Items.CHEST, null),
                        new Node("forest_spar", 3, 1, 2, spar, hub),
                        new Node("driftfruit", 4, 1, 6, Pyrion.DRIFTFRUIT.get(), null),
                        new Node("drift_shore", 3, 2, 2, Pyrion.HUSK_LAMP.get(), null),
                        new Node("cave_lamp", 4, 2, 8, Pyrion.CAVE_LAMP.get(), null),
                        new Node("canopy", 5, 2, 9, Pyrion.TOTEM.get(), null),
                        new Node("undergrove", 5, 1, 7, Pyrion.HANGING_SHOOT.get(), null),
                        new Node("grotto", 5, 0, 11, Pyrion.LANTERN_BED.get(), null))),
                new GuideRoute("forging", List.of(
                        new Node("bench", 0, 1, -1, forge, forge),
                        new Node("parts", 1, 1, 0, Pyrion.STEEL_PLATE.get(), forge),
                        new Node("drive", 2, 1, 1, Pyrion.DRIVE_CORE.get(), forge),
                        new Node("upgrade", 3, 1, 2, Pyrion.PRECISION_HUB.get(), hub),
                        new Node("create_drive", 1, 0, 0, Pyrion.SHAFT.get(), forge),
                        new Node("create_pump", 1, 2, 0, Pyrion.PIPE.get(), steel),
                        new Node("create_arm", 2, 2, 5, Items.HOPPER, null),
                        new Node("home", 2, 0, 1, Pyrion.RING_INGOT.get(), null),
                        new Node("tools", 3, 0, 2, DrivenTools.PICKAXE.get(), table),
                        new Node("wave", 4, 0, 8, DrivenTools.SWORD.get(), table),
                        new Node("hunt", 4, 1, 9, HuntingGear.DRIVEN_BOW.get(), table),
                        new Node("kettle", 3, 2, 6, Pyrion.MECHANICAL_POT.get(), null))),
                new GuideRoute("trials", List.of(
                        new Node("prepare", 0, 1, -1, PyrionShield.STEEL.get(), null),
                        new Node("stag", 1, 0, 0, Pyrion.RESONANT_FRUIT.get(), null),
                        new Node("bearing", 2, 0, 1, Pyrion.SHED_CROWN.get(), hub),
                        new Node("golem", 1, 2, 0, Items.ANVIL, null),
                        new Node("armor", 2, 2, 7, Pyrion.GOLEM_CORE.get(), table),
                        new Node("refill", 3, 2, 4, SteelGear.DRIVEN_CHEST.get(), SteelGear.DRIVEN_CHEST.get()),
                        new Node("flask", 4, 2, 5, Pyrion.FIELD_FLASK.get(), Pyrion.FIELD_FLASK.get()),
                        new Node("outfitting", 2, 1, 3, table, table),
                        new Node("parry", 1, 1, 0, PyrionShield.STEEL.get(), null),
                        new Node("recoil", 3, 1, 7, PyrionShield.DRIVEN.get(), table),
                        new Node("curios", 0, 0, 0, Pyrion.WIND_PENDANT.get(), null),
                        new Node("lossa", 0, 2, 0, HorizonMaterials.PEARL_LAMP.get(), null),
                        new Node("seal_guard", 5, 0, 11, Pyrion.SLUICE_PIN.get(), null),
                        new Node("seal_eel", 5, 1, 11, Pyrion.STORM_BARB.get(), null),
                        new Node("seal_duet", 5, 2, 11, Pyrion.TWIN_CREST.get(), null))));
    }
}
