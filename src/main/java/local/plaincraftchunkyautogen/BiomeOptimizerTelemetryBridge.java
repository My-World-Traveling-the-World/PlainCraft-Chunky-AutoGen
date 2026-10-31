package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;

public final class BiomeOptimizerTelemetryBridge {
   private static volatile BiomeOptimizerTelemetryBridge.Hooks hooks;
   private static volatile boolean resolved;

   private BiomeOptimizerTelemetryBridge() {
   }

   public static void reset() {
      BiomeOptimizerTelemetryBridge.Hooks var0 = resolve();
      if (var0 != null) {
         invoke(var0.resetTelemetry());
         invoke(var0.selfAudit());
         DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Biome optimizer telemetry bridge=active.");
      }
   }

   public static void log() {
      BiomeOptimizerTelemetryBridge.Hooks var0 = resolve();
      if (var0 != null) {
         invoke(var0.logTelemetry());
      }
   }

   private static BiomeOptimizerTelemetryBridge.Hooks resolve() {
      if (resolved) {
         return hooks;
      } else {
         synchronized (BiomeOptimizerTelemetryBridge.class) {
            if (resolved) {
               return hooks;
            } else {
               try {
                  ClassLoader var1 = BiomeOptimizerTelemetryBridge.class.getClassLoader();
                  Class var2 = Class.forName("local.plaincraftbiomeoptimizer.BiomeOptimizerTelemetry", false, var1);
                  Class var3 = Class.forName("local.plaincraftbiomeoptimizer.MixinSelfAudit", false, var1);
                  hooks = new BiomeOptimizerTelemetryBridge.Hooks(var2.getMethod("resetTelemetry"), var2.getMethod("logTelemetry"), var3.getMethod("run"));
               } catch (ReflectiveOperationException var5) {
                  hooks = null;
               }

               resolved = true;
               return hooks;
            }
         }
      }
   }

   private static void invoke(Method var0) {
      try {
         var0.invoke(null);
      } catch (ReflectiveOperationException var2) {
         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Biome optimizer telemetry invocation failed: %s: %s.",
            var2.getClass().getSimpleName(),
            String.valueOf(var2.getMessage())
         );
      }
   }

   private static record Hooks(Method resetTelemetry, Method logTelemetry, Method selfAudit) {
   }
}
