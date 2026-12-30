package local.plaincraftchunkyautogen;

import java.util.stream.LongStream;

/** 两端按区块中心垂直截断。以区块中心判定归属，沿线宽 1 + 2 × 10 个区块。 */
final class ChunkCorridor {
    static final int SIDE = 10;

    private ChunkCorridor() {}

    static long[] between(int startX, int startZ, int endX, int endZ) {
        int dx = endX - startX;
        int dz = endZ - startZ;
        if (dx == 0 && dz == 0) return new long[0];

        // 沿较长的轴逐排推进。只扫描直线附近的窄带，斜线也不遍历整个外接矩形。
        boolean alongX = Math.abs(dx) >= Math.abs(dz);
        int major = alongX ? dx : dz;
        int minor = alongX ? dz : dx;
        int length = Math.abs(major);
        long squared = (long) dx * dx + (long) dz * dz;
        double crossLimit = (SIDE + 0.5) * Math.sqrt(squared);
        int reach = (int) Math.ceil(crossLimit / length);
        var chunks = LongStream.builder();
        // 斜向截面的两角可能伸到起终点的主轴坐标以外。
        for (int step = -SIDE; step <= length + SIDE; step++) {
            int u = step * Integer.signum(major);
            int middle = (int) Math.round((double) step * minor / length);
            for (int v = middle - reach; v <= middle + reach; v++) {
                long projection = (long) u * major + (long) v * minor;
                if (projection < 0 || projection > squared) continue;
                long cross = (long) v * major - (long) u * minor;
                if (Math.abs(cross) >= crossLimit) continue;
                int x = startX + (alongX ? u : v);
                int z = startZ + (alongX ? v : u);
                chunks.accept(Integer.toUnsignedLong(x) | ((long) z << 32));
            }
        }
        return chunks.build().toArray();
    }
}
