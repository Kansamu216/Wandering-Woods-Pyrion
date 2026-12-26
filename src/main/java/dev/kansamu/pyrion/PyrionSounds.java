package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class PyrionSounds {
    private static final DeferredRegister<SoundEvent> EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, Pyrion.ID);
    private static final Map<Player, Map<SoundEvent, Integer>> NEXT_SOUND = new WeakHashMap<>();

    // Throttle repeated input on the server independently of gameplay cooldowns.
    static boolean ready(Player player, SoundEvent sound, int interval) {
        if (player.level().isClientSide) return false;
        var next = NEXT_SOUND.computeIfAbsent(player, ignored -> new HashMap<>());
        if (player.tickCount < next.getOrDefault(sound, 0)) return false;
        next.put(sound, player.tickCount + interval);
        return true;
    }

    static void gauge(Player player, float pitch) {
        if (ready(player, WORKSHOP_GAUGE.get(), 20)) {
            player.playNotifySound(WORKSHOP_GAUGE.get(), SoundSource.BLOCKS, .35f, pitch);
        }
    }

    static void depleted(Player player) {
        if (ready(player, GEAR_DEPLETED.get(), 100)) {
            player.playNotifySound(GEAR_DEPLETED.get(), SoundSource.PLAYERS, .39f, 1);
        }
    }

    static void register(IEventBus bus) { EVENTS.register(bus); }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(Pyrion.id(name)));
    }

    static final DeferredHolder<SoundEvent, SoundEvent> CICADA = sound("fig_cicada.call");
    static final DeferredHolder<SoundEvent, SoundEvent> FOREST_PATH = sound("music.forest_path");
    static final DeferredHolder<SoundEvent, SoundEvent> UNDERRIVER = sound("music.underriver");
    static final DeferredHolder<SoundEvent, SoundEvent> CROWN_STAG = sound("music.crown_stag");
    static final DeferredHolder<SoundEvent, SoundEvent> CROWN_BLOOM = sound("music.crown_bloom");
    static final DeferredHolder<SoundEvent, SoundEvent> EMBER_OATH = sound("music.ember_oath");
    static final DeferredHolder<SoundEvent, SoundEvent> EMBER_DRIVE = sound("music.ember_drive");
    static final DeferredHolder<SoundEvent, SoundEvent> EMBER_BREAK = sound("music.ember_break");
    static final DeferredHolder<SoundEvent, SoundEvent> LOSSA_GUARD_MUSIC = sound("music.lossa_guard");
    static final DeferredHolder<SoundEvent, SoundEvent> LOSSA_EEL_MUSIC = sound("music.lossa_eel");
    static final DeferredHolder<SoundEvent, SoundEvent> LOSSA_MARLIN_MUSIC = sound("music.lossa_marlin");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_AWAKEN = sound("golem.awaken");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_LOCK = sound("golem.lock");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_JET = sound("golem.jet");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_STEP = sound("golem.step");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_SWING = sound("golem.swing");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_SLAM = sound("golem.slam");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_LAUNCH = sound("golem.launch");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_BURST = sound("golem.burst");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_GUARD = sound("golem.guard");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_VENT = sound("golem.vent");
    static final DeferredHolder<SoundEvent, SoundEvent> GOLEM_DOWN = sound("golem.down");
    static final DeferredHolder<SoundEvent, SoundEvent> LOSSA_GUARD_ATTACK = sound("lossa.guard_attack");
    static final DeferredHolder<SoundEvent, SoundEvent> LOSSA_GUARD_WAVE = sound("lossa.guard_wave");
    static final DeferredHolder<SoundEvent, SoundEvent> LOSSA_EEL_ATTACK = sound("lossa.eel_attack");
    static final DeferredHolder<SoundEvent, SoundEvent> LOSSA_EEL_SHOCK = sound("lossa.eel_shock");
    static final DeferredHolder<SoundEvent, SoundEvent> LOSSA_MARLIN_ATTACK = sound("lossa.marlin_attack");
    static final DeferredHolder<SoundEvent, SoundEvent> LOSSA_MARLIN_WAVE = sound("lossa.marlin_wave");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_BREATH = sound("stag.breath");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_BELLOW = sound("stag.bellow");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_BLOOM = sound("stag.bloom");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_ROOTS = sound("stag.roots");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_STAMP = sound("stag.stamp");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_RUSH = sound("stag.rush");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_SWEEP = sound("stag.sweep");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_SAP = sound("stag.sap");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_BREAK = sound("stag.break");
    static final DeferredHolder<SoundEvent, SoundEvent> STAG_FADE = sound("stag.fade");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_KILN = sound("workshop.kiln");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_FURNACE = sound("workshop.furnace");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_HOIST = sound("workshop.hoist");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_STRIKE = sound("workshop.strike");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_INLAY = sound("workshop.inlay");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_POUR = sound("workshop.pour");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_TEMPER = sound("workshop.temper");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_SAIL = sound("workshop.sail");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_PRECISION = sound("workshop.precision");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_DROP = sound("workshop.drop");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_WHEEL = sound("workshop.wheel");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_GEAR = sound("workshop.gear");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_CRANK = sound("workshop.crank");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_WRENCH = sound("workshop.wrench");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_FIT = sound("workshop.fit");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_RELEASE = sound("workshop.release");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_PIPE = sound("workshop.pipe");
    static final DeferredHolder<SoundEvent, SoundEvent> WORKSHOP_GAUGE = sound("workshop.gauge");
    static final DeferredHolder<SoundEvent, SoundEvent> FLUID_FILL = sound("fluid.fill");
    static final DeferredHolder<SoundEvent, SoundEvent> FLUID_EMPTY = sound("fluid.empty");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_EQUIP = sound("gear.equip");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_REFILL = sound("gear.refill");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_AIR = sound("gear.air");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_BOOST = sound("gear.boost");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_DASH = sound("gear.dash");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_WAVE = sound("gear.wave");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_DIG = sound("gear.dig");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_DEPLETED = sound("gear.depleted");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_FLASK = sound("gear.flask");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_LENS = sound("gear.lens");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_LENS_MISS = sound("gear.lens_miss");
    static final DeferredHolder<SoundEvent, SoundEvent> GEAR_LAND = sound("gear.land");
    static final DeferredHolder<SoundEvent, SoundEvent> GUIDE_READ = sound("guide.read");
    static final DeferredHolder<SoundEvent, SoundEvent> GUIDE_PAGE = sound("guide.page");
    static final DeferredHolder<SoundEvent, SoundEvent> RESEARCH_PLACE = sound("research.place");
    static final DeferredHolder<SoundEvent, SoundEvent> RESEARCH_LIFT = sound("research.lift");
    static final DeferredHolder<SoundEvent, SoundEvent> RESEARCH_REED = sound("research.reed");
    static final DeferredHolder<SoundEvent, SoundEvent> RESEARCH_DAMP = sound("research.damp");
    static final DeferredHolder<SoundEvent, SoundEvent> RESEARCH_BLOOM = sound("research.bloom");
    static final DeferredHolder<SoundEvent, SoundEvent> QUILL = sound("research.quill");
    static final DeferredHolder<SoundEvent, SoundEvent> UNFOLD = sound("research.unfold");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_TOTEM = sound("grove.totem");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_ENTER = sound("grove.enter");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_RETURN = sound("grove.return");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_CACHE = sound("grove.cache");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_SEAL = sound("grove.seal");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_ECHO = sound("grove.echo");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_TAP = sound("grove.tap");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_LAMP = sound("grove.lamp");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_CUT = sound("grove.cut");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_FRUIT = sound("grove.fruit");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_RESIN = sound("grove.resin");
    static final DeferredHolder<SoundEvent, SoundEvent> GROVE_PLUCK = sound("grove.pluck");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_SHEAR = sound("animal.shear");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_NIBBLE = sound("animal.nibble");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_FORAGE = sound("animal.forage");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_SHELL = sound("animal.shell");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_GLIDE = sound("animal.glide");
    static final DeferredHolder<SoundEvent, SoundEvent> HUNTER_CAP = sound("hunter.cap");
    static final DeferredHolder<SoundEvent, SoundEvent> HUNTER_SPORE = sound("hunter.spore");
    static final DeferredHolder<SoundEvent, SoundEvent> HUNTER_SKITTER = sound("hunter.skitter");
    static final DeferredHolder<SoundEvent, SoundEvent> HUNTER_SLATE = sound("hunter.slate");
    static final DeferredHolder<SoundEvent, SoundEvent> HUNTER_THORN = sound("hunter.thorn");
    static final DeferredHolder<SoundEvent, SoundEvent> HUNTER_WRAITH = sound("hunter.wraith");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_DOE = sound("animal.doe");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_BOAR = sound("animal.boar");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_BADGER = sound("animal.badger");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_HARE = sound("animal.hare");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_GLIDER = sound("animal.glider");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_CRAB = sound("animal.crab");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_BEETLE = sound("animal.beetle");
    static final DeferredHolder<SoundEvent, SoundEvent> ANIMAL_TURTLE = sound("animal.turtle");
    static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_HIGHWOOD = sound("ambient.highwood");
    static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_BANYAN_GROVE = sound("ambient.banyan_grove");
    static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_PLUM_GLADE = sound("ambient.plum_glade");
    static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_FIG_BANK = sound("ambient.fig_bank");
    static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_FLOODED_VALLEY = sound("ambient.flooded_valley");
    static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_FIREFLY_WOOD = sound("ambient.firefly_wood");
    static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_UNDERRIVER = sound("ambient.underriver");
    static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_GLOWROOT_GROTTO = sound("ambient.glowroot_grotto");
    static final DeferredHolder<SoundEvent, SoundEvent> AMBIENT_HANGING_FOREST = sound("ambient.hanging_forest");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_BRONZE_PLACE = sound("material.bronze_place");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_BRONZE_BREAK = sound("material.bronze_break");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_BRONZE_STEP = sound("material.bronze_step");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_BRONZE_HIT = sound("material.bronze_hit");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_CLAY_PLACE = sound("material.clay_place");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_CLAY_BREAK = sound("material.clay_break");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_CLAY_STEP = sound("material.clay_step");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_CLAY_HIT = sound("material.clay_hit");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_WOOD_PLACE = sound("material.wood_place");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_WOOD_BREAK = sound("material.wood_break");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_WOOD_STEP = sound("material.wood_step");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_WOOD_HIT = sound("material.wood_hit");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_ORE_PLACE = sound("material.ore_place");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_ORE_BREAK = sound("material.ore_break");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_ORE_STEP = sound("material.ore_step");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_ORE_HIT = sound("material.ore_hit");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_LEAF_PLACE = sound("material.leaf_place");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_LEAF_BREAK = sound("material.leaf_break");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_LEAF_STEP = sound("material.leaf_step");
    static final DeferredHolder<SoundEvent, SoundEvent> MATERIAL_LEAF_HIT = sound("material.leaf_hit");

    static final SoundType BRONZE = new DeferredSoundType(.85f, 1, MATERIAL_BRONZE_BREAK, MATERIAL_BRONZE_STEP,
            MATERIAL_BRONZE_PLACE, MATERIAL_BRONZE_HIT, MATERIAL_BRONZE_PLACE);
    static final SoundType CLAY = new DeferredSoundType(.85f, 1, MATERIAL_CLAY_BREAK, MATERIAL_CLAY_STEP,
            MATERIAL_CLAY_PLACE, MATERIAL_CLAY_HIT, MATERIAL_CLAY_PLACE);
    static final SoundType WOOD = new DeferredSoundType(.85f, 1, MATERIAL_WOOD_BREAK, MATERIAL_WOOD_STEP,
            MATERIAL_WOOD_PLACE, MATERIAL_WOOD_HIT, MATERIAL_WOOD_PLACE);
    static final SoundType ORE = new DeferredSoundType(.85f, 1, MATERIAL_ORE_BREAK, MATERIAL_ORE_STEP,
            MATERIAL_ORE_PLACE, MATERIAL_ORE_HIT, MATERIAL_ORE_PLACE);
    static final SoundType LEAF = new DeferredSoundType(.85f, 1, MATERIAL_LEAF_BREAK, MATERIAL_LEAF_STEP,
            MATERIAL_LEAF_PLACE, MATERIAL_LEAF_HIT, MATERIAL_LEAF_PLACE);
}
