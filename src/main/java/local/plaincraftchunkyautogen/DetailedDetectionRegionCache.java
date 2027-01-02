package local.plaincraftchunkyautogen;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class DetailedDetectionRegionCache {
   private static final String OCEAN_FLOOR = "OCEAN_FLOOR_WG";
   private static final String WORLD_SURFACE = "WORLD_SURFACE_WG";
   private static final Object FALLBACK_LOCK = new Object();
   private static final int MAX_REGIONS = 32;
   private static volatile ConcurrentHashMap<RegionKey, RegionCache> regions = new ConcurrentHashMap<>();
   private static final ThreadLocal<DetailedDetectionRegionCache.Context> CURRENT = new ThreadLocal<>();
   private static int active;
   private static boolean trimPending;
   private static final AtomicLong HEIGHT_HITS = new AtomicLong();
   private static final AtomicLong HEIGHT_MISSES = new AtomicLong();
   private static final AtomicLong STATUS_HITS = new AtomicLong();
   private static final AtomicLong STATUS_MISSES = new AtomicLong();
   private static final AtomicLong HEIGHT_QUERY_NANOS = new AtomicLong();
   private static final AtomicLong DIRECT_HEIGHT_QUERIES = new AtomicLong();
   private static final AtomicLong ORIGINAL_HEIGHT_FALLBACKS = new AtomicLong();
   private static final AtomicLong STATUS_QUERY_NANOS = new AtomicLong();
   private static final AtomicLong STRUCTURE_HITS = new AtomicLong();
   private static final AtomicLong STRUCTURE_MISSES = new AtomicLong();
   private static final AtomicLong STRUCTURE_QUERY_NANOS = new AtomicLong();
   private static final AtomicLong PREPARED_REGIONS = new AtomicLong();
   private static volatile MethodHandle heightMethod;
   private static volatile MethodHandle statusMethod;

   private DetailedDetectionRegionCache() {
   }

   public static void enter(Object world, String dimension, int regionX, int regionZ,
                            int fromChunkX, int fromChunkZ, int toChunkX, int toChunkZ) {
      synchronized (DetailedDetectionRegionCache.class) {
         if (CURRENT.get() == null) active++;
      }

      RegionCache lockCache = region(world, dimension, regionX, regionZ);
      CURRENT.set(new Context(world, dimension, lockCache, ConcurrentHashMap.newKeySet()));

      // THT passes two (x, z) corners. A tree far from the diagonal still covers only its own footprint.
      for (int x = fromChunkX >> 5; x <= toChunkX >> 5; x++) {
         for (int z = fromChunkZ >> 5; z <= toChunkZ >> 5; z++) {
            region(world, dimension, x, z);
            PREPARED_REGIONS.incrementAndGet();
         }
      }
   }

   public static void exit() {
      if (CURRENT.get() != null) {
         CURRENT.remove();
         synchronized (DetailedDetectionRegionCache.class) {
            if (--active == 0 && (trimPending || regions.size() > MAX_REGIONS)) clearCaches();
         }
      }
   }

   public static Object lock() {
      DetailedDetectionRegionCache.Context var0 = CURRENT.get();
      return var0 == null ? FALLBACK_LOCK : var0.lockCache.lock;
   }

   public static int height(Object var0, Object var1, Object var2, int var3, int var4, String var5, String var6) {
      DetailedDetectionRegionCache.Context var7 = CURRENT.get();
      if (var7 == null) {
         return invokeHeight(var0, var1, var2, var3, var4, var5, var6);
      } else {
         DetailedDetectionRegionCache.RegionCache var8 = region(var7.world, var7.dimension, var3 >> 9, var4 >> 9);
         DetailedDetectionRegionCache.HeightKind var9 = DetailedDetectionRegionCache.HeightKind.of(var5, var6);
         DetailedDetectionRegionCache.HeightTile var10 = var9 == null ? null : var8.heightTile(var9, var3 >> 4, var4 >> 4);
         int var11 = (var4 & 15) << 4 | var3 & 15;
         Integer var12 = var10 == null ? var8.otherHeights.get(new DetailedDetectionRegionCache.HeightKey(pack(var3, var4), var5, var6)) : var10.get(var11);
         if (var12 != null) {
            HEIGHT_HITS.incrementAndGet();
            return var12;
         } else if (var10 != null) {
            synchronized (var10) {
               var12 = var10.get(var11);
               if (var12 != null) {
                  HEIGHT_HITS.incrementAndGet();
                  return var12;
               } else {
                  int var14 = queryHeight(var0, var1, var2, var3, var4, var5, var6);
                  var10.put(var11, var14);
                  HEIGHT_MISSES.incrementAndGet();
                  return var14;
               }
            }
         } else {
            int var13 = queryHeight(var0, var1, var2, var3, var4, var5, var6);
            var8.otherHeights.put(new DetailedDetectionRegionCache.HeightKey(pack(var3, var4), var5, var6), var13);
            HEIGHT_MISSES.incrementAndGet();
            return var13;
         }
      }
   }

   public static boolean chunkStatus(Object var0, Object var1, int var2, int var3, String var4) {
      DetailedDetectionRegionCache.Context var5 = CURRENT.get();
      if (var5 == null) {
         return invokeStatus(var0, var1, var4);
      } else {
         DetailedDetectionRegionCache.RegionCache var6 = region(var5.world, var5.dimension, var2 >> 5, var3 >> 5);
         DetailedDetectionRegionCache.StatusKey var7 = new DetailedDetectionRegionCache.StatusKey(var2, var3, var4);
         Boolean var8 = var6.statuses.get(var7);
         if (var8 != null) {
            STATUS_HITS.incrementAndGet();
            return var8;
         } else if (var5.incompleteStatuses.contains(var7)) {
            STATUS_HITS.incrementAndGet();
            return false;
         } else {
            long var9 = System.nanoTime();
            boolean var11 = invokeStatus(var0, var1, var4);
            STATUS_QUERY_NANOS.addAndGet(System.nanoTime() - var9);
            STATUS_MISSES.incrementAndGet();
            if (var11) {
               var6.statuses.put(var7, true);
            } else {
               var5.incompleteStatuses.add(var7);
            }

            return var11;
         }
      }
   }

   public static Map blockingStructureReferences(ChunkAccess var0) {
      DetailedDetectionRegionCache.Context var1 = CURRENT.get();
      if (var1 == null) {
         return filterBlockingStructureReferences(var0);
      } else {
         ChunkPos var2 = var0.getPos();
         int var3 = var2.x;
         int var4 = var2.z;
         DetailedDetectionRegionCache.RegionCache var5 = region(var1.world, var1.dimension, var3 >> 5, var4 >> 5);
         long var6 = pack(var3, var4);
         Map var8 = var5.blockingStructures.get(var6);
         if (var8 != null) {
            STRUCTURE_HITS.incrementAndGet();
            return var8;
         } else {
            AtomicBoolean var9 = new AtomicBoolean();
            Map var10 = var5.blockingStructures.computeIfAbsent(var6, var2x -> {
               var9.set(true);
               STRUCTURE_MISSES.incrementAndGet();
               return filterBlockingStructureReferences(var0);
            });
            if (!var9.get()) {
               STRUCTURE_HITS.incrementAndGet();
            }

            return var10;
         }
      }
   }

   public static void resetTelemetryAndCaches() {
      HEIGHT_HITS.set(0L);
      HEIGHT_MISSES.set(0L);
      STATUS_HITS.set(0L);
      STATUS_MISSES.set(0L);
      HEIGHT_QUERY_NANOS.set(0L);
      DIRECT_HEIGHT_QUERIES.set(0L);
      ORIGINAL_HEIGHT_FALLBACKS.set(0L);
      STATUS_QUERY_NANOS.set(0L);
      STRUCTURE_HITS.set(0L);
      STRUCTURE_MISSES.set(0L);
      STRUCTURE_QUERY_NANOS.set(0L);
      PREPARED_REGIONS.set(0L);
   }

   public static synchronized void clearCaches() {
      // The cache also owns the region locks. A running detection must keep the same lock until exit.
      trimPending = active > 0;
      if (!trimPending) regions = new ConcurrentHashMap<>();
   }

   public static long heightHits() {
      return HEIGHT_HITS.get();
   }

   public static long heightMisses() {
      return HEIGHT_MISSES.get();
   }

   public static long statusHits() {
      return STATUS_HITS.get();
   }

   public static long statusMisses() {
      return STATUS_MISSES.get();
   }

   public static long heightQueryNanos() {
      return HEIGHT_QUERY_NANOS.get();
   }

   public static long directHeightQueries() {
      return DIRECT_HEIGHT_QUERIES.get();
   }

   public static long originalHeightFallbacks() {
      return ORIGINAL_HEIGHT_FALLBACKS.get();
   }

   public static long heightTiles() {
      long var0 = 0L;

      for (DetailedDetectionRegionCache.RegionCache var3 : regions.values()) {
         var0 += (long)var3.heightTileCount();
      }

      return var0;
   }

   public static long statusQueryNanos() {
      return STATUS_QUERY_NANOS.get();
   }

   public static long structureHits() {
      return STRUCTURE_HITS.get();
   }

   public static long structureMisses() {
      return STRUCTURE_MISSES.get();
   }

   public static long structureQueryNanos() {
      return STRUCTURE_QUERY_NANOS.get();
   }

   public static long preparedRegions() {
      return PREPARED_REGIONS.get();
   }

   public static int regionCount() {
      return regions.size();
   }

   private static int invokeHeight(Object var0, Object var1, Object var2, int var3, int var4, String var5, String var6) {
      try {
         MethodHandle var7 = heightMethod;
         if (var7 == null) {
            var7 = resolveHeightMethod();
         }

         return (int)var7.invokeExact((Object)var0, (Object)var1, (Object)var2, (int)var3, (int)var4, (String)var5, (String)var6);
      } catch (Throwable var8) {
         throw propagate(var8);
      }
   }

   private static int queryHeight(Object var0, Object var1, Object var2, int var3, int var4, String var5, String var6) {
      long var7 = System.nanoTime();

      int var10;
      try {
         Integer var9 = WorldGenHeightResolver.tryHeight(var0, var1, var2, var3, var4, var5, var6);
         if (var9 == null) {
            ORIGINAL_HEIGHT_FALLBACKS.incrementAndGet();
            return invokeHeight(var0, var1, var2, var3, var4, var5, var6);
         }

         DIRECT_HEIGHT_QUERIES.incrementAndGet();
         var10 = var9;
      } finally {
         HEIGHT_QUERY_NANOS.addAndGet(System.nanoTime() - var7);
      }

      return var10;
   }

   private static boolean invokeStatus(Object var0, Object var1, String var2) {
      try {
         MethodHandle var3 = statusMethod;
         if (var3 == null) {
            var3 = resolveStatusMethod();
         }

         return (boolean)var3.invokeExact((Object)var0, (Object)var1, (String)var2);
      } catch (Throwable var4) {
         throw propagate(var4);
      }
   }

   private static Map filterBlockingStructureReferences(ChunkAccess var0) {
      long var1 = System.nanoTime();

      Map var8;
      try {
         Map var3 = var0.getAllReferences();
         if (var3.isEmpty()) {
            return Collections.emptyMap();
         }

         Iterator var4 = var3.entrySet().iterator();

         Entry var6;
         Structure var7;
         do {
            if (!var4.hasNext()) {
               return Collections.emptyMap();
            }

            Object var5 = var4.next();
            var6 = (Entry)var5;
            var7 = (Structure)var6.getKey();
         } while (var7.step() == Decoration.SURFACE_STRUCTURES);

         var8 = Collections.singletonMap(var6.getKey(), var6.getValue());
      } finally {
         STRUCTURE_QUERY_NANOS.addAndGet(System.nanoTime() - var1);
      }

      return var8;
   }

   private static synchronized MethodHandle resolveHeightMethod() throws ReflectiveOperationException {
      if (heightMethod == null) {
         Method var0 = findMethod("getHeightWorldGen", 7);
         heightMethod = MethodHandles.lookup()
            .unreflect(var0)
            .asType(MethodType.methodType(int.class, Object.class, Object.class, Object.class, int.class, int.class, String.class, String.class));
      }

      return heightMethod;
   }

   private static synchronized MethodHandle resolveStatusMethod() throws ReflectiveOperationException {
      if (statusMethod == null) {
         Method var0 = findMethod("testChunkStatus", 3);
         statusMethod = MethodHandles.lookup().unreflect(var0).asType(MethodType.methodType(boolean.class, Object.class, Object.class, String.class));
      }

      return statusMethod;
   }

   private static Method findMethod(String var0, int var1) throws ReflectiveOperationException {
      Class var2 = Class.forName("tannyjung.tanshugetrees_core.game.GameUtils$Space");

      for (Method var6 : var2.getDeclaredMethods()) {
         if (var6.getName().equals(var0) && var6.getParameterCount() == var1) {
            var6.setAccessible(true);
            return var6;
         }
      }

      throw new NoSuchMethodException(var2.getName() + "." + var0);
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

   private static DetailedDetectionRegionCache.RegionCache region(Object var0, String var1, int var2, int var3) {
      return regions.computeIfAbsent(
         new DetailedDetectionRegionCache.RegionKey(var0, var1, var2, var3), var0x -> new DetailedDetectionRegionCache.RegionCache()
      );
   }

   private static record Context(
      Object world, String dimension, DetailedDetectionRegionCache.RegionCache lockCache, Set<DetailedDetectionRegionCache.StatusKey> incompleteStatuses
   ) {
   }

   private static record HeightKey(long coordinate, String primaryType, String fallbackType) {
   }

   private static enum HeightKind {
      OCEAN_FLOOR_WORLD_GEN,
      WORLD_SURFACE_WORLD_GEN,
      OCEAN_FLOOR_FALLBACK,
      WORLD_SURFACE_FALLBACK;

      private static DetailedDetectionRegionCache.HeightKind of(String var0, String var1) {
         if ("OCEAN_FLOOR_WG".equals(var0) && "OCEAN_FLOOR_WG".equals(var1)) {
            return OCEAN_FLOOR_WORLD_GEN;
         } else if ("WORLD_SURFACE_WG".equals(var0) && "WORLD_SURFACE_WG".equals(var1)) {
            return WORLD_SURFACE_WORLD_GEN;
         } else if ("OCEAN_FLOOR".equals(var0) && "OCEAN_FLOOR_WG".equals(var1)) {
            return OCEAN_FLOOR_FALLBACK;
         } else {
            return "WORLD_SURFACE".equals(var0) && "WORLD_SURFACE_WG".equals(var1) ? WORLD_SURFACE_FALLBACK : null;
         }
      }
   }

   private static final class HeightTile {
      private static final int EMPTY = Integer.MIN_VALUE;
      private final int[] heights = new int[256];

      private HeightTile() {
         Arrays.fill(this.heights, Integer.MIN_VALUE);
      }

      private Integer get(int var1) {
         int var2 = this.heights[var1];
         return var2 == Integer.MIN_VALUE ? null : var2;
      }

      private void put(int var1, int var2) {
         this.heights[var1] = var2;
      }
   }

   private static final class RegionCache {
      private final Object lock = new Object();
      private final Map<Long, DetailedDetectionRegionCache.HeightTile> oceanFloorWorldGen = new ConcurrentHashMap<>();
      private final Map<Long, DetailedDetectionRegionCache.HeightTile> worldSurfaceWorldGen = new ConcurrentHashMap<>();
      private final Map<Long, DetailedDetectionRegionCache.HeightTile> oceanFloorFallback = new ConcurrentHashMap<>();
      private final Map<Long, DetailedDetectionRegionCache.HeightTile> worldSurfaceFallback = new ConcurrentHashMap<>();
      private final Map<DetailedDetectionRegionCache.HeightKey, Integer> otherHeights = new ConcurrentHashMap<>();
      private final Map<DetailedDetectionRegionCache.StatusKey, Boolean> statuses = new ConcurrentHashMap<>();
      private final Map<Long, Map> blockingStructures = new ConcurrentHashMap<>();

      private DetailedDetectionRegionCache.HeightTile heightTile(DetailedDetectionRegionCache.HeightKind var1, int var2, int var3) {
         Map var4 = switch (var1) {
            case OCEAN_FLOOR_WORLD_GEN -> this.oceanFloorWorldGen;
            case WORLD_SURFACE_WORLD_GEN -> this.worldSurfaceWorldGen;
            case OCEAN_FLOOR_FALLBACK -> this.oceanFloorFallback;
            case WORLD_SURFACE_FALLBACK -> this.worldSurfaceFallback;
         };
         return ((java.util.concurrent.ConcurrentHashMap<Long, DetailedDetectionRegionCache.HeightTile>)(Object)var4).computeIfAbsent(DetailedDetectionRegionCache.pack(var2, var3), var0 -> new DetailedDetectionRegionCache.HeightTile());
      }

      private int heightTileCount() {
         return this.oceanFloorWorldGen.size() + this.worldSurfaceWorldGen.size() + this.oceanFloorFallback.size() + this.worldSurfaceFallback.size();
      }
   }

   private static final class RegionKey {
      private final Object world;
      private final String dimension;
      private final int regionX;
      private final int regionZ;
      private final int hash;

      private RegionKey(Object var1, String var2, int var3, int var4) {
         this.world = var1;
         this.dimension = var2;
         this.regionX = var3;
         this.regionZ = var4;
         this.hash = ((System.identityHashCode(var1) * 31 + var2.hashCode()) * 31 + var3) * 31 + var4;
      }

      @Override
      public boolean equals(Object var1) {
         if (this == var1) {
            return true;
         } else {
            return !(var1 instanceof DetailedDetectionRegionCache.RegionKey var2)
               ? false
               : this.world == var2.world && this.regionX == var2.regionX && this.regionZ == var2.regionZ && this.dimension.equals(var2.dimension);
         }
      }

      @Override
      public int hashCode() {
         return this.hash;
      }
   }

   private static record StatusKey(int chunkX, int chunkZ, String status) {
   }
}
