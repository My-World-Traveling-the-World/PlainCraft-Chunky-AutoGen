/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import local.plaincraftchunkyautogen.DiagnosticLog;

public final class BiomeOptimizerTelemetryBridge {
    private static volatile Hooks hooks;
    private static volatile boolean resolved;

    private BiomeOptimizerTelemetryBridge() {
    }

    public static void reset() {
        Hooks hooks = BiomeOptimizerTelemetryBridge.resolve();
        if (hooks == null) {
            return;
        }
        BiomeOptimizerTelemetryBridge.invoke(hooks.resetTelemetry());
        BiomeOptimizerTelemetryBridge.invoke(hooks.selfAudit());
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Biome optimizer telemetry bridge=active.", new Object[0]);
    }

    public static void log() {
        Hooks hooks = BiomeOptimizerTelemetryBridge.resolve();
        if (hooks != null) {
            BiomeOptimizerTelemetryBridge.invoke(hooks.logTelemetry());
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Hooks resolve() {
        if (resolved) {
            return hooks;
        }
        Class<BiomeOptimizerTelemetryBridge> clazz = BiomeOptimizerTelemetryBridge.class;
        synchronized (BiomeOptimizerTelemetryBridge.class) {
            if (resolved) {
                // ** MonitorExit[var0] (shouldn't be in output)
                return hooks;
            }
            try {
                ClassLoader classLoader = BiomeOptimizerTelemetryBridge.class.getClassLoader();
                Class<?> clazz2 = Class.forName("local.plaincraftbiomeoptimizer.BiomeOptimizerTelemetry", false, classLoader);
                Class<?> clazz3 = Class.forName("local.plaincraftbiomeoptimizer.MixinSelfAudit", false, classLoader);
                hooks = new Hooks(clazz2.getMethod("resetTelemetry", new Class[0]), clazz2.getMethod("logTelemetry", new Class[0]), clazz3.getMethod("run", new Class[0]));
            }
            catch (ReflectiveOperationException reflectiveOperationException) {
                hooks = null;
            }
            resolved = true;
            // ** MonitorExit[var0] (shouldn't be in output)
            return hooks;
        }
    }

    private static void invoke(Method method) {
        try {
            method.invoke(null, new Object[0]);
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Biome optimizer telemetry invocation failed: %s: %s.", reflectiveOperationException.getClass().getSimpleName(), String.valueOf(reflectiveOperationException.getMessage()));
        }
    }

    private record Hooks(Method resetTelemetry, Method logTelemetry, Method selfAudit) {
    }
}

