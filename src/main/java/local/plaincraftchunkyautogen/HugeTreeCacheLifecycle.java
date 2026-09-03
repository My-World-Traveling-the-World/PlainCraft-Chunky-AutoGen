/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import local.plaincraftchunkyautogen.DetailedDetectionRegionCache;
import local.plaincraftchunkyautogen.DetailedDetectionStateIndex;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.HugeTreeCachePrewarmer;
import local.plaincraftchunkyautogen.HugeTreeRegionPrewarmer;
import local.plaincraftchunkyautogen.HugeTreeStorageCache;
import local.plaincraftchunkyautogen.TreePlacerRegionIndex;
import local.plaincraftchunkyautogen.TreeShapeBlueprintCache;

public final class HugeTreeCacheLifecycle {
    private static final long CHECK_INTERVAL_NANOS = 5000000000L;
    private static String currentWorldRoot = "";
    private static long currentFingerprint;
    private static long nextCheckNanos;
    private static volatile Field configPath;

    private HugeTreeCacheLifecycle() {
    }

    public static synchronized boolean observe(String string, Map<String, Map<String, String>> map) {
        boolean bl;
        long l = System.nanoTime();
        boolean bl2 = bl = !currentWorldRoot.isEmpty() && !currentWorldRoot.equals(string);
        if (!bl && currentWorldRoot.equals(string) && l < nextCheckNanos) {
            return false;
        }
        long l2 = HugeTreeCacheLifecycle.fingerprint(map);
        boolean bl3 = currentFingerprint != 0L && currentFingerprint != l2;
        boolean bl4 = bl || bl3;
        currentWorldRoot = string;
        currentFingerprint = l2;
        nextCheckNanos = l + 5000000000L;
        if (bl4) {
            HugeTreeCacheLifecycle.clearCaches();
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees cache epoch advanced: worldChanged=%s, configChanged=%s, fingerprint=%016x.%n", bl, bl3, l2);
        }
        return bl4;
    }

    static synchronized void resetForTest() {
        currentWorldRoot = "";
        currentFingerprint = 0L;
        nextCheckNanos = 0L;
    }

    private static void clearCaches() {
        DetailedDetectionStateIndex.clear();
        DetailedDetectionRegionCache.clearCaches();
        TreePlacerRegionIndex.clear();
        TreeShapeBlueprintCache.clear();
        HugeTreeStorageCache.clear();
        HugeTreeCachePrewarmer.clear();
        HugeTreeRegionPrewarmer.clear();
    }

    private static long fingerprint(Map<String, Map<String, String>> map) {
        long l = -3750763034362895579L;
        ArrayList<String> arrayList = new ArrayList<String>(map.keySet());
        Collections.sort(arrayList);
        for (String string : arrayList) {
            l = HugeTreeCacheLifecycle.mix(l, string);
            Map<String, String> map2 = map.get(string);
            if (map2 == null) continue;
            ArrayList<String> arrayList2 = new ArrayList<String>(map2.keySet());
            Collections.sort(arrayList2);
            for (String string2 : arrayList2) {
                l = HugeTreeCacheLifecycle.mix(l, string2);
                l = HugeTreeCacheLifecycle.mix(l, map2.get(string2));
            }
            if (!"true".equals(map2.get("enable"))) continue;
            l = HugeTreeCacheLifecycle.fingerprintStorage(l, map2.get("path_storage"));
        }
        return l;
    }

    private static long fingerprintStorage(long l, String string) {
        if (string == null || string.isBlank()) {
            return l;
        }
        try {
            List<Path> list;
            Path path2 = Path.of(HugeTreeCacheLifecycle.resolveConfigPath(), new String[0]).resolve("dev").resolve("temporary").resolve(string);
            if (!Files.isDirectory(path2, new LinkOption[0])) {
                return HugeTreeCacheLifecycle.mix(l, "missing:" + string);
            }
            try (Stream<Path> stream = Files.list(path2);){
                list = stream.filter(path -> Files.isRegularFile(path, new LinkOption[0])).sorted().toList();
            }
            for (Path path3 : list) {
                l = HugeTreeCacheLifecycle.mix(l, path3.getFileName().toString());
                l ^= Files.size(path3);
                l *= 1099511628211L;
                l ^= Files.getLastModifiedTime(path3, new LinkOption[0]).toMillis();
                l *= 1099511628211L;
            }
        }
        catch (Throwable throwable) {
            return HugeTreeCacheLifecycle.mix(l, "unavailable:" + string);
        }
        return l;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    private static String resolveConfigPath() throws ReflectiveOperationException {
        Field field = configPath;
        if (field != null) return String.valueOf(field.get(null));
        Class<HugeTreeCacheLifecycle> clazz = HugeTreeCacheLifecycle.class;
        synchronized (HugeTreeCacheLifecycle.class) {
            field = configPath;
            if (field != null) return String.valueOf(field.get(null));
            Class<?> clazz2 = Class.forName("tannyjung.tanshugetrees_core.Core");
            field = clazz2.getDeclaredField("path_config");
            field.setAccessible(true);
            configPath = field;
            // ** MonitorExit[var1_1] (shouldn't be in output)
            return String.valueOf(field.get(null));
        }
    }

    private static long mix(long l, String string) {
        String string2 = string == null ? "<null>" : string;
        for (int i = 0; i < string2.length(); ++i) {
            l ^= (long)string2.charAt(i);
            l *= 1099511628211L;
        }
        return l;
    }
}

