/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.SystemPressureMonitor;

public final class HugeTreeRegionTuner {
    private static final Object MONITOR = new Object();

    /**
     * 巨型树区域处理的并发上限。
     *
     * <p>0.7.28：由 {@code /4}（16 核 → 4）改为 {@code /2}（16 核 → 8，上限 8）。
     * 依据（2026-09-15 真机实测）：14 个 c2me worker 合计只占 5.65 核、平均每个
     * 约 40% 负载，且有 10~11 个长期处于 WAITING —— 说明瓶颈不是 CPU 算力而是
     * 「可并行的活不够」；同时磁盘延迟 EWMA 的 111 次采样里 0 次达到 90ms 以上
     * （55% 在 25ms 以下），磁盘也远未饱和。故放宽上限是安全的。</p>
     */
    private static final int HARDWARE_MAXIMUM = Math.min(8, Math.max(2, Runtime.getRuntime().availableProcessors() / 2));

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

    /**
     * 当前允许的巨型树区域并发数。
     *
     * <p>0.7.28 的关键变化：<b>Chunky 全速预生成期间不再按常规 CPU 阈值降级</b>。</p>
     *
     * <p>原实现用系统级 CPU 占用（{@code OS.getCpuLoad()}，含渲染、GC 与游戏外的
     * 后台进程）做线性降档，阈值 0.72/0.80/0.88/0.95。真机长期实测 CPU 处于
     * 85~98%，于是并发被压在 1~2 —— 而这 CPU 占用里 worker 只贡献约 5.65/16 核
     * （每一个约 40%），大头是 ZGC 与游戏外进程。也就是说：<b>阈值把「别人占用的
     * CPU」误判成「世界生成已经过载」，进而主动饿死了生成本身</b>。</p>
     *
     * <p>现在改为：预生成（turbo）期间直接给予上限，只在出现<b>真实危险信号</b>时
     * 才收敛 —— CPU 几乎打满（≥0.985）或磁盘延迟极高（≥180ms）。这样既恢复并发，
     * 又保留对真正过载的保护。非预生成期间维持原有的渐进降档策略不变。</p>
     */
    public static int currentLimit() {
        double d = SystemPressureMonitor.cpuLoad();
        double d2 = SystemPressureMonitor.hugeTreeDiskLatencyMillis();
        if (AdaptiveChunkController.postTaskStabilizationActive()) {
            HugeTreeRegionTuner.logLimit(1, d, d2);
            return 1;
        }
        // 预生成全速期间：CPU 高是预期状态（渲染/GC/后台进程所致），不据此饿死生成。
        if (AdaptiveChunkController.turboModeActive()) {
            int n2 = HARDWARE_MAXIMUM;
            if (d2 >= 180.0 || d >= 0.985) {
                n2 = 1;                       // 真实危险：几乎打满或磁盘极慢
            } else if (d2 >= 90.0 || d >= 0.97) {
                n2 = Math.max(2, n2 / 2);     // 明显吃紧：折半
            }
            HugeTreeRegionTuner.logLimit(n2, d, d2);
            return n2;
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

