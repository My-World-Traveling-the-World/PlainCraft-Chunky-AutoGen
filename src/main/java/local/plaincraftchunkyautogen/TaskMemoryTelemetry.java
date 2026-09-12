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

    /**
     * 0.7.19：Chunky 运行中按周期采样内存分解。
     *
     * <p>2026-09-12 事故复盘时，日志只有 {@code Runtime Telemetry} 的 heap/nonHeap/direct 总量，
     * <b>缺少 direct/mapped buffer 数量与 GC 次数/耗时</b>，无法判断 6.6GB 常驻是堆内对象还是
     * native buffer，也无法区分「占用稳定」与「GC 追不上」。本方法补齐该维度。</p>
     *
     * <p>由 {@code AdaptiveChunkController} 的准入路径以固定间隔调用（见 {@link #maybeSamplePeriodic()}），
     * 且仅在 Chunky 任务进行中输出，避免空闲期刷日志。</p>
     */
    private static final AtomicLong LAST_PERIODIC_NANOS = new AtomicLong();

    /** 周期采样的最小间隔：60 秒，与既有低频遥测口径一致。 */
    private static final long PERIODIC_INTERVAL_NANOS = 60000000000L;

    /** 供准入路径调用：到点且任务进行中时输出一份内存分解。 */
    public static void maybeSamplePeriodic() {
        if (!AdaptiveChunkController.hasActiveTasks()) return;
        long now = System.nanoTime();
        long last = LAST_PERIODIC_NANOS.get();
        if (last != 0L && now - last < PERIODIC_INTERVAL_NANOS) return;
        if (!LAST_PERIODIC_NANOS.compareAndSet(last, now)) return;
        TaskMemoryTelemetry.log("during-chunky", Snapshot.capture(), taskStart);
        TaskMemoryTelemetry.maybeRequestHeapDumpOnCriticalHeap();
    }

    /** 触发过一次堆转储后置位，避免反复 dump 把磁盘写满。 */
    private static final java.util.concurrent.atomic.AtomicBoolean HEAP_DUMP_REQUESTED =
            new java.util.concurrent.atomic.AtomicBoolean();

    /** 堆占用达到该比例即请求一次堆转储（留出余量，确保 dump 有机会完成）。 */
    private static final double HEAP_DUMP_RATIO = 0.97;

    /**
     * 堆逼近上限时请求一次堆转储，作为「6.6GB 到底被谁占着」的取证手段。
     *
     * <p>2026-09-12 事故因未生成 dump（{@code -XX:HeapDumpPath} 目录为空）而无法定性，
     * 只能停在推测层面。这里在堆达 97% 时主动调 {@code HotSpotDiagnosticMXBean.dumpHeap}，
     * 即使在「卡死但未 OOM」的情形下也能留下证据。全程 best-effort，任何失败都只记日志。</p>
     */
    public static void maybeRequestHeapDumpOnCriticalHeap() {
        try {
            Snapshot snapshot = Snapshot.capture();
            long max = snapshot.heapMax > 0L ? snapshot.heapMax : snapshot.heapCommitted;
            if (max <= 0L) return;
            if ((double) snapshot.heapUsed / (double) max < HEAP_DUMP_RATIO) return;
            if (!HEAP_DUMP_REQUESTED.compareAndSet(false, true)) return;
            java.nio.file.Path dir = java.nio.file.Path.of("plaincraft-dumps");
            java.nio.file.Files.createDirectories(dir);
            java.nio.file.Path target = dir.resolve("chunky-heap-" + System.currentTimeMillis() + ".hprof");
            com.sun.management.HotSpotDiagnosticMXBean bean = ManagementFactory.getPlatformMXBean(
                    com.sun.management.HotSpotDiagnosticMXBean.class);
            if (bean == null) {
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Heap dump requested at %.0f%% but HotSpotDiagnosticMXBean is unavailable (non-HotSpot JVM).%n",
                        (double) snapshot.heapUsed / (double) max * 100.0);
                return;
            }
            // live=false：保留全部对象（含待回收的），便于看清是谁把堆撑满。
            bean.dumpHeap(target.toAbsolutePath().toString(), false);
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Heap dump written at %.0f%% heap: %s.%n",
                    (double) snapshot.heapUsed / (double) max * 100.0, target.toAbsolutePath());
        } catch (Throwable failure) {
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Heap dump request failed (ignored): %s.%n", failure.toString());
        }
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
        // 2026-09-12：旧格式串引用 ChunkyTaskDrain.trackedTasks()/totalInFlight()，
        // 但该类在成品 jar 中并不存在这两个方法（CFR 反编译恢复的残留）。
        // 该调用点此前从未被触发（onTaskStart 无调用者）所以没暴露；现在周期采样会真的走到这里，
        // 若保留就会 NoSuchMethodError。因此改为只输出确定存在的数据。
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Memory telemetry %s: heap=%dMB used/%dMB committed/%dMB max, heapDelta=%+dMB, nonHeap=%dMB, direct=%dMB/%d buffers, mapped=%dMB/%d buffers, gc=%d collections/%dms since task start, chunkyCap=%s.%n", string, snapshot.heapUsed / 0x100000L, snapshot.heapCommitted / 0x100000L, snapshot.heapMax / 0x100000L, (snapshot.heapUsed - snapshot2.heapUsed) / 0x100000L, snapshot.nonHeapUsed / 0x100000L, snapshot.directBytes / 0x100000L, snapshot.directBuffers, snapshot.mappedBytes / 0x100000L, snapshot.mappedBuffers, Math.max(0L, snapshot.gcCollections - snapshot2.gcCollections), Math.max(0L, snapshot.gcMillis - snapshot2.gcMillis), System.getProperty("chunky.maxWorkingCount", "unset"));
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

