package dev.kansamu.pyrion;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CacheChartsGameTest {
    @GameTest(template = "kiln_test")
    public static void chartsSurviveWorldReload(GameTestHelper test) {
        var level = test.getLevel();
        var woods = level.getServer().getLevel(GroveTravel.WOODS);
        if (woods != null) level = woods;
        var book = new CacheCharts();
        var ids = new HashSet<MapId>();
        for (var route : CacheCharts.Route.values()) {
            boolean loaded = level.hasChunkAt(route.goal);
            var map = book.copy(level, route);
            var id = map.get(DataComponents.MAP_ID);
            test.assertTrue(map.is(Items.FILLED_MAP) && id != null && ids.add(id), "Unusable map " + route);
            var data = MapItem.getSavedData(map, level);
            test.assertTrue(data != null && data.locked && data.dimension == level.dimension(), "Wrong survey world");
            inFrame(test, data, route.goal);
            var mark = map.get(DataComponents.MAP_DECORATIONS).decorations().get("pyrion_destination");
            test.assertTrue(mark.type().equals(MapDecorationTypes.RED_X) && mark.x() == route.goal.getX()
                    && mark.z() == route.goal.getZ(), "Wrong destination " + route);
            var restored = MapItemSavedData.load(data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            test.assertTrue(restored.centerX == route.x && restored.centerZ == route.z
                    && java.util.Arrays.equals(restored.colors, data.colors) && data.colors[64 * 128 + 64] != 0,
                    "Lost chart colours or off-grid centre " + route);
            book = CacheCharts.load(book.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            test.assertTrue(ItemStack.matches(map, book.copy(level, route)), "Map id churn on re-copy");
            test.assertTrue(loaded == level.hasChunkAt(route.goal), "Chart loaded the destination " + route);
        }
        for (var site : HorizonOutposts.Cache.values()) {
            var route = CacheCharts.route(site.pos, RainCache.state(site.facing, 2, false));
            inFrame(test, MapItem.getSavedData(book.copy(level, route), level), site.pos);
        }
        var salvaged = LossaTrials.CACHE.get().defaultBlockState().setValue(RainCache.RICH, false);
        for (var site : LossaSalvage.values()) {
            var route = CacheCharts.route(site.pos, salvaged);
            test.assertTrue(route == CacheCharts.Route.COVE, "Missing diving chart");
            inFrame(test, MapItem.getSavedData(book.copy(level, route), level), site.pos);
            test.assertTrue(CacheCharts.route(site.pos, salvaged.setValue(RainCache.RICH, true)) == null,
                    "Boss reward changed");
        }
        test.assertTrue(CacheCharts.route(BlockPos.ZERO, RainCache.state(Direction.NORTH, 2, false)) == null,
                "Common cache gave a map");
        test.succeed();
    }

    private static void inFrame(GameTestHelper test, MapItemSavedData data, BlockPos pos) {
        int radius = 60 << data.scale;
        test.assertTrue(Math.abs(data.centerX - pos.getX()) < radius && Math.abs(data.centerZ - pos.getZ()) < radius,
                "Out of frame " + pos);
    }
}
