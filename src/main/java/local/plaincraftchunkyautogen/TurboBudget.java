package local.plaincraftchunkyautogen;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** 同一轮预生成的各维度共用一个窗口。仅提交线程采样，OpenCL 借队列时只读已发布的额度。 */
final class TurboBudget {
    private static final long SECOND = 1_000_000_000L;
    private static final long SAMPLE_INTERVAL = SECOND / 10;
    private static final int FULL = 8;
    private static final List<GarbageCollectorMXBean> COLLECTORS = ManagementFactory.getGarbageCollectorMXBeans();
    private final boolean smallHeap;
    private final int stopPercent;
    private final int resumePercent;
    private volatile int shares = FULL;
    private volatile int generationBonus;
    private volatile boolean probeAllowed;
    private volatile boolean trimmed;
    private volatile long nextSample;
    private volatile long nextProbe;
    private long nextIncrease;
    private long highSince;
    private long windowStart;
    private long previousGcMillis;
    private double lowWater = 1;
    private int localPressure;
    private int decreases;
    private int increases;

    TurboBudget(long maxBytes) {
        smallHeap = maxBytes <= (8L << 30);
        // 8 GiB 以上每多 2 GiB 放宽一个百分点，给已获准的区块和远景回交留余量。
        stopPercent = 93 + Math.clamp((maxBytes >> 31) - 4, 0, 3);
        resumePercent = stopPercent - 4;
    }

    boolean needsSample(long now) {
        return nextSample == 0 || now - nextSample >= 0;
    }

    synchronized void invalidate() {
        nextSample = 0;
    }

    synchronized void sample(long now, double heap, boolean protectGameplay, boolean generation) {
        if (!needsSample(now) && !emergency(heap)) return;
        int pressure = Integer.getInteger("plaincraft.autotune.heapPressure", -1);
        int retained = Integer.getInteger("plaincraft.autotune.afterGcPercent", -1);
        if (pressure < 0 || pressure > 3) {
            pressure = smallHeap ? fallback(now, heap) : 0;
            retained = -1;
        } else {
            windowStart = 0;
            lowWater = 1;
        }
        // Manual and startup work can use the full healthy window, even during
        // long server ticks. Only automatic background jobs yield to gameplay.
        if (protectGameplay) {
            int frame = Integer.getInteger("plaincraft.autotune.framePressure", 0);
            if (frame >= 2) pressure = Math.max(pressure, Math.min(2, frame - 1));
        }
        // The producer and C2ME both used to halve their windows at level 2.
        // Spend the extra CPU slots only with a measured post-GC reserve.
        if (!generation || pressure >= 3 || retained < 0 || retained > (generationBonus > 0 ? 82 : 81)) {
            generationBonus = 0;
        } else {
            // 回收后仍有约四分之一可用时，CPU 可恢复全部在途额度，设备继续按压力降档。
            generationBonus = retained <= (generationBonus == 4 ? 76 : 75) ? 4 : 2;
        }
        // 只有用量已离开临界区、上次回收确实留出了余量，才在回差区试投。
        probeAllowed = !emergency(heap) && retained >= 0 && retained < resumePercent;
        adjust(now, heap, pressure);
        nextSample = now + SAMPLE_INTERVAL;
    }

    boolean emergency(double heap) {
        return heap >= stopPercent / 100.0;
    }

    // 未安装 AutoTune 时只对小堆采样。用一秒内的低水位避开常规新生代回收前的锯齿尖峰。
    private int fallback(long now, double heap) {
        lowWater = Math.min(lowWater, heap);
        if (windowStart == 0) {
            windowStart = now;
            previousGcMillis = gcMillis();
            localPressure = heap >= 0.80 ? 1 : 0;
        } else if (now - windowStart >= SECOND) {
            long gc = gcMillis();
            double gcRatio = (gc - previousGcMillis) * 1_000_000.0 / (now - windowStart);
            localPressure = fallbackPressure(lowWater, gcRatio);
            previousGcMillis = gc;
            windowStart = now;
            lowWater = heap;
        }
        return localPressure;
    }

    private static long gcMillis() {
        long total = 0;
        for (var gc : COLLECTORS) total += Math.max(0, gc.getCollectionTime());
        return total;
    }

    static int fallbackPressure(double lowWater, double gcRatio) {
        if (lowWater >= 0.84 || gcRatio >= 0.20) return 3;
        if (lowWater >= 0.79 || gcRatio >= 0.10) return 2;
        if (lowWater >= 0.74 || gcRatio >= 0.06) return 1;
        return 0;
    }

    void adjust(long now, double heap, int pressure) {
        int target = switch (pressure) {
            case 1 -> 6;
            case 2 -> 4;
            case 3 -> 1;
            default -> FULL;
        };
        int previous = shares;
        // A brief Eden peak is common on G1. Confirm the soft threshold before
        // cutting a healthy generation window, but always stop at the hard one.
        if (heap >= (stopPercent - 2) / 100.0) {
            if (highSince == 0) highSince = now;
            if (now - highSince >= SECOND / 4 || smallHeap && generationBonus == 0) target = Math.min(target, 2);
        } else {
            highSince = 0;
        }
        if (emergency(heap) || previous == 0 && heap >= resumePercent / 100.0) target = 0;

        long recoveryInterval = generationBonus == 4 ? SECOND / 4 : SECOND;
        if (target < previous) {
            if (target == 0) {
                nextProbe = now + 2 * SECOND;
                trimmed = false;
            }
            shares = target;
            decreases++;
            nextIncrease = now + recoveryInterval;
        } else if (target == previous) {
            nextIncrease = now + recoveryInterval;
        } else if (previous == 0 || now - nextIncrease >= 0) {
            shares = previous + 1;
            increases++;
            nextIncrease = now + recoveryInterval;
        }
    }

    int limit(int minimum, int maximum) {
        return limit(minimum, maximum, shares);
    }

    int chunkLimit(int minimum, int maximum) {
        int current = shares;
        // 新提交可以为零，已在途的区块仍需一个 OpenCL 名额才能完成。
        if (current == 0 && !probeAllowed) return 0;
        if (current >= 4) current = Math.min(FULL, current + generationBonus);
        return limit(minimum, maximum, current);
    }

    private static int limit(int minimum, int maximum, int current) {
        if (current == 0) return 1;
        return Math.max(minimum, (maximum * current + FULL - 1) / FULL);
    }

    boolean windowClosed() {
        return shares == 0;
    }

    boolean suspended(long now) {
        return windowClosed() && (!probeAllowed || now - nextProbe < 0);
    }

    // Only display a pause after the pipeline has drained. A single G1 peak
    // should not make the progress indicator flicker.
    boolean waitingForHeap() {
        return trimmed && windowClosed() && !probeAllowed;
    }

    // 多个维度共用同一轮暂停。只在锁内领取一次清理机会，清理本身在锁外执行。
    synchronized boolean claimColdCacheTrim(long now) {
        if (!windowClosed() || probeAllowed || trimmed || now - nextProbe < 0) return false;
        trimmed = true;
        return true;
    }

    // Recheck a concurrent pressure transition under the same lock as sample().
    // Only the producer that takes the sole probe slot consumes its deadline.
    synchronized boolean tryAcquire(AtomicInteger inFlight, int observed, int minimum, int maximum, long now) {
        if (suspended(now) || observed >= chunkLimit(minimum, maximum)) return false;
        if (!inFlight.compareAndSet(observed, observed + 1)) return false;
        if (shares == 0) nextProbe = now + 2 * SECOND;
        return true;
    }

    void log() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Turbo window=%d/%d, decreases=%d, increases=%d, chunkLimit=%d, afterGcPercent=%d, admissions=%s",
                shares, FULL, decreases, increases, AdaptiveChunkController.currentTurboChunkLimit(),
                Integer.getInteger("plaincraft.autotune.afterGcPercent", -1),
                !windowClosed() ? "active" : probeAllowed ? "probe" : "waiting-for-heap");
    }
}
