/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;

public final class SystemPressureMonitor {
    private static final OperatingSystemMXBean OS = SystemPressureMonitor.operatingSystemBean();
    private static volatile long lastCpuSampleNanos;
    private static volatile double cpuLoad;
    private static volatile double hugeTreeDiskLatencyNanos;
    private static volatile double voxySaveLatencyNanos;
    private static volatile double voxyIngestLatencyNanos;

    private SystemPressureMonitor() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    public static double cpuLoad() {
        long l = System.nanoTime();
        if (l - lastCpuSampleNanos < 500000000L) return cpuLoad;
        Class<SystemPressureMonitor> clazz = SystemPressureMonitor.class;
        synchronized (SystemPressureMonitor.class) {
            double d;
            if (l - lastCpuSampleNanos < 500000000L) return cpuLoad;
            double d2 = d = OS == null ? -1.0 : OS.getCpuLoad();
            if (d >= 0.0) {
                cpuLoad = cpuLoad == 0.0 ? d : cpuLoad + 0.25 * (d - cpuLoad);
            }
            lastCpuSampleNanos = l;
            // ** MonitorExit[var2_1] (shouldn't be in output)
            return cpuLoad;
        }
    }

    public static void recordHugeTreeDiskLatency(long l) {
        hugeTreeDiskLatencyNanos = SystemPressureMonitor.ewma(hugeTreeDiskLatencyNanos, l, 0.2);
    }

    public static double hugeTreeDiskLatencyMillis() {
        return hugeTreeDiskLatencyNanos / 1000000.0;
    }

    public static void recordVoxySaveLatency(long l) {
        voxySaveLatencyNanos = SystemPressureMonitor.ewma(voxySaveLatencyNanos, l, 0.12);
    }

    public static double voxySaveLatencyMillis() {
        return voxySaveLatencyNanos / 1000000.0;
    }

    public static void recordVoxyIngestLatency(long l) {
        voxyIngestLatencyNanos = SystemPressureMonitor.ewma(voxyIngestLatencyNanos, l, 0.12);
    }

    public static double voxyIngestLatencyMillis() {
        return voxyIngestLatencyNanos / 1000000.0;
    }

    private static double ewma(double d, long l, double d2) {
        if (l <= 0L) {
            return d;
        }
        return d == 0.0 ? (double)l : d + d2 * ((double)l - d);
    }

    private static OperatingSystemMXBean operatingSystemBean() {
        OperatingSystemMXBean operatingSystemMXBean;
        java.lang.management.OperatingSystemMXBean operatingSystemMXBean2 = ManagementFactory.getOperatingSystemMXBean();
        return operatingSystemMXBean2 instanceof OperatingSystemMXBean ? (operatingSystemMXBean = (OperatingSystemMXBean)operatingSystemMXBean2) : null;
    }
}

