/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class HugeTreeSpatialIndex {
    private static final int BUCKET_SIZE = 64;
    private static final ConcurrentHashMap<String, DimensionIndex> DIMENSIONS = new ConcurrentHashMap();
    private static final ThreadLocal<List<Reservation>> TRANSACTION = new ThreadLocal();
    private static final ThreadLocal<Reservation> PENDING = new ThreadLocal();
    private static volatile Field worldPathField;
    private static volatile Method dictionaryMethod;

    private HugeTreeSpatialIndex() {
    }

    public static void begin() {
        TRANSACTION.set(new ArrayList());
        PENDING.remove();
    }

    public static void commit() {
        HugeTreeSpatialIndex.clearPending();
        TRANSACTION.remove();
    }

    public static void abort() {
        List<Reservation> list = TRANSACTION.get();
        TRANSACTION.remove();
        HugeTreeSpatialIndex.clearPending();
        if (list == null) {
            return;
        }
        for (Reservation reservation : list) {
            reservation.index.remove(reservation.bucket, reservation.point);
        }
    }

    public static Boolean testAndReserve(String string, String string2, int n, int n2, int n3) {
        try {
            HugeTreeSpatialIndex.clearPending();
            String string4 = HugeTreeSpatialIndex.dictionary(string2);
            String string5 = HugeTreeSpatialIndex.worldPath();
            String string6 = string5 + "|" + string;
            DimensionIndex dimensionIndex = DIMENSIONS.computeIfAbsent(string6, string3 -> new DimensionIndex(Path.of(string5, new String[0]), string));
            Reservation reservation = dimensionIndex.testAndReserve(string4, n, n2, n3);
            if (reservation == null) {
                return false;
            }
            PENDING.set(reservation);
            return true;
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Huge Trees spatial index fell back to original distance scan: " + String.valueOf(throwable));
            return null;
        }
    }

    public static void consumePending() {
        Reservation reservation = PENDING.get();
        PENDING.remove();
        if (reservation == null) {
            return;
        }
        List<Reservation> list = TRANSACTION.get();
        if (list != null) {
            list.add(reservation);
        }
    }

    public static void clearPending() {
        Reservation reservation = PENDING.get();
        PENDING.remove();
        if (reservation != null) {
            reservation.index.remove(reservation.bucket, reservation.point);
        }
    }

    public static int dimensionCount() {
        return DIMENSIONS.size();
    }

    private static String dictionary(String string) throws ReflectiveOperationException {
        Method method = dictionaryMethod;
        if (method == null) {
            Class<?> clazz = Class.forName("tannyjung.tanshugetrees_core.outside.CacheManager");
            method = clazz.getDeclaredMethod("getDictionary", String.class, Boolean.TYPE);
            method.setAccessible(true);
            dictionaryMethod = method;
        }
        return String.valueOf(method.invoke(null, string, false));
    }

    private static String worldPath() throws ReflectiveOperationException {
        Field field = worldPathField;
        if (field == null) {
            Class<?> clazz = Class.forName("tannyjung.tanshugetrees_core.Core");
            field = clazz.getDeclaredField("path_world_mod");
            field.setAccessible(true);
            worldPathField = field;
        }
        return String.valueOf(field.get(null));
    }

    private static long bucketKey(int n, int n2) {
        return (long)Math.floorDiv(n, 64) << 32 ^ (long)Math.floorDiv(n2, 64) & 0xFFFFFFFFL;
    }

    private record Reservation(DimensionIndex index, long bucket, Point point) {
    }

    private static final class DimensionIndex {
        private final Path root;
        private final String dimension;
        private final Map<Long, List<Point>> buckets = new HashMap<Long, List<Point>>();
        private final Set<Long> loadedRegions = new HashSet<Long>();

        private DimensionIndex(Path path, String string) {
            this.root = path;
            this.dimension = string;
        }

        private synchronized Reservation testAndReserve(String string, int n, int n2, int n3) throws Exception {
            List<Point> list;
            this.loadRegions(n, n2, n3);
            int n4 = Math.floorDiv(n - n3, 64);
            int n5 = Math.floorDiv(n + n3, 64);
            int n6 = Math.floorDiv(n2 - n3, 64);
            int n7 = Math.floorDiv(n2 + n3, 64);
            for (int i = n4; i <= n5; ++i) {
                for (int j = n6; j <= n7; ++j) {
                    list = this.buckets.get((long)i << 32 ^ (long)j & 0xFFFFFFFFL);
                    if (list == null) continue;
                    for (Point point : list) {
                        if (!point.id.equals(string) || Math.abs(n - point.x) > n3 || Math.abs(n2 - point.z) > n3) continue;
                        return null;
                    }
                }
            }
            long l2 = HugeTreeSpatialIndex.bucketKey(n, n2);
            list = new Point(string, n, n2);
            this.buckets.computeIfAbsent(l2, l -> new ArrayList()).add(list);
            return new Reservation(this, l2, (Point)((Object)list));
        }

        private void loadRegions(int n, int n2, int n3) throws Exception {
            int n4 = Math.floorDiv(n - n3, 512);
            int n5 = Math.floorDiv(n + n3, 512);
            int n6 = Math.floorDiv(n2 - n3, 512);
            int n7 = Math.floorDiv(n2 + n3, 512);
            for (int i = n4; i <= n5; ++i) {
                for (int j = n6; j <= n7; ++j) {
                    Path path;
                    long l2 = (long)i << 32 ^ (long)j & 0xFFFFFFFFL;
                    if (!this.loadedRegions.add(l2) || !Files.isRegularFile(path = this.root.resolve("world_gen/tree_locations").resolve(this.dimension).resolve(i + "," + j + ".bin"), new LinkOption[0])) continue;
                    ByteBuffer byteBuffer = ByteBuffer.wrap(Files.readAllBytes(path)).order(ByteOrder.BIG_ENDIAN);
                    while (byteBuffer.remaining() >= 10) {
                        String string = String.valueOf(byteBuffer.getShort());
                        int n8 = byteBuffer.getInt();
                        int n9 = byteBuffer.getInt();
                        this.buckets.computeIfAbsent(HugeTreeSpatialIndex.bucketKey(n8, n9), l -> new ArrayList()).add(new Point(string, n8, n9));
                    }
                }
            }
        }

        private synchronized void remove(long l, Point point) {
            List<Point> list = this.buckets.get(l);
            if (list != null) {
                list.remove(point);
                if (list.isEmpty()) {
                    this.buckets.remove(l);
                }
            }
        }
    }

    private record Point(String id, int x, int z) {
    }
}

