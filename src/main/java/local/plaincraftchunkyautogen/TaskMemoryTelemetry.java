/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.management.BufferPoolMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.ChunkyTaskDrain;
import local.plaincraftchunkyautogen.DiagnosticLog;

public final class TaskMemoryTelemetry {
    private static final long MEBIBYTE = 0x100000L;
    private static final AtomicLong EPOCH = new AtomicLong();
    private static volatile Snapshot taskStart = Snapshot.capture();

    private TaskMemoryTelemetry() {
    }

    public static void onTaskStart() {
        EPOCH.incrementAndGet();
        taskStart = Snapshot.capture();
        TaskMemoryTelemetry.log("start", taskStart, taskStart);
    }

    public static void onTaskEnd() {
        long l = EPOCH.get();
        Snapshot snapshot = taskStart;
        TaskMemoryTelemetry.log("end", Snapshot.capture(), snapshot);
        Thread thread = new Thread(() -> TaskMemoryTelemetry.sampleAfterTask(l, snapshot), "PlainCraft post-Chunky memory sampler");
        thread.setDaemon(true);
        thread.setPriority(4);
        thread.start();
    }

    private static void sampleAfterTask(long l, Snapshot snapshot) {
        int[] nArray = new int[]{10, 20, 30, 60, 180};
        int n = 0;
        for (int n2 : nArray) {
            try {
                Thread.sleep((long)n2 * 1000L);
            }
            catch (InterruptedException interruptedException) {
                Thread.currentThread().interrupt();
                return;
            }
            n += n2;
            if (EPOCH.get() != l || AdaptiveChunkController.hasActiveTasks()) {
                return;
            }
            TaskMemoryTelemetry.log("end+" + n + "s", Snapshot.capture(), snapshot);
        }
    }

    private static void log(String string, Snapshot snapshot, Snapshot snapshot2) {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Memory telemetry %s: heap=%dMB used/%dMB committed/%dMB max, heapDelta=%+dMB, nonHeap=%dMB, direct=%dMB/%d buffers, mapped=%dMB/%d buffers, gc=%d collections/%dms since task start, trackedTasks=%d, callbacks=%d, chunkyCap=%s.%n", string, snapshot.heapUsed / 0x100000L, snapshot.heapCommitted / 0x100000L, snapshot.heapMax / 0x100000L, (snapshot.heapUsed - snapshot2.heapUsed) / 0x100000L, snapshot.nonHeapUsed / 0x100000L, snapshot.directBytes / 0x100000L, snapshot.directBuffers, snapshot.mappedBytes / 0x100000L, snapshot.mappedBuffers, Math.max(0L, snapshot.gcCollections - snapshot2.gcCollections), Math.max(0L, snapshot.gcMillis - snapshot2.gcMillis), ChunkyTaskDrain.trackedTasks(), ChunkyTaskDrain.totalInFlight(), System.getProperty("chunky.maxWorkingCount", "unset"));
    }

    private record Snapshot(long heapUsed, long heapCommitted, long heapMax, long nonHeapUsed, long directBytes, long directBuffers, long mappedBytes, long mappedBuffers, long gcCollections, long gcMillis) {
        private static Snapshot capture() {
            MemoryUsage memoryUsage = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
            MemoryUsage memoryUsage2 = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();
            long l = 0L;
            long l2 = 0L;
            long l3 = 0L;
            long l4 = 0L;
            List<BufferPoolMXBean> list = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class);
            for (BufferPoolMXBean bufferPoolMXBean : list) {
                if ("direct".equals(bufferPoolMXBean.getName())) {
                    l = Math.max(0L, bufferPoolMXBean.getMemoryUsed());
                    l2 = Math.max(0L, bufferPoolMXBean.getCount());
                    continue;
                }
                if (!bufferPoolMXBean.getName().startsWith("mapped")) continue;
                l3 += Math.max(0L, bufferPoolMXBean.getMemoryUsed());
                l4 += Math.max(0L, bufferPoolMXBean.getCount());
            }
            long l5 = 0L;
            long l6 = 0L;
            for (GarbageCollectorMXBean garbageCollectorMXBean : ManagementFactory.getGarbageCollectorMXBeans()) {
                l5 += Math.max(0L, garbageCollectorMXBean.getCollectionCount());
                l6 += Math.max(0L, garbageCollectorMXBean.getCollectionTime());
            }
            return new Snapshot(Math.max(0L, memoryUsage.getUsed()), Math.max(0L, memoryUsage.getCommitted()), Math.max(0L, memoryUsage.getMax()), Math.max(0L, memoryUsage2.getUsed()), l, l2, l3, l4, l5, l6);
        }
    }
}

