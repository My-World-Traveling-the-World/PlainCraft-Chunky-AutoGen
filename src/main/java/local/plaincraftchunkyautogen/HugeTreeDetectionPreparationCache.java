package local.plaincraftchunkyautogen;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public final class HugeTreeDetectionPreparationCache {
   private static final ConcurrentHashMap<HugeTreeDetectionPreparationCache.TreeKey, HugeTreeDetectionPreparationCache.Preparation> PREPARATIONS = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, String[]> SPLITS = new ConcurrentHashMap<>();
   private static final ThreadLocal<Object> STABLE_WORLD = new ThreadLocal<>();
   private static final ThreadLocal<HugeTreeDetectionPreparationCache.TreeKey> CURRENT_TREE = new ThreadLocal<>();
   private static final AtomicLong DEAD_HITS = new AtomicLong();
   private static final AtomicLong DEAD_MISSES = new AtomicLong();
   private static final AtomicLong ROTATION_HITS = new AtomicLong();
   private static final AtomicLong ROTATION_MISSES = new AtomicLong();
   private static final AtomicLong FALLEN_HITS = new AtomicLong();
   private static final AtomicLong FALLEN_MISSES = new AtomicLong();
   private static final AtomicLong SPLIT_HITS = new AtomicLong();
   private static final AtomicLong SPLIT_MISSES = new AtomicLong();
   private static volatile HugeTreeDetectionPreparationCache.Reflection reflection;

   private HugeTreeDetectionPreparationCache() {
   }

   public static void enterWorld(Object var0) {
      CURRENT_TREE.remove();
      STABLE_WORLD.set(var0);
   }

   public static void exitWorld() {
      CURRENT_TREE.remove();
      STABLE_WORLD.remove();
   }

   public static void enterTree(Object var0, String var1, String var2, int var3, int var4) {
      STABLE_WORLD.set(var0);
      CURRENT_TREE.set(new HugeTreeDetectionPreparationCache.TreeKey(var0, var1, var2, var3, var4));
   }

   public static int deadTreeLevel(Object var0, String var1, String var2, int var3, int var4, boolean var5) {
      return deadTreeLevelForTest(var0, var1, var2, var3, var4, var5, () -> invokeDeadTreeLevel(var0, var1, var2, var3, var4, var5));
   }

   static int deadTreeLevelForTest(Object var0, String var1, String var2, int var3, int var4, boolean var5, IntSupplier var6) {
      HugeTreeDetectionPreparationCache.TreeKey var7 = new HugeTreeDetectionPreparationCache.TreeKey(stableWorld(var0), var1, var2, var3, var4);
      return preparation(keyForCurrentTree(var7)).deadTreeLevel(var5, var6);
   }

   public static int[] rotationMirrored(Object var0, int var1, int var2, String var3) {
      return rotationMirroredForTest(var0, var1, var2, var3, () -> invokeRotationMirrored(var0, var1, var2, var3));
   }

   static int[] rotationMirroredForTest(Object var0, int var1, int var2, String var3, Supplier<int[]> var4) {
      HugeTreeDetectionPreparationCache.TreeKey var5 = new HugeTreeDetectionPreparationCache.TreeKey(stableWorld(var0), var3, "", var1, var2);
      return preparation(keyForCurrentTree(var5)).rotationMirrored(var4);
   }

   public static int fallenDirection(Object var0, int var1, int var2) {
      return fallenDirectionForTest(var0, var1, var2, () -> invokeFallenDirection(var0, var1, var2));
   }

   static int fallenDirectionForTest(Object var0, int var1, int var2, IntSupplier var3) {
      HugeTreeDetectionPreparationCache.TreeKey var4 = new HugeTreeDetectionPreparationCache.TreeKey(stableWorld(var0), "", "", var1, var2);
      return preparation(keyForCurrentTree(var4)).fallenDirection(var3);
   }

   public static String[] split(String var0, String var1) {
      String var2 = var0 + "\u0000" + var1;
      String[] var3 = SPLITS.get(var2);
      if (var3 != null) {
         SPLIT_HITS.incrementAndGet();
         return var3;
      } else {
         AtomicBoolean var4 = new AtomicBoolean();
         String[] var5 = SPLITS.computeIfAbsent(var2, var3x -> {
            var4.set(true);
            SPLIT_MISSES.incrementAndGet();
            return var0.split(var1);
         });
         if (!var4.get()) {
            SPLIT_HITS.incrementAndGet();
         }

         return var5;
      }
   }

   public static void reset() {
      PREPARATIONS.clear();
      SPLITS.clear();
      CURRENT_TREE.remove();
      STABLE_WORLD.remove();
      DEAD_HITS.set(0L);
      DEAD_MISSES.set(0L);
      ROTATION_HITS.set(0L);
      ROTATION_MISSES.set(0L);
      FALLEN_HITS.set(0L);
      FALLEN_MISSES.set(0L);
      SPLIT_HITS.set(0L);
      SPLIT_MISSES.set(0L);
   }

   public static void logTelemetry() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Huge Trees preparation cache: dead=%d hits/%d misses, rotation=%d/%d, fallen=%d/%d, split=%d/%d, entries=%d.%n",
         DEAD_HITS.get(),
         DEAD_MISSES.get(),
         ROTATION_HITS.get(),
         ROTATION_MISSES.get(),
         FALLEN_HITS.get(),
         FALLEN_MISSES.get(),
         SPLIT_HITS.get(),
         SPLIT_MISSES.get(),
         PREPARATIONS.size() + SPLITS.size()
      );
   }

   static long deadHits() {
      return DEAD_HITS.get();
   }

   static long deadMisses() {
      return DEAD_MISSES.get();
   }

   static long rotationHits() {
      return ROTATION_HITS.get();
   }

   static long rotationMisses() {
      return ROTATION_MISSES.get();
   }

   static int preparationEntries() {
      return PREPARATIONS.size();
   }

   private static HugeTreeDetectionPreparationCache.Preparation preparation(HugeTreeDetectionPreparationCache.TreeKey var0) {
      return PREPARATIONS.computeIfAbsent(var0, var0x -> new HugeTreeDetectionPreparationCache.Preparation());
   }

   private static HugeTreeDetectionPreparationCache.TreeKey keyForCurrentTree(HugeTreeDetectionPreparationCache.TreeKey var0) {
      HugeTreeDetectionPreparationCache.TreeKey var1 = CURRENT_TREE.get();
      return var1 == null ? var0 : var1;
   }

   private static Object stableWorld(Object var0) {
      Object var1 = STABLE_WORLD.get();
      return var1 == null ? var0 : var1;
   }

   private static int invokeDeadTreeLevel(Object var0, String var1, String var2, int var3, int var4, boolean var5) {
      return (Integer)invoke(reflection().deadTreeLevel, var0, var1, var2, var3, var4, var5);
   }

   private static int[] invokeRotationMirrored(Object var0, int var1, int var2, String var3) {
      return (int[])invoke(reflection().rotationMirrored, var0, var1, var2, var3);
   }

   private static int invokeFallenDirection(Object var0, int var1, int var2) {
      return (Integer)invoke(reflection().fallenDirection, var0, var1, var2);
   }

   private static HugeTreeDetectionPreparationCache.Reflection reflection() {
      HugeTreeDetectionPreparationCache.Reflection var0 = reflection;
      if (var0 != null) {
         return var0;
      } else {
         synchronized (HugeTreeDetectionPreparationCache.class) {
            if (reflection == null) {
               reflection = new HugeTreeDetectionPreparationCache.Reflection();
            }

            return reflection;
         }
      }
   }

   private static Object invoke(Method var0, Object... var1) {
      try {
         return var0.invoke(null, var1);
      } catch (InvocationTargetException var5) {
         Throwable var3 = var5.getCause();
         if (var3 instanceof RuntimeException var7) {
            throw var7;
         } else if (var3 instanceof Error var4) {
            throw var4;
         } else {
            throw new RuntimeException(var3);
         }
      } catch (ReflectiveOperationException var6) {
         throw new IllegalStateException("Unable to invoke Huge Trees deterministic preparation", var6);
      }
   }

   private static Method method(Class<?> var0, String var1, int var2) throws NoSuchMethodException {
      return Arrays.stream(var0.getDeclaredMethods())
         .filter(var2x -> var2x.getName().equals(var1) && var2x.getParameterCount() == var2)
         .findFirst()
         .map(var0x -> {
            var0x.setAccessible(true);
            return (Method)var0x;
         })
         .orElseThrow(() -> new NoSuchMethodException(var0.getName() + "." + var1));
   }

   private static final class Preparation {
      private static final int UNSET = Integer.MIN_VALUE;
      private volatile int normalDeadTreeLevel = Integer.MIN_VALUE;
      private volatile int unviableDeadTreeLevel = Integer.MIN_VALUE;
      private volatile int fallenDirection = Integer.MIN_VALUE;
      private volatile int[] rotationMirrored;

      private int deadTreeLevel(boolean var1, IntSupplier var2) {
         int var3 = var1 ? this.unviableDeadTreeLevel : this.normalDeadTreeLevel;
         if (var3 != Integer.MIN_VALUE) {
            HugeTreeDetectionPreparationCache.DEAD_HITS.incrementAndGet();
            return var3;
         } else {
            synchronized (this) {
               var3 = var1 ? this.unviableDeadTreeLevel : this.normalDeadTreeLevel;
               if (var3 != Integer.MIN_VALUE) {
                  HugeTreeDetectionPreparationCache.DEAD_HITS.incrementAndGet();
                  return var3;
               } else {
                  var3 = var2.getAsInt();
                  if (var1) {
                     this.unviableDeadTreeLevel = var3;
                  } else {
                     this.normalDeadTreeLevel = var3;
                  }

                  HugeTreeDetectionPreparationCache.DEAD_MISSES.incrementAndGet();
                  return var3;
               }
            }
         }
      }

      private int[] rotationMirrored(Supplier<int[]> var1) {
         int[] var2 = this.rotationMirrored;
         if (var2 != null) {
            HugeTreeDetectionPreparationCache.ROTATION_HITS.incrementAndGet();
            return (int[])var2.clone();
         } else {
            synchronized (this) {
               var2 = this.rotationMirrored;
               if (var2 != null) {
                  HugeTreeDetectionPreparationCache.ROTATION_HITS.incrementAndGet();
                  return (int[])var2.clone();
               } else {
                  int[] var4 = (int[])var1.get();
                  var2 = var4 == null ? new int[0] : (int[])var4.clone();
                  this.rotationMirrored = var2;
                  HugeTreeDetectionPreparationCache.ROTATION_MISSES.incrementAndGet();
                  return (int[])var2.clone();
               }
            }
         }
      }

      private int fallenDirection(IntSupplier var1) {
         int var2 = this.fallenDirection;
         if (var2 != Integer.MIN_VALUE) {
            HugeTreeDetectionPreparationCache.FALLEN_HITS.incrementAndGet();
            return var2;
         } else {
            synchronized (this) {
               var2 = this.fallenDirection;
               if (var2 != Integer.MIN_VALUE) {
                  HugeTreeDetectionPreparationCache.FALLEN_HITS.incrementAndGet();
                  return var2;
               } else {
                  var2 = var1.getAsInt();
                  this.fallenDirection = var2;
                  HugeTreeDetectionPreparationCache.FALLEN_MISSES.incrementAndGet();
                  return var2;
               }
            }
         }
      }
   }

   private static final class Reflection {
      private final Method deadTreeLevel;
      private final Method rotationMirrored;
      private final Method fallenDirection;

      private Reflection() {
         try {
            Class var1 = Class.forName("tannyjung.tanshugetrees_handcode.systems.world_gen.TreeLocation");
            this.deadTreeLevel = HugeTreeDetectionPreparationCache.method(var1, "getDeadTreeLevel", 6);
            this.rotationMirrored = HugeTreeDetectionPreparationCache.method(var1, "getRotationMirrored", 4);
            this.fallenDirection = HugeTreeDetectionPreparationCache.method(var1, "getFallenDirection", 3);
         } catch (ReflectiveOperationException var2) {
            throw new IllegalStateException("Unable to resolve Huge Trees deterministic preparation", var2);
         }
      }
   }

   private static final class TreeKey {
      private final Object world;
      private final String id;
      private final String location;
      private final int centerX;
      private final int centerZ;
      private final int hash;

      private TreeKey(Object var1, String var2, String var3, int var4, int var5) {
         this.world = var1;
         this.id = var2;
         this.location = var3;
         this.centerX = var4;
         this.centerZ = var5;
         int var6 = System.identityHashCode(var1);
         var6 = 31 * var6 + var2.hashCode();
         var6 = 31 * var6 + var3.hashCode();
         var6 = 31 * var6 + var4;
         var6 = 31 * var6 + var5;
         this.hash = var6;
      }

      @Override
      public boolean equals(Object var1) {
         if (this == var1) {
            return true;
         } else {
            return !(var1 instanceof HugeTreeDetectionPreparationCache.TreeKey var2)
               ? false
               : this.world == var2.world
                  && this.centerX == var2.centerX
                  && this.centerZ == var2.centerZ
                  && this.id.equals(var2.id)
                  && this.location.equals(var2.location);
         }
      }

      @Override
      public int hashCode() {
         return this.hash;
      }
   }
}
