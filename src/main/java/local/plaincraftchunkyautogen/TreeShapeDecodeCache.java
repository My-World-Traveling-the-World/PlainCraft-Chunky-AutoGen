/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public final class TreeShapeDecodeCache {
    private static final Object[] LOCKS = new Object[64];
    private static final AtomicLong HITS = new AtomicLong();
    private static final AtomicLong MISSES = new AtomicLong();
    private static final AtomicLong DECODE_NANOS = new AtomicLong();
    private static volatile Reflection reflection;

    private TreeShapeDecodeCache() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void ensureDecoded(String string) {
        try {
            Object object;
            Reflection reflection = TreeShapeDecodeCache.reflection();
            if (reflection.complete(string)) {
                HITS.incrementAndGet();
                return;
            }
            Object object2 = object = LOCKS[(string.hashCode() & Integer.MAX_VALUE) % LOCKS.length];
            synchronized (object2) {
                if (reflection.complete(string)) {
                    HITS.incrementAndGet();
                    return;
                }
                MISSES.incrementAndGet();
                long l = System.nanoTime();
                reflection.decode.invoke(null, string);
                DECODE_NANOS.addAndGet(System.nanoTime() - l);
            }
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Tree shape decode cache failed: " + String.valueOf(throwable));
        }
    }

    public static long hits() {
        return HITS.get();
    }

    public static long misses() {
        return MISSES.get();
    }

    public static long decodeNanos() {
        return DECODE_NANOS.get();
    }

    public static void resetTelemetry() {
        HITS.set(0L);
        MISSES.set(0L);
        DECODE_NANOS.set(0L);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection() throws ReflectiveOperationException {
        Reflection reflection = TreeShapeDecodeCache.reflection;
        if (reflection != null) {
            return reflection;
        }
        Class<TreeShapeDecodeCache> clazz = TreeShapeDecodeCache.class;
        synchronized (TreeShapeDecodeCache.class) {
            reflection = TreeShapeDecodeCache.reflection;
            if (reflection == null) {
                TreeShapeDecodeCache.reflection = reflection = new Reflection();
            }
            // ** MonitorExit[var1_1] (shouldn't be in output)
            return reflection;
        }
    }

    static {
        for (int i = 0; i < LOCKS.length; ++i) {
            TreeShapeDecodeCache.LOCKS[i] = new Object();
        }
    }

    private static final class Reflection {
        private final Method decode;
        private final Method shortArrays;
        private final Method intArrays;

        private Reflection() throws ReflectiveOperationException {
            Class<?> clazz = Class.forName("tannyjung.tanshugetrees_handcode.systems.Caches$TreeShape");
            this.decode = clazz.getDeclaredMethod("getTreeShape", String.class);
            this.decode.setAccessible(true);
            Class<?> clazz2 = Class.forName("tannyjung.tanshugetrees_core.outside.CacheManager$DataShort");
            Class<?> clazz3 = Class.forName("tannyjung.tanshugetrees_core.outside.CacheManager$DataInt");
            this.shortArrays = clazz2.getDeclaredMethod("getArray", String.class);
            this.intArrays = clazz3.getDeclaredMethod("getArray", String.class);
            this.shortArrays.setAccessible(true);
            this.intArrays.setAccessible(true);
        }

        private boolean complete(String string) throws ReflectiveOperationException {
            Map map = (Map)this.shortArrays.invoke(null, "tree_shape_size");
            Map map2 = (Map)this.shortArrays.invoke(null, "tree_shape_data");
            Map map3 = (Map)this.intArrays.invoke(null, "tree_shape_block_count");
            return map.containsKey(string) && map2.containsKey(string) && map3.containsKey(string);
        }
    }
}

