package local.plaincraftchunkyautogen;

public final class TaskMemoryCleanup {
   private TaskMemoryCleanup() {}

   /** Approximate retained payloads only. Submitted sections belong to Voxy's accounting. */
   static long estimatedCacheBytes() {
      return TreeShapeBlueprintCache.estimatedBytes()
            + DetailedDetectionRegionCache.heightTiles() * 1024L
            + DetailedDetectionStateIndex.estimatedBytes()
            + TreePlacerRegionIndex.estimatedBytes()
            + TreePlacementIdempotency.trees() * 256L
            + HugeTreeDetectionPreparationCache.preparationEntries() * 160L
            + TrekStructureHeightCache.cachedEntries() * 64L
            + ChunkyGeneratedIndex.size() * 88L
            + VoxyNewChunkIngestTracker.pendingMarkers() * 64L;
   }

   /** Only derived data may be dropped while the task is paused. Keep pending writes and detection locks. */
   static void releaseColdCaches() {
      long before = estimatedCacheBytes();
      long slices = TreeShapeBlueprintCache.estimatedBytes();
      long tiles = DetailedDetectionRegionCache.heightTiles();
      trimDerivedData();
      DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Heap pressure trim: estimatedCacheMiB=%.2f->%.2f, treeShardMiB=%.2f, heightTiles=%d.%n",
            before / 1048576.0, estimatedCacheBytes() / 1048576.0, slices / 1048576.0, tiles);
   }

   private static void trimDerivedData() {
      TreeShapeBlueprintCache.clear();
      DetailedDetectionRegionCache.clearCaches();
      TrekStructureHeightCache.clearCaches();
   }

   /** Called only when the last concurrent generation task finishes. */
   public static void releaseAfterTask() {
      trimDerivedData();
      VoxyNewChunkIngestTracker.resetTelemetry();
   }

   static void releaseWorld() {
      releaseAfterTask();
      TreePlacementIdempotency.reset();
      HugeTreeDetectionSingleFlight.reset();
      HugeTreeDetectionPreparationCache.reset();
      TreePlacerRegionIndex.clear();
      DetailedDetectionStateIndex.clear();
      ChunkyGeneratedIndex.releaseWorld();
   }
}
