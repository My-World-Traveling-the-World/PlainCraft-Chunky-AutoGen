package local.plaincraftchunkyautogen;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public final class DeltaFeatureBoundaryGuard {
   private static final ThreadLocal<DeltaFeatureBoundaryGuard.Bounds> BOUNDS = new ThreadLocal<>();
   private static volatile DeltaFeatureBoundaryGuard.Reflection reflection;

   private DeltaFeatureBoundaryGuard() {
   }

   public static void begin(Object var0) {
      try {
         DeltaFeatureBoundaryGuard.Reflection var1 = reflection(var0);
         Object var2 = var1.contextConfig.invoke(var0);
         Object var3 = var1.configContents.invoke(var2);
         Object var4 = var1.configRim.invoke(var2);
         String var5 = var3 + "|" + var4;
         if (!var5.contains("minecraft:water") || !var5.contains("minecraft:grass_block")) {
            BOUNDS.remove();
            return;
         }

         Object var6 = var1.contextOrigin.invoke(var0);
         int var7 = ((Number)var1.blockX.invoke(var6)).intValue();
         int var8 = ((Number)var1.blockZ.invoke(var6)).intValue();
         BOUNDS.set(new DeltaFeatureBoundaryGuard.Bounds(var7 & -16, var8 & -16));
      } catch (Throwable var9) {
         BOUNDS.remove();
      }
   }

   public static Object clamp(Object var0) {
      DeltaFeatureBoundaryGuard.Bounds var1 = BOUNDS.get();
      if (var1 == null) {
         return var0;
      } else {
         try {
            DeltaFeatureBoundaryGuard.Reflection var2 = reflection;
            int var3 = ((Number)var2.blockX.invoke(var0)).intValue();
            int var4 = ((Number)var2.blockY.invoke(var0)).intValue();
            int var5 = ((Number)var2.blockZ.invoke(var0)).intValue();
            int var6 = Math.max(var1.minimumX, Math.min(var1.minimumX + 15, var3));
            int var7 = Math.max(var1.minimumZ, Math.min(var1.minimumZ + 15, var5));
            return var6 == var3 && var7 == var5 ? var0 : var2.blockConstructor.newInstance(var6, var4, var7);
         } catch (Throwable var8) {
            return var0;
         }
      }
   }

   public static void end() {
      BOUNDS.remove();
   }

   private static DeltaFeatureBoundaryGuard.Reflection reflection(Object var0) throws ReflectiveOperationException {
      DeltaFeatureBoundaryGuard.Reflection var1 = reflection;
      if (var1 != null && var1.contextClass.isInstance(var0)) {
         return var1;
      } else {
         synchronized (DeltaFeatureBoundaryGuard.class) {
            var1 = reflection;
            if (var1 == null || !var1.contextClass.isInstance(var0)) {
               var1 = new DeltaFeatureBoundaryGuard.Reflection(var0.getClass());
               reflection = var1;
            }

            return var1;
         }
      }
   }

   private static record Bounds(int minimumX, int minimumZ) {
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

      private Reflection(Class<?> var1) throws ReflectiveOperationException {
         this.contextClass = var1;
         this.contextConfig = var1.getMethod("method_33656");
         this.contextOrigin = var1.getMethod("method_33655");
         Class var2 = this.contextConfig.getReturnType();
         this.configContents = var2.getMethod("method_30400");
         this.configRim = var2.getMethod("method_30397");
         Class var3 = this.contextOrigin.getReturnType();
         this.blockConstructor = var3.getDeclaredConstructor(int.class, int.class, int.class);
         this.blockX = var3.getMethod("method_10263");
         this.blockY = var3.getMethod("method_10264");
         this.blockZ = var3.getMethod("method_10260");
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
}
