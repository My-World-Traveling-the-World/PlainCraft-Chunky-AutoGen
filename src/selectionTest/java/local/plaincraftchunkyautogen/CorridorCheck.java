package local.plaincraftchunkyautogen;

import java.util.HashSet;
import java.util.Set;

/** 小选区用整张网格独立判定，核对逐排算法的宽度、端面、方向和负坐标。 */
final class CorridorCheck {
    static void run() {
        int[][] cases = {{0, 0}, {1, 0}, {0, -1}, {1, 1}, {0, 55}, {-33, 0}, {61, 61},
                {-71, 38}, {-24, -37}, {32, -93}, {127, 1}, {-1, 109}};
        for (int[] delta : cases) {
            int dx = delta[0], dz = delta[1];
            Set<Long> actual = collect(-32, 17, -32 + dx, 17 + dz);
            if (!actual.equals(collect(-32 + dx, 17 + dz, -32, 17))) throw new AssertionError("正反向选区不同");
            if (dx == 0 && dz == 0) {
                if (!actual.isEmpty()) throw new AssertionError("同区块仍有任务");
                continue;
            }
            if ((dx == 0 || dz == 0) && actual.size() != (Math.abs(dx + dz) + 1) * 21) {
                throw new AssertionError("轴向宽度应为 21");
            }
            double length = Math.hypot(dx, dz);
            for (int x = Math.min(0, dx) - 11; x <= Math.max(0, dx) + 11; x++) {
                for (int z = Math.min(0, dz) - 11; z <= Math.max(0, dz) + 11; z++) {
                    double along = (x * dx + z * dz) / length;
                    double across = (x * dz - z * dx) / length;
                    if (along < 0 || along > length + 1e-9 || Math.abs(across) >= 10.5) continue;
                    if (!actual.remove(key(x - 32, z + 17))) throw new AssertionError("漏块 " + x + "," + z);
                }
            }
            if (!actual.isEmpty()) throw new AssertionError("选区越界");
        }
        long[] distant = ChunkCorridor.between(-1250, 800, 1250, -800);
        if (distant.length < 61000 || distant.length > 64000) throw new AssertionError("长斜线宽度异常");
        System.out.println("PASS line geometry: reverse, corners, 21 chunks wide, long diagonal=" + distant.length);
    }

    private static Set<Long> collect(int x, int z, int endX, int endZ) {
        var chunks = new HashSet<Long>();
        for (long key : ChunkCorridor.between(x, z, endX, endZ)) {
            if (!chunks.add(key)) throw new AssertionError("重复区块");
        }
        return chunks;
    }

    private static long key(int x, int z) {
        return (x & 0xffffffffL) | (long) z << 32;
    }
}
