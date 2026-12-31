package dev.kansamu.pyrion;

import java.util.EnumMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Survey sheets point to entrances, never to individual ore blocks. One immutable map per route. */
final class CacheCharts extends SavedData {
    enum Route {
        COAST("lossa", -8, 432, 3, LossaSalvage.BATH.pos),
        COVE("lossa_rift", 2, 894, 0, new BlockPos(12, 58, 875)),
        WIND("elan", -666, 84, 1, new BlockPos(-585, 152, 31)),
        RIFT("sova", -1207, 1685, 1, new BlockPos(-1194, 63, 1762)),
        VENTS("geothermal_canyon", -696, 2218, 3, new BlockPos(-562, 81, 2461));

        final String biome;
        final int x, z;
        final byte scale;
        final BlockPos goal;

        Route(String biome, int x, int z, int scale, BlockPos goal) {
            this.biome = biome;
            this.x = x;
            this.z = z;
            this.scale = (byte) scale;
            this.goal = goal;
        }
    }

    private static final Factory<CacheCharts> FACTORY = new Factory<>(CacheCharts::new, CacheCharts::load);
    private final EnumMap<Route, MapId> sheets = new EnumMap<>(Route.class);

    static CacheCharts load(CompoundTag tag, HolderLookup.Provider registries) {
        var charts = new CacheCharts();
        for (var route : Route.values()) {
            if (tag.contains(route.name(), Tag.TAG_INT)) charts.sheets.put(route, new MapId(tag.getInt(route.name())));
        }
        return charts;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        sheets.forEach((route, id) -> tag.putInt(route.name(), id.id()));
        return tag;
    }

    static Route route(BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof LossaCache) {
            if (state.getValue(RainCache.RICH)) return null;
            for (var site : LossaSalvage.values()) if (site.pos.equals(pos)) return Route.COVE;
            return null;
        }
        if (!state.is(RainCache.get())) return null;
        if (state.getValue(RainCache.RICH)) return Route.COAST;
        for (var site : HorizonOutposts.Cache.values()) if (site.pos.equals(pos)) return switch (site) {
            case ORCHARD -> Route.WIND;
            case ICE -> Route.RIFT;
            case FLUE -> Route.VENTS;
        };
        return null;
    }

    static ItemStack chart(ServerLevel level, Route route) {
        if (route == null || level.dimension() != GroveTravel.WOODS) return ItemStack.EMPTY;
        return level.getDataStorage().computeIfAbsent(FACTORY, "pyrion_cache_charts").copy(level, route);
    }

    ItemStack copy(ServerLevel level, Route route) {
        var id = sheets.get(route);
        var data = id == null ? null : level.getMapData(id);
        if (data == null || !data.locked || data.dimension != level.dimension()
                || data.centerX != route.x || data.centerZ != route.z || data.scale != route.scale) {
            // The two canyon landmarks straddle a vanilla map seam even at maximum scale.
            // Round-trip through the native format to centre both within a single sheet.
            var tag = MapItemSavedData.createFresh(route.x, route.z, route.scale, true, true, level.dimension())
                    .save(new CompoundTag(), level.registryAccess());
            tag.putInt("xCenter", route.x);
            tag.putInt("zCenter", route.z);
            tag.putBoolean("locked", true);
            data = MapItemSavedData.load(tag, level.registryAccess());
            draw(level, data);
            id = level.getFreeMapId();
            level.setMapData(id, data);
            sheets.put(route, id);
            setDirty();
        }
        var map = new ItemStack(Items.FILLED_MAP);
        map.set(DataComponents.MAP_ID, id);
        map.set(DataComponents.ITEM_NAME, Component.translatable("biome.pyrion." + route.biome));
        MapItemSavedData.addTargetDecoration(map, route.goal, "pyrion_destination", MapDecorationTypes.RED_X);
        return map;
    }

    // Use the world's density function directly. Never load or generate a remote chunk to draw a map.
    private static void draw(ServerLevel level, MapItemSavedData data) {
        var density = level.getChunkSource().randomState().router().finalDensity();
        int step = 1 << data.scale;
        var north = new int[128];
        for (int row = 0; row < 128; row++) {
            int z = data.centerZ + (row - 64) * step;
            int west = 0;
            for (int col = 0; col < 128; col++) {
                int x = data.centerX + (col - 64) * step;
                var region = RegionMap.at(x, z);
                if (region == RegionMap.Region.OUTER) continue;
                int y = Mth.floor(density.compute(new DensityFunction.SinglePointContext(x, 0, z)) * 8);
                boolean island = false;
                if (region == RegionMap.Region.ELAN) {
                    for (var shelf : SkyIslands.near(x >> 4, z >> 4)) {
                        int top = shelf.top(x, z, 0);
                        if (top > y) { y = top; island = true; }
                    }
                }
                int slope = (row == 0 ? 0 : y - north[col]) + (col == 0 ? 0 : y - west);
                north[col] = west = y;
                MapColor ink = switch (region) {
                    case LOSSA -> y < 23 ? MapColor.COLOR_BLUE : y < 46 ? MapColor.COLOR_CYAN
                            : y < 63 ? MapColor.COLOR_LIGHT_BLUE : MapColor.SAND;
                    case SOVA -> y < 63 ? MapColor.COLOR_LIGHT_BLUE : y < 88 ? MapColor.ICE
                            : y < 122 ? MapColor.COLOR_LIGHT_GRAY : MapColor.SNOW;
                    case CANYON -> y < 63 ? MapColor.TERRACOTTA_RED : y < 84 ? MapColor.TERRACOTTA_ORANGE
                            : y < 112 ? MapColor.TERRACOTTA_YELLOW : MapColor.TERRACOTTA_WHITE;
                    case ELAN -> island ? MapColor.COLOR_YELLOW : MapColor.TERRACOTTA_LIGHT_GREEN;
                    default -> y < 63 ? MapColor.COLOR_CYAN : y < 93 ? MapColor.PLANT : MapColor.COLOR_GREEN;
                };
                data.colors[col + row * 128] = ink.getPackedId(slope < -step ? MapColor.Brightness.LOWEST
                        : slope < 0 ? MapColor.Brightness.LOW : slope > 0 ? MapColor.Brightness.HIGH : MapColor.Brightness.NORMAL);
            }
        }
        data.setDirty();
    }
}
