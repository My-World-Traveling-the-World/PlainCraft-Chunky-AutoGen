/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class HyperSpeedCruiseBridge {
    private static final long REFRESH_NANOS = 25000000L;
    private static final Class<?> STATE_CLASS = HyperSpeedCruiseBridge.findStateClass();
    private static final Method PROTECTION_METHOD = HyperSpeedCruiseBridge.findProtectionMethod();
    private static final Method SODIUM_LIMIT_METHOD = HyperSpeedCruiseBridge.findMethod("sodiumBuilderThreadLimit", Integer.TYPE);
    private static final Method RESOURCE_STAGE_METHOD = HyperSpeedCruiseBridge.findMethod("resourceStageName", String.class);
    private static volatile long refreshAfterNanos;
    private static volatile boolean cachedProtectionActive;
    private static volatile int cachedSodiumLimit;
    private static volatile String cachedResourceStage;

    private HyperSpeedCruiseBridge() {
    }

    static boolean isProtectionActive() {
        HyperSpeedCruiseBridge.refresh();
        return cachedProtectionActive;
    }

    static int sodiumBuilderThreadLimit() {
        HyperSpeedCruiseBridge.refresh();
        return cachedSodiumLimit;
    }

    static String resourceStageName() {
        HyperSpeedCruiseBridge.refresh();
        return cachedResourceStage;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void refresh() {
        if (STATE_CLASS == null) {
            return;
        }
        long l = System.nanoTime();
        if (l - refreshAfterNanos < 0L) {
            return;
        }
        Class<HyperSpeedCruiseBridge> clazz = HyperSpeedCruiseBridge.class;
        synchronized (HyperSpeedCruiseBridge.class) {
            l = System.nanoTime();
            if (l - refreshAfterNanos < 0L) {
                // ** MonitorExit[var2_1] (shouldn't be in output)
                return;
            }
            try {
                Method method = PROTECTION_METHOD;
                cachedProtectionActive = method != null && Boolean.TRUE.equals(method.invoke(null, new Object[0]));
                Method method2 = SODIUM_LIMIT_METHOD;
                cachedSodiumLimit = method2 == null ? 16 : Math.max(1, Math.min(16, (Integer)method2.invoke(null, new Object[0])));
                Method method3 = RESOURCE_STAGE_METHOD;
                cachedResourceStage = method3 == null ? (cachedProtectionActive ? "PROTECTED_COMPAT" : "NORMAL") : String.valueOf(method3.invoke(null, new Object[0]));
                refreshAfterNanos = l + 25000000L;
            }
            catch (LinkageError | ReflectiveOperationException throwable) {
                cachedProtectionActive = false;
                cachedSodiumLimit = 16;
                cachedResourceStage = "UNAVAILABLE";
                refreshAfterNanos = l + 1000000000L;
            }
            return;
        }
    }

    private static Method findProtectionMethod() {
        Class<?> clazz = STATE_CLASS;
        if (clazz != null) {
            for (String string : new String[]{"isCpuProtectionActive", "isActive"}) {
                Method method = HyperSpeedCruiseBridge.findMethod(string, Boolean.TYPE);
                if (method == null) continue;
                return method;
            }
        }
        return null;
    }

    private static Class<?> findStateClass() {
        try {
            return Class.forName("local.plaincraft.hyperspeed.CruiseState", false, HyperSpeedCruiseBridge.class.getClassLoader());
        }
        catch (ClassNotFoundException | LinkageError throwable) {
            return null;
        }
    }

    private static Method findMethod(String string, Class<?> clazz) {
        Class<?> clazz2 = STATE_CLASS;
        if (clazz2 == null) {
            return null;
        }
        try {
            Method method = clazz2.getMethod(string, new Class[0]);
            return method.getReturnType() == clazz && Modifier.isStatic(method.getModifiers()) ? method : null;
        }
        catch (NoSuchMethodException noSuchMethodException) {
            return null;
        }
    }

    static {
        cachedSodiumLimit = 16;
        cachedResourceStage = "NORMAL";
    }
}

