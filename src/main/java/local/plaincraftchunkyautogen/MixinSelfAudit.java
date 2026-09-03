/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import local.plaincraftchunkyautogen.DiagnosticLog;

public final class MixinSelfAudit {
    private MixinSelfAudit() {
    }

    public static void log() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Production self-audit: intrusiveWorldgenTelemetry=false, optimizerInjector=%s, optimizerTelemetry=%s.", MixinSelfAudit.hasField("dev.worldgen.lithostitched.impl.worldgen.biomeinjector.internal.InjectorBiomeSource", "plaincraft$compiledSource"), MixinSelfAudit.hasMethod("local.plaincraftbiomeoptimizer.BiomeOptimizerTelemetry", "logTelemetry"));
    }

    private static boolean hasMethod(String string, String string2) {
        try {
            Class<?> clazz = Class.forName(string, false, MixinSelfAudit.class.getClassLoader());
            for (Method method : clazz.getDeclaredMethods()) {
                if (!method.getName().contains(string2)) continue;
                return true;
            }
        }
        finally {
            return false;
        }
        {
        }
    }

    private static boolean hasField(String string, String string2) {
        try {
            Class<?> clazz = Class.forName(string, false, MixinSelfAudit.class.getClassLoader());
            for (Field field : clazz.getDeclaredFields()) {
                if (!field.getName().contains(string2)) continue;
                return true;
            }
        }
        finally {
            return false;
        }
        {
        }
    }
}

