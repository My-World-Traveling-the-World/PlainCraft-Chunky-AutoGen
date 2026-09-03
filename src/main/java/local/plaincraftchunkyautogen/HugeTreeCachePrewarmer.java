/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.HugeTreeStorageCache;

public final class HugeTreeCachePrewarmer {
    static final int SIZE_HEADER_BYTES = 12;
    private static final Set<String> OBSERVED = ConcurrentHashMap.newKeySet();
    private static final AtomicBoolean CURRENT_CONFIG_PREWARM_REQUESTED = new AtomicBoolean();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "PlainCraft Huge Trees cache prewarmer");
        thread.setDaemon(true);
        thread.setPriority(4);
        return thread;
    });
    private static volatile Reflection reflection;

    private HugeTreeCachePrewarmer() {
    }

    public static void prewarmCurrentConfigAsync() {
        if (!CURRENT_CONFIG_PREWARM_REQUESTED.compareAndSet(false, true)) {
            return;
        }
        try {
            Map<String, Map<String, String>> map = HugeTreeCachePrewarmer.reflection().worldGenConfig();
            if (map == null || map.isEmpty()) {
                CURRENT_CONFIG_PREWARM_REQUESTED.set(false);
                return;
            }
            HugeTreeCachePrewarmer.observe(map);
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees header prewarm queued from loaded world-gen config: entries=%d.%n", map.size());
        }
        catch (Throwable throwable) {
            CURRENT_CONFIG_PREWARM_REQUESTED.set(false);
            System.err.println("[PlainCraft Chunky AutoGen] Huge Trees startup cache prewarm could not be queued: " + String.valueOf(throwable));
        }
    }

    public static void observe(Map<String, Map<String, String>> map) {
        for (Map.Entry<String, Map<String, String>> entry : map.entrySet()) {
            String string;
            Map<String, String> map2 = entry.getValue();
            if (!"true".equals(map2.get("enable")) || (string = map2.get("path_storage")) == null || string.isBlank() || !OBSERVED.add(string)) continue;
            EXECUTOR.execute(() -> HugeTreeCachePrewarmer.prewarm(string));
        }
    }

    public static void clear() {
        OBSERVED.clear();
    }

    private static void prewarm(String string) {
        long l = System.nanoTime();
        int n = 0;
        try {
            Reflection reflection = HugeTreeCachePrewarmer.reflection();
            File file = new File(reflection.configPath() + "/dev/temporary/" + string);
            File[] fileArray = HugeTreeStorageCache.listFiles(file);
            if (fileArray == null) {
                return;
            }
            for (File file2 : fileArray) {
                if (!file2.isFile()) continue;
                String string2 = string + "|" + file2.getName();
                if (!reflection.hasTreeShapeSize(string2)) {
                    reflection.setTreeShapeSize.invoke(null, "tree_shape_size", string2, HugeTreeCachePrewarmer.readSizeHeader(file2));
                }
                ++n;
            }
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees size headers prewarmed: storage=%s, shapes=%d, bytes=%d, time=%.1fms.%n", string, n, (long)n * 12L, (double)(System.nanoTime() - l) / 1000000.0);
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Huge Trees cache prewarm skipped for " + string + ": " + String.valueOf(throwable));
        }
    }

    static short[] readSizeHeader(File file) throws IOException {
        ByteBuffer byteBuffer = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN);
        try (Object object = FileChannel.open(file.toPath(), StandardOpenOption.READ);){
            while (byteBuffer.hasRemaining() && ((FileChannel)object).read(byteBuffer) >= 0) {
            }
        }
        if (byteBuffer.hasRemaining()) {
            throw new IOException("Tree shape header is truncated: " + String.valueOf(file));
        }
        byteBuffer.flip();
        object = new short[6];
        for (int i = 0; i < ((Object)object).length; ++i) {
            object[i] = byteBuffer.getShort();
        }
        return object;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection() throws ReflectiveOperationException {
        Reflection reflection = HugeTreeCachePrewarmer.reflection;
        if (reflection != null) {
            return reflection;
        }
        Class<HugeTreeCachePrewarmer> clazz = HugeTreeCachePrewarmer.class;
        synchronized (HugeTreeCachePrewarmer.class) {
            reflection = HugeTreeCachePrewarmer.reflection;
            if (reflection == null) {
                HugeTreeCachePrewarmer.reflection = reflection = new Reflection();
            }
            // ** MonitorExit[var1_1] (shouldn't be in output)
            return reflection;
        }
    }

    private static final class Reflection {
        private final Field configPath;
        private final Method getWorldGenConfig;
        private final Method getTreeShapeSizes;
        private final Method setTreeShapeSize;

        private Reflection() throws ReflectiveOperationException {
            Class<?> clazz = Class.forName("tannyjung.tanshugetrees_core.Core");
            this.configPath = clazz.getDeclaredField("path_config");
            this.configPath.setAccessible(true);
            Class<?> clazz2 = Class.forName("tannyjung.tanshugetrees_core.outside.ConfigDynamic");
            this.getWorldGenConfig = clazz2.getDeclaredMethod("getData", String.class);
            this.getWorldGenConfig.setAccessible(true);
            Class<?> clazz3 = Class.forName("tannyjung.tanshugetrees_core.outside.CacheManager$DataShort");
            this.getTreeShapeSizes = clazz3.getDeclaredMethod("getArray", String.class);
            this.setTreeShapeSize = clazz3.getDeclaredMethod("setArray", String.class, String.class, short[].class);
            this.getTreeShapeSizes.setAccessible(true);
            this.setTreeShapeSize.setAccessible(true);
        }

        private String configPath() throws IllegalAccessException {
            return String.valueOf(this.configPath.get(null));
        }

        private Map<String, Map<String, String>> worldGenConfig() throws ReflectiveOperationException {
            return (Map)this.getWorldGenConfig.invoke(null, "world_gen");
        }

        private boolean hasTreeShapeSize(String string) throws ReflectiveOperationException {
            Map map = (Map)this.getTreeShapeSizes.invoke(null, "tree_shape_size");
            return map.containsKey(string);
        }
    }
}

