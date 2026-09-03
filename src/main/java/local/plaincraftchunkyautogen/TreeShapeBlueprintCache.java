/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.TreeBodyBudget;

public final class TreeShapeBlueprintCache {
    private static final ConcurrentHashMap<String, Blueprint> BLUEPRINTS = new ConcurrentHashMap();
    private static final ConcurrentLinkedDeque<IndexEntry> INDEX_ORDER = new ConcurrentLinkedDeque();
    private static final AtomicInteger INDEX_COUNT = new AtomicInteger();
    private static final int MAX_INDEXES = 64;
    private static final ThreadLocal<PlacementContext> CURRENT = new ThreadLocal();
    private static final AtomicLong BLUEPRINT_HITS = new AtomicLong();
    private static final AtomicLong BLUEPRINT_MISSES = new AtomicLong();
    private static final AtomicLong INDEX_HITS = new AtomicLong();
    private static final AtomicLong INDEX_MISSES = new AtomicLong();
    private static final AtomicLong ORIENTATION_HITS = new AtomicLong();
    private static final AtomicLong ORIENTATION_MISSES = new AtomicLong();
    private static final AtomicLong ORIENTATION_NANOS = new AtomicLong();
    private static final AtomicLong BUILD_NANOS = new AtomicLong();
    private static final AtomicLong RAW_RECORDS = new AtomicLong();
    private static final AtomicLong SHARD_RECORDS = new AtomicLong();
    private static volatile MethodHandle shapeDataMethod;

    private TreeShapeBlueprintCache() {
    }

    public static void begin(int n, int n2, int n3, int n4, int n5, int n6, int n7, int n8) {
        CURRENT.set(new PlacementContext(n, n2, n3, n4, n5, n6, n7, n8));
    }

    public static void end() {
        CURRENT.remove();
        TreeBodyBudget.release();
    }

    public static short[] shapeData(String string) {
        Object object;
        PlacementContext placementContext = CURRENT.get();
        if (placementContext == null || placementContext.deadTreeLevel != 0) {
            short[] sArray = TreeShapeBlueprintCache.rawShapeData(string);
            TreeBodyBudget.acquireRecords((long)sArray.length / 4L);
            return sArray;
        }
        Blueprint blueprint = BLUEPRINTS.get(string);
        if (blueprint == null) {
            long l = System.nanoTime();
            Blueprint blueprint2 = Blueprint.compile(TreeShapeBlueprintCache.rawShapeData(string));
            Blueprint blueprint3 = BLUEPRINTS.putIfAbsent(string, blueprint2);
            Blueprint blueprint4 = blueprint = blueprint3 == null ? blueprint2 : blueprint3;
            if (blueprint3 == null) {
                BLUEPRINT_MISSES.incrementAndGet();
                BUILD_NANOS.addAndGet(System.nanoTime() - l);
                RAW_RECORDS.addAndGet(blueprint2.recordCount());
            } else {
                BLUEPRINT_HITS.incrementAndGet();
            }
        } else {
            BLUEPRINT_HITS.incrementAndGet();
        }
        TransformKey transformKey = new TransformKey(placementContext.rotation, placementContext.mirrored, placementContext.fallenDirection, Math.floorMod(placementContext.centerX, 16), Math.floorMod(placementContext.centerZ, 16));
        TransformIndex transformIndex = blueprint.indexes.get(transformKey);
        if (transformIndex == null) {
            long l = System.nanoTime();
            object = blueprint.buildIndex(transformKey);
            TransformIndex transformIndex2 = blueprint.indexes.putIfAbsent(transformKey, (TransformIndex)object);
            TransformIndex transformIndex3 = transformIndex = transformIndex2 == null ? object : transformIndex2;
            if (transformIndex2 == null) {
                INDEX_MISSES.incrementAndGet();
                BUILD_NANOS.addAndGet(System.nanoTime() - l);
                TreeShapeBlueprintCache.registerIndex(blueprint, transformKey, (TransformIndex)object);
            } else {
                INDEX_HITS.incrementAndGet();
            }
        } else {
            INDEX_HITS.incrementAndGet();
        }
        int n = Math.floorDiv(placementContext.centerX, 16);
        int n2 = Math.floorDiv(placementContext.centerZ, 16);
        object = transformIndex.shards.get(TreeShapeBlueprintCache.pack(placementContext.chunkX - n, placementContext.chunkZ - n2));
        if (object == null) {
            return transformIndex.missSentinel;
        }
        SHARD_RECORDS.addAndGet((long)((Object)object).length / 4L);
        TreeBodyBudget.acquireRecords((long)((Object)object).length / 4L);
        return object;
    }

    public static void resetTelemetry() {
        BLUEPRINT_HITS.set(0L);
        BLUEPRINT_MISSES.set(0L);
        INDEX_HITS.set(0L);
        INDEX_MISSES.set(0L);
        ORIENTATION_HITS.set(0L);
        ORIENTATION_MISSES.set(0L);
        ORIENTATION_NANOS.set(0L);
        BUILD_NANOS.set(0L);
        RAW_RECORDS.set(0L);
        SHARD_RECORDS.set(0L);
    }

    public static void clear() {
        CURRENT.remove();
        BLUEPRINTS.clear();
        INDEX_ORDER.clear();
        INDEX_COUNT.set(0);
    }

    public static long blueprintHits() {
        return BLUEPRINT_HITS.get();
    }

    public static long blueprintMisses() {
        return BLUEPRINT_MISSES.get();
    }

    public static long indexHits() {
        return INDEX_HITS.get();
    }

    public static long indexMisses() {
        return INDEX_MISSES.get();
    }

    public static long orientationHits() {
        return ORIENTATION_HITS.get();
    }

    public static long orientationMisses() {
        return ORIENTATION_MISSES.get();
    }

    public static long orientationNanos() {
        return ORIENTATION_NANOS.get();
    }

    public static long buildNanos() {
        return BUILD_NANOS.get();
    }

    public static long rawRecords() {
        return RAW_RECORDS.get();
    }

    public static long shardRecords() {
        return SHARD_RECORDS.get();
    }

    public static int cachedBlueprints() {
        return BLUEPRINTS.size();
    }

    private static short[] rawShapeData(String string) {
        try {
            MethodHandle methodHandle = shapeDataMethod;
            if (methodHandle == null) {
                methodHandle = TreeShapeBlueprintCache.resolveShapeDataMethod();
            }
            return methodHandle.invokeExact(string);
        }
        catch (Throwable throwable) {
            throw TreeShapeBlueprintCache.propagate(throwable);
        }
    }

    private static synchronized MethodHandle resolveShapeDataMethod() throws ReflectiveOperationException {
        if (shapeDataMethod == null) {
            Class<?> clazz = Class.forName("tannyjung.tanshugetrees_handcode.systems.Caches$TreeShape");
            Method method = clazz.getDeclaredMethod("getTreeShapeData", String.class);
            method.setAccessible(true);
            shapeDataMethod = MethodHandles.lookup().unreflect(method).asType(MethodType.methodType(short[].class, String.class));
        }
        return shapeDataMethod;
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

    private static long transformXZ(int n, int n2, int n3, OrientationKey orientationKey) {
        int n4 = n;
        int n5 = n2;
        int n6 = n3;
        if (orientationKey.rotation == 2) {
            n4 = n3;
            n6 = -n;
        } else if (orientationKey.rotation == 3) {
            n4 = -n;
            n6 = -n3;
        } else if (orientationKey.rotation == 4) {
            n4 = -n3;
            n6 = n;
        }
        if (orientationKey.mirrored == 1) {
            n4 = -n4;
        } else if (orientationKey.mirrored == 2) {
            n6 = -n6;
        }
        int n7 = n4;
        int n8 = n5;
        int n9 = n6;
        if (orientationKey.fallenDirection == 1) {
            n5 = n7;
            n4 = n8;
        } else if (orientationKey.fallenDirection == 2) {
            n5 = n9;
            n6 = n8;
        } else if (orientationKey.fallenDirection == 3) {
            n5 = n7;
            n4 = -n8;
        } else if (orientationKey.fallenDirection == 4) {
            n5 = n9;
            n6 = -n8;
        }
        return (long)n4 << 32 ^ (long)n6 & 0xFFFFFFFFL;
    }

    private static void registerIndex(Blueprint blueprint, TransformKey transformKey, TransformIndex transformIndex) {
        INDEX_ORDER.addLast(new IndexEntry(blueprint, transformKey, transformIndex));
        INDEX_COUNT.incrementAndGet();
        while (INDEX_COUNT.get() > 64) {
            IndexEntry indexEntry = INDEX_ORDER.pollFirst();
            if (indexEntry == null) {
                return;
            }
            if (!indexEntry.blueprint.indexes.remove(indexEntry.key, indexEntry.index)) continue;
            INDEX_COUNT.decrementAndGet();
        }
    }

    private record PlacementContext(int chunkX, int chunkZ, int centerX, int centerZ, int rotation, int mirrored, int fallenDirection, int deadTreeLevel) {
    }

    private static final class Blueprint {
        private static final short[] EMPTY = new short[0];
        private final short[] types;
        private final short[] x;
        private final short[] y;
        private final short[] z;
        private final ConcurrentHashMap<TransformKey, TransformIndex> indexes = new ConcurrentHashMap();
        private final ConcurrentHashMap<OrientationKey, OrientedGeometry> orientations = new ConcurrentHashMap();

        private Blueprint(short[] sArray, short[] sArray2, short[] sArray3, short[] sArray4) {
            this.types = sArray;
            this.x = sArray2;
            this.y = sArray3;
            this.z = sArray4;
        }

        private static Blueprint compile(short[] sArray) {
            if (sArray == null || sArray.length == 0 || sArray.length % 4 != 0) {
                return new Blueprint(EMPTY, EMPTY, EMPTY, EMPTY);
            }
            int n = sArray.length / 4;
            short[] sArray2 = new short[n];
            short[] sArray3 = new short[n];
            short[] sArray4 = new short[n];
            short[] sArray5 = new short[n];
            int n2 = 0;
            for (int i = 0; i < n; ++i) {
                sArray2[i] = sArray[n2++];
                sArray3[i] = sArray[n2++];
                sArray4[i] = sArray[n2++];
                sArray5[i] = sArray[n2++];
            }
            return new Blueprint(sArray2, sArray3, sArray4, sArray5);
        }

        private int recordCount() {
            return this.types.length;
        }

        private TransformIndex buildIndex(TransformKey transformKey) {
            Object object;
            OrientationKey orientationKey = new OrientationKey(transformKey.rotation, transformKey.mirrored, transformKey.fallenDirection);
            OrientedGeometry orientedGeometry = this.orientations.get(orientationKey);
            if (orientedGeometry == null) {
                long l2 = System.nanoTime();
                object = this.buildOrientation(orientationKey);
                OrientedGeometry orientedGeometry2 = this.orientations.putIfAbsent(orientationKey, (OrientedGeometry)object);
                OrientedGeometry orientedGeometry3 = orientedGeometry = orientedGeometry2 == null ? object : orientedGeometry2;
                if (orientedGeometry2 == null) {
                    ORIENTATION_MISSES.incrementAndGet();
                    ORIENTATION_NANOS.addAndGet(System.nanoTime() - l2);
                } else {
                    ORIENTATION_HITS.incrementAndGet();
                }
            } else {
                ORIENTATION_HITS.incrementAndGet();
            }
            HashMap<Long, ShortBuilder> hashMap = new HashMap<Long, ShortBuilder>();
            for (int i = 0; i < this.types.length; ++i) {
                int n = orientedGeometry.x[i];
                int n2 = orientedGeometry.z[i];
                int n3 = Math.floorDiv(transformKey.centerLocalX + n, 16);
                int n4 = Math.floorDiv(transformKey.centerLocalZ + n2, 16);
                hashMap.computeIfAbsent(TreeShapeBlueprintCache.pack(n3, n4), l -> new ShortBuilder()).add(this.types[i], this.x[i], this.y[i], this.z[i]);
            }
            HashMap hashMap2 = new HashMap(hashMap.size());
            hashMap.forEach((l, shortBuilder) -> hashMap2.put(l, shortBuilder.toArray()));
            object = EMPTY;
            for (short[] sArray : hashMap2.values()) {
                if (sArray.length < 4) continue;
                object = Arrays.copyOf(sArray, 4);
                break;
            }
            return new TransformIndex(Map.copyOf(hashMap2), (short[])object);
        }

        private OrientedGeometry buildOrientation(OrientationKey orientationKey) {
            int[] nArray = new int[this.types.length];
            int[] nArray2 = new int[this.types.length];
            for (int i = 0; i < this.types.length; ++i) {
                long l = TreeShapeBlueprintCache.transformXZ(this.x[i], this.y[i], this.z[i], orientationKey);
                nArray[i] = (int)(l >> 32);
                nArray2[i] = (int)l;
            }
            return new OrientedGeometry(nArray, nArray2);
        }
    }

    private record TransformKey(int rotation, int mirrored, int fallenDirection, int centerLocalX, int centerLocalZ) {
    }

    private record TransformIndex(Map<Long, short[]> shards, short[] missSentinel) {
    }

    private record OrientationKey(int rotation, int mirrored, int fallenDirection) {
    }

    private record IndexEntry(Blueprint blueprint, TransformKey key, TransformIndex index) {
    }

    private record OrientedGeometry(int[] x, int[] z) {
    }

    private static final class ShortBuilder {
        private short[] values = new short[256];
        private int size;

        private ShortBuilder() {
        }

        private void add(short s, short s2, short s3, short s4) {
            if (this.size + 4 > this.values.length) {
                this.values = Arrays.copyOf(this.values, this.values.length * 2);
            }
            this.values[this.size++] = s;
            this.values[this.size++] = s2;
            this.values[this.size++] = s3;
            this.values[this.size++] = s4;
        }

        private short[] toArray() {
            return Arrays.copyOf(this.values, this.size);
        }
    }
}

