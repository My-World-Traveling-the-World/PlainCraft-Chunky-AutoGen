/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class HugeTreeConfigValueCache {
    private static final ConcurrentHashMap<String, Double> DOUBLES = new ConcurrentHashMap();
    private static final ConcurrentHashMap<String, Integer> INTEGERS = new ConcurrentHashMap();
    private static volatile int configFingerprint;

    private HugeTreeConfigValueCache() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void observe(Map<String, Map<String, String>> map) {
        int n = map.hashCode();
        if (n == configFingerprint) {
            return;
        }
        Class<HugeTreeConfigValueCache> clazz = HugeTreeConfigValueCache.class;
        synchronized (HugeTreeConfigValueCache.class) {
            if (n == configFingerprint) {
                // ** MonitorExit[var2_2] (shouldn't be in output)
                return;
            }
            DOUBLES.clear();
            INTEGERS.clear();
            map.values().parallelStream().forEach(HugeTreeConfigValueCache::preparse);
            configFingerprint = n;
            // ** MonitorExit[var2_2] (shouldn't be in output)
            return;
        }
    }

    public static double parseDouble(String string) {
        return DOUBLES.computeIfAbsent(string, Double::parseDouble);
    }

    public static int parseInt(String string) {
        return INTEGERS.computeIfAbsent(string, Integer::parseInt);
    }

    public static int doubleCount() {
        return DOUBLES.size();
    }

    public static int integerCount() {
        return INTEGERS.size();
    }

    private static void preparse(Map<String, String> map) {
        HugeTreeConfigValueCache.cacheDouble(map.get("rarity"));
        HugeTreeConfigValueCache.cacheInt(map.get("min_distance"));
        String string = map.get("group_size");
        if (string != null) {
            for (String string2 : string.split(" <> ")) {
                HugeTreeConfigValueCache.cacheInt(string2);
            }
        }
    }

    private static void cacheDouble(String string) {
        if (string != null) {
            DOUBLES.computeIfAbsent(string, Double::parseDouble);
        }
    }

    private static void cacheInt(String string) {
        if (string != null) {
            INTEGERS.computeIfAbsent(string, Integer::parseInt);
        }
    }
}

