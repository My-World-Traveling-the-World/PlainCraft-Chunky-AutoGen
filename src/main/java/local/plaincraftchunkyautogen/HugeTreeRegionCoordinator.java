package local.plaincraftchunkyautogen;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import java.util.concurrent.locks.ReentrantLock;

public final class HugeTreeRegionCoordinator {
   private static final int MAX_CHUNKS_PER_BATCH = 16;
   private static final int CORRECTNESS_SCAN_SLICE_CANDIDATES = 64;
   private static final long CORRECTNESS_SCAN_SLICE_NANOS = 12000000L;
   private static final ConcurrentHashMap<String, HugeTreeRegionCoordinator.RegionState> REGIONS = new ConcurrentHashMap<>();
   private static final AtomicInteger ACTIVE_SCANS = new AtomicInteger();
   private static final AtomicBoolean CLEAR_TREE_PLACER_CACHE = new AtomicBoolean();
   private static final AtomicLong COMPLETED_BATCHES = new AtomicLong();
   private static final AtomicLong COMPLETED_CHUNKS = new AtomicLong();
   private static final AtomicLong COMPLETED_TREES = new AtomicLong();
   private static final AtomicLong BARRIER_OWNERS = new AtomicLong();
   private static final AtomicLong BARRIER_WAITS = new AtomicLong();
   private static final AtomicLong BARRIER_FAST_PATHS = new AtomicLong();
   private static final AtomicLong BARRIER_FLUSHES = new AtomicLong();
   private static final AtomicLong BARRIER_FAILURES = new AtomicLong();
   private static final AtomicLong CORRECTNESS_SCAN_SLICES = new AtomicLong();
   private static final AtomicLong CORRECTNESS_SCAN_YIELD_NANOS = new AtomicLong();
   private static volatile long lastBatchLogNanos;
   private static volatile long lastGatewayForegroundLogNanos;
   private static volatile HugeTreeRegionCoordinator.Reflection reflection;
   private static volatile HugeTreeRegionCoordinator.GatewayForegroundProbe gatewayForegroundProbe;

   private HugeTreeRegionCoordinator() {
   }

   public static boolean scan(Object var0, String var1, Object var2) {
      try {
         HugeTreeRegionCoordinator.Reflection var3 = reflection();
         var3.globalLockTest.invoke(null);
         Map var22 = (Map)var3.getConfig.invoke(null, "world_gen");
         var3.logConfig.invoke(null, var22);
         HugeTreeBiomeIndex.observeConfig(var22);
         HugeTreeConfigValueCache.observe(var22);
         HugeTreeCachePrewarmer.observe(var22);
         if (var22.isEmpty()) {
            return true;
         } else {
            int var5 = var3.chunkX.getInt(var2);
            int var6 = var3.chunkZ.getInt(var2);
            if (gatewayForegroundPausesScan(var1, var5, var6)) {
               logGatewayForegroundDeferral(var1, var5, var6);
            }

            String var7 = var3.worldPath();
            if (HugeTreeCacheLifecycle.observe(var7, var22) && ACTIVE_SCANS.get() == 0) {
               REGIONS.clear();
            }

            HugeTreeRegionPrewarmer.observe(var7, var1, var5, var6);
            LinkedHashMap var8 = new LinkedHashMap();
            int[] var9 = new int[]{4, -4};

            for (int var13 : var9) {
               for (int var17 : var9) {
                  int var18 = var5 + var13;
                  int var19 = var6 + var17;
                  HugeTreeRegionCoordinator.RegionState var20 = regionState(var7, var1, var18, var19);
                  var8.putIfAbsent(var20, var3.chunkConstructor.newInstance(var18, var19));
               }
            }

            for (Entry var24 : (Iterable<Entry>)(Object)var8.entrySet()) {
               scanIncrementalRegion(var3, (HugeTreeRegionCoordinator.RegionState)var24.getKey(), var0, var24.getValue(), var22);
            }

            return true;
         }
      } catch (Throwable var21) {
         Throwable var4 = var21 instanceof InvocationTargetException && var21.getCause() != null ? var21.getCause() : var21;
         System.err.println("[PlainCraft Chunky AutoGen] Huge Trees lazy scan fell back to the original region scan: " + var4);
         return false;
      }
   }

   private static void scanCompleteRegion(
      HugeTreeRegionCoordinator.Reflection var0, HugeTreeRegionCoordinator.RegionState var1, Object var2, Object var3, Map<String, Map<String, String>> var4
   ) throws Exception {
      HugeTreeRegionPrewarmer.recordUse(var1.worldRoot.toString(), var1.dimension, var1.regionX, var1.regionZ);
      RegionStateBarrier.Ticket var5 = var1.barrier.acquire();
      if (!var5.owner()) {
         if (var5.completion().isDone()) {
            BARRIER_FAST_PATHS.incrementAndGet();
         } else {
            BARRIER_WAITS.incrementAndGet();
         }

         var5.await();
      } else {
         BARRIER_OWNERS.incrementAndGet();

         try {
            var1.lock.lockInterruptibly();
         } catch (InterruptedException var18) {
            var1.barrier.failed(var18);
            BARRIER_FAILURES.incrementAndGet();
            throw var18;
         }

         try {
            if (!Files.isRegularFile(var1.fullRegionMarker())) {
               HugeTreeRegionTuner.acquire();
               ACTIVE_SCANS.incrementAndGet();
               HugeTreeThreadContext.reset();
               HugeTreeSpatialIndex.begin();
               HugeTreeWriteBatch.begin();
               boolean var6 = false;

               try {
                  runPreparedRegion(var0, var1, var2, var4);
                  int var23 = Math.max(0, HugeTreeThreadContext.getInt(0));
                  var1.barrier.ready();
                  HugeTreeWriteBatch.commit();
                  HugeTreeSpatialIndex.commit();
                  var1.setTreeCount(var23);
                  var6 = true;
                  var1.barrier.flushed();
                  BARRIER_FLUSHES.incrementAndGet();
                  recordBatch(1024, var23);
                  DiagnosticLog.infof(
                     "[PlainCraft Chunky AutoGen] Huge Trees correctness scan completed: %s %d,%d, scheduled=%d.%n",
                     var1.dimension,
                     var1.regionX,
                     var1.regionZ,
                     var23
                  );
                  return;
               } finally {
                  if (!var6) {
                     HugeTreeWriteBatch.abort();
                     HugeTreeSpatialIndex.abort();
                  }

                  HugeTreeThreadContext.remove();
                  if (ACTIVE_SCANS.decrementAndGet() == 0) {
                     clearTreePlacerCache(var0);
                  }

                  HugeTreeRegionTuner.release();
               }
            }

            var1.barrier.existingMarker();
            BARRIER_FLUSHES.incrementAndGet();
         } catch (Throwable var20) {
            var1.barrier.failed(var20);
            BARRIER_FAILURES.incrementAndGet();
            if (var20 instanceof Exception var22) {
               throw var22;
            }

            if (var20 instanceof Error var7) {
               throw var7;
            }

            throw new RuntimeException(var20);
         } finally {
            var1.lock.unlock();
         }
      }
   }

   private static void scanIncrementalRegion(
      HugeTreeRegionCoordinator.Reflection var0, HugeTreeRegionCoordinator.RegionState var1, Object var2, Object var3, Map<String, Map<String, String>> var4
   ) throws Exception {
      int var5 = var0.chunkX.getInt(var3);
      int var6 = var0.chunkZ.getInt(var3);
      if (var1.request(var2, var5, var6) != null) {
         drainRegion(var0, var1, var4);
      }
   }

   private static void runPreparedRegion(
      HugeTreeRegionCoordinator.Reflection var0, HugeTreeRegionCoordinator.RegionState var1, Object var2, Map<String, Map<String, String>> var3
   ) throws Exception {
      var0.resetScanDiagnostics.invoke(null);
      HugeTreeWriteBatch.write(var1.fullRegionMarker().toString(), Collections.emptyList(), false);
      long var4 = var0.worldSeed(var2);
      int var6 = var0.regionScanPercent.getInt(null);
      int var7 = Math.max(0, var0.maxTreeLocationsPerRegion.getInt(null));
      boolean[] var8 = DeterministicRegionScanPlanner.prepare(var4, var1.regionX, var1.regionZ, var6, var0::sampleSeed);
      int var9 = 0;
      int var10 = 0;
      int var11 = 0;
      long var12 = 0L;
      long var14 = System.nanoTime();

      for (int var16 = 0; var16 < var8.length; var16++) {
         if (var8[var16]) {
            if (var7 > 0 && HugeTreeThreadContext.getInt(0) >= var7) {
               HugeTreeThreadContext.limitedByRegionCap(true);
               break;
            }

            int var17 = DeterministicRegionScanPlanner.chunkX(var1.regionX, var16);
            int var18 = DeterministicRegionScanPlanner.chunkZ(var1.regionZ, var16);
            Object var19 = var0.chunkConstructor.newInstance(var17, var18);
            var0.getData.invoke(null, var2, var1.dimension, var19, var3);
            var9++;
            var10++;
            long var20 = System.nanoTime();
            if (AdaptiveChunkController.postTaskStabilizationActive() && (var10 >= 64 || var20 - var14 >= 12000000L)) {
               long var22 = postTaskScanYieldNanos();
               LockSupport.parkNanos(var22);
               var12 += var22;
               var11++;
               var10 = 0;
               var14 = System.nanoTime();
            }
         }
      }

      CORRECTNESS_SCAN_SLICES.addAndGet((long)var11);
      CORRECTNESS_SCAN_YIELD_NANOS.addAndGet(var12);
      flushPlacementCaches(var0, var1.worldRoot, var1.dimension);
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Huge Trees deterministic filter: %s %d,%d, selected=%d, committed=%d, slices=%d, yielded=%.1fms, numericCache=%d/%d.%n",
         var1.dimension,
         var1.regionX,
         var1.regionZ,
         countSelected(var8),
         var9,
         var11,
         (double)var12 / 1000000.0,
         HugeTreeConfigValueCache.doubleCount(),
         HugeTreeConfigValueCache.integerCount()
      );
   }

   private static long postTaskScanYieldNanos() {
      double var0 = SystemPressureMonitor.cpuLoad();
      if (var0 >= 0.9) {
         return 6000000L;
      } else {
         return var0 >= 0.8 ? 4000000L : 2000000L;
      }
   }

   private static int countSelected(boolean[] var0) {
      int var1 = 0;

      for (boolean var5 : var0) {
         if (var5) {
            var1++;
         }
      }

      return var1;
   }

   private static boolean gatewayForegroundPausesScan(String var0, int var1, int var2) {
      HugeTreeRegionCoordinator.GatewayForegroundProbe var3 = gatewayForegroundProbe;
      if (var3 == null) {
         synchronized (HugeTreeRegionCoordinator.class) {
            var3 = gatewayForegroundProbe;
            if (var3 == null) {
               var3 = HugeTreeRegionCoordinator.GatewayForegroundProbe.resolve();
               gatewayForegroundProbe = var3;
            }
         }
      }

      return var3.pausesScan(var0, var1, var2);
   }

   private static void logGatewayForegroundDeferral(String var0, int var1, int var2) {
      long var3 = System.nanoTime();
      if (var3 - lastGatewayForegroundLogNanos >= 5000000000L) {
         synchronized (HugeTreeRegionCoordinator.class) {
            if (var3 - lastGatewayForegroundLogNanos >= 5000000000L) {
               lastGatewayForegroundLogNanos = var3;
               DiagnosticLog.infof(
                  "[PlainCraft Chunky AutoGen] Huge Trees gateway foreground uses incremental target scan: %s %d,%d; full-region scan remains deferred.%n",
                  var0,
                  var1,
                  var2
               );
            }
         }
      }
   }

   public static void deferTreePlacerCacheClear() {
      CLEAR_TREE_PLACER_CACHE.set(true);
   }

   private static HugeTreeRegionCoordinator.RegionState regionState(String var0, String var1, int var2, int var3) {
      int var4 = var2 >> 5;
      int var5 = var3 >> 5;
      return regionStateForRegion(Path.of(var0), var1, var4, var5);
   }

   private static HugeTreeRegionCoordinator.RegionState regionStateForRegion(Path var0, String var1, int var2, int var3) {
      String var4 = var0 + "|" + var1 + "|" + var2 + "," + var3;
      return REGIONS.computeIfAbsent(var4, var4x -> new HugeTreeRegionCoordinator.RegionState(var0, var1, var2, var3));
   }

   private static void drainRegion(HugeTreeRegionCoordinator.Reflection var0, HugeTreeRegionCoordinator.RegionState var1, Map<String, Map<String, String>> var2) throws Exception {
      int var3 = var1.pendingCount();
      if (var3 < 8) {
         double var4 = SystemPressureMonitor.hugeTreeDiskLatencyMillis();
         long var6 = var4 >= 30.0 ? 1000000L : (var4 >= 15.0 ? 3000000L : 8000000L);
         long var8 = System.nanoTime() + var6;

         while (var1.pendingCount() < 8) {
            long var10 = var8 - System.nanoTime();
            if (var10 <= 0L) {
               break;
            }

            LockSupport.parkNanos(Math.min(var10, 1000000L));
         }
      }

      var1.lock.lockInterruptibly();

      try {
         List var20 = var1.takeBatch();
         if (var20.isEmpty()) {
            return;
         }

         Path var5 = var1.fullRegionMarker();
         if (!Files.isRegularFile(var5)) {
            HugeTreeRegionTuner.acquire();
            ACTIVE_SCANS.incrementAndGet();
            HugeTreeThreadContext.reset();
            HugeTreeSpatialIndex.begin();
            HugeTreeWriteBatch.begin();
            boolean var21 = false;

            try {
               var0.resetScanDiagnostics.invoke(null);
               int var7 = var1.treeCount();
               HugeTreeThreadContext.setInt(0, var7);

               for (HugeTreeRegionCoordinator.Request var9 : (Iterable<HugeTreeRegionCoordinator.Request>)(Object)var20) {
                  if (!var1.isScanned(var9.chunkX, var9.chunkZ)) {
                     Object var25 = var0.chunkConstructor.newInstance(var9.chunkX, var9.chunkZ);
                     var0.getData.invoke(null, var9.levelAccessor, var1.dimension, var25, var2);
                  }
               }

               flushPlacementCaches(var0, var1.worldRoot, var1.dimension);
               boolean var23 = var1.shouldFlushIndex(var20.size());
               if (var23) {
                  HugeTreeWriteBatch.write(var1.scanIndex().toString(), var1.bitmapValues(var20), false);
               }

               int var24 = Math.max(var7, HugeTreeThreadContext.getInt(0));
               HugeTreeWriteBatch.commit();
               HugeTreeSpatialIndex.commit();
               var1.setTreeCount(var24);
               var1.complete(var20, null, true, var23);
               var21 = true;
               recordBatch(var20.size(), Math.max(0, var24 - var7));
               return;
            } finally {
               if (!var21) {
                  HugeTreeWriteBatch.abort();
                  HugeTreeSpatialIndex.abort();
                  var1.complete(var20, new IllegalStateException("Huge Trees lazy batch failed"), false, false);
               }

               HugeTreeThreadContext.remove();
               if (ACTIVE_SCANS.decrementAndGet() == 0) {
                  clearTreePlacerCache(var0);
               }

               HugeTreeRegionTuner.release();
            }
         }

         var1.complete(var20, null, false, false);
      } finally {
         var1.lock.unlock();
      }
   }

   public static void flushScanIndexes() {
      for (HugeTreeRegionCoordinator.RegionState var1 : REGIONS.values()) {
         var1.flushIndex();
      }
   }

   public static void preloadRegion(Path var0, String var1, int var2, int var3) {
      regionStateForRegion(var0, var1, var2, var3).preload();
   }

   public static void resetBarrierTelemetry() {
      BARRIER_OWNERS.set(0L);
      BARRIER_WAITS.set(0L);
      BARRIER_FAST_PATHS.set(0L);
      BARRIER_FLUSHES.set(0L);
      BARRIER_FAILURES.set(0L);
      CORRECTNESS_SCAN_SLICES.set(0L);
      CORRECTNESS_SCAN_YIELD_NANOS.set(0L);
      HugeTreeRegionPrewarmer.resetTelemetry();
      DeterministicRegionScanPlanner.resetTelemetry();
   }

   public static void logBarrierTelemetry() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Huge Trees region pipeline: owners=%d, waits=%d, fastPaths=%d, flushed=%d, failures=%d, scanSlices=%d/%.1fms yield, prewarm=%d scheduled/%d unique completed/%.1fms, deterministic=%d plans/%d candidates/%d selected/%.1fms.%n",
         BARRIER_OWNERS.get(),
         BARRIER_WAITS.get(),
         BARRIER_FAST_PATHS.get(),
         BARRIER_FLUSHES.get(),
         BARRIER_FAILURES.get(),
         CORRECTNESS_SCAN_SLICES.get(),
         (double)CORRECTNESS_SCAN_YIELD_NANOS.get() / 1000000.0,
         HugeTreeRegionPrewarmer.scheduled(),
         HugeTreeRegionPrewarmer.uniqueCompletedRegions(),
         (double)HugeTreeRegionPrewarmer.prewarmNanos() / 1000000.0,
         DeterministicRegionScanPlanner.plans(),
         DeterministicRegionScanPlanner.candidates(),
         DeterministicRegionScanPlanner.selected(),
         (double)DeterministicRegionScanPlanner.planNanos() / 1000000.0
      );
   }

   private static void recordBatch(int var0, int var1) {
      long var2 = COMPLETED_BATCHES.incrementAndGet();
      long var4 = COMPLETED_CHUNKS.addAndGet((long)var0);
      long var6 = COMPLETED_TREES.addAndGet((long)var1);
      long var8 = System.nanoTime();
      if (var8 - lastBatchLogNanos >= 5000000000L) {
         synchronized (HugeTreeRegionCoordinator.class) {
            if (var8 - lastBatchLogNanos >= 5000000000L) {
               lastBatchLogNanos = var8;
               DiagnosticLog.infof(
                  "[PlainCraft Chunky AutoGen] Huge Trees lazy totals: batches=%d, chunks=%d, trees=%d, averageBatch=%.2f.%n",
                  var2,
                  var4,
                  var6,
                  var2 == 0L ? 0.0 : (double)var4 / (double)var2
               );
            }
         }
      }
   }

   private static void flushPlacementCaches(HugeTreeRegionCoordinator.Reflection var0, Path var1, String var2) throws Exception {
      for (Entry var4 : HugeTreeThreadContext.treeLocations().entrySet()) {
         int var5 = var0.chunkX.getInt(var4.getKey());
         int var6 = var0.chunkZ.getInt(var4.getKey());
         ArrayList var7 = new ArrayList(((Map)var4.getValue()).size() * 3);

         for (Entry var9 : (Iterable<Entry>)(Object)((Map)var4.getValue()).entrySet()) {
            var7.add("s" + (String)var9.getValue());
            var7.add("i" + var0.blockX.invoke(var9.getKey()));
            var7.add("i" + var0.blockZ.invoke(var9.getKey()));
         }

         Path var13 = var1.resolve("world_gen").resolve("tree_locations").resolve(var2).resolve((var5 >> 5) + "," + (var6 >> 5) + ".bin");
         HugeTreeWriteBatch.write(var13.toString(), var7, true);
      }

      for (Entry var11 : HugeTreeThreadContext.places().entrySet()) {
         Path var12 = var1.resolve("world_gen").resolve("place").resolve(var2).resolve((String)var11.getKey() + ".bin");
         HugeTreeWriteBatch.write(var12.toString(), (List<String>)var11.getValue(), true);
      }

      HugeTreeThreadContext.treeLocations().clear();
      HugeTreeThreadContext.places().clear();
      HugeTreeThreadContext.otherRegions().clear();
      HugeTreeThreadContext.biomes().clear();
      deferTreePlacerCacheClear();
   }

   private static void clearTreePlacerCache(HugeTreeRegionCoordinator.Reflection var0) {
      if (CLEAR_TREE_PLACER_CACHE.compareAndSet(true, false)) {
         try {
            var0.clearTreePlacerData.invoke(null);
         } catch (ReflectiveOperationException var2) {
            System.err.println("[PlainCraft Chunky AutoGen] Could not invalidate Huge Trees placement cache: " + var2);
         }
      }
   }

   private static HugeTreeRegionCoordinator.Reflection reflection() throws ReflectiveOperationException {
      HugeTreeRegionCoordinator.Reflection var0 = reflection;
      if (var0 != null) {
         return var0;
      } else {
         synchronized (HugeTreeRegionCoordinator.class) {
            var0 = reflection;
            if (var0 == null) {
               var0 = new HugeTreeRegionCoordinator.Reflection();
               reflection = var0;
            }

            return var0;
         }
      }
   }

   private static long chunkKey(int var0, int var1) {
      return (long)var0 << 32 ^ (long)var1 & 4294967295L;
   }

   private static Method findMethod(Class<?> var0, String var1, int var2) throws NoSuchMethodException {
      for (Method var6 : var0.getDeclaredMethods()) {
         if (var6.getName().equals(var1) && var6.getParameterCount() == var2) {
            var6.setAccessible(true);
            return var6;
         }
      }

      throw new NoSuchMethodException(var0.getName() + "." + var1);
   }

   private static final class GatewayForegroundProbe {
      private static final HugeTreeRegionCoordinator.GatewayForegroundProbe UNAVAILABLE = new HugeTreeRegionCoordinator.GatewayForegroundProbe(null);
      private final Method method;

      private GatewayForegroundProbe(Method var1) {
         this.method = var1;
      }

      private static HugeTreeRegionCoordinator.GatewayForegroundProbe resolve() {
         try {
            Class var0 = Class.forName(
               "local.plaincraft.immersivegatewaysstability.GatewayPrewarmManager", false, HugeTreeRegionCoordinator.class.getClassLoader()
            );
            return new HugeTreeRegionCoordinator.GatewayForegroundProbe(var0.getMethod("shouldPauseHugeTreeScan", String.class, int.class, int.class));
         } catch (NoSuchMethodException | LinkageError | RuntimeException | ClassNotFoundException var1) {
            return UNAVAILABLE;
         }
      }

      private boolean pausesScan(String var1, int var2, int var3) {
         if (this.method == null) {
            return false;
         } else {
            try {
               return Boolean.TRUE.equals(this.method.invoke(null, var1, var2, var3));
            } catch (LinkageError | RuntimeException | ReflectiveOperationException var5) {
               return false;
            }
         }
      }
   }

   private static final class Reflection {
      private final Constructor<?> chunkConstructor;
      private final Field chunkX;
      private final Field chunkZ;
      private final Method blockX;
      private final Method blockZ;
      private final Method getConfig;
      private final Method logConfig;
      private final Method run;
      private final Method getData;
      private final Method resetScanDiagnostics;
      private final Method globalLockTest;
      private final Method clearTreePlacerData;
      private final Field worldPath;
      private final Method randomCreate;
      private final Method randomNextDouble;
      private final Method levelServer;
      private final Method serverSession;
      private final Method sessionSeed;
      private final Field regionScanPercent;
      private final Field maxTreeLocationsPerRegion;

      private Reflection() throws ReflectiveOperationException {
         Class var1 = Class.forName("tannyjung.tanshugetrees_handcode.systems.world_gen.TreeLocation");
         Class var2 = Class.forName("net.minecraft.class_1923");
         Class var3 = Class.forName("net.minecraft.class_2338");
         Class var4 = Class.forName("tannyjung.tanshugetrees_core.outside.ConfigDynamic");
         Class var5 = Class.forName("tannyjung.tanshugetrees_core.Core$GlobalLocking");
         Class var6 = Class.forName("tannyjung.tanshugetrees_core.Core");
         Class var7 = Class.forName("tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer$Data");
         Class var8 = Class.forName("net.minecraft.class_5819");
         Class var9 = Class.forName("net.minecraft.class_1936");
         Class var10 = Class.forName("tannyjung.tanshugetrees_handcode.Handcode$Config");
         this.chunkConstructor = var2.getDeclaredConstructor(int.class, int.class);
         this.chunkConstructor.setAccessible(true);
         this.chunkX = var2.getDeclaredField("field_9181");
         this.chunkZ = var2.getDeclaredField("field_9180");
         this.chunkX.setAccessible(true);
         this.chunkZ.setAccessible(true);
         this.blockX = var3.getMethod("method_10263");
         this.blockZ = var3.getMethod("method_10260");
         this.blockX.setAccessible(true);
         this.blockZ.setAccessible(true);
         this.getConfig = var4.getDeclaredMethod("getData", String.class);
         this.getConfig.setAccessible(true);
         this.logConfig = HugeTreeRegionCoordinator.findMethod(var1, "logWorldGenConfig", 1);
         this.run = HugeTreeRegionCoordinator.findMethod(var1, "run", 4);
         this.getData = HugeTreeRegionCoordinator.findMethod(var1, "getData", 4);
         this.resetScanDiagnostics = HugeTreeRegionCoordinator.findMethod(var1, "resetScanDiagnostics", 0);
         this.globalLockTest = var5.getDeclaredMethod("test");
         this.globalLockTest.setAccessible(true);
         this.clearTreePlacerData = var7.getDeclaredMethod("clear");
         this.clearTreePlacerData.setAccessible(true);
         this.worldPath = var6.getDeclaredField("path_world_mod");
         this.worldPath.setAccessible(true);
         this.randomCreate = var8.getDeclaredMethod("method_43049", long.class);
         this.randomCreate.setAccessible(true);
         this.randomNextDouble = var8.getMethod("method_43058");
         this.randomNextDouble.setAccessible(true);
         this.levelServer = HugeTreeRegionCoordinator.findMethod(var9, "method_8503", 0);
         this.serverSession = HugeTreeRegionCoordinator.findMethod(this.levelServer.getReturnType(), "method_30002", 0);
         this.sessionSeed = HugeTreeRegionCoordinator.findMethod(this.serverSession.getReturnType(), "method_8412", 0);
         this.regionScanPercent = var10.getDeclaredField("region_scan_percent");
         this.regionScanPercent.setAccessible(true);
         this.maxTreeLocationsPerRegion = var10.getDeclaredField("max_tree_locations_per_region");
         this.maxTreeLocationsPerRegion.setAccessible(true);
      }

      private String worldPath() throws IllegalAccessException {
         return String.valueOf(this.worldPath.get(null));
      }

      private long worldSeed(Object var1) throws ReflectiveOperationException {
         Object var2 = this.levelServer.invoke(var1);
         Object var3 = this.serverSession.invoke(var2);
         return ((Number)this.sessionSeed.invoke(var3)).longValue();
      }

      private double sampleSeed(long var1) {
         try {
            Object var3 = this.randomCreate.invoke(null, var1);
            return ((Number)this.randomNextDouble.invoke(var3)).doubleValue();
         } catch (ReflectiveOperationException var4) {
            throw new IllegalStateException(var4);
         }
      }
   }

   private static final class RegionState {
      private final Path worldRoot;
      private final String dimension;
      private final int regionX;
      private final int regionZ;
      private final ReentrantLock lock = new ReentrantLock();
      private final RegionStateBarrier barrier = new RegionStateBarrier();
      private final ConcurrentHashMap<Long, HugeTreeRegionCoordinator.Request> pending = new ConcurrentHashMap<>();
      private final Set<Long> scanned = ConcurrentHashMap.newKeySet();
      private final byte[] scanBitmap = new byte[128];
      private volatile boolean scanIndexLoaded;
      private volatile int treeCount = -1;
      private int dirtyScans;

      private RegionState(Path var1, String var2, int var3, int var4) {
         this.worldRoot = var1;
         this.dimension = var2;
         this.regionX = var3;
         this.regionZ = var4;
      }

      private void preload() {
         this.loadScanIndex();
         this.treeCount();
         if (Files.isRegularFile(this.fullRegionMarker())) {
            this.barrier.existingMarker();
         }
      }

      private HugeTreeRegionCoordinator.Request request(Object var1, int var2, int var3) {
         this.loadScanIndex();
         long var4 = HugeTreeRegionCoordinator.chunkKey(var2, var3);
         return !this.scanned.contains(var4) && !Files.isRegularFile(this.fullRegionMarker())
            ? this.pending.computeIfAbsent(var4, var3x -> new HugeTreeRegionCoordinator.Request(var1, var2, var3))
            : null;
      }

      private List<HugeTreeRegionCoordinator.Request> takeBatch() {
         if (this.pending.isEmpty()) {
            return Collections.emptyList();
         } else {
            ArrayList var1 = new ArrayList(16);

            for (HugeTreeRegionCoordinator.Request var3 : this.pending.values()) {
               if (!var3.completion.isDone()) {
                  var1.add(var3);
                  if (var1.size() >= 16) {
                     break;
                  }
               }
            }

            return var1;
         }
      }

      private int pendingCount() {
         return this.pending.size();
      }

      private void complete(List<HugeTreeRegionCoordinator.Request> var1, Throwable var2, boolean var3, boolean var4) {
         for (HugeTreeRegionCoordinator.Request var6 : var1) {
            long var7 = HugeTreeRegionCoordinator.chunkKey(var6.chunkX, var6.chunkZ);
            if (var3) {
               this.scanned.add(var7);
               markBitmap(this.scanBitmap, var6.chunkX, var6.chunkZ);
               this.dirtyScans++;
            }

            this.pending.remove(var7, var6);
            if (var2 == null) {
               var6.completion.complete(null);
            } else {
               var6.completion.completeExceptionally(var2);
            }
         }

         if (var4) {
            this.dirtyScans = 0;
         }
      }

      private boolean isScanned(int var1, int var2) {
         return this.scanned.contains(HugeTreeRegionCoordinator.chunkKey(var1, var2));
      }

      private synchronized void loadScanIndex() {
         if (!this.scanIndexLoaded) {
            Path var1 = this.scanIndex();
            if (Files.isRegularFile(var1)) {
               try {
                  byte[] var2 = Files.readAllBytes(var1);
                  if (var2.length == this.scanBitmap.length) {
                     System.arraycopy(var2, 0, this.scanBitmap, 0, this.scanBitmap.length);

                     for (int var3 = 0; var3 < 32; var3++) {
                        for (int var4 = 0; var4 < 32; var4++) {
                           int var5 = this.regionX * 32 + var4;
                           int var6 = this.regionZ * 32 + var3;
                           if (bitmapContains(this.scanBitmap, var5, var6)) {
                              this.scanned.add(HugeTreeRegionCoordinator.chunkKey(var5, var6));
                           }
                        }
                     }
                  } else {
                     ByteBuffer var8 = ByteBuffer.wrap(var2).order(ByteOrder.BIG_ENDIAN);

                     while (var8.remaining() >= 8) {
                        int var9 = var8.getInt();
                        int var10 = var8.getInt();
                        this.scanned.add(HugeTreeRegionCoordinator.chunkKey(var9, var10));
                        markBitmap(this.scanBitmap, var9, var10);
                     }

                     this.dirtyScans = 64;
                  }
               } catch (Exception var7) {
                  System.err.println("[PlainCraft Chunky AutoGen] Failed to read Huge Trees chunk scan index " + var1 + ": " + var7);
               }
            }

            this.scanIndexLoaded = true;
         }
      }

      private boolean shouldFlushIndex(int var1) {
         int var2 = AdaptiveChunkController.hasActiveTasks() ? 64 : 8;
         return this.dirtyScans + var1 >= var2;
      }

      private List<String> bitmapValues(List<HugeTreeRegionCoordinator.Request> var1) {
         byte[] var2 = (byte[])this.scanBitmap.clone();

         for (HugeTreeRegionCoordinator.Request var4 : var1) {
            markBitmap(var2, var4.chunkX, var4.chunkZ);
         }

         return bitmapValues(var2);
      }

      private void flushIndex() {
         this.lock.lock();

         try {
            if (this.dirtyScans == 0) {
               return;
            }

            HugeTreeWriteBatch.begin();

            try {
               HugeTreeWriteBatch.write(this.scanIndex().toString(), bitmapValues(this.scanBitmap), false);
               HugeTreeWriteBatch.commit();
               this.dirtyScans = 0;
            } catch (Throwable var5) {
               HugeTreeWriteBatch.abort();
               throw var5;
            }
         } finally {
            this.lock.unlock();
         }
      }

      private int treeCount() {
         int var1 = this.treeCount;
         if (var1 >= 0) {
            return var1;
         } else {
            synchronized (this) {
               if (this.treeCount < 0) {
                  Path var3 = this.worldRoot
                     .resolve("world_gen")
                     .resolve("tree_locations")
                     .resolve(this.dimension)
                     .resolve(this.regionX + "," + this.regionZ + ".bin");

                  try {
                     this.treeCount = Files.isRegularFile(var3) ? (int)(Files.size(var3) / 10L) : 0;
                  } catch (Exception var6) {
                     this.treeCount = 0;
                  }
               }

               return this.treeCount;
            }
         }
      }

      private void setTreeCount(int var1) {
         this.treeCount = Math.max(0, var1);
      }

      private Path fullRegionMarker() {
         return this.worldRoot.resolve("world_gen").resolve("regions").resolve(this.dimension).resolve(this.regionX + "," + this.regionZ + ".bin");
      }

      private Path scanIndex() {
         return this.worldRoot.resolve("world_gen").resolve("chunk_scans").resolve(this.dimension).resolve(this.regionX + "," + this.regionZ + ".bin");
      }

      private static List<String> bitmapValues(byte[] var0) {
         ArrayList var1 = new ArrayList(var0.length);

         for (byte var5 : var0) {
            var1.add("b" + var5);
         }

         return var1;
      }

      private static boolean bitmapContains(byte[] var0, int var1, int var2) {
         int var3 = var1 & 31 | (var2 & 31) << 5;
         return (var0[var3 >>> 3] & 1 << (var3 & 7)) != 0;
      }

      private static void markBitmap(byte[] var0, int var1, int var2) {
         int var3 = var1 & 31 | (var2 & 31) << 5;
         var0[var3 >>> 3] = (byte)(var0[var3 >>> 3] | 1 << (var3 & 7));
      }
   }

   private static final class Request {
      private final Object levelAccessor;
      private final int chunkX;
      private final int chunkZ;
      private final CompletableFuture<Void> completion = new CompletableFuture<>();

      private Request(Object var1, int var2, int var3) {
         this.levelAccessor = var1;
         this.chunkX = var2;
         this.chunkZ = var3;
      }
   }
}
