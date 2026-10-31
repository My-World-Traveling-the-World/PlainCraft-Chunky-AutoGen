package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class HyperSpeedCruiseBridge {
   private static final long REFRESH_NANOS = 25000000L;
   private static final Class<?> STATE_CLASS = findStateClass();
   private static final Method PROTECTION_METHOD = findProtectionMethod();
   private static final Method SODIUM_LIMIT_METHOD = findMethod("sodiumBuilderThreadLimit", int.class);
   private static final Method RESOURCE_STAGE_METHOD = findMethod("resourceStageName", String.class);
   private static volatile long refreshAfterNanos;
   private static volatile boolean cachedProtectionActive;
   private static volatile int cachedSodiumLimit = 16;
   private static volatile String cachedResourceStage = "NORMAL";

   private HyperSpeedCruiseBridge() {
   }

   static boolean isProtectionActive() {
      refresh();
      return cachedProtectionActive;
   }

   static int sodiumBuilderThreadLimit() {
      refresh();
      return cachedSodiumLimit;
   }

   static String resourceStageName() {
      refresh();
      return cachedResourceStage;
   }

   private static void refresh() {
      if (STATE_CLASS != null) {
         long var0 = System.nanoTime();
         if (var0 - refreshAfterNanos >= 0L) {
            synchronized (HyperSpeedCruiseBridge.class) {
               var0 = System.nanoTime();
               if (var0 - refreshAfterNanos >= 0L) {
                  try {
                     Method var3 = PROTECTION_METHOD;
                     cachedProtectionActive = var3 != null && Boolean.TRUE.equals(var3.invoke(null));
                     Method var4 = SODIUM_LIMIT_METHOD;
                     cachedSodiumLimit = var4 == null ? 16 : Math.max(1, Math.min(16, (Integer)var4.invoke(null)));
                     Method var5 = RESOURCE_STAGE_METHOD;
                     cachedResourceStage = var5 == null ? (cachedProtectionActive ? "PROTECTED_COMPAT" : "NORMAL") : String.valueOf(var5.invoke(null));
                     refreshAfterNanos = var0 + 25000000L;
                  } catch (LinkageError | ReflectiveOperationException var7) {
                     cachedProtectionActive = false;
                     cachedSodiumLimit = 16;
                     cachedResourceStage = "UNAVAILABLE";
                     refreshAfterNanos = var0 + 1000000000L;
                  }
               }
            }
         }
      }
   }

   private static Method findProtectionMethod() {
      Class var0 = STATE_CLASS;
      if (var0 != null) {
         for (String var4 : new String[]{"isCpuProtectionActive", "isActive"}) {
            Method var5 = findMethod(var4, boolean.class);
            if (var5 != null) {
               return var5;
            }
         }
      }

      return null;
   }

   private static Class<?> findStateClass() {
      try {
         return Class.forName("local.plaincraft.hyperspeed.CruiseState", false, HyperSpeedCruiseBridge.class.getClassLoader());
      } catch (LinkageError | ClassNotFoundException var1) {
         return null;
      }
   }

   private static Method findMethod(String var0, Class<?> var1) {
      Class var2 = STATE_CLASS;
      if (var2 == null) {
         return null;
      } else {
         try {
            Method var3 = var2.getMethod(var0);
            return var3.getReturnType() == var1 && Modifier.isStatic(var3.getModifiers()) ? var3 : null;
         } catch (NoSuchMethodException var4) {
            return null;
         }
      }
   }
}
