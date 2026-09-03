/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class TreePlacerRegionIndex {
    private static final int RECORD_BYTES = 28;
    private static final int MAXIMUM_REGIONS = 128;
    private static final ConcurrentHashMap<String, RegionIndex> REGIONS = new ConcurrentHashMap();
    private static final AtomicLong HITS = new AtomicLong();
    private static final AtomicLong MISSES = new AtomicLong();
    private static final AtomicLong LOAD_NANOS = new AtomicLong();
    private static final AtomicLong EVICTIONS = new AtomicLong();
    private static final AtomicInteger HIGH_WATER_REGIONS = new AtomicInteger();
    private static volatile Reflection reflection;

    private TreePlacerRegionIndex() {
    }

    public static ByteBuffer get(String string, Object object) {
        try {
            Reflection reflection = TreePlacerRegionIndex.reflection();
            int n = reflection.chunkX.getInt(object);
            int n2 = reflection.chunkZ.getInt(object);
            return TreePlacerRegionIndex.get(Path.of(reflection.worldPath(), new String[0]), string, n, n2);
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] TreePlacer region index failed: " + String.valueOf(throwable));
            return ByteBuffer.allocate(0);
        }
    }

    static ByteBuffer get(Path path, String string2, int n, int n2) {
        try {
            int n3 = n >> 5;
            int n4 = n2 >> 5;
            Path path2 = path.resolve("world_gen").resolve("place").resolve(string2).resolve(n3 + "," + n4 + ".bin").toAbsolutePath().normalize();
            FileSignature fileSignature = TreePlacerRegionIndex.signature(path2);
            String string3 = path2.toString();
            RegionIndex regionIndex2 = REGIONS.get(string3);
            if (regionIndex2 != null && regionIndex2.signature.equals(fileSignature)) {
                HITS.incrementAndGet();
                regionIndex2.lastAccessNanos = System.nanoTime();
                return regionIndex2.buffer(n, n2);
            }
            MISSES.incrementAndGet();
            RegionIndex regionIndex3 = REGIONS.compute(string3, (string, regionIndex) -> {
                FileSignature fileSignature = TreePlacerRegionIndex.signature(path2);
                if (regionIndex != null && regionIndex.signature.equals(fileSignature)) {
                    return regionIndex;
                }
                return TreePlacerRegionIndex.load(path2, fileSignature, n3, n4);
            });
            TreePlacerRegionIndex.trim();
            TreePlacerRegionIndex.recordHighWater();
            return regionIndex3.buffer(n, n2);
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] TreePlacer region index failed: " + String.valueOf(throwable));
            return ByteBuffer.allocate(0);
        }
    }

    public static void prewarmRegion(Path path, String string2, int n, int n2) {
        try {
            Path path2 = path.resolve("world_gen").resolve("place").resolve(string2).resolve(n + "," + n2 + ".bin").toAbsolutePath().normalize();
            FileSignature fileSignature = TreePlacerRegionIndex.signature(path2);
            REGIONS.compute(path2.toString(), (string, regionIndex) -> {
                if (regionIndex != null && regionIndex.signature.equals(fileSignature)) {
                    return regionIndex;
                }
                return TreePlacerRegionIndex.load(path2, fileSignature, n, n2);
            });
            TreePlacerRegionIndex.trim();
            TreePlacerRegionIndex.recordHighWater();
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] TreePlacer region prewarm failed: " + String.valueOf(throwable));
        }
    }

    public static void clear() {
        REGIONS.clear();
    }

    public static long hits() {
        return HITS.get();
    }

    public static long misses() {
        return MISSES.get();
    }

    public static long loadNanos() {
        return LOAD_NANOS.get();
    }

    public static int cachedRegions() {
        return REGIONS.size();
    }

    public static long evictions() {
        return EVICTIONS.get();
    }

    public static int highWaterRegions() {
        return HIGH_WATER_REGIONS.get();
    }

    public static long estimatedBytes() {
        long l = 0L;
        for (RegionIndex regionIndex : REGIONS.values()) {
            l += regionIndex.estimatedBytes();
        }
        return l;
    }

    public static void resetTelemetry() {
        HITS.set(0L);
        MISSES.set(0L);
        LOAD_NANOS.set(0L);
        EVICTIONS.set(0L);
        HIGH_WATER_REGIONS.set(REGIONS.size());
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static RegionIndex load(Path path, FileSignature fileSignature, int n, int n2) {
        Object object;
        long l2 = System.nanoTime();
        HashMap<Long, ByteArrayOutputStream> hashMap = new HashMap<Long, ByteArrayOutputStream>();
        try {
            object = Files.isRegularFile(path, new LinkOption[0]) ? Files.readAllBytes(path) : new byte[]{};
            ByteBuffer byteBuffer = ByteBuffer.wrap((byte[])object).order(ByteOrder.BIG_ENDIAN);
            while (byteBuffer.remaining() >= 28) {
                int n3 = byteBuffer.position();
                byteBuffer.getShort();
                byteBuffer.getShort();
                byteBuffer.getInt();
                byteBuffer.getInt();
                int n4 = byteBuffer.getInt();
                int n5 = byteBuffer.getInt();
                int n6 = byteBuffer.getInt();
                int n7 = byteBuffer.getInt();
                byte[] byArray = new byte[28];
                System.arraycopy(object, n3, byArray, 0, 28);
                for (int i = n4; i <= n6; ++i) {
                    if (i >> 5 != n) continue;
                    for (int j = n5; j <= n7; ++j) {
                        if (j >> 5 != n2) continue;
                        hashMap.computeIfAbsent(TreePlacerRegionIndex.chunkKey(i, j), l -> new ByteArrayOutputStream()).writeBytes(byArray);
                    }
                }
            }
        }
        catch (Exception exception) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to load TreePlacer region " + String.valueOf(path) + ": " + String.valueOf(exception));
        }
        finally {
            LOAD_NANOS.addAndGet(System.nanoTime() - l2);
        }
        object = new HashMap(hashMap.size());
        for (Map.Entry entry : hashMap.entrySet()) {
            ((HashMap)object).put((Long)entry.getKey(), ((ByteArrayOutputStream)entry.getValue()).toByteArray());
        }
        return new RegionIndex(fileSignature, Map.copyOf(object));
    }

    private static FileSignature signature(Path path) {
        try {
            if (!Files.isRegularFile(path, new LinkOption[0])) {
                return FileSignature.EMPTY;
            }
            FileTime fileTime = Files.getLastModifiedTime(path, new LinkOption[0]);
            return new FileSignature(Files.size(path), fileTime.toMillis());
        }
        catch (Exception exception) {
            return FileSignature.EMPTY;
        }
    }

    private static void trim() {
        while (REGIONS.size() > 128) {
            Map.Entry<String, RegionIndex> entry = null;
            for (Map.Entry<String, RegionIndex> entry2 : REGIONS.entrySet()) {
                if (entry != null && entry2.getValue().lastAccessNanos >= entry.getValue().lastAccessNanos) continue;
                entry = entry2;
            }
            if (entry == null || !REGIONS.remove(entry.getKey(), entry.getValue())) {
                return;
            }
            EVICTIONS.incrementAndGet();
        }
    }

    private static void recordHighWater() {
        HIGH_WATER_REGIONS.accumulateAndGet(REGIONS.size(), Math::max);
    }

    private static long chunkKey(int n, int n2) {
        return (long)n << 32 ^ (long)n2 & 0xFFFFFFFFL;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection() throws ReflectiveOperationException {
        Reflection reflection = TreePlacerRegionIndex.reflection;
        if (reflection != null) {
            return reflection;
        }
        Class<TreePlacerRegionIndex> clazz = TreePlacerRegionIndex.class;
        synchronized (TreePlacerRegionIndex.class) {
            reflection = TreePlacerRegionIndex.reflection;
            if (reflection == null) {
                TreePlacerRegionIndex.reflection = reflection = new Reflection();
            }
            // ** MonitorExit[var1_1] (shouldn't be in output)
            return reflection;
        }
    }

    private static final class Reflection {
        private final Field chunkX;
        private final Field chunkZ;
        private final Field worldPath;

        private Reflection() throws ReflectiveOperationException {
            Class<?> clazz = Class.forName("net.minecraft.class_1923");
            this.chunkX = clazz.getDeclaredField("field_9181");
            this.chunkZ = clazz.getDeclaredField("field_9180");
            this.chunkX.setAccessible(true);
            this.chunkZ.setAccessible(true);
            Class<?> clazz2 = Class.forName("tannyjung.tanshugetrees_core.Core");
            this.worldPath = clazz2.getDeclaredField("path_world_mod");
            this.worldPath.setAccessible(true);
        }

        private String worldPath() throws IllegalAccessException {
            return String.valueOf(this.worldPath.get(null));
        }
    }

    private record FileSignature(long size, long modifiedMillis) {
        private static final FileSignature EMPTY = new FileSignature(0L, 0L);
    }

    private static final class RegionIndex {
        private final FileSignature signature;
        private final Map<Long, byte[]> chunks;
        private volatile long lastAccessNanos = System.nanoTime();

        private RegionIndex(FileSignature fileSignature, Map<Long, byte[]> map) {
            this.signature = fileSignature;
            this.chunks = map;
        }

        private ByteBuffer buffer(int n, int n2) {
            this.lastAccessNanos = System.nanoTime();
            byte[] byArray = this.chunks.get(TreePlacerRegionIndex.chunkKey(n, n2));
            return byArray == null ? ByteBuffer.allocate(0) : ByteBuffer.wrap(byArray).order(ByteOrder.BIG_ENDIAN);
        }

        private long estimatedBytes() {
            long l = 0L;
            for (byte[] byArray : this.chunks.values()) {
                l += 48L + (long)byArray.length;
            }
            return l;
        }
    }
}

