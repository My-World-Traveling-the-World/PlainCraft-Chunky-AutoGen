package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class MixinSelfAudit {
   private MixinSelfAudit() {
   }

   public static void log() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Production self-audit: intrusiveWorldgenTelemetry=false, optimizerInjector=%s, optimizerTelemetry=%s.",
         hasField("dev.worldgen.lithostitched.impl.worldgen.biomeinjector.internal.InjectorBiomeSource", "plaincraft$compiledSource"),
         hasMethod("local.plaincraftbiomeoptimizer.BiomeOptimizerTelemetry", "logTelemetry")
      );
   }

   private static boolean hasMethod(String var0, String var1) {
      try {
         Class var2 = Class.forName(var0, false, MixinSelfAudit.class.getClassLoader());

         for (Method var6 : var2.getDeclaredMethods()) {
            if (var6.getName().contains(var1)) {
               return true;
            }
         }

         return false;
      } catch (Throwable var7) {
         return false;
      }
   }

   private static boolean hasField(String var0, String var1) {
      try {
         Class var2 = Class.forName(var0, false, MixinSelfAudit.class.getClassLoader());

         for (Field var6 : var2.getDeclaredFields()) {
            if (var6.getName().contains(var1)) {
               return true;
            }
         }

         return false;
      } catch (Throwable var7) {
         return false;
      }
   }
}
