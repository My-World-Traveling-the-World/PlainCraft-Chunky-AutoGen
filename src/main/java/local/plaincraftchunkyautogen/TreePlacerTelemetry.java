package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicLong;

public final class TreePlacerTelemetry {
   private static final ThreadLocal<Long> START = new ThreadLocal<>();
   private static final ThreadLocal<Long> DETECTION = new ThreadLocal<>();
   private static final ThreadLocal<Long> PLACE = new ThreadLocal<>();
   private static final AtomicLong START_CALLS = new AtomicLong();
   private static final AtomicLong START_NANOS = new AtomicLong();
   private static final AtomicLong DETECTION_CALLS = new AtomicLong();
   private static final AtomicLong DETECTION_NANOS = new AtomicLong();
   private static final AtomicLong PLACE_CALLS = new AtomicLong();
   private static final AtomicLong PLACE_NANOS = new AtomicLong();

   private TreePlacerTelemetry() {
   }

   public static void onTaskStart() {
      START_CALLS.set(0L);
      START_NANOS.set(0L);
      DETECTION_CALLS.set(0L);
      DETECTION_NANOS.set(0L);
      PLACE_CALLS.set(0L);
      PLACE_NANOS.set(0L);
      TreePlacerRegionIndex.resetTelemetry();
      TreeShapeDecodeCache.resetTelemetry();
      DetailedDetectionRegionCache.resetTelemetryAndCaches();
      DetailedDetectionStateIndex.resetTelemetry();
      TreeShapeBlueprintCache.resetTelemetry();
      TreePlacementIdempotency.reset();
      HugeTreeRegionCoordinator.resetBarrierTelemetry();
      TreeBodyBudget.resetTelemetry();
      VoxyIngestBatchScheduler.resetTelemetry();
      VoxySaveBatchScheduler.resetTelemetry();
      PipelineTelemetry.reset();
      ChunkStatusStageTelemetry.reset();
      HugeTreeDetectionSingleFlight.reset();
      HugeTreeDetectionPreparationCache.reset();
   }

   public static void beginStart() {
      START.set(System.nanoTime());
   }

   public static void endStart() {
      record(START, START_CALLS, START_NANOS);
   }

   public static void beginDetection() {
      DETECTION.set(System.nanoTime());
   }

   public static void endDetection() {
      record(DETECTION, DETECTION_CALLS, DETECTION_NANOS);
   }

   public static void beginPlace() {
      PLACE.set(System.nanoTime());
   }

   public static void endPlace() {
      record(PLACE, PLACE_CALLS, PLACE_NANOS);
   }

   public static void onTaskEnd() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] TreePlacer telemetry: start=%d/%.1fms, detection=%d/%.1fms, place=%d/%.1fms, regionIndex=%d hits/%d misses/%.1fms/%d cached/%d evicted, detectionState=%d hits/%d misses/%.1fms/%d cached/%d records/%d prewarmed/%d evicted/%dKB, shapeDecode=%d hits/%d misses/%.1fms, surfaceHeight=%d hits/%d misses, chunkStatus=%d hits/%d misses, regionCaches=%d, blueprints=%d hits/%d misses, shardIndexes=%d hits/%d misses/%.1fms, records=%d raw/%d placed, idempotency=%d commits/%d skips/%d trees.%n",
         START_CALLS.get(),
         millis(START_NANOS.get()),
         DETECTION_CALLS.get(),
         millis(DETECTION_NANOS.get()),
         PLACE_CALLS.get(),
         millis(PLACE_NANOS.get()),
         TreePlacerRegionIndex.hits(),
         TreePlacerRegionIndex.misses(),
         millis(TreePlacerRegionIndex.loadNanos()),
         TreePlacerRegionIndex.cachedRegions(),
         TreePlacerRegionIndex.evictions(),
         DetailedDetectionStateIndex.hits(),
         DetailedDetectionStateIndex.misses(),
         millis(DetailedDetectionStateIndex.loadNanos()),
         DetailedDetectionStateIndex.cachedRegions(),
         DetailedDetectionStateIndex.loadedRecords(),
         DetailedDetectionStateIndex.prewarmedRegions(),
         DetailedDetectionStateIndex.evictions(),
         DetailedDetectionStateIndex.estimatedBytes() / 1024L,
         TreeShapeDecodeCache.hits(),
         TreeShapeDecodeCache.misses(),
         millis(TreeShapeDecodeCache.decodeNanos()),
         DetailedDetectionRegionCache.heightHits(),
         DetailedDetectionRegionCache.heightMisses(),
         DetailedDetectionRegionCache.statusHits(),
         DetailedDetectionRegionCache.statusMisses(),
         DetailedDetectionRegionCache.regionCount(),
         TreeShapeBlueprintCache.blueprintHits(),
         TreeShapeBlueprintCache.blueprintMisses(),
         TreeShapeBlueprintCache.indexHits(),
         TreeShapeBlueprintCache.indexMisses(),
         millis(TreeShapeBlueprintCache.buildNanos()),
         TreeShapeBlueprintCache.rawRecords(),
         TreeShapeBlueprintCache.shardRecords(),
         TreePlacementIdempotency.commits(),
         TreePlacementIdempotency.skips(),
         TreePlacementIdempotency.trees()
      );
      long var0 = Math.max(0L, DETECTION_NANOS.get() - PLACE_NANOS.get());
      long var2 = Math.max(0L, START_NANOS.get() - DETECTION_NANOS.get());
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] TreePlacer exclusive stages: startOverhead=%.1fms, detectionWithoutPlace=%.1fms, place=%.1fms, heightQueries=%.1fms, directHeight=%d, originalFallback=%d, heightTiles=%d, statusQueries=%.1fms, structures=%d hits/%d misses/%.1fms, preparedRegions=%d.%n",
         millis(var2),
         millis(var0),
         millis(PLACE_NANOS.get()),
         millis(DetailedDetectionRegionCache.heightQueryNanos()),
         DetailedDetectionRegionCache.directHeightQueries(),
         DetailedDetectionRegionCache.originalHeightFallbacks(),
         DetailedDetectionRegionCache.heightTiles(),
         millis(DetailedDetectionRegionCache.statusQueryNanos()),
         DetailedDetectionRegionCache.structureHits(),
         DetailedDetectionRegionCache.structureMisses(),
         millis(DetailedDetectionRegionCache.structureQueryNanos()),
         DetailedDetectionRegionCache.preparedRegions()
      );
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Tree blueprint orientations: hits=%d, misses=%d, compile=%.1fms.%n",
         TreeShapeBlueprintCache.orientationHits(),
         TreeShapeBlueprintCache.orientationMisses(),
         millis(TreeShapeBlueprintCache.orientationNanos())
      );
      HugeTreeRegionCoordinator.logBarrierTelemetry();
      VoxyIngestBatchScheduler.logTelemetry();
      VoxySaveBatchScheduler.logTelemetry();
      PipelineTelemetry.log();
      ChunkStatusStageTelemetry.logTelemetry();
      HugeTreeDetectionSingleFlight.logTelemetry();
      HugeTreeDetectionPreparationCache.logTelemetry();
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Tree body budget: acquisitions=%d, waits=%d/%.1fms, records=%d, maxWeight=%d, final=%d/%d.%n",
         TreeBodyBudget.acquisitions(),
         TreeBodyBudget.waits(),
         millis(TreeBodyBudget.waitNanos()),
         TreeBodyBudget.records(),
         TreeBodyBudget.maximumWeight(),
         TreeBodyBudget.activeWeight(),
         TreeBodyBudget.currentCapacity()
      );
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Tree cache pressure: place=%dKB/%d high/%d evicted, detection=%dKB/%d high/%d evicted.%n",
         TreePlacerRegionIndex.estimatedBytes() / 1024L,
         TreePlacerRegionIndex.highWaterRegions(),
         TreePlacerRegionIndex.evictions(),
         DetailedDetectionStateIndex.estimatedBytes() / 1024L,
         DetailedDetectionStateIndex.highWaterRegions(),
         DetailedDetectionStateIndex.evictions()
      );
      TreeShapeBlueprintCache.clear();
   }

   private static void record(ThreadLocal<Long> var0, AtomicLong var1, AtomicLong var2) {
      Long var3 = (Long)var0.get();
      var0.remove();
      if (var3 != null) {
         var1.incrementAndGet();
         var2.addAndGet(System.nanoTime() - var3);
      }
   }

   private static double millis(long var0) {
      return (double)var0 / 1000000.0;
   }
}
