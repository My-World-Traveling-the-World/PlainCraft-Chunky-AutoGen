/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import local.plaincraftchunkyautogen.ChunkyTaskDrain;
import local.plaincraftchunkyautogen.DetailedDetectionRegionCache;
import local.plaincraftchunkyautogen.DetailedDetectionStateIndex;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.HugeTreeDetectionPreparationCache;
import local.plaincraftchunkyautogen.HugeTreeDetectionSingleFlight;
import local.plaincraftchunkyautogen.TreePlacerRegionIndex;
import local.plaincraftchunkyautogen.TreeShapeBlueprintCache;
import local.plaincraftchunkyautogen.TrekStructureHeightCache;
import local.plaincraftchunkyautogen.VoxyNewChunkIngestTracker;

public final class TaskMemoryCleanup {
    private TaskMemoryCleanup() {
    }

    public static void releaseAfterTask() {
        TaskMemoryCleanup.run("DetailedDetection region cache", DetailedDetectionRegionCache::clearCaches);
        TaskMemoryCleanup.run("DetailedDetection state index", DetailedDetectionStateIndex::clear);
        TaskMemoryCleanup.run("TreePlacer region index", TreePlacerRegionIndex::clear);
        TaskMemoryCleanup.run("tree blueprint cache", TreeShapeBlueprintCache::clear);
        TaskMemoryCleanup.run("Huge Trees SingleFlight", HugeTreeDetectionSingleFlight::reset);
        TaskMemoryCleanup.run("Huge Trees preparation cache", HugeTreeDetectionPreparationCache::reset);
        TaskMemoryCleanup.run("Trek structure height cache", TrekStructureHeightCache::resetTelemetry);
        TaskMemoryCleanup.run("Voxy new-chunk markers", VoxyNewChunkIngestTracker::resetTelemetry);
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Task-scoped memory cleanup completed: trackedTasks=%d, callbacks=%d.%n", ChunkyTaskDrain.trackedTasks(), ChunkyTaskDrain.totalInFlight());
    }

    private static void run(String string, Runnable runnable) {
        try {
            runnable.run();
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to release " + string + ": " + String.valueOf(throwable));
        }
    }
}

