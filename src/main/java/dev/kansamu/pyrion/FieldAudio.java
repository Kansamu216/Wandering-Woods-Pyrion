package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
final class FieldAudio {
    private static int listener = Integer.MIN_VALUE;
    private static int lastStep, lastWater;

    private static void track(LocalPlayer player) {
        if (listener != player.getId() || player.tickCount < Math.max(lastStep, lastWater)) {
            listener = player.getId();
            lastStep = lastWater = -100;
        }
    }

    @SubscribeEvent
    static void movement(PlayLevelSoundEvent.AtEntity event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player
                || player.level().dimension() != GroveTravel.WOODS || event.getSound() == null
                || event.getSource() != SoundSource.PLAYERS || player.isPassenger()) return;
        var sound = event.getSound().value();
        track(player);
        SoundEvent replacement;
        if (sound == SoundEvents.PLAYER_SPLASH || sound == SoundEvents.PLAYER_SPLASH_HIGH_SPEED) {
            // A full dive also triggers the eye-level transition below.
            if (player.tickCount - lastWater < 8) {
                event.setCanceled(true);
                return;
            }
            lastWater = player.tickCount;
            replacement = player.onGround() && sound == SoundEvents.PLAYER_SPLASH
                    ? AudioBank.get("step.shoal") : AudioBank.get("under.dive");
        } else if (sound == SoundEvents.PLAYER_SWIM) {
            boolean wading = player.onGround() && !player.isUnderWater();
            if (player.tickCount - lastWater < 6 || player.tickCount - lastStep < (wading ? 4 : 12)) {
                event.setCanceled(true);
                return;
            }
            lastStep = player.tickCount;
            replacement = wading ? AudioBank.get("step.shoal") : AudioBank.get("under.swim");
        } else {
            var id = sound.getLocation();
            if (!(id.getNamespace().equals("minecraft") && id.getPath().startsWith("block.")
                    && id.getPath().endsWith(".step")) && !(id.getNamespace().equals(Pyrion.ID)
                    && id.getPath().startsWith("material.") && id.getPath().endsWith("_step"))) return;
            // Vanilla adds a muffled second step under carpets and while wading.
            if (player.isInWater() || lastStep == player.tickCount) {
                event.setCanceled(true);
                return;
            }
            replacement = step(player, sound);
            if (replacement == null) return;
            lastStep = player.tickCount;
        }
        event.setSound(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(replacement));
    }

    private static SoundEvent step(LocalPlayer player, SoundEvent sound) {
        var floor = player.level().getBlockState(player.getOnPos());
        if (floor.is(BlockTags.ICE) || floor.is(Pyrion.BANDED_ICE.get()) || floor.is(Pyrion.RESIN_ICE.get()))
            return AudioBank.get("step.blueice");
        if (sound == SoundEvents.SNOW_STEP || sound == SoundEvents.POWDER_SNOW_STEP)
            return AudioBank.get("step.step_snow");
        if (sound == SoundEvents.MOSS_STEP || sound == SoundEvents.MOSS_CARPET_STEP || sound == SoundEvents.MUD_STEP)
            return AudioBank.get("step.moss");
        if (sound == SoundEvents.METAL_STEP || sound == PyrionSounds.MATERIAL_BRONZE_STEP.get())
            return AudioBank.get("step.steelstep");
        if (floor.is(BlockTags.LOGS) || sound == SoundEvents.WOOD_STEP || sound == PyrionSounds.MATERIAL_WOOD_STEP.get())
            return AudioBank.get("step.roots");
        if (floor.is(BlockTags.LEAVES) || sound == PyrionSounds.MATERIAL_LEAF_STEP.get())
            return AudioBank.get("step.leaves");
        if (floor.is(Pyrion.SHELLSTONE.get()) || floor.is(Blocks.SAND)) return AudioBank.get("step.whitesand");
        var region = RegionMap.at(player.getX(), player.getZ());
        if (sound == SoundEvents.GRASS_STEP || floor.is(BlockTags.DIRT))
            return region == RegionMap.Region.ELAN ? AudioBank.get("step.slope") : AudioBank.get("step.leaves");
        if (sound == SoundEvents.STONE_STEP || sound == SoundEvents.GRAVEL_STEP || sound == SoundEvents.TUFF_STEP
                || sound == SoundEvents.DEEPSLATE_STEP || sound == PyrionSounds.MATERIAL_ORE_STEP.get()
                || floor.is(HorizonMaterials.RED_SHALE.get()) || floor.is(HorizonMaterials.SINTER.get())) {
            return region == RegionMap.Region.CANYON ? AudioBank.get("step.hotrock") : AudioBank.get("step.cliffs");
        }
        return null;
    }

    // LocalPlayer plays these directly through playLocalSound, bypassing AtEntity.
    @SubscribeEvent
    static void surface(PlaySoundEvent event) {
        var sound = event.getSound();
        if (sound == null || sound.getSource() != SoundSource.AMBIENT) return;
        boolean entering = sound.getLocation().equals(SoundEvents.AMBIENT_UNDERWATER_ENTER.getLocation());
        if (!entering && !sound.getLocation().equals(SoundEvents.AMBIENT_UNDERWATER_EXIT.getLocation())) return;
        var player = Minecraft.getInstance().player;
        if (player == null || player.level().dimension() != GroveTravel.WOODS || player.isPassenger()
                || player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()) > .01) return;
        track(player);
        if (player.tickCount - lastWater < 8) {
            event.setSound(null);
            return;
        }
        lastWater = player.tickCount;
        event.setSound(new SimpleSoundInstance(entering ? AudioBank.get("under.dive") : AudioBank.get("under.rise"),
                sound.getSource(), .65f, 1f, SoundInstance.createUnseededRandom(), sound.getX(), sound.getY(), sound.getZ()));
    }

    @SubscribeEvent
    static void planting(PlayLevelSoundEvent.AtPosition event) {
        var level = event.getLevel();
        if (!level.isClientSide || level.dimension() != GroveTravel.WOODS || event.getSound() == null
                || event.getSource() != SoundSource.BLOCKS) return;
        var pos = BlockPos.containing(event.getPosition());
        var state = level.getBlockState(pos);
        SoundEvent sound;
        if (state.is(Pyrion.LANTERN_BED.get())) sound = AudioBank.get("grow.plant");
        else if (state.is(RegionalCraft.ORCHID.get())) sound = AudioBank.get("grow.transplant");
        else if (state.is(Pyrion.HUSK_LAMP.get())) sound = AudioBank.get("grow.hang");
        else return;
        if (event.getSound().value() != state.getSoundType(level, pos, null).getPlaceSound()) return;
        event.setSound(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound));
    }

    @SubscribeEvent
    static void registerHarvestSounds(RegisterClientExtensionsEvent event) {
        harvest(event, AudioBank.get("grow.amber"), Pyrion.GLOW_AMBER.get());
        harvest(event, AudioBank.get("grow.chip"), Pyrion.ORE.get(), Pyrion.RICH.get(), Pyrion.RING_ORE.get());
        harvest(event, AudioBank.get("grow.ore"), Pyrion.RING_BLOOM.get());
        harvest(event, AudioBank.get("grow.fluff"), Pyrion.WIND_FLAX.get());
        harvest(event, AudioBank.get("grow.icepine"), Pyrion.RESIN_ICE.get());
        harvest(event, AudioBank.get("step.breakice"), Pyrion.BANDED_ICE.get());
        harvest(event, AudioBank.get("grow.pearlpick"), Pyrion.PEARL_REEF.get());
        harvest(event, AudioBank.get("grow.basalt"), HorizonMaterials.SULFUR_CRUST.get());
        harvest(event, AudioBank.get("grow.twig"), HorizonMaterials.STONEWOOD.get(), HorizonMaterials.SKY_ROOT.get(),
                HorizonMaterials.FROZEN_WOOD.get(), HorizonMaterials.REEF_WOOD.get());
    }

    private static void harvest(RegisterClientExtensionsEvent event, SoundEvent sound, Block... blocks) {
        event.registerBlock(new IClientBlockExtensions() {
            @Override public boolean playBreakSound(BlockState state, Level level, BlockPos pos) {
                if (level.dimension() != GroveTravel.WOODS) return false;
                level.playLocalSound(pos, sound, SoundSource.BLOCKS, .75f, 1f, false);
                return true;
            }
        }, blocks);
    }
}
