/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.ChunkStatusStageTelemetry;
import local.plaincraftchunkyautogen.DetailedDetectionRegionCache;
import local.plaincraftchunkyautogen.DetailedDetectionStateIndex;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.HugeTreeDetectionPreparationCache;
import local.plaincraftchunkyautogen.HugeTreeDetectionSingleFlight;
import local.plaincraftchunkyautogen.HugeTreeRegionCoordinator;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import local.plaincraftchunkyautogen.TreeBodyBudget;
import local.plaincraftchunkyautogen.TreePlacementIdempotency;
import local.plaincraftchunkyautogen.TreePlacerRegionIndex;
import local.plaincraftchunkyautogen.TreeShapeBlueprintCache;
import local.plaincraftchunkyautogen.TreeShapeDecodeCache;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;
import local.plaincraftchunkyautogen.VoxySaveBatchScheduler;

public final class TreePlacerTelemetry {
    private static final ThreadLocal<Long> START = new ThreadLocal();
    private static final ThreadLocal<Long> DETECTION = new ThreadLocal();
    private static final ThreadLocal<Long> PLACE = new ThreadLocal();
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
        TreePlacerTelemetry.record(START, START_CALLS, START_NANOS);
    }

    public static void beginDetection() {
        DETECTION.set(System.nanoTime());
    }

    public static void endDetection() {
        TreePlacerTelemetry.record(DETECTION, DETECTION_CALLS, DETECTION_NANOS);
    }

    public static void beginPlace() {
        PLACE.set(System.nanoTime());
    }

    public static void endPlace() {
        TreePlacerTelemetry.record(PLACE, PLACE_CALLS, PLACE_NANOS);
    }

    public static void onTaskEnd() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] TreePlacer telemetry: start=%d/%.1fms, detection=%d/%.1fms, place=%d/%.1fms, regionIndex=%d hits/%d misses/%.1fms/%d cached/%d evicted, detectionState=%d hits/%d misses/%.1fms/%d cached/%d records/%d prewarmed/%d evicted/%dKB, shapeDecode=%d hits/%d misses/%.1fms, surfaceHeight=%d hits/%d misses, chunkStatus=%d hits/%d misses, regionCaches=%d, blueprints=%d hits/%d misses, shardIndexes=%d hits/%d misses/%.1fms, records=%d raw/%d placed, idempotency=%d commits/%d skips/%d trees.%n", START_CALLS.get(), TreePlacerTelemetry.millis(START_NANOS.get()), DETECTION_CALLS.get(), TreePlacerTelemetry.millis(DETECTION_NANOS.get()), PLACE_CALLS.get(), TreePlacerTelemetry.millis(PLACE_NANOS.get()), TreePlacerRegionIndex.hits(), TreePlacerRegionIndex.misses(), TreePlacerTelemetry.millis(TreePlacerRegionIndex.loadNanos()), TreePlacerRegionIndex.cachedRegions(), TreePlacerRegionIndex.evictions(), DetailedDetectionStateIndex.hits(), DetailedDetectionStateIndex.misses(), TreePlacerTelemetry.millis(DetailedDetectionStateIndex.loadNanos()), DetailedDetectionStateIndex.cachedRegions(), DetailedDetectionStateIndex.loadedRecords(), DetailedDetectionStateIndex.prewarmedRegions(), DetailedDetectionStateIndex.evictions(), DetailedDetectionStateIndex.estimatedBytes() / 1024L, TreeShapeDecodeCache.hits(), TreeShapeDecodeCache.misses(), TreePlacerTelemetry.millis(TreeShapeDecodeCache.decodeNanos()), DetailedDetectionRegionCache.heightHits(), DetailedDetectionRegionCache.heightMisses(), DetailedDetectionRegionCache.statusHits(), DetailedDetectionRegionCache.statusMisses(), DetailedDetectionRegionCache.regionCount(), TreeShapeBlueprintCache.blueprintHits(), TreeShapeBlueprintCache.blueprintMisses(), TreeShapeBlueprintCache.indexHits(), TreeShapeBlueprintCache.indexMisses(), TreePlacerTelemetry.millis(TreeShapeBlueprintCache.buildNanos()), TreeShapeBlueprintCache.rawRecords(), TreeShapeBlueprintCache.shardRecords(), TreePlacementIdempotency.commits(), TreePlacementIdempotency.skips(), TreePlacementIdempotency.trees());
        long l = Math.max(0L, DETECTION_NANOS.get() - PLACE_NANOS.get());
        long l2 = Math.max(0L, START_NANOS.get() - DETECTION_NANOS.get());
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] TreePlacer exclusive stages: startOverhead=%.1fms, detectionWithoutPlace=%.1fms, place=%.1fms, heightQueries=%.1fms, directHeight=%d, originalFallback=%d, heightTiles=%d, statusQueries=%.1fms, structures=%d hits/%d misses/%.1fms, preparedRegions=%d.%n", TreePlacerTelemetry.millis(l2), TreePlacerTelemetry.millis(l), TreePlacerTelemetry.millis(PLACE_NANOS.get()), TreePlacerTelemetry.millis(DetailedDetectionRegionCache.heightQueryNanos()), DetailedDetectionRegionCache.directHeightQueries(), DetailedDetectionRegionCache.originalHeightFallbacks(), DetailedDetectionRegionCache.heightTiles(), TreePlacerTelemetry.millis(DetailedDetectionRegionCache.statusQueryNanos()), DetailedDetectionRegionCache.structureHits(), DetailedDetectionRegionCache.structureMisses(), TreePlacerTelemetry.millis(DetailedDetectionRegionCache.structureQueryNanos()), DetailedDetectionRegionCache.preparedRegions());
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Tree blueprint orientations: hits=%d, misses=%d, compile=%.1fms.%n", TreeShapeBlueprintCache.orientationHits(), TreeShapeBlueprintCache.orientationMisses(), TreePlacerTelemetry.millis(TreeShapeBlueprintCache.orientationNanos()));
        HugeTreeRegionCoordinator.logBarrierTelemetry();
        VoxyIngestBatchScheduler.logTelemetry();
        VoxySaveBatchScheduler.logTelemetry();
        PipelineTelemetry.log();
        ChunkStatusStageTelemetry.logTelemetry();
        HugeTreeDetectionSingleFlight.logTelemetry();
        HugeTreeDetectionPreparationCache.logTelemetry();
        // 0.7.37：地表规则优化器的遥测此前【从未被调用】（logTelemetry 定义了但没人接），
        // 于是真机日志里看不到它的任何统计，无法判断「139 层规则树」的开销到底花在哪。
        // 这里接上；同时新增 biome 缓存命中率一行，用于量化 0.7.37 的优化效果。
        SurfaceRuleCompileOptimizerTelemetry.logTelemetry();
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Tree body budget: acquisitions=%d, waits=%d/%.1fms, records=%d, maxWeight=%d, final=%d/%d.%n", TreeBodyBudget.acquisitions(), TreeBodyBudget.waits(), TreePlacerTelemetry.millis(TreeBodyBudget.waitNanos()), TreeBodyBudget.records(), TreeBodyBudget.maximumWeight(), TreeBodyBudget.activeWeight(), TreeBodyBudget.currentCapacity());
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Tree cache pressure: place=%dKB/%d high/%d evicted, detection=%dKB/%d high/%d evicted.%n", TreePlacerRegionIndex.estimatedBytes() / 1024L, TreePlacerRegionIndex.highWaterRegions(), TreePlacerRegionIndex.evictions(), DetailedDetectionStateIndex.estimatedBytes() / 1024L, DetailedDetectionStateIndex.highWaterRegions(), DetailedDetectionStateIndex.evictions());
        TreeShapeBlueprintCache.clear();
    }

    private static void record(ThreadLocal<Long> threadLocal, AtomicLong atomicLong, AtomicLong atomicLong2) {
        Long l = threadLocal.get();
        threadLocal.remove();
        if (l != null) {
            atomicLong.incrementAndGet();
            atomicLong2.addAndGet(System.nanoTime() - l);
        }
    }

    private static double millis(long l) {
        return (double)l / 1000000.0;
    }
}

