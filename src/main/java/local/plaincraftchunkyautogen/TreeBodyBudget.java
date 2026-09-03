/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.SystemPressureMonitor;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;

public final class TreeBodyBudget {
    private static final Object MONITOR = new Object();
    private static final int HARDWARE_CAPACITY = Math.min(32, Math.max(8, Runtime.getRuntime().availableProcessors() / 2));
    private static final int POST_TASK_CAPACITY = 2;
    private static final ThreadLocal<Integer> HELD_WEIGHT = new ThreadLocal();
    private static final AtomicLong ACQUISITIONS = new AtomicLong();
    private static final AtomicLong WAITS = new AtomicLong();
    private static final AtomicLong RECORDS = new AtomicLong();
    private static final AtomicLong WAIT_NANOS = new AtomicLong();
    private static int activeWeight;
    private static int activeTasks;
    private static int maximumWeight;

    private TreeBodyBudget() {
    }

    public static void acquireRecords(long l) {
        TreeBodyBudget.acquireRecords(l, true);
    }

    static void acquireRecordsForTest(long l) {
        TreeBodyBudget.acquireRecords(l, false);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void acquireRecords(long l, boolean bl) {
        if (l <= 0L || HELD_WEIGHT.get() != null || bl && !AdaptiveChunkController.hasActiveTasks() && !AdaptiveChunkController.postTaskStabilizationActive()) {
            return;
        }
        int n = Math.max(1, Math.min(8, (int)((l + 4095L) / 4096L)));
        long l2 = 0L;
        Object object = MONITOR;
        synchronized (object) {
            int n2;
            int n3;
            while (activeWeight + (n3 = Math.min(n, n2 = TreeBodyBudget.currentCapacity())) > n2) {
                if (l2 == 0L) {
                    l2 = System.nanoTime();
                    WAITS.incrementAndGet();
                }
                try {
                    MONITOR.wait(1L);
                }
                catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            ++activeTasks;
            maximumWeight = Math.max(maximumWeight, activeWeight += n3);
            HELD_WEIGHT.set(n3);
        }
        if (l2 != 0L) {
            WAIT_NANOS.addAndGet(System.nanoTime() - l2);
        }
        ACQUISITIONS.incrementAndGet();
        RECORDS.addAndGet(l);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void release() {
        Integer n = HELD_WEIGHT.get();
        HELD_WEIGHT.remove();
        if (n == null) {
            return;
        }
        Object object = MONITOR;
        synchronized (object) {
            activeWeight = Math.max(0, activeWeight - n);
            activeTasks = Math.max(0, activeTasks - 1);
            MONITOR.notifyAll();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static int activeWeight() {
        Object object = MONITOR;
        synchronized (object) {
            return activeWeight;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static int activeTasks() {
        Object object = MONITOR;
        synchronized (object) {
            return activeTasks;
        }
    }

    public static int currentCapacity() {
        if (AdaptiveChunkController.postTaskStabilizationActive()) {
            return 2;
        }
        double d = SystemPressureMonitor.hugeTreeDiskLatencyMillis();
        double d2 = Math.max(VoxyChunkyBackpressure.pressureRatio(), VoxySaveBackpressure.pressureRatio());
        if (d2 >= 1.25 || d >= 120.0) {
            return Math.max(8, HARDWARE_CAPACITY / 2);
        }
        if (d2 >= 1.0 || d >= 60.0) {
            return Math.max(8, HARDWARE_CAPACITY * 2 / 3);
        }
        if (d2 >= 0.65 || d >= 30.0) {
            return Math.max(8, HARDWARE_CAPACITY * 3 / 4);
        }
        return HARDWARE_CAPACITY;
    }

    public static int limitWorkingCount(int n, int n2) {
        double d = TreeBodyBudget.pressureRatio();
        if (d >= 0.9) {
            return Math.max(n2, n * 3 / 4);
        }
        if (d >= 0.75) {
            return Math.max(n2, n * 4 / 5);
        }
        return n;
    }

    public static int limitOpenClTasks(int n, int n2) {
        double d = TreeBodyBudget.pressureRatio();
        if (d >= 0.9) {
            return Math.max(n2, n * 4 / 5);
        }
        if (d >= 0.75) {
            return Math.max(n2, n * 6 / 7);
        }
        return n;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static double pressureRatio() {
        Object object = MONITOR;
        synchronized (object) {
            return TreeBodyBudget.currentCapacity() == 0 ? 0.0 : (double)activeWeight / (double)TreeBodyBudget.currentCapacity();
        }
    }

    public static boolean shouldYield() {
        return TreeBodyBudget.pressureRatio() >= 0.75;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void resetTelemetry() {
        ACQUISITIONS.set(0L);
        WAITS.set(0L);
        RECORDS.set(0L);
        WAIT_NANOS.set(0L);
        Object object = MONITOR;
        synchronized (object) {
            maximumWeight = activeWeight;
        }
    }

    public static long acquisitions() {
        return ACQUISITIONS.get();
    }

    public static long waits() {
        return WAITS.get();
    }

    public static long records() {
        return RECORDS.get();
    }

    public static long waitNanos() {
        return WAIT_NANOS.get();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static int maximumWeight() {
        Object object = MONITOR;
        synchronized (object) {
            return maximumWeight;
        }
    }
}

