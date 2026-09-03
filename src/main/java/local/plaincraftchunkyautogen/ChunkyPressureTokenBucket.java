/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import local.plaincraftchunkyautogen.PipelinePhaseController;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;

public final class ChunkyPressureTokenBucket {
    private static double tokens;
    private static long lastRefillNanos;
    private static int currentCapacity;

    private ChunkyPressureTokenBucket() {
    }

    public static synchronized void reset(int n) {
        tokens = Math.max(1, n);
        currentCapacity = Math.max(1, n);
        lastRefillNanos = System.nanoTime();
    }

    public static synchronized boolean tryAcquire(int n, int n2, int n3, PipelinePhaseController.Phase phase) {
        int n4;
        if (n < n2) {
            return true;
        }
        currentCapacity = n4 = Math.max(1, n3 - n2 + 1);
        ChunkyPressureTokenBucket.refill(n4, phase);
        if (tokens < 1.0) {
            return false;
        }
        tokens -= 1.0;
        return true;
    }

    public static synchronized double availableTokens() {
        return tokens;
    }

    public static synchronized void onCompletion() {
        tokens = Math.min((double)Math.max(1, currentCapacity), tokens + 1.0);
        lastRefillNanos = System.nanoTime();
    }

    private static void refill(int n, PipelinePhaseController.Phase phase) {
        long l = System.nanoTime();
        if (lastRefillNanos == 0L) {
            tokens = n;
            lastRefillNanos = l;
            return;
        }
        double d = (double)Math.max(0L, l - lastRefillNanos) / 1.0E9;
        double d2 = Math.max(VoxySaveBackpressure.pressureRatio(), VoxyChunkyBackpressure.pressureRatio());
        double d3 = d2 >= 1.25 ? 4.0 : (d2 >= 1.0 ? 6.0 : (d2 >= 0.75 ? 8.0 : (d2 >= 0.5 ? 12.0 : (phase == PipelinePhaseController.Phase.HUGE_TREE ? 16.0 : 24.0))));
        tokens = Math.min((double)n, tokens + d * d3);
        lastRefillNanos = l;
    }
}

