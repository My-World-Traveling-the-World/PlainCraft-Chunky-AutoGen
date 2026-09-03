/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.SystemPressureMonitor;

public final class HugeTreeRegionTuner {
    private static final Object MONITOR = new Object();
    private static final int HARDWARE_MAXIMUM = Math.min(8, Math.max(2, Runtime.getRuntime().availableProcessors() / 4));
    private static int active;
    private static int lastLoggedLimit;
    private static long lastLogNanos;

    private HugeTreeRegionTuner() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void acquire() throws InterruptedException {
        Object object = MONITOR;
        synchronized (object) {
            while (active >= HugeTreeRegionTuner.currentLimit()) {
                MONITOR.wait(2L);
            }
            ++active;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void release() {
        Object object = MONITOR;
        synchronized (object) {
            if (active > 0) {
                --active;
            }
            MONITOR.notifyAll();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static int activeCount() {
        Object object = MONITOR;
        synchronized (object) {
            return active;
        }
    }

    public static int currentLimit() {
        double d = SystemPressureMonitor.cpuLoad();
        double d2 = SystemPressureMonitor.hugeTreeDiskLatencyMillis();
        if (AdaptiveChunkController.postTaskStabilizationActive()) {
            HugeTreeRegionTuner.logLimit(1, d, d2);
            return 1;
        }
        int n = HARDWARE_MAXIMUM;
        if (d2 >= 180.0 || d >= 0.95) {
            n = 1;
        } else if (d2 >= 90.0 || d >= 0.88) {
            n = Math.max(1, n / 3);
        } else if (d2 >= 45.0 || d >= 0.8) {
            n = Math.max(2, n / 2);
        } else if (d2 >= 25.0 || d >= 0.72) {
            n = Math.max(2, n - 2);
        }
        HugeTreeRegionTuner.logLimit(n, d, d2);
        return n;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void logLimit(int n, double d, double d2) {
        long l = System.nanoTime();
        if (n == lastLoggedLimit || lastLogNanos != 0L && l - lastLogNanos < 5000000000L) {
            return;
        }
        Object object = MONITOR;
        synchronized (object) {
            if (n == lastLoggedLimit || lastLogNanos != 0L && l - lastLogNanos < 5000000000L) {
                return;
            }
            lastLoggedLimit = n;
            lastLogNanos = l;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees region concurrency=%d, cpu=%.0f%%, disk-ewma=%.1fms.%n", n, d * 100.0, d2);
        }
    }

    static {
        lastLoggedLimit = -1;
    }
}

