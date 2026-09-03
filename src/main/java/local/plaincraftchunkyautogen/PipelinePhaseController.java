/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.DynamicPipelineWindow;
import local.plaincraftchunkyautogen.HugeTreeRegionTuner;
import local.plaincraftchunkyautogen.TreeBodyBudget;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;

public final class PipelinePhaseController {
    private static volatile Phase lastPhase = Phase.BALANCED;
    private static volatile long lastLogNanos;

    private PipelinePhaseController() {
    }

    public static Phase currentPhase() {
        double d = VoxySaveBackpressure.pressureRatio();
        double d2 = PipelinePhaseController.ingestPressure();
        Phase phase = d >= 1.0 || d > d2 * 1.25 && d >= 0.65 ? Phase.VOXY_SAVE : (d2 >= 1.0 || d2 >= 0.65 ? Phase.VOXY_INGEST : (HugeTreeRegionTuner.activeCount() > 0 || TreeBodyBudget.shouldYield() ? Phase.HUGE_TREE : (AdaptiveChunkController.openClActive() ? Phase.OPENCL : Phase.BALANCED)));
        PipelinePhaseController.logPhase(phase, d2, d);
        return phase;
    }

    public static int limitWorkingCount(int n, int n2) {
        return PipelinePhaseController.limitWorkingCount(n, n2, PipelinePhaseController.currentPhase());
    }

    public static int limitWorkingCount(int n, int n2, Phase phase) {
        if ((phase == Phase.VOXY_SAVE || phase == Phase.VOXY_INGEST) && DynamicPipelineWindow.smoothedVoxyPressure() < 0.45) {
            phase = Phase.BALANCED;
        }
        int n3 = switch (phase.ordinal()) {
            default -> throw new MatchException(null, null);
            case 4 -> Math.max(n2, n / 2);
            case 3 -> Math.max(n2, n * 3 / 5);
            case 2 -> Math.max(n2, n * 4 / 5);
            case 0, 1 -> n;
        };
        return phase == Phase.BALANCED || phase == Phase.OPENCL ? PipelinePhaseController.proportionalLimit(n3, n2, PipelinePhaseController.combinedVoxyPressure()) : n3;
    }

    public static int limitOpenClTasks(int n, int n2) {
        Phase phase = PipelinePhaseController.currentPhase();
        if ((phase == Phase.VOXY_SAVE || phase == Phase.VOXY_INGEST) && DynamicPipelineWindow.smoothedVoxyPressure() < 0.5) {
            phase = Phase.BALANCED;
        }
        int n3 = switch (phase.ordinal()) {
            default -> throw new MatchException(null, null);
            case 4 -> Math.max(n2, n / 2);
            case 3 -> Math.max(n2, n * 2 / 3);
            case 2 -> Math.max(n2, n * 3 / 4);
            case 0, 1 -> n;
        };
        return phase == Phase.BALANCED || phase == Phase.OPENCL ? PipelinePhaseController.proportionalLimit(n3, n2, PipelinePhaseController.combinedVoxyPressure() * 1.1) : n3;
    }

    private static double ingestPressure() {
        return Math.max(VoxyChunkyBackpressure.pressureRatio(), VoxyIngestBatchScheduler.pressureRatio());
    }

    private static double combinedVoxyPressure() {
        double d = PipelinePhaseController.ingestPressure();
        double d2 = VoxySaveBackpressure.pressureRatio();
        return Math.max(d, d2) + Math.min(d, d2) * 0.25;
    }

    private static int proportionalLimit(int n, int n2, double d) {
        if (d <= 0.45) {
            return n;
        }
        if (d >= 1.0) {
            return n2;
        }
        double d2 = (1.0 - d) / 0.55;
        int n3 = n2 + (int)Math.floor((double)(n - n2) * d2);
        return Math.max(n2, Math.min(n, n3));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void logPhase(Phase phase, double d, double d2) {
        long l = System.nanoTime();
        if (phase == lastPhase || lastLogNanos != 0L && l - lastLogNanos < 2000000000L) {
            return;
        }
        Class<PipelinePhaseController> clazz = PipelinePhaseController.class;
        synchronized (PipelinePhaseController.class) {
            if (phase == lastPhase || lastLogNanos != 0L && l - lastLogNanos < 2000000000L) {
                // ** MonitorExit[var7_4] (shouldn't be in output)
                return;
            }
            lastPhase = phase;
            lastLogNanos = l;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Pipeline phase=%s, ingest-pressure=%.2f, save-pressure=%.2f, huge-scans=%d, tree-body=%d/%d.%n", new Object[]{phase, d, d2, HugeTreeRegionTuner.activeCount(), TreeBodyBudget.activeWeight(), TreeBodyBudget.currentCapacity()});
            // ** MonitorExit[var7_4] (shouldn't be in output)
            return;
        }
    }

    public static enum Phase {
        BALANCED,
        OPENCL,
        HUGE_TREE,
        VOXY_INGEST,
        VOXY_SAVE;

    }
}

