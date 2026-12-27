package local.plaincraftchunkyautogen;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** 按本轮区块回交顺序重放。使用虚拟时钟测试超时，不在测试线程睡眠。 */
public final class IngestAdmissionCheck {
    public static void main(String[] args) {
        // 实测配置下，空队列也要给在途区块记账。消费恢复后可扩大窗口，高水位收回提前额度。
        window(true, 0, 14, 0);
        window(false, 0, 15, 0);
        window(false, 0, 28, 0);
        window(true, 0, 28, 2048);
        window(false, 800, 10, 2048);
        window(true, 800, 8, 0);
        window(false, 1900, 1, 2048);
        if (!VoxyChunkyBackpressure.fitsWindow(0, 0, 128, 512, 2, 64, 0)) {
            throw new AssertionError("空队列至少能投递一个区块");
        }
        Object oldOwner = new Object();
        Object newOwner = new Object();
        AtomicInteger jobs = new AtomicInteger(77_069);
        VoxyChunkyBackpressure.registerIngest(oldOwner, jobs::get);
        check(false, 28, 1);
        jobs.set(VoxyChunkyBackpressure.resumeWatermarkSections() + 1);
        check(false, 0, 2);
        jobs.set(0);
        check(true, 0, 3);
        jobs.set(VoxyChunkyBackpressure.highWatermarkSections() - 1);
        check(false, 1, 4);
        check(false, 1, 36);
        check(true, 0, 36);
        check(false, 0, 36);
        VoxyChunkyBackpressure.registerIngest(newOwner, jobs::get);
        VoxyChunkyBackpressure.onIngestShutdown(oldOwner);
        check(false, 0, 37);
        VoxyChunkyBackpressure.onIngestShutdown(newOwner);
        check(true, 0, 38);
        VoxyChunkyBackpressure.registerIngest(oldOwner, () -> {
            VoxyChunkyBackpressure.registerIngest(newOwner, jobs::get);
            throw new IllegalStateException("旧世界在读取期间关闭");
        });
        VoxyChunkyBackpressure.currentBacklog();
        check(false, 0, 39);
        VoxyChunkyBackpressure.onIngestShutdown(newOwner);
        System.out.println("PASS Chunky producer admission: pressure, drain, probe, replacement, shutdown");
    }

    private static void window(boolean expected, int backlog, int inFlight, int drain) {
        boolean allowed = VoxyChunkyBackpressure.fitsWindow(backlog, inFlight, 2048L - backlog, 136, 2, 768, drain);
        if (allowed != expected) throw new AssertionError("在途额度错误，积压 " + backlog + "，在途 " + inFlight);
    }

    private static void check(boolean expected, int inFlight, long second) {
        int backlog = VoxyChunkyBackpressure.currentBacklog();
        boolean allowed = VoxyChunkyBackpressure.allowSubmission(backlog, inFlight, TimeUnit.SECONDS.toNanos(second));
        if (allowed != expected) throw new AssertionError("区段积压 " + backlog + "，在途 " + inFlight + "，时刻 " + second);
    }
}
