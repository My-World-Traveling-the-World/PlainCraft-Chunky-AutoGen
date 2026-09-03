/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicLong;

public final class WorldGenRegionAvailability {
    private static final String WORLD_GEN_REGION = "net.minecraft.class_3233";
    private static final AtomicLong CHECKS = new AtomicLong();
    private static final AtomicLong REJECTED = new AtomicLong();
    private static final AtomicLong FAILURES = new AtomicLong();
    private static volatile Access access;

    private WorldGenRegionAvailability() {
    }

    public static boolean canRead(Object object, int n, int n2) {
        if (object == null || !WORLD_GEN_REGION.equals(object.getClass().getName())) {
            return true;
        }
        CHECKS.incrementAndGet();
        try {
            Access access = WorldGenRegionAvailability.access(object.getClass());
            Object object2 = access.centerChunk.get(object);
            Object object3 = access.chunkPosition.invoke(object2, new Object[0]);
            int n3 = ((Number)access.distance.invoke(object3, n, n2)).intValue();
            Object object4 = access.step.get(object);
            Object object5 = access.accumulatedDependencies.invoke(object4, new Object[0]);
            int n4 = ((Number)access.dependencyCount.invoke(object5, new Object[0])).intValue();
            if (n3 >= n4) {
                WorldGenRegionAvailability.rejected(n, n2, n3, "outside-dependency-window");
                return false;
            }
            Object object6 = access.statusAtDistance.invoke(object5, n3);
            Object object7 = access.chunkCache.get(object);
            Object object8 = access.holderAt.invoke(object7, n, n2);
            if (object8 == null || access.chunkAtStatus.invoke(object8, object6) == null) {
                WorldGenRegionAvailability.rejected(n, n2, n3, "status-not-ready");
                return false;
            }
            return true;
        }
        catch (Throwable throwable) {
            long l = FAILURES.incrementAndGet();
            if (l == 1L || l % 64L == 0L) {
                System.err.println("[PlainCraft Chunky AutoGen] Huge Trees worldgen availability check failed; skipping unsafe cross-chunk read: " + String.valueOf(WorldGenRegionAvailability.unwrap(throwable)));
            }
            return false;
        }
    }

    public static void reset() {
        CHECKS.set(0L);
        REJECTED.set(0L);
        FAILURES.set(0L);
    }

    public static void logSummary() {
        System.out.printf("[PlainCraft Chunky AutoGen] Huge Trees worldgen availability guard: checks=%d, rejected=%d, failures=%d.%n", CHECKS.get(), REJECTED.get(), FAILURES.get());
    }

    private static void rejected(int n, int n2, int n3, String string) {
        long l = REJECTED.incrementAndGet();
        if (l == 1L || l % 256L == 0L) {
            System.out.printf("[PlainCraft Chunky AutoGen] Huge Trees skipped unavailable worldgen chunk %d,%d (distance=%d, reason=%s, rejected=%d).%n", n, n2, n3, string, l);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Access access(Class<?> clazz) throws ReflectiveOperationException {
        Access access = WorldGenRegionAvailability.access;
        if (access != null && access.worldClass == clazz) {
            return access;
        }
        Class<WorldGenRegionAvailability> clazz2 = WorldGenRegionAvailability.class;
        synchronized (WorldGenRegionAvailability.class) {
            access = WorldGenRegionAvailability.access;
            if (access == null || access.worldClass != clazz) {
                WorldGenRegionAvailability.access = access = new Access(clazz);
            }
            // ** MonitorExit[var2_2] (shouldn't be in output)
            return access;
        }
    }

    private static Throwable unwrap(Throwable throwable) {
        Throwable throwable2 = throwable;
        while (throwable2 instanceof InvocationTargetException && throwable2.getCause() != null) {
            throwable2 = throwable2.getCause();
        }
        return throwable2;
    }

    private static Field field(Class<?> clazz, String string) throws NoSuchFieldException {
        for (Class<?> clazz2 = clazz; clazz2 != null; clazz2 = clazz2.getSuperclass()) {
            try {
                Field field = clazz2.getDeclaredField(string);
                field.setAccessible(true);
                return field;
            }
            catch (NoSuchFieldException noSuchFieldException) {
                continue;
            }
        }
        throw new NoSuchFieldException(clazz.getName() + "." + string);
    }

    private static Method method(Class<?> clazz, String string, int n) throws NoSuchMethodException {
        for (Class<?> clazz2 = clazz; clazz2 != null; clazz2 = clazz2.getSuperclass()) {
            for (Method method : clazz2.getDeclaredMethods()) {
                if (!method.getName().equals(string) || method.getParameterCount() != n) continue;
                method.setAccessible(true);
                return method;
            }
        }
        throw new NoSuchMethodException(clazz.getName() + "." + string);
    }

    private static final class Access {
        private final Class<?> worldClass;
        private final Field centerChunk;
        private final Field step;
        private final Field chunkCache;
        private final Method chunkPosition;
        private final Method distance;
        private final Method accumulatedDependencies;
        private final Method dependencyCount;
        private final Method statusAtDistance;
        private final Method holderAt;
        private final Method chunkAtStatus;

        private Access(Class<?> clazz) throws ReflectiveOperationException {
            this.worldClass = clazz;
            this.centerChunk = WorldGenRegionAvailability.field(clazz, "field_28557");
            this.step = WorldGenRegionAvailability.field(clazz, "field_51876");
            this.chunkCache = WorldGenRegionAvailability.field(clazz, "field_14098");
            this.chunkPosition = WorldGenRegionAvailability.method(this.centerChunk.getType(), "method_12004", 0);
            this.distance = WorldGenRegionAvailability.method(this.chunkPosition.getReturnType(), "method_60510", 2);
            this.accumulatedDependencies = WorldGenRegionAvailability.method(this.step.getType(), "comp_2804", 0);
            Class<?> clazz2 = this.accumulatedDependencies.getReturnType();
            this.dependencyCount = WorldGenRegionAvailability.method(clazz2, "method_60516", 0);
            this.statusAtDistance = WorldGenRegionAvailability.method(clazz2, "method_60514", 1);
            this.holderAt = WorldGenRegionAvailability.method(this.chunkCache.getType(), "method_60482", 2);
            Class<?> clazz3 = Class.forName("net.minecraft.class_9761", false, clazz.getClassLoader());
            this.chunkAtStatus = WorldGenRegionAvailability.method(clazz3, "method_60457", 1);
        }
    }
}

