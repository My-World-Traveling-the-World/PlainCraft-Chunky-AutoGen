/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.PipelinePhaseController;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;

public final class DynamicPipelineWindow {
    private static final long STARTUP_RESEED_COMPLETIONS = 64L;
    private static final long OPENCL_CONGESTION_MIN_COMPLETIONS = 32L;
    private static final double OPENCL_CONGESTION_MAX_AVAILABLE_RATIO = 0.08;
    private static final double OPENCL_CONGESTION_LATENCY_RATIO = 1.45;
    private static final double OPENCL_CONGESTION_MIN_DELTA_NANOS = 4.0E7;
    private static final double VOXY_ACTUAL_HIGH_RATIO = 1.0;
    private static final double VOXY_PREDICTED_TRIGGER_RATIO = 0.82;
    private static final double VOXY_PREDICTED_RESET_RATIO = 0.7;
    private static final double VOXY_RECOVERY_ACTUAL_RATIO = 0.55;
    private static final double VOXY_RECOVERY_PREDICTED_RATIO = 0.65;
    private static final long VOXY_PREDICTED_SUSTAIN_NANOS = 750000000L;
    private static final long VOXY_REARM_STABLE_NANOS = 1500000000L;
    private static final AtomicLong CHUNK_COMPLETIONS = new AtomicLong();
    private static final AtomicLong OPENCL_COMPLETIONS = new AtomicLong();
    private static final AtomicLong CHUNK_INCREASES = new AtomicLong();
    private static final AtomicLong CHUNK_DECREASES = new AtomicLong();
    private static final AtomicLong CONGESTION_CHECKS = new AtomicLong();
    private static final AtomicLong LATENCY_SIGNALS = new AtomicLong();
    private static final AtomicLong THROUGHPUT_SIGNALS = new AtomicLong();
    private static final AtomicLong OVERSIZED_SIGNALS = new AtomicLong();
    private static final AtomicLong OPENCL_CONGESTION_SIGNALS = new AtomicLong();
    private static final AtomicLong CONFIRMED_CONGESTION_SIGNALS = new AtomicLong();
    private static final AtomicLong VOXY_SAFETY_DECREASES = new AtomicLong();
    private static final AtomicLong VOXY_ACTUAL_DECREASES = new AtomicLong();
    private static final AtomicLong VOXY_PREDICTED_DECREASES = new AtomicLong();
    private static final AtomicLong VOXY_PREDICTED_SUSTAINED_SIGNALS = new AtomicLong();
    private static final AtomicLong VOXY_SAFETY_REARMS = new AtomicLong();
    private static final AtomicLong PIPELINE_CONGESTION_DECREASES = new AtomicLong();
    private static volatile double chunkLatencyNanos;
    private static volatile double chunkLatencyFloorNanos;
    private static volatile double completionRatePerSecond;
    private static volatile double completionRatePeak;
    private static volatile double openClDispatchNanos;
    private static volatile double openClCompletionNanos;
    private static volatile double openClCompletionFloorNanos;
    private static volatile double openClCompletionBaselineNanos;
    private static volatile double openClAvailableRatio;
    private static volatile double smoothedVoxyPressure;
    private static volatile double voxyActualPressure;
    private static volatile double voxyPredictedPressure;
    private static volatile long voxyPredictedPressureSinceNanos;
    private static volatile long voxyRecoverySinceNanos;
    private static volatile boolean voxyPredictionSustained;
    private static volatile boolean voxySafetyArmed;
    private static volatile long rateWindowStartNanos;
    private static volatile int rateWindowCompletions;
    private static volatile long lastChunkIncreaseNanos;
    private static volatile long lastChunkDecreaseNanos;
    private static volatile long chunkCapUntilNanos;
    private static volatile long lastOpenClIncreaseNanos;
    private static volatile long lastOpenClDecreaseNanos;
    private static volatile int chunkWindow;
    private static volatile int openClWindow;
    private static volatile int littleWindow;
    private static volatile int chunkAnomalyScore;
    private static volatile int observedOpenClMaximum;
    private static volatile int startupReleaseWindow;
    private static volatile int startupReleaseMaximum;
    private static volatile int startupReseeds;
    private static volatile boolean startupReseedPending;

    private DynamicPipelineWindow() {
    }

    public static synchronized void reset(int n, int n2) {
        long l;
        CHUNK_COMPLETIONS.set(0L);
        OPENCL_COMPLETIONS.set(0L);
        CHUNK_INCREASES.set(0L);
        CHUNK_DECREASES.set(0L);
        CONGESTION_CHECKS.set(0L);
        LATENCY_SIGNALS.set(0L);
        THROUGHPUT_SIGNALS.set(0L);
        OVERSIZED_SIGNALS.set(0L);
        OPENCL_CONGESTION_SIGNALS.set(0L);
        CONFIRMED_CONGESTION_SIGNALS.set(0L);
        VOXY_SAFETY_DECREASES.set(0L);
        VOXY_ACTUAL_DECREASES.set(0L);
        VOXY_PREDICTED_DECREASES.set(0L);
        VOXY_PREDICTED_SUSTAINED_SIGNALS.set(0L);
        VOXY_SAFETY_REARMS.set(0L);
        PIPELINE_CONGESTION_DECREASES.set(0L);
        chunkLatencyNanos = 0.0;
        chunkLatencyFloorNanos = 0.0;
        completionRatePerSecond = 0.0;
        completionRatePeak = 0.0;
        openClDispatchNanos = 0.0;
        openClCompletionNanos = 0.0;
        openClCompletionFloorNanos = 0.0;
        openClCompletionBaselineNanos = 0.0;
        openClAvailableRatio = 1.0;
        smoothedVoxyPressure = 0.0;
        voxyActualPressure = 0.0;
        voxyPredictedPressure = 0.0;
        voxyPredictedPressureSinceNanos = 0L;
        voxyRecoverySinceNanos = 0L;
        voxyPredictionSustained = false;
        voxySafetyArmed = true;
        rateWindowStartNanos = l = System.nanoTime();
        rateWindowCompletions = 0;
        lastChunkIncreaseNanos = l;
        lastChunkDecreaseNanos = l;
        chunkCapUntilNanos = 0L;
        lastOpenClIncreaseNanos = l;
        lastOpenClDecreaseNanos = l;
        chunkWindow = Math.max(1, n);
        openClWindow = Math.max(1, n2);
        littleWindow = chunkWindow;
        chunkAnomalyScore = 0;
        observedOpenClMaximum = Math.max(1, n2);
        startupReleaseWindow = 0;
        startupReleaseMaximum = chunkWindow;
        startupReseeds = 0;
        startupReseedPending = false;
    }

    public static synchronized void onChunkCompleted(long l) {
        if (l <= 0L) {
            return;
        }
        long l2 = System.nanoTime();
        chunkLatencyNanos = DynamicPipelineWindow.ewma(chunkLatencyNanos, l, 0.12);
        chunkLatencyFloorNanos = DynamicPipelineWindow.slowFloor(chunkLatencyFloorNanos, chunkLatencyNanos);
        ++rateWindowCompletions;
        long l3 = l2 - rateWindowStartNanos;
        if (l3 >= 1000000000L) {
            double d = (double)rateWindowCompletions * 1.0E9 / (double)l3;
            completionRatePerSecond = DynamicPipelineWindow.ewma(completionRatePerSecond, d, 0.3);
            completionRatePeak = DynamicPipelineWindow.slowPeak(completionRatePeak, completionRatePerSecond);
            rateWindowStartNanos = l2;
            rateWindowCompletions = 0;
        }
        CHUNK_COMPLETIONS.incrementAndGet();
        DynamicPipelineWindow.updateLittleWindow();
    }

    public static synchronized int recommendChunkWindow(int n, int n2, int n3, boolean bl, boolean bl2, boolean bl3, PipelinePhaseController.Phase phase) {
        long l;
        boolean bl4;
        int n4 = Math.max(1, n2);
        int n5 = Math.max(n4, n3);
        if (chunkWindow < n4 || chunkWindow > n5) {
            chunkWindow = DynamicPipelineWindow.clamp(n, n4, n5);
        }
        long l2 = System.nanoTime();
        voxyActualPressure = Math.max(VoxyChunkyBackpressure.actualPressureRatio(), VoxySaveBackpressure.actualPressureRatio());
        voxyPredictedPressure = Math.max(VoxyChunkyBackpressure.predictedPressureRatio(), VoxySaveBackpressure.predictedPressureRatio());
        smoothedVoxyPressure = DynamicPipelineWindow.ewma(smoothedVoxyPressure, Math.max(voxyActualPressure, voxyPredictedPressure), 0.1);
        DynamicPipelineWindow.updateVoxySafetyGate(l2);
        long l3 = CHUNK_COMPLETIONS.get();
        boolean bl5 = l3 >= 64L && chunkLatencyFloorNanos > 0.0 && chunkLatencyNanos >= chunkLatencyFloorNanos * 1.38;
        boolean bl6 = l3 >= 256L && completionRatePeak > 0.0 && completionRatePerSecond < completionRatePeak * 0.72;
        boolean bl7 = littleWindow + 2 < chunkWindow;
        boolean bl8 = DynamicPipelineWindow.openClCongestedForTest(OPENCL_COMPLETIONS.get(), openClAvailableRatio, openClCompletionNanos, openClCompletionBaselineNanos);
        if (l3 >= 256L) {
            CONGESTION_CHECKS.incrementAndGet();
            if (bl5) {
                LATENCY_SIGNALS.incrementAndGet();
            }
            if (bl6) {
                THROUGHPUT_SIGNALS.incrementAndGet();
            }
            if (bl7) {
                OVERSIZED_SIGNALS.incrementAndGet();
            }
            if (bl8) {
                OPENCL_CONGESTION_SIGNALS.incrementAndGet();
            }
        }
        if (bl4 = DynamicPipelineWindow.shouldCongestionDecreaseForTest(bl5, bl6, bl7, bl8)) {
            CONFIRMED_CONGESTION_SIGNALS.incrementAndGet();
            chunkAnomalyScore = Math.min(4, chunkAnomalyScore + 1);
        } else {
            chunkAnomalyScore = Math.max(0, chunkAnomalyScore - 1);
        }
        boolean bl9 = voxyActualPressure >= 1.0;
        boolean bl10 = voxySafetyArmed;
        boolean bl11 = voxySafetyArmed && (bl9 || voxyPredictionSustained);
        boolean bl12 = chunkAnomalyScore >= 2;
        boolean bl13 = DynamicPipelineWindow.shouldDeferredStartupReseedForTest(startupReseedPending, l3, bl, bl2, bl3, smoothedVoxyPressure, phase);
        long l4 = l = bl11 ? 1000000000L : 2000000000L;
        if ((bl11 || bl12) && l2 - lastChunkDecreaseNanos >= l) {
            int n6 = chunkWindow;
            chunkWindow = DynamicPipelineWindow.stabilizedReductionForTest(chunkWindow, littleWindow, n4, bl11);
            lastChunkDecreaseNanos = l2;
            lastChunkIncreaseNanos = l2;
            chunkCapUntilNanos = l2 + (bl11 ? 2000000000L : 1500000000L);
            chunkAnomalyScore = 0;
            CHUNK_DECREASES.incrementAndGet();
            if (bl11) {
                VOXY_SAFETY_DECREASES.incrementAndGet();
                if (bl9) {
                    VOXY_ACTUAL_DECREASES.incrementAndGet();
                } else {
                    VOXY_PREDICTED_DECREASES.incrementAndGet();
                }
                voxySafetyArmed = false;
                voxyPredictedPressureSinceNanos = 0L;
                voxyRecoverySinceNanos = 0L;
                voxyPredictionSustained = false;
            } else {
                PIPELINE_CONGESTION_DECREASES.incrementAndGet();
            }
            Object[] objectArray = new Object[15];
            objectArray[0] = bl11 ? (bl9 ? "voxy-actual" : "voxy-predicted") : "pipeline";
            objectArray[1] = n6;
            objectArray[2] = chunkWindow;
            objectArray[3] = littleWindow;
            objectArray[4] = chunkLatencyNanos / 1000000.0;
            objectArray[5] = chunkLatencyFloorNanos / 1000000.0;
            objectArray[6] = completionRatePerSecond;
            objectArray[7] = completionRatePeak;
            objectArray[8] = openClAvailableRatio;
            objectArray[9] = openClCompletionNanos / 1000000.0;
            objectArray[10] = openClCompletionBaselineNanos / 1000000.0;
            objectArray[11] = voxyActualPressure;
            objectArray[12] = voxyPredictedPressure;
            objectArray[13] = bl11 && !bl9;
            objectArray[14] = bl10;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Dynamic chunk decrease: reason=%s, window=%d->%d, little=%d, latency=%.1f/%.1fms, rate=%.2f/%.2f, openclAvailable=%.2f, openclComplete=%.1f/%.1fms, voxyActual=%.2f, voxyPredicted=%.2f, sustained=%s, armedBefore=%s.%n", objectArray);
        } else if (bl13) {
            int n7 = chunkWindow;
            int n8 = DynamicPipelineWindow.deferredStartupReleaseTargetForTest(n7, littleWindow, n5);
            startupReseedPending = false;
            if (n8 > n7) {
                chunkWindow = n8;
                startupReleaseWindow = n8;
                ++startupReseeds;
                lastChunkIncreaseNanos = l2;
                chunkCapUntilNanos = 0L;
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Deferred startup reseed: completions=%d, little=%d, window=%d->%d, phase=%s, voxy=%.2f.%n", new Object[]{l3, littleWindow, n7, n8, phase, smoothedVoxyPressure});
            }
        } else if (l2 >= chunkCapUntilNanos && !bl2 && bl3 && smoothedVoxyPressure < 0.55 && phase != PipelinePhaseController.Phase.VOXY_SAVE && l2 - lastChunkIncreaseNanos >= 400000000L) {
            int n9;
            int n10 = n9 = littleWindow > 0 ? Math.min(n5, littleWindow + 2) : n5;
            if (chunkWindow < n9) {
                ++chunkWindow;
                lastChunkIncreaseNanos = l2;
                CHUNK_INCREASES.incrementAndGet();
            }
        }
        return DynamicPipelineWindow.clamp(chunkWindow, n4, n5);
    }

    public static synchronized int releaseStartupRamp(int n, int n2) {
        int n3;
        int n4 = Math.max(1, n2);
        chunkWindow = n3 = DynamicPipelineWindow.startupReleaseTargetForTest(n, littleWindow, n4);
        startupReleaseWindow = n3;
        startupReleaseMaximum = n4;
        startupReseedPending = n3 < n4;
        lastChunkIncreaseNanos = System.nanoTime();
        return n3;
    }

    public static synchronized void observeOpenClPermits(int n, int n2) {
        int n3;
        observedOpenClMaximum = n3 = Math.max(1, n2);
        double d = Math.max(0.0, Math.min(1.0, (double)Math.max(0, n) / (double)n3));
        openClAvailableRatio = DynamicPipelineWindow.ewma(openClAvailableRatio, d, 0.16);
    }

    public static synchronized void onOpenClDispatched(long l) {
        openClDispatchNanos = DynamicPipelineWindow.ewma(openClDispatchNanos, l, 0.12);
    }

    public static synchronized void onOpenClCompleted(long l) {
        if (l <= 0L) {
            return;
        }
        openClCompletionNanos = DynamicPipelineWindow.ewma(openClCompletionNanos, l, 0.12);
        openClCompletionFloorNanos = DynamicPipelineWindow.slowFloor(openClCompletionFloorNanos, openClCompletionNanos);
        openClCompletionBaselineNanos = DynamicPipelineWindow.updateOpenClBaselineForTest(openClCompletionBaselineNanos, openClCompletionNanos, OPENCL_COMPLETIONS.get());
        OPENCL_COMPLETIONS.incrementAndGet();
    }

    public static synchronized int recommendOpenClWindow(int n, int n2, int n3, boolean bl, boolean bl2, boolean bl3) {
        int n4 = Math.max(1, n2);
        int n5 = Math.max(n4, n3);
        if (openClWindow < n4 || openClWindow > n5) {
            openClWindow = DynamicPipelineWindow.clamp(n, n4, n5);
        }
        long l = System.nanoTime();
        boolean bl4 = DynamicPipelineWindow.openClCongestedForTest(OPENCL_COMPLETIONS.get(), openClAvailableRatio, openClCompletionNanos, openClCompletionBaselineNanos);
        if ((bl || bl4) && l - lastOpenClDecreaseNanos >= 300000000L) {
            openClWindow = Math.max(n4, Math.min(openClWindow - 2, (int)Math.floor((double)openClWindow * 0.75)));
            lastOpenClDecreaseNanos = l;
            lastOpenClIncreaseNanos = l;
        } else if (!bl2 && bl3 && smoothedVoxyPressure < 0.6 && openClAvailableRatio >= 0.12 && l - lastOpenClIncreaseNanos >= 800000000L) {
            openClWindow = Math.min(n5, openClWindow + 1);
            lastOpenClIncreaseNanos = l;
        }
        return DynamicPipelineWindow.clamp(openClWindow, n4, n5);
    }

    public static double smoothedVoxyPressure() {
        return smoothedVoxyPressure;
    }

    public static boolean chunkCapActive() {
        return System.nanoTime() < chunkCapUntilNanos;
    }

    public static void logTelemetry() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Dynamic pipeline window: chunks=%d, latency=%.1fms, rate=%.2f/%.2f peak, little=%d, startup=%d/%d, reseeds=%d, pending=%s, aimd=%d, changes=%d up/%d down (%d voxy=%d actual/%d predicted, %d pipeline), cap=%s, voxy=%.2f actual/%.2f predicted/%s sustained/%d sustainedSignals/%s armed/%d rearms, voxyEwma=%.2f, congestion=%d/%d, signals=%d latency/%d throughput/%d oversized/%d opencl, opencl=%d, dispatch=%.1fms, complete=%.1f/%.1fms, available=%.2f, gpuWindow=%d/%d.%n", CHUNK_COMPLETIONS.get(), chunkLatencyNanos / 1000000.0, completionRatePerSecond, completionRatePeak, littleWindow, startupReleaseWindow, startupReleaseMaximum, startupReseeds, startupReseedPending, chunkWindow, CHUNK_INCREASES.get(), CHUNK_DECREASES.get(), VOXY_SAFETY_DECREASES.get(), VOXY_ACTUAL_DECREASES.get(), VOXY_PREDICTED_DECREASES.get(), PIPELINE_CONGESTION_DECREASES.get(), DynamicPipelineWindow.chunkCapActive(), voxyActualPressure, voxyPredictedPressure, voxyPredictionSustained, VOXY_PREDICTED_SUSTAINED_SIGNALS.get(), voxySafetyArmed, VOXY_SAFETY_REARMS.get(), smoothedVoxyPressure, CONFIRMED_CONGESTION_SIGNALS.get(), CONGESTION_CHECKS.get(), LATENCY_SIGNALS.get(), THROUGHPUT_SIGNALS.get(), OVERSIZED_SIGNALS.get(), OPENCL_CONGESTION_SIGNALS.get(), OPENCL_COMPLETIONS.get(), openClDispatchNanos / 1000000.0, openClCompletionNanos / 1000000.0, openClCompletionBaselineNanos / 1000000.0, openClAvailableRatio, openClWindow, observedOpenClMaximum);
    }

    private static void updateVoxySafetyGate(long l) {
        boolean bl;
        boolean bl2;
        boolean bl3 = bl2 = voxyPredictedPressure >= 0.82 && voxyActualPressure < 1.0;
        if (bl2) {
            if (voxyPredictedPressureSinceNanos == 0L) {
                voxyPredictedPressureSinceNanos = l;
            }
        } else if (voxyPredictedPressure <= 0.7 || voxyActualPressure >= 1.0) {
            voxyPredictedPressureSinceNanos = 0L;
        }
        if (voxyPredictionSustained = DynamicPipelineWindow.predictedSafetySustainedForTest(voxySafetyArmed, voxyActualPressure, voxyPredictedPressure, voxyPredictedPressureSinceNanos, l)) {
            VOXY_PREDICTED_SUSTAINED_SIGNALS.incrementAndGet();
        }
        if (voxySafetyArmed) {
            voxyRecoverySinceNanos = 0L;
            return;
        }
        boolean bl4 = bl = voxyActualPressure <= 0.55 && voxyPredictedPressure <= 0.65;
        if (!bl) {
            voxyRecoverySinceNanos = 0L;
            return;
        }
        if (voxyRecoverySinceNanos == 0L) {
            voxyRecoverySinceNanos = l;
            return;
        }
        if (DynamicPipelineWindow.recoveryStableForTest(voxyActualPressure, voxyPredictedPressure, voxyRecoverySinceNanos, l)) {
            voxySafetyArmed = true;
            voxyRecoverySinceNanos = 0L;
            VOXY_SAFETY_REARMS.incrementAndGet();
        }
    }

    static int littleWindowForTest(double d, double d2, double d3, int n, int n2) {
        if (d <= 0.0 || d2 <= 0.0) {
            return n;
        }
        return DynamicPipelineWindow.clamp((int)Math.ceil(d * d2 * d3), n, n2);
    }

    static int stabilizedReductionForTest(int n, int n2, int n3, boolean bl) {
        int n4 = (int)Math.floor((double)n * (bl ? 0.72 : 0.82));
        int n5 = Math.min(n - 2, n4);
        int n6 = bl ? n3 : Math.max(n3, n2 - 2);
        return Math.max(n6, n5);
    }

    static boolean shouldCongestionDecreaseForTest(boolean bl, boolean bl2, boolean bl3, boolean bl4) {
        return bl && bl2 && bl3 && bl4;
    }

    static boolean predictedSafetySustainedForTest(boolean bl, double d, double d2, long l, long l2) {
        return bl && d < 1.0 && d2 >= 0.82 && l > 0L && l2 - l >= 750000000L;
    }

    static boolean recoveryStableForTest(double d, double d2, long l, long l2) {
        return d <= 0.55 && d2 <= 0.65 && l > 0L && l2 - l >= 1500000000L;
    }

    static boolean openClCongestedForTest(long l, double d, double d2, double d3) {
        return l >= 32L && d <= 0.08 && d3 > 0.0 && d2 >= d3 * 1.45 && d2 - d3 >= 4.0E7;
    }

    static double updateOpenClBaselineForTest(double d, double d2, long l) {
        if (d2 <= 0.0) {
            return d;
        }
        if (d <= 0.0) {
            return d2;
        }
        double d3 = l < 16L ? 0.25 : (d2 <= d * 1.15 ? 0.08 : 0.01);
        return d + d3 * (d2 - d);
    }

    static int startupReleaseTargetForTest(int n, int n2, int n3) {
        int n4 = Math.max(1, n3);
        int n5 = DynamicPipelineWindow.clamp(n, 1, n4);
        return DynamicPipelineWindow.clamp(Math.max(n5, n2), 1, n4);
    }

    static int deferredStartupReleaseTargetForTest(int n, int n2, int n3) {
        int n4 = Math.max(1, n3);
        int n5 = DynamicPipelineWindow.clamp(n, 1, n4);
        int n6 = Math.min(n4, Math.max(24, n2));
        return Math.max(n5, n6);
    }

    static boolean shouldDeferredStartupReseedForTest(boolean bl, long l, boolean bl2, boolean bl3, boolean bl4, double d, PipelinePhaseController.Phase phase) {
        return bl && l >= 64L && !bl2 && !bl3 && bl4 && d < 0.55 && phase != PipelinePhaseController.Phase.HUGE_TREE && phase != PipelinePhaseController.Phase.VOXY_INGEST && phase != PipelinePhaseController.Phase.VOXY_SAVE;
    }

    private static void updateLittleWindow() {
        if (completionRatePerSecond <= 0.0 || chunkLatencyNanos <= 0.0) {
            return;
        }
        double d = chunkLatencyNanos / 1.0E9;
        littleWindow = DynamicPipelineWindow.littleWindowForTest(completionRatePerSecond, d, 1.12, 1, 64);
    }

    private static double slowFloor(double d, double d2) {
        if (d2 <= 0.0) {
            return d;
        }
        if (d == 0.0 || d2 < d) {
            return d2;
        }
        return d + 0.005 * (d2 - d);
    }

    private static double slowPeak(double d, double d2) {
        if (d2 <= 0.0) {
            return d;
        }
        if (d == 0.0 || d2 > d) {
            return d2;
        }
        return d + 0.01 * (d2 - d);
    }

    private static double ewma(double d, double d2, double d3) {
        if (d2 < 0.0) {
            return d;
        }
        return d == 0.0 ? d2 : d + d3 * (d2 - d);
    }

    private static int clamp(int n, int n2, int n3) {
        return Math.max(n2, Math.min(n3, n));
    }

    static {
        openClAvailableRatio = 1.0;
    }
}

