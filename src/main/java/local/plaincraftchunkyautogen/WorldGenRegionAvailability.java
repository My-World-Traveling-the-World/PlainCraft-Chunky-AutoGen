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
   private static volatile WorldGenRegionAvailability.Access access;

   private WorldGenRegionAvailability() {
   }

   public static boolean canRead(Object var0, int var1, int var2) {
      if (var0 != null && "net.minecraft.class_3233".equals(var0.getClass().getName())) {
         CHECKS.incrementAndGet();

         try {
            WorldGenRegionAvailability.Access var3 = access(var0.getClass());
            Object var14 = var3.centerChunk.get(var0);
            Object var5 = var3.chunkPosition.invoke(var14);
            int var6 = ((Number)var3.distance.invoke(var5, var1, var2)).intValue();
            Object var7 = var3.step.get(var0);
            Object var8 = var3.accumulatedDependencies.invoke(var7);
            int var9 = ((Number)var3.dependencyCount.invoke(var8)).intValue();
            if (var6 >= var9) {
               rejected(var1, var2, var6, "outside-dependency-window");
               return false;
            } else {
               Object var10 = var3.statusAtDistance.invoke(var8, var6);
               Object var11 = var3.chunkCache.get(var0);
               Object var12 = var3.holderAt.invoke(var11, var1, var2);
               if (var12 != null && var3.chunkAtStatus.invoke(var12, var10) != null) {
                  return true;
               } else {
                  rejected(var1, var2, var6, "status-not-ready");
                  return false;
               }
            }
         } catch (Throwable var13) {
            long var4 = FAILURES.incrementAndGet();
            if (var4 == 1L || var4 % 64L == 0L) {
               System.err
                  .println("[PlainCraft Chunky AutoGen] Huge Trees worldgen availability check failed; skipping unsafe cross-chunk read: " + unwrap(var13));
            }

            return false;
         }
      } else {
         return true;
      }
   }

   public static void reset() {
      CHECKS.set(0L);
      REJECTED.set(0L);
      FAILURES.set(0L);
   }

   public static void logSummary() {
      System.out
         .printf(
            "[PlainCraft Chunky AutoGen] Huge Trees worldgen availability guard: checks=%d, rejected=%d, failures=%d.%n",
            CHECKS.get(),
            REJECTED.get(),
            FAILURES.get()
         );
   }

   private static void rejected(int var0, int var1, int var2, String var3) {
      long var4 = REJECTED.incrementAndGet();
      if (var4 == 1L || var4 % 256L == 0L) {
         System.out
            .printf(
               "[PlainCraft Chunky AutoGen] Huge Trees skipped unavailable worldgen chunk %d,%d (distance=%d, reason=%s, rejected=%d).%n",
               var0,
               var1,
               var2,
               var3,
               var4
            );
      }
   }

   private static WorldGenRegionAvailability.Access access(Class<?> var0) throws ReflectiveOperationException {
      WorldGenRegionAvailability.Access var1 = access;
      if (var1 != null && var1.worldClass == var0) {
         return var1;
      } else {
         synchronized (WorldGenRegionAvailability.class) {
            var1 = access;
            if (var1 == null || var1.worldClass != var0) {
               var1 = new WorldGenRegionAvailability.Access(var0);
               access = var1;
            }

            return var1;
         }
      }
   }

   private static Throwable unwrap(Throwable var0) {
      Throwable var1 = var0;

      while (var1 instanceof InvocationTargetException && var1.getCause() != null) {
         var1 = var1.getCause();
      }

      return var1;
   }

   private static Field field(Class<?> var0, String var1) throws NoSuchFieldException {
      for (Class var2 = var0; var2 != null; var2 = var2.getSuperclass()) {
         try {
            Field var3 = var2.getDeclaredField(var1);
            var3.setAccessible(true);
            return var3;
         } catch (NoSuchFieldException var4) {
         }
      }

      throw new NoSuchFieldException(var0.getName() + "." + var1);
   }

   private static Method method(Class<?> var0, String var1, int var2) throws NoSuchMethodException {
      for (Class var3 = var0; var3 != null; var3 = var3.getSuperclass()) {
         for (Method var7 : var3.getDeclaredMethods()) {
            if (var7.getName().equals(var1) && var7.getParameterCount() == var2) {
               var7.setAccessible(true);
               return var7;
            }
         }
      }

      throw new NoSuchMethodException(var0.getName() + "." + var1);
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

      private Access(Class<?> var1) throws ReflectiveOperationException {
         this.worldClass = var1;
         this.centerChunk = WorldGenRegionAvailability.field(var1, "field_28557");
         this.step = WorldGenRegionAvailability.field(var1, "field_51876");
         this.chunkCache = WorldGenRegionAvailability.field(var1, "field_14098");
         this.chunkPosition = WorldGenRegionAvailability.method(this.centerChunk.getType(), "method_12004", 0);
         this.distance = WorldGenRegionAvailability.method(this.chunkPosition.getReturnType(), "method_60510", 2);
         this.accumulatedDependencies = WorldGenRegionAvailability.method(this.step.getType(), "comp_2804", 0);
         Class var2 = this.accumulatedDependencies.getReturnType();
         this.dependencyCount = WorldGenRegionAvailability.method(var2, "method_60516", 0);
         this.statusAtDistance = WorldGenRegionAvailability.method(var2, "method_60514", 1);
         this.holderAt = WorldGenRegionAvailability.method(this.chunkCache.getType(), "method_60482", 2);
         Class var3 = Class.forName("net.minecraft.class_9761", false, var1.getClassLoader());
         this.chunkAtStatus = WorldGenRegionAvailability.method(var3, "method_60457", 1);
      }
   }
}
