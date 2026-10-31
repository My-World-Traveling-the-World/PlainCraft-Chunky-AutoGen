package local.plaincraftchunkyautogen;

public final class TaskMemoryCleanup {
   private TaskMemoryCleanup() {
   }

   public static void releaseAfterTask() {
      run("DetailedDetection region cache", DetailedDetectionRegionCache::clearCaches);
      run("DetailedDetection state index", DetailedDetectionStateIndex::clear);
      run("TreePlacer region index", TreePlacerRegionIndex::clear);
      run("tree blueprint cache", TreeShapeBlueprintCache::clear);
      run("Huge Trees SingleFlight", HugeTreeDetectionSingleFlight::reset);
      run("Huge Trees preparation cache", HugeTreeDetectionPreparationCache::reset);
      run("Trek structure height cache", TrekStructureHeightCache::resetTelemetry);
      run("Voxy new-chunk markers", VoxyNewChunkIngestTracker::resetTelemetry);
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Task-scoped memory cleanup completed: trackedTasks=%d, callbacks=%d.%n",
         ChunkyTaskDrain.trackedTasks(),
         ChunkyTaskDrain.totalInFlight()
      );
   }

   private static void run(String var0, Runnable var1) {
      try {
         var1.run();
      } catch (Throwable var3) {
         System.err.println("[PlainCraft Chunky AutoGen] Failed to release " + var0 + ": " + var3);
      }
   }
}
