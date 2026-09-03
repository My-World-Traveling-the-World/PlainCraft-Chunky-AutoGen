/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public final class DeltaFeatureBoundaryGuard {
    private static final ThreadLocal<Bounds> BOUNDS = new ThreadLocal();
    private static volatile Reflection reflection;

    private DeltaFeatureBoundaryGuard() {
    }

    public static void begin(Object object) {
        try {
            Reflection reflection = DeltaFeatureBoundaryGuard.reflection(object);
            Object object2 = reflection.contextConfig.invoke(object, new Object[0]);
            Object object3 = reflection.configContents.invoke(object2, new Object[0]);
            Object object4 = reflection.configRim.invoke(object2, new Object[0]);
            String string = String.valueOf(object3) + "|" + String.valueOf(object4);
            if (!string.contains("minecraft:water") || !string.contains("minecraft:grass_block")) {
                BOUNDS.remove();
                return;
            }
            Object object5 = reflection.contextOrigin.invoke(object, new Object[0]);
            int n = ((Number)reflection.blockX.invoke(object5, new Object[0])).intValue();
            int n2 = ((Number)reflection.blockZ.invoke(object5, new Object[0])).intValue();
            BOUNDS.set(new Bounds(n & 0xFFFFFFF0, n2 & 0xFFFFFFF0));
        }
        catch (Throwable throwable) {
            BOUNDS.remove();
        }
    }

    public static Object clamp(Object object) {
        Bounds bounds = BOUNDS.get();
        if (bounds == null) {
            return object;
        }
        try {
            Reflection reflection = DeltaFeatureBoundaryGuard.reflection;
            int n = ((Number)reflection.blockX.invoke(object, new Object[0])).intValue();
            int n2 = ((Number)reflection.blockY.invoke(object, new Object[0])).intValue();
            int n3 = ((Number)reflection.blockZ.invoke(object, new Object[0])).intValue();
            int n4 = Math.max(bounds.minimumX, Math.min(bounds.minimumX + 15, n));
            int n5 = Math.max(bounds.minimumZ, Math.min(bounds.minimumZ + 15, n3));
            if (n4 == n && n5 == n3) {
                return object;
            }
            return reflection.blockConstructor.newInstance(n4, n2, n5);
        }
        catch (Throwable throwable) {
            return object;
        }
    }

    public static void end() {
        BOUNDS.remove();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection(Object object) throws ReflectiveOperationException {
        Reflection reflection = DeltaFeatureBoundaryGuard.reflection;
        if (reflection != null && reflection.contextClass.isInstance(object)) {
            return reflection;
        }
        Class<DeltaFeatureBoundaryGuard> clazz = DeltaFeatureBoundaryGuard.class;
        synchronized (DeltaFeatureBoundaryGuard.class) {
            reflection = DeltaFeatureBoundaryGuard.reflection;
            if (reflection == null || !reflection.contextClass.isInstance(object)) {
                DeltaFeatureBoundaryGuard.reflection = reflection = new Reflection(object.getClass());
            }
            // ** MonitorExit[var2_2] (shouldn't be in output)
            return reflection;
        }
    }

    private static final class Reflection {
        private final Class<?> contextClass;
        private final Method contextConfig;
        private final Method contextOrigin;
        private final Method configContents;
        private final Method configRim;
        private final Constructor<?> blockConstructor;
        private final Method blockX;
        private final Method blockY;
        private final Method blockZ;

        private Reflection(Class<?> clazz) throws ReflectiveOperationException {
            this.contextClass = clazz;
            this.contextConfig = clazz.getMethod("method_33656", new Class[0]);
            this.contextOrigin = clazz.getMethod("method_33655", new Class[0]);
            Class<?> clazz2 = this.contextConfig.getReturnType();
            this.configContents = clazz2.getMethod("method_30400", new Class[0]);
            this.configRim = clazz2.getMethod("method_30397", new Class[0]);
            Class<?> clazz3 = this.contextOrigin.getReturnType();
            this.blockConstructor = clazz3.getDeclaredConstructor(Integer.TYPE, Integer.TYPE, Integer.TYPE);
            this.blockX = clazz3.getMethod("method_10263", new Class[0]);
            this.blockY = clazz3.getMethod("method_10264", new Class[0]);
            this.blockZ = clazz3.getMethod("method_10260", new Class[0]);
            this.contextConfig.setAccessible(true);
            this.contextOrigin.setAccessible(true);
            this.configContents.setAccessible(true);
            this.configRim.setAccessible(true);
            this.blockConstructor.setAccessible(true);
            this.blockX.setAccessible(true);
            this.blockY.setAccessible(true);
            this.blockZ.setAccessible(true);
        }
    }

    private record Bounds(int minimumX, int minimumZ) {
    }
}

