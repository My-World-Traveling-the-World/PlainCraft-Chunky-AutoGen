package local.plaincraftchunkyautogen;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** 按本轮区块回交顺序重放。使用虚拟时钟测试超时，不在测试线程睡眠。 */
public final class IngestAdmissionCheck {
    public static void main(String[] args) {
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

    private static void check(boolean expected, int inFlight, long second) {
        int backlog = VoxyChunkyBackpressure.currentBacklog();
        boolean allowed = VoxyChunkyBackpressure.allowSubmission(backlog, inFlight, TimeUnit.SECONDS.toNanos(second));
        if (allowed != expected) throw new AssertionError("区段积压 " + backlog + "，在途 " + inFlight + "，时刻 " + second);
    }
}
