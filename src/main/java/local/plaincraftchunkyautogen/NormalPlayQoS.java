/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.HyperSpeedCruiseBridge;
import local.plaincraftchunkyautogen.SystemPressureMonitor;

public final class NormalPlayQoS {
    private static final long MINIMUM_FRAME_SAMPLE_NANOS = 1000000L;
    private static final long MAXIMUM_FRAME_SAMPLE_NANOS = 100000000L;
    private static final long FRAME_PRESSURE_HOLD_NANOS = 750000000L;
    private static final AtomicLong NEXT_VOXY_SUBMIT_NANOS = new AtomicLong();
    private static volatile long lastFrameNanos;
    private static volatile double frameTimeEwmaNanos;
    private static volatile double frameBaselineNanos;
    private static volatile long framePressureUntilNanos;

    private NormalPlayQoS() {
    }

    public static void onClientFrame() {
        long l = System.nanoTime();
        long l2 = lastFrameNanos;
        lastFrameNanos = l;
        if (l2 == 0L) {
            return;
        }
        long l3 = l - l2;
        if (l3 < 1000000L || l3 > 100000000L) {
            return;
        }
        double d = frameTimeEwmaNanos;
        frameTimeEwmaNanos = d == 0.0 ? (double)l3 : d + 0.15 * ((double)l3 - d);
        double d2 = frameBaselineNanos;
        d2 = d2 == 0.0 ? (double)l3 : ((double)l3 < d2 ? (d2 += 0.1 * ((double)l3 - d2)) : (d2 += 0.002 * ((double)l3 - d2)));
        frameBaselineNanos = d2;
        double d3 = Math.max(d2 * 1.35, d2 + 2000000.0);
        if ((double)l3 >= d3 || frameTimeEwmaNanos >= d2 * 1.18) {
            framePressureUntilNanos = l + 750000000L;
        }
    }

    public static boolean shouldYieldHugeTreeScan() {
        return !AdaptiveChunkController.hasActiveTasks();
    }

    public static long hugeTreeYieldNanos() {
        return NormalPlayQoS.hugeTreeYieldNanosForTest(SystemPressureMonitor.cpuLoad(), NormalPlayQoS.framePressureActive(), HyperSpeedCruiseBridge.isProtectionActive());
    }

    public static void beforeVoxySubmit() {
        if (AdaptiveChunkController.hasActiveTasks()) {
            return;
        }
        long l = NormalPlayQoS.voxySubmitIntervalNanosForTest(SystemPressureMonitor.cpuLoad(), NormalPlayQoS.framePressureActive(), HyperSpeedCruiseBridge.isProtectionActive());
        if (l <= 0L) {
            return;
        }
        NormalPlayQoS.reserveVoxySubmitSlot(l);
    }

    static long hugeTreeYieldNanosForTest(double d, boolean bl, boolean bl2) {
        if (bl || d >= 0.9) {
            return 8000000L;
        }
        if (d >= 0.82) {
            return 6000000L;
        }
        if (d >= 0.72 || bl2) {
            return 4000000L;
        }
        return 2000000L;
    }

    static long voxySubmitIntervalNanosForTest(double d, boolean bl, boolean bl2) {
        if (bl2) {
            if (bl || d >= 0.88) {
                return 750000L;
            }
            if (d >= 0.8) {
                return 500000L;
            }
            if (d >= 0.72) {
                return 300000L;
            }
            return 200000L;
        }
        if (bl && d >= 0.65) {
            return 250000L;
        }
        if (d >= 0.9) {
            return 250000L;
        }
        if (d >= 0.82) {
            return 150000L;
        }
        if (d >= 0.76) {
            return 75000L;
        }
        return 0L;
    }

    private static boolean framePressureActive() {
        return System.nanoTime() < framePressureUntilNanos;
    }

    private static void reserveVoxySubmitSlot(long l) {
        long l2;
        long l3;
        long l4 = System.nanoTime();
        while (!NEXT_VOXY_SUBMIT_NANOS.compareAndSet(l3 = NEXT_VOXY_SUBMIT_NANOS.get(), (l2 = Math.max(l4, l3)) + l)) {
            l4 = System.nanoTime();
        }
        long l5 = l2 - l4;
        if (l5 > 0L) {
            LockSupport.parkNanos(l5);
        }
    }
}

