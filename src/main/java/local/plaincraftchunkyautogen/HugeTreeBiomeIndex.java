/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class HugeTreeBiomeIndex {
    private static final ConcurrentHashMap<String, Set<String>> ENABLED_BY_BIOME = new ConcurrentHashMap();
    private static volatile int configFingerprint;
    private static volatile Map<String, Map<String, String>> lastConfigReference;

    private HugeTreeBiomeIndex() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void observeConfig(Map<String, Map<String, String>> map) {
        if (map == lastConfigReference) {
            return;
        }
        int n = map.hashCode();
        if (n == configFingerprint) {
            lastConfigReference = map;
            return;
        }
        Class<HugeTreeBiomeIndex> clazz = HugeTreeBiomeIndex.class;
        synchronized (HugeTreeBiomeIndex.class) {
            if (n != configFingerprint) {
                ENABLED_BY_BIOME.clear();
                configFingerprint = n;
                lastConfigReference = map;
            }
            // ** MonitorExit[var2_2] (shouldn't be in output)
            return;
        }
    }

    public static Map<String, Set<String>> index(String string) {
        return "set_tree".equals(string) ? ENABLED_BY_BIOME : new ConcurrentHashMap();
    }

    public static void store(String string, String string2, Set<String> set) {
        if ("set_tree".equals(string) && string2 != null && set != null) {
            ENABLED_BY_BIOME.putIfAbsent(string2, Set.copyOf(set));
        }
    }

    public static int size() {
        return ENABLED_BY_BIOME.size();
    }
}

