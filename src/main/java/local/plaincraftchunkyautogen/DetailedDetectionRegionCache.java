/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.level.ChunkPos
 *  net.minecraft.world.level.chunk.ChunkAccess
 *  net.minecraft.world.level.levelgen.GenerationStep$Decoration
 *  net.minecraft.world.level.levelgen.structure.Structure
 */
package local.plaincraftchunkyautogen;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.WorldGenHeightResolver;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class DetailedDetectionRegionCache {
    private static final String OCEAN_FLOOR = "OCEAN_FLOOR_WG";
    private static final String WORLD_SURFACE = "WORLD_SURFACE_WG";
    private static final Object FALLBACK_LOCK = new Object();
    private static final ConcurrentHashMap<RegionKey, RegionCache> REGIONS = new ConcurrentHashMap();
    private static final ThreadLocal<Context> CURRENT = new ThreadLocal();
    private static final AtomicInteger ACTIVE = new AtomicInteger();
    private static final AtomicLong HEIGHT_HITS = new AtomicLong();
    private static final AtomicLong HEIGHT_MISSES = new AtomicLong();
    private static final AtomicLong STATUS_HITS = new AtomicLong();
    private static final AtomicLong STATUS_MISSES = new AtomicLong();
    private static final AtomicLong HEIGHT_QUERY_NANOS = new AtomicLong();
    private static final AtomicLong DIRECT_HEIGHT_QUERIES = new AtomicLong();
    private static final AtomicLong ORIGINAL_HEIGHT_FALLBACKS = new AtomicLong();
    private static final AtomicLong STATUS_QUERY_NANOS = new AtomicLong();
    private static final AtomicLong STRUCTURE_HITS = new AtomicLong();
    private static final AtomicLong STRUCTURE_MISSES = new AtomicLong();
    private static final AtomicLong STRUCTURE_QUERY_NANOS = new AtomicLong();
    private static final AtomicLong PREPARED_REGIONS = new AtomicLong();
    private static volatile MethodHandle heightMethod;
    private static volatile MethodHandle statusMethod;

    private DetailedDetectionRegionCache() {
    }

    public static void enter(Object object, String string, int n, int n2, int n3, int n4, int n5, int n6) {
        if (CURRENT.get() != null) {
            CURRENT.remove();
            ACTIVE.decrementAndGet();
        }
        RegionCache regionCache = DetailedDetectionRegionCache.region(object, string, n, n2);
        CURRENT.set(new Context(object, string, regionCache, ConcurrentHashMap.newKeySet()));
        for (int i = n3 >> 5; i <= n4 >> 5; ++i) {
            for (int j = n5 >> 5; j <= n6 >> 5; ++j) {
                DetailedDetectionRegionCache.region(object, string, i, j);
                PREPARED_REGIONS.incrementAndGet();
            }
        }
        ACTIVE.incrementAndGet();
    }

    public static void exit() {
        if (CURRENT.get() != null) {
            CURRENT.remove();
            ACTIVE.decrementAndGet();
        }
    }

    public static Object lock() {
        Context context = CURRENT.get();
        return context == null ? FALLBACK_LOCK : context.lockCache.lock;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static int height(Object object, Object object2, Object object3, int n, int n2, String string, String string2) {
        Integer n3;
        Context context = CURRENT.get();
        if (context == null) {
            return DetailedDetectionRegionCache.invokeHeight(object, object2, object3, n, n2, string, string2);
        }
        RegionCache regionCache = DetailedDetectionRegionCache.region(context.world, context.dimension, n >> 9, n2 >> 9);
        HeightKind heightKind = HeightKind.of(string, string2);
        HeightTile heightTile = heightKind == null ? null : regionCache.heightTile(heightKind, n >> 4, n2 >> 4);
        int n4 = (n2 & 0xF) << 4 | n & 0xF;
        Integer n5 = n3 = heightTile == null ? regionCache.otherHeights.get(new HeightKey(DetailedDetectionRegionCache.pack(n, n2), string, string2)) : heightTile.get(n4);
        if (n3 != null) {
            HEIGHT_HITS.incrementAndGet();
            return n3;
        }
        if (heightTile != null) {
            HeightTile heightTile2 = heightTile;
            synchronized (heightTile2) {
                n3 = heightTile.get(n4);
                if (n3 != null) {
                    HEIGHT_HITS.incrementAndGet();
                    return n3;
                }
                int n6 = DetailedDetectionRegionCache.queryHeight(object, object2, object3, n, n2, string, string2);
                heightTile.put(n4, n6);
                HEIGHT_MISSES.incrementAndGet();
                return n6;
            }
        }
        int n7 = DetailedDetectionRegionCache.queryHeight(object, object2, object3, n, n2, string, string2);
        regionCache.otherHeights.put(new HeightKey(DetailedDetectionRegionCache.pack(n, n2), string, string2), n7);
        HEIGHT_MISSES.incrementAndGet();
        return n7;
    }

    public static boolean chunkStatus(Object object, Object object2, int n, int n2, String string) {
        Context context = CURRENT.get();
        if (context == null) {
            return DetailedDetectionRegionCache.invokeStatus(object, object2, string);
        }
        RegionCache regionCache = DetailedDetectionRegionCache.region(context.world, context.dimension, n >> 5, n2 >> 5);
        StatusKey statusKey = new StatusKey(n, n2, string);
        Boolean bl = regionCache.statuses.get(statusKey);
        if (bl != null) {
            STATUS_HITS.incrementAndGet();
            return bl;
        }
        if (context.incompleteStatuses.contains(statusKey)) {
            STATUS_HITS.incrementAndGet();
            return false;
        }
        long l = System.nanoTime();
        boolean bl2 = DetailedDetectionRegionCache.invokeStatus(object, object2, string);
        STATUS_QUERY_NANOS.addAndGet(System.nanoTime() - l);
        STATUS_MISSES.incrementAndGet();
        if (bl2) {
            regionCache.statuses.put(statusKey, true);
        } else {
            context.incompleteStatuses.add(statusKey);
        }
        return bl2;
    }

    public static Map blockingStructureReferences(ChunkAccess chunkAccess) {
        Context context = CURRENT.get();
        if (context == null) {
            return DetailedDetectionRegionCache.filterBlockingStructureReferences(chunkAccess);
        }
        ChunkPos chunkPos = chunkAccess.method_12004();
        int n = chunkPos.field_9181;
        int n2 = chunkPos.field_9180;
        RegionCache regionCache = DetailedDetectionRegionCache.region(context.world, context.dimension, n >> 5, n2 >> 5);
        long l2 = DetailedDetectionRegionCache.pack(n, n2);
        Map map = regionCache.blockingStructures.get(l2);
        if (map != null) {
            STRUCTURE_HITS.incrementAndGet();
            return map;
        }
        AtomicBoolean atomicBoolean = new AtomicBoolean();
        Map map2 = regionCache.blockingStructures.computeIfAbsent(l2, l -> {
            atomicBoolean.set(true);
            STRUCTURE_MISSES.incrementAndGet();
            return DetailedDetectionRegionCache.filterBlockingStructureReferences(chunkAccess);
        });
        if (!atomicBoolean.get()) {
            STRUCTURE_HITS.incrementAndGet();
        }
        return map2;
    }

    public static void resetTelemetryAndCaches() {
        HEIGHT_HITS.set(0L);
        HEIGHT_MISSES.set(0L);
        STATUS_HITS.set(0L);
        STATUS_MISSES.set(0L);
        HEIGHT_QUERY_NANOS.set(0L);
        DIRECT_HEIGHT_QUERIES.set(0L);
        ORIGINAL_HEIGHT_FALLBACKS.set(0L);
        STATUS_QUERY_NANOS.set(0L);
        STRUCTURE_HITS.set(0L);
        STRUCTURE_MISSES.set(0L);
        STRUCTURE_QUERY_NANOS.set(0L);
        PREPARED_REGIONS.set(0L);
    }

    public static void clearCaches() {
        if (ACTIVE.get() == 0) {
            REGIONS.clear();
        }
    }

    public static long heightHits() {
        return HEIGHT_HITS.get();
    }

    public static long heightMisses() {
        return HEIGHT_MISSES.get();
    }

    public static long statusHits() {
        return STATUS_HITS.get();
    }

    public static long statusMisses() {
        return STATUS_MISSES.get();
    }

    public static long heightQueryNanos() {
        return HEIGHT_QUERY_NANOS.get();
    }

    public static long directHeightQueries() {
        return DIRECT_HEIGHT_QUERIES.get();
    }

    public static long originalHeightFallbacks() {
        return ORIGINAL_HEIGHT_FALLBACKS.get();
    }

    public static long heightTiles() {
        long l = 0L;
        for (RegionCache regionCache : REGIONS.values()) {
            l += (long)regionCache.heightTileCount();
        }
        return l;
    }

    public static long statusQueryNanos() {
        return STATUS_QUERY_NANOS.get();
    }

    public static long structureHits() {
        return STRUCTURE_HITS.get();
    }

    public static long structureMisses() {
        return STRUCTURE_MISSES.get();
    }

    public static long structureQueryNanos() {
        return STRUCTURE_QUERY_NANOS.get();
    }

    public static long preparedRegions() {
        return PREPARED_REGIONS.get();
    }

    public static int regionCount() {
        return REGIONS.size();
    }

    private static int invokeHeight(Object object, Object object2, Object object3, int n, int n2, String string, String string2) {
        try {
            MethodHandle methodHandle = heightMethod;
            if (methodHandle == null) {
                methodHandle = DetailedDetectionRegionCache.resolveHeightMethod();
            }
            return methodHandle.invokeExact(object, object2, object3, n, n2, string, string2);
        }
        catch (Throwable throwable) {
            throw DetailedDetectionRegionCache.propagate(throwable);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static int queryHeight(Object object, Object object2, Object object3, int n, int n2, String string, String string2) {
        long l = System.nanoTime();
        try {
            Integer n3 = WorldGenHeightResolver.tryHeight(object, object2, object3, n, n2, string, string2);
            if (n3 != null) {
                DIRECT_HEIGHT_QUERIES.incrementAndGet();
                int n4 = n3;
                return n4;
            }
            ORIGINAL_HEIGHT_FALLBACKS.incrementAndGet();
            int n5 = DetailedDetectionRegionCache.invokeHeight(object, object2, object3, n, n2, string, string2);
            return n5;
        }
        finally {
            HEIGHT_QUERY_NANOS.addAndGet(System.nanoTime() - l);
        }
    }

    private static boolean invokeStatus(Object object, Object object2, String string) {
        try {
            MethodHandle methodHandle = statusMethod;
            if (methodHandle == null) {
                methodHandle = DetailedDetectionRegionCache.resolveStatusMethod();
            }
            return methodHandle.invokeExact(object, object2, string);
        }
        catch (Throwable throwable) {
            throw DetailedDetectionRegionCache.propagate(throwable);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Map filterBlockingStructureReferences(ChunkAccess chunkAccess) {
        long l = System.nanoTime();
        try {
            Map map = chunkAccess.method_12179();
            if (map.isEmpty()) {
                Map map2 = Collections.emptyMap();
                return map2;
            }
            for (Map.Entry entry : map.entrySet()) {
                Map.Entry entry2 = entry;
                Structure structure = (Structure)entry2.getKey();
                if (structure.method_41616() == GenerationStep.Decoration.field_13173) continue;
                Map map3 = Collections.singletonMap(entry2.getKey(), entry2.getValue());
                return map3;
            }
            Map map4 = Collections.emptyMap();
            return map4;
        }
        finally {
            STRUCTURE_QUERY_NANOS.addAndGet(System.nanoTime() - l);
        }
    }

    private static synchronized MethodHandle resolveHeightMethod() throws ReflectiveOperationException {
        if (heightMethod == null) {
            Method method = DetailedDetectionRegionCache.findMethod("getHeightWorldGen", 7);
            heightMethod = MethodHandles.lookup().unreflect(method).asType(MethodType.methodType(Integer.TYPE, Object.class, Object.class, Object.class, Integer.TYPE, Integer.TYPE, String.class, String.class));
        }
        return heightMethod;
    }

    private static synchronized MethodHandle resolveStatusMethod() throws ReflectiveOperationException {
        if (statusMethod == null) {
            Method method = DetailedDetectionRegionCache.findMethod("testChunkStatus", 3);
            statusMethod = MethodHandles.lookup().unreflect(method).asType(MethodType.methodType(Boolean.TYPE, Object.class, Object.class, String.class));
        }
        return statusMethod;
    }

    private static Method findMethod(String string, int n) throws ReflectiveOperationException {
        Class<?> clazz = Class.forName("tannyjung.tanshugetrees_core.game.GameUtils$Space");
        for (Method method : clazz.getDeclaredMethods()) {
            if (!method.getName().equals(string) || method.getParameterCount() != n) continue;
            method.setAccessible(true);
            return method;
        }
        throw new NoSuchMethodException(clazz.getName() + "." + string);
    }

    private static RuntimeException propagate(Throwable throwable) {
        if (throwable instanceof RuntimeException) {
            RuntimeException runtimeException = (RuntimeException)throwable;
            return runtimeException;
        }
        if (throwable instanceof Error) {
            Error error = (Error)throwable;
            throw error;
        }
        return new RuntimeException(throwable);
    }

    private static long pack(int n, int n2) {
        return (long)n << 32 ^ (long)n2 & 0xFFFFFFFFL;
    }

    private static RegionCache region(Object object, String string, int n, int n2) {
        return REGIONS.computeIfAbsent(new RegionKey(object, string, n, n2), regionKey -> new RegionCache());
    }

    private static final class RegionCache {
        private final Object lock = new Object();
        private final Map<Long, HeightTile> oceanFloorWorldGen = new ConcurrentHashMap<Long, HeightTile>();
        private final Map<Long, HeightTile> worldSurfaceWorldGen = new ConcurrentHashMap<Long, HeightTile>();
        private final Map<Long, HeightTile> oceanFloorFallback = new ConcurrentHashMap<Long, HeightTile>();
        private final Map<Long, HeightTile> worldSurfaceFallback = new ConcurrentHashMap<Long, HeightTile>();
        private final Map<HeightKey, Integer> otherHeights = new ConcurrentHashMap<HeightKey, Integer>();
        private final Map<StatusKey, Boolean> statuses = new ConcurrentHashMap<StatusKey, Boolean>();
        private final Map<Long, Map> blockingStructures = new ConcurrentHashMap<Long, Map>();

        private RegionCache() {
        }

        private HeightTile heightTile(HeightKind heightKind, int n, int n2) {
            Map<Long, HeightTile> map = switch (heightKind.ordinal()) {
                default -> throw new MatchException(null, null);
                case 0 -> this.oceanFloorWorldGen;
                case 1 -> this.worldSurfaceWorldGen;
                case 2 -> this.oceanFloorFallback;
                case 3 -> this.worldSurfaceFallback;
            };
            return map.computeIfAbsent(DetailedDetectionRegionCache.pack(n, n2), l -> new HeightTile());
        }

        private int heightTileCount() {
            return this.oceanFloorWorldGen.size() + this.worldSurfaceWorldGen.size() + this.oceanFloorFallback.size() + this.worldSurfaceFallback.size();
        }
    }

    private record Context(Object world, String dimension, RegionCache lockCache, Set<StatusKey> incompleteStatuses) {
    }

    private static enum HeightKind {
        OCEAN_FLOOR_WORLD_GEN,
        WORLD_SURFACE_WORLD_GEN,
        OCEAN_FLOOR_FALLBACK,
        WORLD_SURFACE_FALLBACK;


        private static HeightKind of(String string, String string2) {
            if (DetailedDetectionRegionCache.OCEAN_FLOOR.equals(string) && DetailedDetectionRegionCache.OCEAN_FLOOR.equals(string2)) {
                return OCEAN_FLOOR_WORLD_GEN;
            }
            if (DetailedDetectionRegionCache.WORLD_SURFACE.equals(string) && DetailedDetectionRegionCache.WORLD_SURFACE.equals(string2)) {
                return WORLD_SURFACE_WORLD_GEN;
            }
            if ("OCEAN_FLOOR".equals(string) && DetailedDetectionRegionCache.OCEAN_FLOOR.equals(string2)) {
                return OCEAN_FLOOR_FALLBACK;
            }
            if ("WORLD_SURFACE".equals(string) && DetailedDetectionRegionCache.WORLD_SURFACE.equals(string2)) {
                return WORLD_SURFACE_FALLBACK;
            }
            return null;
        }
    }

    private static final class HeightTile {
        private static final int EMPTY = Integer.MIN_VALUE;
        private final int[] heights = new int[256];

        private HeightTile() {
            Arrays.fill(this.heights, Integer.MIN_VALUE);
        }

        private Integer get(int n) {
            int n2 = this.heights[n];
            return n2 == Integer.MIN_VALUE ? null : Integer.valueOf(n2);
        }

        private void put(int n, int n2) {
            this.heights[n] = n2;
        }
    }

    private record HeightKey(long coordinate, String primaryType, String fallbackType) {
    }

    private record StatusKey(int chunkX, int chunkZ, String status) {
    }

    private static final class RegionKey {
        private final Object world;
        private final String dimension;
        private final int regionX;
        private final int regionZ;
        private final int hash;

        private RegionKey(Object object, String string, int n, int n2) {
            this.world = object;
            this.dimension = string;
            this.regionX = n;
            this.regionZ = n2;
            this.hash = ((System.identityHashCode(object) * 31 + string.hashCode()) * 31 + n) * 31 + n2;
        }

        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof RegionKey)) {
                return false;
            }
            RegionKey regionKey = (RegionKey)object;
            return this.world == regionKey.world && this.regionX == regionKey.regionX && this.regionZ == regionKey.regionZ && this.dimension.equals(regionKey.dimension);
        }

        public int hashCode() {
            return this.hash;
        }
    }
}

