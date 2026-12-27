package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.client.PyrionForgeParticleRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class PlantBlocks {
    static final ResourceKey<Level> WOODS = ResourceKey.create(Registries.DIMENSION, id("wandering_woods"));

    private PlantBlocks() {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("pyrion", path);
    }

    static SoundEvent sound(String path) {
        return SoundEvent.createVariableRangeEvent(id(path));
    }

    public static RegistryObject<Block> register(DeferredRegister<Block> blocks, DeferredRegister<Item> items, String name) {
        RegistryObject<Block> block = blocks.register(name, () -> switch (name) {
            case "apricot_bracket" -> new ApricotBracket();
            case "bent_reed" -> new BentReed();
            case "cave_lamp" -> new CaveLamp();
            case "chime_stone" -> new ChimeStone();
            case "cicada_shell" -> new FigCicada(true);
            case "crystal_orchid" -> new CrystalOrchid(BlockBehaviour.Properties.copy(Blocks.POPPY)
                    .lightLevel(state -> state.getValue(CrystalOrchid.OPEN) ? 6 : 0));
            case "driftfruit" -> new Driftfruit();
            case "fig_cicada" -> new FigCicada(false);
            case "glow_thread" -> new GlowThread();
            case "hanging_shoot" -> new GroveCutting(true);
            case "husk_lamp" -> new HuskLamp();
            case "lantern_bed" -> new GroveCutting(false);
            case "rain_cache" -> new RainCache();
            case "root_bloom" -> new RootBloom();
            case "sap_knot" -> new SapKnot();
            case "vial_rack" -> new VialRack();
            default -> throw new IllegalArgumentException(name);
        });
        // Existing Forge saves and loot tables reference all three wild plant items.
        items.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    static void rest(Level world, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) != 0 || !world.isEmptyBlock(pos.above())) return;
        for (int i = 0; i < 3; i++) {
            world.addParticle(PyrionForgeParticleRegistries.VEIL_MOTH, pos.getX()+.24+i*.25, pos.getY()+1.07,
                    pos.getZ()+.5+.24*Math.cos(i*3.1), 0, 0, 0);
        }
    }

    static boolean guide(ServerLevel world, BlockPos lamp, int range) {
        var target = find(world, lamp, range, false);
        if (target == null) return false;
        flight(world, target, lamp);
        return true;
    }

    private static boolean mineral(BlockState state) {
        return state.is(PyrionForgeRegistries.RING_IRON_ORE.get()) || state.is(PyrionForgeRegistries.RING_BLOOM.get()) || state.is(PyrionForgeExtendedRegistries.CHIME_STONE.get());
    }

    private static BlockPos find(ServerLevel world, BlockPos center, int radius, boolean light) {
        BlockPos best = null;
        double score = Double.MAX_VALUE;
        for (var pos : BlockPos.withinManhattan(center, radius, Math.min(5,radius), radius)) {
            double distance = pos.distSqr(center);
            if (distance > radius*radius || distance >= score || !world.isLoaded(pos)) continue;
            var state = world.getBlockState(pos);
            if (light ? state.getLightEmission(world,pos) < 10 : !mineral(state) && !state.is(PyrionForgeExtendedRegistries.ROOT_BLOOM.get())) continue;
            if (!light && state.is(PyrionForgeExtendedRegistries.ROOT_BLOOM.get()) && world.getBlockState(center).is(PyrionForgeExtendedRegistries.CAVE_LAMP.get())) continue;
            double cost = distance;
            if (!light && !state.is(PyrionForgeRegistries.RING_IRON_ORE.get())) cost += radius*radius;
            if (cost >= score) continue;
            for (var dir : Direction.values()) {
                var face = pos.relative(dir);
                if (!world.isLoaded(face) || !world.isEmptyBlock(face) || !clear(world, center, face)) continue;
                score = cost;
                best = face;
                break;
            }
        }
        return best;
    }

    private static boolean clear(ServerLevel world, BlockPos from, BlockPos to) {
        return clear(world, from.getCenter(), to.getCenter());
    }

    static boolean clear(ServerLevel world, Vec3 start, Vec3 end) {
        var delta = end.subtract(start);
        int steps = (int)Math.ceil(delta.length()*3);
        for (int i = 1; i < steps; i++) {
            var sample = BlockPos.containing(start.add(delta.scale(i/(double)steps)));
            if (!world.isLoaded(sample) || world.getBlockState(sample).isSolidRender(world, sample)) return false;
        }
        return true;
    }

    private static void flight(ServerLevel world, BlockPos home, BlockPos target) {
        for (int i = 0; i < 6; i++) {
            double a = 2.4*i;
            var start = Vec3.atCenterOf(home).add(.28*Math.cos(a), .075*(i-2), .28*Math.sin(a));
            var d = Vec3.atCenterOf(target).subtract(start);
            world.sendParticles(PyrionForgeParticleRegistries.VEIL_MOTH, start.x, start.y, start.z, 0, d.x, d.y, d.z, 1);
        }
    }
}
