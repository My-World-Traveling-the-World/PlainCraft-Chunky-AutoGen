package local.plaincraftchunkyautogen;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class TreeShapeBlueprintCache {
   private static final ConcurrentHashMap<String, TreeShapeBlueprintCache.Blueprint> BLUEPRINTS = new ConcurrentHashMap<>();
   private static final ConcurrentLinkedDeque<TreeShapeBlueprintCache.IndexEntry> INDEX_ORDER = new ConcurrentLinkedDeque<>();
   private static final AtomicInteger INDEX_COUNT = new AtomicInteger();
   private static final int MAX_INDEXES = 64;
   private static final ThreadLocal<TreeShapeBlueprintCache.PlacementContext> CURRENT = new ThreadLocal<>();
   private static final AtomicLong BLUEPRINT_HITS = new AtomicLong();
   private static final AtomicLong BLUEPRINT_MISSES = new AtomicLong();
   private static final AtomicLong INDEX_HITS = new AtomicLong();
   private static final AtomicLong INDEX_MISSES = new AtomicLong();
   private static final AtomicLong ORIENTATION_HITS = new AtomicLong();
   private static final AtomicLong ORIENTATION_MISSES = new AtomicLong();
   private static final AtomicLong ORIENTATION_NANOS = new AtomicLong();
   private static final AtomicLong BUILD_NANOS = new AtomicLong();
   private static final AtomicLong RAW_RECORDS = new AtomicLong();
   private static final AtomicLong SHARD_RECORDS = new AtomicLong();
   private static volatile MethodHandle shapeDataMethod;

   private TreeShapeBlueprintCache() {
   }

   public static void begin(int var0, int var1, int var2, int var3, int var4, int var5, int var6, int var7) {
      CURRENT.set(new TreeShapeBlueprintCache.PlacementContext(var0, var1, var2, var3, var4, var5, var6, var7));
   }

   public static void end() {
      CURRENT.remove();
      TreeBodyBudget.release();
   }

   public static short[] shapeData(String var0) {
      TreeShapeBlueprintCache.PlacementContext var1 = CURRENT.get();
      if (var1 != null && var1.deadTreeLevel == 0) {
         TreeShapeBlueprintCache.Blueprint var9 = BLUEPRINTS.get(var0);
         if (var9 == null) {
            long var3 = System.nanoTime();
            TreeShapeBlueprintCache.Blueprint var5 = TreeShapeBlueprintCache.Blueprint.compile(rawShapeData(var0));
            TreeShapeBlueprintCache.Blueprint var6 = BLUEPRINTS.putIfAbsent(var0, var5);
            var9 = var6 == null ? var5 : var6;
            if (var6 == null) {
               BLUEPRINT_MISSES.incrementAndGet();
               BUILD_NANOS.addAndGet(System.nanoTime() - var3);
               RAW_RECORDS.addAndGet((long)var5.recordCount());
            } else {
               BLUEPRINT_HITS.incrementAndGet();
            }
         } else {
            BLUEPRINT_HITS.incrementAndGet();
         }

         TreeShapeBlueprintCache.TransformKey var10 = new TreeShapeBlueprintCache.TransformKey(
            var1.rotation, var1.mirrored, var1.fallenDirection, Math.floorMod(var1.centerX, 16), Math.floorMod(var1.centerZ, 16)
         );
         TreeShapeBlueprintCache.TransformIndex var4 = var9.indexes.get(var10);
         if (var4 == null) {
            long var11 = System.nanoTime();
            TreeShapeBlueprintCache.TransformIndex var7 = var9.buildIndex(var10);
            TreeShapeBlueprintCache.TransformIndex var8 = var9.indexes.putIfAbsent(var10, var7);
            var4 = var8 == null ? var7 : var8;
            if (var8 == null) {
               INDEX_MISSES.incrementAndGet();
               BUILD_NANOS.addAndGet(System.nanoTime() - var11);
               registerIndex(var9, var10, var7);
            } else {
               INDEX_HITS.incrementAndGet();
            }
         } else {
            INDEX_HITS.incrementAndGet();
         }

         int var12 = Math.floorDiv(var1.centerX, 16);
         int var13 = Math.floorDiv(var1.centerZ, 16);
         short[] var14 = var4.shards.get(pack(var1.chunkX - var12, var1.chunkZ - var13));
         if (var14 == null) {
            return var4.missSentinel;
         } else {
            SHARD_RECORDS.addAndGet((long)var14.length / 4L);
            TreeBodyBudget.acquireRecords((long)var14.length / 4L);
            return var14;
         }
      } else {
         short[] var2 = rawShapeData(var0);
         TreeBodyBudget.acquireRecords((long)var2.length / 4L);
         return var2;
      }
   }

   public static void resetTelemetry() {
      BLUEPRINT_HITS.set(0L);
      BLUEPRINT_MISSES.set(0L);
      INDEX_HITS.set(0L);
      INDEX_MISSES.set(0L);
      ORIENTATION_HITS.set(0L);
      ORIENTATION_MISSES.set(0L);
      ORIENTATION_NANOS.set(0L);
      BUILD_NANOS.set(0L);
      RAW_RECORDS.set(0L);
      SHARD_RECORDS.set(0L);
   }

   public static void clear() {
      CURRENT.remove();
      BLUEPRINTS.clear();
      INDEX_ORDER.clear();
      INDEX_COUNT.set(0);
   }

   public static long blueprintHits() {
      return BLUEPRINT_HITS.get();
   }

   public static long blueprintMisses() {
      return BLUEPRINT_MISSES.get();
   }

   public static long indexHits() {
      return INDEX_HITS.get();
   }

   public static long indexMisses() {
      return INDEX_MISSES.get();
   }

   public static long orientationHits() {
      return ORIENTATION_HITS.get();
   }

   public static long orientationMisses() {
      return ORIENTATION_MISSES.get();
   }

   public static long orientationNanos() {
      return ORIENTATION_NANOS.get();
   }

   public static long buildNanos() {
      return BUILD_NANOS.get();
   }

   public static long rawRecords() {
      return RAW_RECORDS.get();
   }

   public static long shardRecords() {
      return SHARD_RECORDS.get();
   }

   public static int cachedBlueprints() {
      return BLUEPRINTS.size();
   }

   private static short[] rawShapeData(String var0) {
      try {
         MethodHandle var1 = shapeDataMethod;
         if (var1 == null) {
            var1 = resolveShapeDataMethod();
         }

         return (short[])var1.invokeExact((String)var0);
      } catch (Throwable var2) {
         throw propagate(var2);
      }
   }

   private static synchronized MethodHandle resolveShapeDataMethod() throws ReflectiveOperationException {
      if (shapeDataMethod == null) {
         Class var0 = Class.forName("tannyjung.tanshugetrees_handcode.systems.Caches$TreeShape");
         Method var1 = var0.getDeclaredMethod("getTreeShapeData", String.class);
         var1.setAccessible(true);
         shapeDataMethod = MethodHandles.lookup().unreflect(var1).asType(MethodType.methodType(short[].class, String.class));
      }

      return shapeDataMethod;
   }

   private static RuntimeException propagate(Throwable var0) {
      if (var0 instanceof RuntimeException) {
         return (RuntimeException)var0;
      } else if (var0 instanceof Error var1) {
         throw var1;
      } else {
         return new RuntimeException(var0);
      }
   }

   private static long pack(int var0, int var1) {
      return (long)var0 << 32 ^ (long)var1 & 4294967295L;
   }

   private static long transformXZ(int var0, int var1, int var2, TreeShapeBlueprintCache.OrientationKey var3) {
      int var4 = var0;
      int var6 = var2;
      if (var3.rotation == 2) {
         var4 = var2;
         var6 = -var0;
      } else if (var3.rotation == 3) {
         var4 = -var0;
         var6 = -var2;
      } else if (var3.rotation == 4) {
         var4 = -var2;
         var6 = var0;
      }

      if (var3.mirrored == 1) {
         var4 = -var4;
      } else if (var3.mirrored == 2) {
         var6 = -var6;
      }

      if (var3.fallenDirection == 1) {
         var4 = var1;
      } else if (var3.fallenDirection == 2) {
         var6 = var1;
      } else if (var3.fallenDirection == 3) {
         var4 = -var1;
      } else if (var3.fallenDirection == 4) {
         var6 = -var1;
      }

      return (long)var4 << 32 ^ (long)var6 & 4294967295L;
   }

   private static void registerIndex(
      TreeShapeBlueprintCache.Blueprint var0, TreeShapeBlueprintCache.TransformKey var1, TreeShapeBlueprintCache.TransformIndex var2
   ) {
      INDEX_ORDER.addLast(new TreeShapeBlueprintCache.IndexEntry(var0, var1, var2));
      INDEX_COUNT.incrementAndGet();

      while (INDEX_COUNT.get() > 64) {
         TreeShapeBlueprintCache.IndexEntry var3 = INDEX_ORDER.pollFirst();
         if (var3 == null) {
            return;
         }

         if (var3.blueprint.indexes.remove(var3.key, var3.index)) {
            INDEX_COUNT.decrementAndGet();
         }
      }
   }

   private static final class Blueprint {
      private static final short[] EMPTY = new short[0];
      private final short[] types;
      private final short[] x;
      private final short[] y;
      private final short[] z;
      private final ConcurrentHashMap<TreeShapeBlueprintCache.TransformKey, TreeShapeBlueprintCache.TransformIndex> indexes = new ConcurrentHashMap<>();
      private final ConcurrentHashMap<TreeShapeBlueprintCache.OrientationKey, TreeShapeBlueprintCache.OrientedGeometry> orientations = new ConcurrentHashMap<>();

      private Blueprint(short[] var1, short[] var2, short[] var3, short[] var4) {
         this.types = var1;
         this.x = var2;
         this.y = var3;
         this.z = var4;
      }

      private static TreeShapeBlueprintCache.Blueprint compile(short[] var0) {
         if (var0 != null && var0.length != 0 && var0.length % 4 == 0) {
            int var1 = var0.length / 4;
            short[] var2 = new short[var1];
            short[] var3 = new short[var1];
            short[] var4 = new short[var1];
            short[] var5 = new short[var1];
            int var6 = 0;

            for (int var7 = 0; var6 < var1; var6++) {
               var2[var6] = var0[var7++];
               var3[var6] = var0[var7++];
               var4[var6] = var0[var7++];
               var5[var6] = var0[var7++];
            }

            return new TreeShapeBlueprintCache.Blueprint(var2, var3, var4, var5);
         } else {
            return new TreeShapeBlueprintCache.Blueprint(EMPTY, EMPTY, EMPTY, EMPTY);
         }
      }

      private int recordCount() {
         return this.types.length;
      }

      private TreeShapeBlueprintCache.TransformIndex buildIndex(TreeShapeBlueprintCache.TransformKey var1) {
         TreeShapeBlueprintCache.OrientationKey var2 = new TreeShapeBlueprintCache.OrientationKey(var1.rotation, var1.mirrored, var1.fallenDirection);
         TreeShapeBlueprintCache.OrientedGeometry var3 = this.orientations.get(var2);
         if (var3 == null) {
            long var4 = System.nanoTime();
            TreeShapeBlueprintCache.OrientedGeometry var6 = this.buildOrientation(var2);
            TreeShapeBlueprintCache.OrientedGeometry var7 = this.orientations.putIfAbsent(var2, var6);
            var3 = var7 == null ? var6 : var7;
            if (var7 == null) {
               TreeShapeBlueprintCache.ORIENTATION_MISSES.incrementAndGet();
               TreeShapeBlueprintCache.ORIENTATION_NANOS.addAndGet(System.nanoTime() - var4);
            } else {
               TreeShapeBlueprintCache.ORIENTATION_HITS.incrementAndGet();
            }
         } else {
            TreeShapeBlueprintCache.ORIENTATION_HITS.incrementAndGet();
         }

         HashMap<Long, TreeShapeBlueprintCache.ShortBuilder> var10 = new HashMap<>();

         for (int var5 = 0; var5 < this.types.length; var5++) {
            int var12 = var3.x[var5];
            int var14 = var3.z[var5];
            int var8 = Math.floorDiv(var1.centerLocalX + var12, 16);
            int var9 = Math.floorDiv(var1.centerLocalZ + var14, 16);
            var10.computeIfAbsent(TreeShapeBlueprintCache.pack(var8, var9), var0 -> new TreeShapeBlueprintCache.ShortBuilder())
               .add(this.types[var5], this.x[var5], this.y[var5], this.z[var5]);
         }

         HashMap<Long, short[]> var11 = new HashMap<>(var10.size());
         var10.forEach((Long var1x, TreeShapeBlueprintCache.ShortBuilder var2x) -> var11.put(var1x, var2x.toArray()));
         short[] var13 = EMPTY;

         for (short[] var16 : (Iterable<short[]>)(Object)var11.values()) {
            if (var16.length >= 4) {
               var13 = Arrays.copyOf(var16, 4);
               break;
            }
         }

         return new TreeShapeBlueprintCache.TransformIndex(Map.copyOf(var11), var13);
      }

      private TreeShapeBlueprintCache.OrientedGeometry buildOrientation(TreeShapeBlueprintCache.OrientationKey var1) {
         int[] var2 = new int[this.types.length];
         int[] var3 = new int[this.types.length];

         for (int var4 = 0; var4 < this.types.length; var4++) {
            long var5 = TreeShapeBlueprintCache.transformXZ(this.x[var4], this.y[var4], this.z[var4], var1);
            var2[var4] = (int)(var5 >> 32);
            var3[var4] = (int)var5;
         }

         return new TreeShapeBlueprintCache.OrientedGeometry(var2, var3);
      }
   }

   private static record IndexEntry(
      TreeShapeBlueprintCache.Blueprint blueprint, TreeShapeBlueprintCache.TransformKey key, TreeShapeBlueprintCache.TransformIndex index
   ) {
   }

   private static record OrientationKey(int rotation, int mirrored, int fallenDirection) {
   }

   private static record OrientedGeometry(int[] x, int[] z) {
   }

   private static record PlacementContext(int chunkX, int chunkZ, int centerX, int centerZ, int rotation, int mirrored, int fallenDirection, int deadTreeLevel) {
   }

   private static final class ShortBuilder {
      private short[] values = new short[256];
      private int size;

      void add(short var1, short var2, short var3, short var4) {
         if (this.size + 4 > this.values.length) {
            this.values = Arrays.copyOf(this.values, this.values.length * 2);
         }

         this.values[this.size++] = var1;
         this.values[this.size++] = var2;
         this.values[this.size++] = var3;
         this.values[this.size++] = var4;
      }

      private short[] toArray() {
         return Arrays.copyOf(this.values, this.size);
      }
   }

   private static record TransformIndex(Map<Long, short[]> shards, short[] missSentinel) {
   }

   private static record TransformKey(int rotation, int mirrored, int fallenDirection, int centerLocalX, int centerLocalZ) {
   }
}
