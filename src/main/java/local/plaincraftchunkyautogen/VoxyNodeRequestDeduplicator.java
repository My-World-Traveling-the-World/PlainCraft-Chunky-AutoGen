package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicLong;

public final class VoxyNodeRequestDeduplicator {
   private static final AtomicLong DEDUPLICATED = new AtomicLong();
   private static volatile VoxyNodeRequestDeduplicator.Reflection reflection;

   private VoxyNodeRequestDeduplicator() {
   }

   public static boolean shouldProcess(Object var0, long var1) {
      try {
         VoxyNodeRequestDeduplicator.Reflection var3 = reflection(var0);
         Object var4 = var3.activeSectionMap.get(var0);
         int var5 = ((Number)var3.activeMapGet.invoke(var4, var1)).intValue();
         if (var5 != -1 && (var5 & -1073741824) == 0) {
            int var6 = var5 & 16777215;
            Object var7 = var3.nodeData.get(var0);
            boolean var8 = (Boolean)var3.isRequestInFlight.invoke(var7, var6);
            if (!var8) {
               return true;
            } else {
               long var9 = DEDUPLICATED.incrementAndGet();
               if ((var9 & 15L) == 0L) {
                  System.out.println("[PlainCraft Chunky AutoGen] Voxy duplicate node requests suppressed=" + var9 + ".");
               }

               return false;
            }
         } else {
            return true;
         }
      } catch (Throwable var11) {
         return true;
      }
   }

   private static VoxyNodeRequestDeduplicator.Reflection reflection(Object var0) throws ReflectiveOperationException {
      VoxyNodeRequestDeduplicator.Reflection var1 = reflection;
      if (var1 != null && var1.ownerClass.isInstance(var0)) {
         return var1;
      } else {
         synchronized (VoxyNodeRequestDeduplicator.class) {
            var1 = reflection;
            if (var1 == null || !var1.ownerClass.isInstance(var0)) {
               var1 = new VoxyNodeRequestDeduplicator.Reflection(var0.getClass());
               reflection = var1;
            }

            return var1;
         }
      }
   }

   private static final class Reflection {
      private final Class<?> ownerClass;
      private final Field activeSectionMap;
      private final Field nodeData;
      private final Method activeMapGet;
      private final Method isRequestInFlight;

      private Reflection(Class<?> var1) throws ReflectiveOperationException {
         this.ownerClass = var1;
         this.activeSectionMap = var1.getDeclaredField("activeSectionMap");
         this.nodeData = var1.getDeclaredField("nodeData");
         this.activeSectionMap.setAccessible(true);
         this.nodeData.setAccessible(true);
         Class var2 = this.activeSectionMap.getType();
         this.activeMapGet = var2.getMethod("get", long.class);
         this.activeMapGet.setAccessible(true);
         this.isRequestInFlight = this.nodeData.getType().getDeclaredMethod("isNodeRequestInFlight", int.class);
         this.isRequestInFlight.setAccessible(true);
      }
   }
}
