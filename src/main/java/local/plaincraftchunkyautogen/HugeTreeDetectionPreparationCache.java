/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import local.plaincraftchunkyautogen.DiagnosticLog;

public final class HugeTreeDetectionPreparationCache {
    private static final ConcurrentHashMap<TreeKey, Preparation> PREPARATIONS = new ConcurrentHashMap();
    private static final ConcurrentHashMap<String, String[]> SPLITS = new ConcurrentHashMap();
    private static final ThreadLocal<Object> STABLE_WORLD = new ThreadLocal();
    private static final ThreadLocal<TreeKey> CURRENT_TREE = new ThreadLocal();
    private static final AtomicLong DEAD_HITS = new AtomicLong();
    private static final AtomicLong DEAD_MISSES = new AtomicLong();
    private static final AtomicLong ROTATION_HITS = new AtomicLong();
    private static final AtomicLong ROTATION_MISSES = new AtomicLong();
    private static final AtomicLong FALLEN_HITS = new AtomicLong();
    private static final AtomicLong FALLEN_MISSES = new AtomicLong();
    private static final AtomicLong SPLIT_HITS = new AtomicLong();
    private static final AtomicLong SPLIT_MISSES = new AtomicLong();
    private static volatile Reflection reflection;

    private HugeTreeDetectionPreparationCache() {
    }

    public static void enterWorld(Object object) {
        CURRENT_TREE.remove();
        STABLE_WORLD.set(object);
    }

    public static void exitWorld() {
        CURRENT_TREE.remove();
        STABLE_WORLD.remove();
    }

    public static void enterTree(Object object, String string, String string2, int n, int n2) {
        STABLE_WORLD.set(object);
        CURRENT_TREE.set(new TreeKey(object, string, string2, n, n2));
    }

    public static int deadTreeLevel(Object object, String string, String string2, int n, int n2, boolean bl) {
        return HugeTreeDetectionPreparationCache.deadTreeLevelForTest(object, string, string2, n, n2, bl, () -> HugeTreeDetectionPreparationCache.invokeDeadTreeLevel(object, string, string2, n, n2, bl));
    }

    static int deadTreeLevelForTest(Object object, String string, String string2, int n, int n2, boolean bl, IntSupplier intSupplier) {
        TreeKey treeKey = new TreeKey(HugeTreeDetectionPreparationCache.stableWorld(object), string, string2, n, n2);
        return HugeTreeDetectionPreparationCache.preparation(HugeTreeDetectionPreparationCache.keyForCurrentTree(treeKey)).deadTreeLevel(bl, intSupplier);
    }

    public static int[] rotationMirrored(Object object, int n, int n2, String string) {
        return HugeTreeDetectionPreparationCache.rotationMirroredForTest(object, n, n2, string, () -> HugeTreeDetectionPreparationCache.invokeRotationMirrored(object, n, n2, string));
    }

    static int[] rotationMirroredForTest(Object object, int n, int n2, String string, Supplier<int[]> supplier) {
        TreeKey treeKey = new TreeKey(HugeTreeDetectionPreparationCache.stableWorld(object), string, "", n, n2);
        return HugeTreeDetectionPreparationCache.preparation(HugeTreeDetectionPreparationCache.keyForCurrentTree(treeKey)).rotationMirrored(supplier);
    }

    public static int fallenDirection(Object object, int n, int n2) {
        return HugeTreeDetectionPreparationCache.fallenDirectionForTest(object, n, n2, () -> HugeTreeDetectionPreparationCache.invokeFallenDirection(object, n, n2));
    }

    static int fallenDirectionForTest(Object object, int n, int n2, IntSupplier intSupplier) {
        TreeKey treeKey = new TreeKey(HugeTreeDetectionPreparationCache.stableWorld(object), "", "", n, n2);
        return HugeTreeDetectionPreparationCache.preparation(HugeTreeDetectionPreparationCache.keyForCurrentTree(treeKey)).fallenDirection(intSupplier);
    }

    public static String[] split(String string, String string2) {
        String string4 = string + "\u0000" + string2;
        String[] stringArray = SPLITS.get(string4);
        if (stringArray != null) {
            SPLIT_HITS.incrementAndGet();
            return stringArray;
        }
        AtomicBoolean atomicBoolean = new AtomicBoolean();
        String[] stringArray2 = SPLITS.computeIfAbsent(string4, string3 -> {
            atomicBoolean.set(true);
            SPLIT_MISSES.incrementAndGet();
            return string.split(string2);
        });
        if (!atomicBoolean.get()) {
            SPLIT_HITS.incrementAndGet();
        }
        return stringArray2;
    }

    public static void reset() {
        PREPARATIONS.clear();
        SPLITS.clear();
        CURRENT_TREE.remove();
        STABLE_WORLD.remove();
        DEAD_HITS.set(0L);
        DEAD_MISSES.set(0L);
        ROTATION_HITS.set(0L);
        ROTATION_MISSES.set(0L);
        FALLEN_HITS.set(0L);
        FALLEN_MISSES.set(0L);
        SPLIT_HITS.set(0L);
        SPLIT_MISSES.set(0L);
    }

    public static void logTelemetry() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees preparation cache: dead=%d hits/%d misses, rotation=%d/%d, fallen=%d/%d, split=%d/%d, entries=%d.%n", DEAD_HITS.get(), DEAD_MISSES.get(), ROTATION_HITS.get(), ROTATION_MISSES.get(), FALLEN_HITS.get(), FALLEN_MISSES.get(), SPLIT_HITS.get(), SPLIT_MISSES.get(), PREPARATIONS.size() + SPLITS.size());
    }

    static long deadHits() {
        return DEAD_HITS.get();
    }

    static long deadMisses() {
        return DEAD_MISSES.get();
    }

    static long rotationHits() {
        return ROTATION_HITS.get();
    }

    static long rotationMisses() {
        return ROTATION_MISSES.get();
    }

    static int preparationEntries() {
        return PREPARATIONS.size();
    }

    private static Preparation preparation(TreeKey treeKey2) {
        return PREPARATIONS.computeIfAbsent(treeKey2, treeKey -> new Preparation());
    }

    private static TreeKey keyForCurrentTree(TreeKey treeKey) {
        TreeKey treeKey2 = CURRENT_TREE.get();
        return treeKey2 == null ? treeKey : treeKey2;
    }

    private static Object stableWorld(Object object) {
        Object object2 = STABLE_WORLD.get();
        return object2 == null ? object : object2;
    }

    private static int invokeDeadTreeLevel(Object object, String string, String string2, int n, int n2, boolean bl) {
        return (Integer)HugeTreeDetectionPreparationCache.invoke(HugeTreeDetectionPreparationCache.reflection().deadTreeLevel, object, string, string2, n, n2, bl);
    }

    private static int[] invokeRotationMirrored(Object object, int n, int n2, String string) {
        return (int[])HugeTreeDetectionPreparationCache.invoke(HugeTreeDetectionPreparationCache.reflection().rotationMirrored, object, n, n2, string);
    }

    private static int invokeFallenDirection(Object object, int n, int n2) {
        return (Integer)HugeTreeDetectionPreparationCache.invoke(HugeTreeDetectionPreparationCache.reflection().fallenDirection, object, n, n2);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection() {
        Reflection reflection = HugeTreeDetectionPreparationCache.reflection;
        if (reflection != null) {
            return reflection;
        }
        Class<HugeTreeDetectionPreparationCache> clazz = HugeTreeDetectionPreparationCache.class;
        synchronized (HugeTreeDetectionPreparationCache.class) {
            if (HugeTreeDetectionPreparationCache.reflection == null) {
                HugeTreeDetectionPreparationCache.reflection = new Reflection();
            }
            // ** MonitorExit[var1_1] (shouldn't be in output)
            return HugeTreeDetectionPreparationCache.reflection;
        }
    }

    private static Object invoke(Method method, Object ... objectArray) {
        try {
            return method.invoke(null, objectArray);
        }
        catch (InvocationTargetException invocationTargetException) {
            Throwable throwable = invocationTargetException.getCause();
            if (throwable instanceof RuntimeException) {
                RuntimeException runtimeException = (RuntimeException)throwable;
                throw runtimeException;
            }
            if (throwable instanceof Error) {
                Error error = (Error)throwable;
                throw error;
            }
            throw new RuntimeException(throwable);
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            throw new IllegalStateException("Unable to invoke Huge Trees deterministic preparation", reflectiveOperationException);
        }
    }

    private static Method method(Class<?> clazz, String string, int n) throws NoSuchMethodException {
        return Arrays.stream(clazz.getDeclaredMethods()).filter(method -> method.getName().equals(string) && method.getParameterCount() == n).findFirst().map(method -> {
            method.setAccessible(true);
            return method;
        }).orElseThrow(() -> new NoSuchMethodException(clazz.getName() + "." + string));
    }

    private static final class TreeKey {
        private final Object world;
        private final String id;
        private final String location;
        private final int centerX;
        private final int centerZ;
        private final int hash;

        private TreeKey(Object object, String string, String string2, int n, int n2) {
            this.world = object;
            this.id = string;
            this.location = string2;
            this.centerX = n;
            this.centerZ = n2;
            int n3 = System.identityHashCode(object);
            n3 = 31 * n3 + string.hashCode();
            n3 = 31 * n3 + string2.hashCode();
            n3 = 31 * n3 + n;
            this.hash = n3 = 31 * n3 + n2;
        }

        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof TreeKey)) {
                return false;
            }
            TreeKey treeKey = (TreeKey)object;
            return this.world == treeKey.world && this.centerX == treeKey.centerX && this.centerZ == treeKey.centerZ && this.id.equals(treeKey.id) && this.location.equals(treeKey.location);
        }

        public int hashCode() {
            return this.hash;
        }
    }

    private static final class Preparation {
        private static final int UNSET = Integer.MIN_VALUE;
        private volatile int normalDeadTreeLevel = Integer.MIN_VALUE;
        private volatile int unviableDeadTreeLevel = Integer.MIN_VALUE;
        private volatile int fallenDirection = Integer.MIN_VALUE;
        private volatile int[] rotationMirrored;

        private Preparation() {
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        private int deadTreeLevel(boolean bl, IntSupplier intSupplier) {
            int n;
            int n2 = n = bl ? this.unviableDeadTreeLevel : this.normalDeadTreeLevel;
            if (n != Integer.MIN_VALUE) {
                DEAD_HITS.incrementAndGet();
                return n;
            }
            Preparation preparation = this;
            synchronized (preparation) {
                int n3 = n = bl ? this.unviableDeadTreeLevel : this.normalDeadTreeLevel;
                if (n != Integer.MIN_VALUE) {
                    DEAD_HITS.incrementAndGet();
                    return n;
                }
                n = intSupplier.getAsInt();
                if (bl) {
                    this.unviableDeadTreeLevel = n;
                } else {
                    this.normalDeadTreeLevel = n;
                }
                DEAD_MISSES.incrementAndGet();
                return n;
            }
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        private int[] rotationMirrored(Supplier<int[]> supplier) {
            int[] nArray = this.rotationMirrored;
            if (nArray != null) {
                ROTATION_HITS.incrementAndGet();
                return (int[])nArray.clone();
            }
            Preparation preparation = this;
            synchronized (preparation) {
                nArray = this.rotationMirrored;
                if (nArray != null) {
                    ROTATION_HITS.incrementAndGet();
                    return (int[])nArray.clone();
                }
                int[] nArray2 = supplier.get();
                this.rotationMirrored = nArray = nArray2 == null ? new int[]{} : (int[])nArray2.clone();
                ROTATION_MISSES.incrementAndGet();
                return (int[])nArray.clone();
            }
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        private int fallenDirection(IntSupplier intSupplier) {
            int n = this.fallenDirection;
            if (n != Integer.MIN_VALUE) {
                FALLEN_HITS.incrementAndGet();
                return n;
            }
            Preparation preparation = this;
            synchronized (preparation) {
                n = this.fallenDirection;
                if (n != Integer.MIN_VALUE) {
                    FALLEN_HITS.incrementAndGet();
                    return n;
                }
                this.fallenDirection = n = intSupplier.getAsInt();
                FALLEN_MISSES.incrementAndGet();
                return n;
            }
        }
    }

    private static final class Reflection {
        private final Method deadTreeLevel;
        private final Method rotationMirrored;
        private final Method fallenDirection;

        private Reflection() {
            try {
                Class<?> clazz = Class.forName("tannyjung.tanshugetrees_handcode.systems.world_gen.TreeLocation");
                this.deadTreeLevel = HugeTreeDetectionPreparationCache.method(clazz, "getDeadTreeLevel", 6);
                this.rotationMirrored = HugeTreeDetectionPreparationCache.method(clazz, "getRotationMirrored", 4);
                this.fallenDirection = HugeTreeDetectionPreparationCache.method(clazz, "getFallenDirection", 3);
            }
            catch (ReflectiveOperationException reflectiveOperationException) {
                throw new IllegalStateException("Unable to resolve Huge Trees deterministic preparation", reflectiveOperationException);
            }
        }
    }
}

