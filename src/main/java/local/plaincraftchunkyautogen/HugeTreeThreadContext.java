/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class HugeTreeThreadContext {
    private static final ThreadLocal<State> STATE = ThreadLocal.withInitial(State::new);

    private HugeTreeThreadContext() {
    }

    public static void reset() {
        STATE.set(new State());
    }

    public static void remove() {
        STATE.remove();
    }

    public static Map<Object, Map<Object, String>> treeLocations() {
        return HugeTreeThreadContext.STATE.get().treeLocations;
    }

    public static Map<String, List<String>> places() {
        return HugeTreeThreadContext.STATE.get().places;
    }

    public static Map<String, Map<Object, Map<Object, String>>> otherRegions() {
        return HugeTreeThreadContext.STATE.get().otherRegions;
    }

    public static Map<Object, Object> biomes() {
        return HugeTreeThreadContext.STATE.get().biomes;
    }

    public static int getInt(int n) {
        return HugeTreeThreadContext.STATE.get().counters[n];
    }

    public static void setInt(int n, int n2) {
        HugeTreeThreadContext.STATE.get().counters[n] = n2;
    }

    public static boolean limitedByRegionCap() {
        return HugeTreeThreadContext.STATE.get().limitedByRegionCap;
    }

    public static void limitedByRegionCap(boolean bl) {
        HugeTreeThreadContext.STATE.get().limitedByRegionCap = bl;
    }

    private static final class State {
        private final Map<Object, Map<Object, String>> treeLocations = new HashMap<Object, Map<Object, String>>();
        private final Map<String, List<String>> places = new HashMap<String, List<String>>();
        private final Map<String, Map<Object, Map<Object, String>>> otherRegions = new HashMap<String, Map<Object, Map<Object, String>>>();
        private final Map<Object, Object> biomes = new HashMap<Object, Object>();
        private final int[] counters = new int[7];
        private boolean limitedByRegionCap;

        private State() {
        }
    }
}

