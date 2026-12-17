package dev.kansamu.pyrion;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * 燃素浓度查询：区块空气里的确定性数值，100 代表基准产速。
 *
 * <p>浓度只由世界种子、维度名和区块坐标决定，与方块位置、高度无关，也不读取存档、
 * 不加载区块、不使用全局随机数或任何缓存。相邻区块之间用 4 区块间隔的正方形网格做双线性
 * 插值，因此浓度场连续且相邻区块差值不超过 25。
 */
final class PyrionConcentration {
    /** 可返回的最低浓度。 */
    static final int MIN = 50;
    /** 可返回的最高浓度。 */
    static final int MAX = 150;
    /** 对应基准产速的浓度。 */
    static final int BASELINE = 100;
    /** 插值网格的边长，单位为区块。 */
    static final int GRID_STEP = 4;

    /** 每单位浓度的定点刻度，使插值只用整数运算。 */
    private static final int SCALE = 1000;
    /** 定点结果向上取整所需的半格。 */
    private static final long ROUND_HALF = (long) SCALE * SCALE / 2;

    private static final long SEED_SALT = 0x9E3779B97F4A7C15L;
    private static final long DIMENSION_SALT = 0xE7037ED1A0B428DBL;
    private static final long X_SALT = 0xD6E8FEB86659FD93L;
    private static final long Z_SALT = 0xA0761D6478BD642FL;

    private static final long FNV_OFFSET = 0xCBF29CE484222325L;
    private static final long FNV_PRIME = 0x100000001B3L;

    private PyrionConcentration() {
    }

    /**
     * 返回该方块所在区块的空气燃素浓度。
     *
     * <p>只使用世界种子、维度名和区块坐标，绝不访问或加载区块。
     */
    static int at(ServerLevel level, BlockPos pos) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(pos, "pos");
        pos = SableBridge.worldPosition(level, pos);
        return sample(level.getSeed(), level.dimension().location().toString(),
                pos.getX() >> 4, pos.getZ() >> 4);
    }

    /**
     * 按种子、维度名和区块坐标返回浓度，结果位于 {@link #MIN} 到 {@link #MAX} 之间。
     */
    static int sample(long worldSeed, String dimensionId, int chunkX, int chunkZ) {
        Objects.requireNonNull(dimensionId, "dimensionId");
        long dimensionHash = hashDimension(dimensionId);

        // 负数区块也落在正确的网格单元里；局部位置用 floorMod 取 0..GRID_STEP-1。
        int gridX = Math.floorDiv(chunkX, GRID_STEP);
        int gridZ = Math.floorDiv(chunkZ, GRID_STEP);
        int localX = Math.floorMod(chunkX, GRID_STEP);
        int localZ = Math.floorMod(chunkZ, GRID_STEP);

        long baseX = (long) gridX * GRID_STEP;
        long baseZ = (long) gridZ * GRID_STEP;

        // 四角各自做独立的 64 位坐标混合，互不共享随机序列。
        int cornerNW = corner(worldSeed, dimensionHash, baseX, baseZ);
        int cornerNE = corner(worldSeed, dimensionHash, baseX + GRID_STEP, baseZ);
        int cornerSW = corner(worldSeed, dimensionHash, baseX, baseZ + GRID_STEP);
        int cornerSE = corner(worldSeed, dimensionHash, baseX + GRID_STEP, baseZ + GRID_STEP);

        int weightX = localX * SCALE / GRID_STEP;
        int weightZ = localZ * SCALE / GRID_STEP;

        long north = (long) (SCALE - weightX) * cornerNW + (long) weightX * cornerNE;
        long south = (long) (SCALE - weightX) * cornerSW + (long) weightX * cornerSE;
        long blended = (long) (SCALE - weightZ) * north + (long) weightZ * south;

        // blended 的单位是 SCALE * SCALE 分之一浓度，四舍五入后落在 MIN..MAX 内。
        long units = SCALE * (long) SCALE;
        int value = (int) ((blended + ROUND_HALF) / units);
        return Math.max(MIN, Math.min(MAX, value));
    }

    /** 网格角点的浓度：种子 + 维度 + 角点区块坐标的独立 64 位混合。 */
    private static int corner(long worldSeed, long dimensionHash, long chunkX, long chunkZ) {
        long h = mix64(worldSeed + SEED_SALT);
        h = mix64(h ^ dimensionHash);
        h = mix64(h ^ (chunkX * X_SALT));
        h = mix64(h ^ (chunkZ * Z_SALT));
        return MIN + (int) Math.floorMod(h, (long) (MAX - MIN + 1));
    }

    /** 维度名的稳定哈希，跨进程与 JVM 一致。 */
    private static long hashDimension(String dimensionId) {
        long h = FNV_OFFSET;
        for (int i = 0; i < dimensionId.length(); i++) {
            h ^= dimensionId.charAt(i);
            h *= FNV_PRIME;
        }
        return mix64(h ^ DIMENSION_SALT);
    }

    /** 64 位雪崩混合，保证坐标或种子的微小变化也会扩散到全部比特。 */
    private static long mix64(long value) {
        long h = value;
        h = (h ^ (h >>> 33)) * 0xFF51AFD7ED558CCDL;
        h = (h ^ (h >>> 33)) * 0xC4CEB9FE1A85EC53L;
        return h ^ (h >>> 33);
    }
}
