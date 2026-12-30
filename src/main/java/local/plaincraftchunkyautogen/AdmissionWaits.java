package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;

/** 同一轮任务累计提交线程实际休眠时间。多个提交者的等待可重叠，不能当作整轮墙钟耗时。 */
final class AdmissionWaits {
    enum Reason { PLAYER, PRESSURE, WORKERS, INGEST, RATE, CONTENTION }

    // 同时执行的维度共用一份额度，整轮结束后迟到的回调只认识旧计数。
    final AtomicInteger inFlight = new AtomicInteger();
    final Consumer<Object> completion = chunk -> AdaptiveChunkController.finishChunk(this, chunk);
    private final LongAdder[] nanos = new LongAdder[Reason.values().length];
    private final LongAdder[] counts = new LongAdder[Reason.values().length];
    private final AtomicInteger peak = new AtomicInteger();
    private final LongAdder admissions = new LongAdder();

    AdmissionWaits() {
        for (Reason reason : Reason.values()) {
            nanos[reason.ordinal()] = new LongAdder();
            counts[reason.ordinal()] = new LongAdder();
        }
    }

    void record(Reason reason, long duration) {
        counts[reason.ordinal()].increment();
        nanos[reason.ordinal()].add(duration);
    }

    void admitted(int inFlight) {
        admissions.increment();
        if (inFlight > peak.get()) peak.accumulateAndGet(inFlight, Math::max);
    }

    void log(String phase) {
        var details = new StringBuilder();
        for (Reason reason : Reason.values()) {
            int i = reason.ordinal();
            details.append(' ').append(reason).append('=').append(counts[i].sum())
                    .append('/').append(nanos[i].sum() / 1_000_000).append("ms");
        }
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] 提交等待（次数/累计线程毫秒）phase=%s admitted=%d inFlight=%d peak=%d%s",
                phase, admissions.sum(), inFlight.get(), peak.get(), details);
    }
}
