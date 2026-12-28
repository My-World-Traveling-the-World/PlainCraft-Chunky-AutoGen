package local.plaincraftchunkyautogen;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** 按本轮区块回交顺序重放。使用虚拟时钟测试超时，不在测试线程睡眠。 */
public final class IngestAdmissionCheck {
    public static void main(String[] args) throws InterruptedException {
        // 实测配置下，空队列也要给在途区块记账。消费恢复后可扩大窗口，高水位收回提前额度。
        window(true, 0, 14, 0);
        window(false, 0, 15, 0);
        window(false, 0, 28, 0);
        window(true, 0, 28, 2048);
        window(false, 800, 10, 2048);
        window(true, 800, 8, 0);
        window(false, 1900, 1, 2048);
        window(false, 0, 20, VoxyChunkyBackpressure.drainCredit(0, 640, 0, 2048));
        window(true, 0, 20, VoxyChunkyBackpressure.drainCredit(640, 640, 0, 2048));
        window(false, 0, 20, VoxyChunkyBackpressure.drainCredit(640, 640, 110_000_000L, 2048));
        window(false, 0, 15, VoxyChunkyBackpressure.drainCredit(640, 640, 251_000_000L, 2048));
        window(false, 0, 15, VoxyChunkyBackpressure.drainCredit(640, 0, 0, 2048));
        if (VoxyChunkyBackpressure.drainCredit(2000, 2000, 0, 2048) != 2048) {
            throw new AssertionError("连续回交不能突破单窗口额外额度");
        }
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
        checkTicketRelease();
        System.out.println("PASS Chunky producer admission: pressure, drain, probe, replacement, shutdown");
    }

    private static void checkTicketRelease() throws InterruptedException {
        var server = new LinkedBlockingQueue<Runnable>();
        var releases = new AtomicInteger();
        var cause = new AtomicReference<Throwable>();
        var complete = VoxyChunkReleaseGate.afterIngest((result, failure) -> {
            releases.incrementAndGet();
            cause.set(failure);
        }, server::add);
        complete.accept(null, null);
        if (releases.get() != 1 || !server.isEmpty()) throw new AssertionError("无积压时直接释放一次");

        // 用真实调度器的提交和完成事件推进水位，模拟后一块先于前一块释放的请求到来。
        var owner = new Object();
        var service = new Object() {
            public void execute() {}
            public int numJobs() { return 0; }
        };
        VoxyIngestBatchScheduler.submit(owner, service);
        var error = new IllegalStateException("区块加载失败");
        complete.accept(null, error);
        if (releases.get() != 2 || cause.get() != error) throw new AssertionError("失败时应直接传回原异常");
        complete.accept(null, null);
        if (releases.get() != 2 || !server.isEmpty()) throw new AssertionError("仍有摄取任务时提前释放");

        VoxyIngestBatchScheduler.submit(owner, service);
        VoxyIngestBatchScheduler.processFinished(owner, () -> {});
        Runnable callback = server.poll(2, TimeUnit.SECONDS);
        if (callback == null || releases.get() != 2) throw new AssertionError("首批完成后应交给服务器执行");
        callback.run();
        VoxyIngestBatchScheduler.processFinished(owner, () -> {});
        if (releases.get() != 3 || cause.get() != null || !server.isEmpty()) throw new AssertionError("区块票重复释放");
        System.out.println("PASS Chunky ticket release: immediate, failed, deferred, original executor, once");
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
