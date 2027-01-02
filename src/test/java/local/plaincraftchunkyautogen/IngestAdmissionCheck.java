package local.plaincraftchunkyautogen;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** 按本轮区块回交顺序重放。使用虚拟时钟测试超时，不在测试线程睡眠。 */
public final class IngestAdmissionCheck {
    public static void main(String[] args) throws InterruptedException, IOException {
        checkChunkText();
        checkSignals();
        checkSpawnOpenClPermits();
        checkTurboPressure();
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
        checkSparseDeliveries();
        checkCancelledAdmission();
        var oldOwner = new VoxyIngestProgress();
        var newOwner = new VoxyIngestProgress();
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
        checkOutOfOrderAndShutdown();
        checkShutdownBetweenStealAndPop();
        checkIndependentReleaseAndFailedShutdown();
        checkIngestPressureReplacement();
        checkSaveShutdown();
        checkDispatchDuringSaveDrain();
        checkJobTiming();
        TaskMemoryTelemetryCheck.run();
        System.out.println("PASS Chunky producer admission: pressure, drain, probe, replacement, shutdown");
    }

    private static void checkSignals() throws InterruptedException {
        var waits = new AdmissionWaits();
        long before = waits.slots.version();
        long ingest = waits.ingest.version();
        waits.ingest.advance();
        if (waits.slots.version() != before || waits.ingest.await(ingest, 1)) {
            throw new AssertionError("摄取进度误唤醒在途等待或丢失回调");
        }
        var ready = new CountDownLatch(1);
        Thread producer = Thread.ofPlatform().daemon().start(() -> {
            try {
                ready.countDown();
                waits.slots.await(before, TimeUnit.SECONDS.toNanos(10));
            } catch (InterruptedException unexpected) {
                throw new AssertionError(unexpected);
            }
        });
        if (!ready.await(2, TimeUnit.SECONDS)) throw new AssertionError("提交线程未启动");
        waits.signalRelease();
        producer.join(2000);
        if (producer.isAlive() || waits.slots.await(before, 1)) throw new AssertionError("区块释放唤醒丢失");
        System.out.println("PASS release signals before and during wait, separate ingest and slot progress");
    }

    private static void checkChunkText() throws IOException {
        var bytes = new ByteArrayOutputStream();
        var output = new DataOutputStream(bytes);
        String[] strings = {"Name", "Name", "Aabb", "Acbb", "Aabb", "", "方块", "\0", "🌊", "\udfff", "z".repeat(65535)};
        for (String value : strings) {
            output.writeUTF(value);
            output.writeInt(value.length());
        }
        var input = new ChunkNbtInput(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        String previous = null;
        for (String expected : strings) {
            String text = input.readUTF();
            if (!text.equals(expected) || input.readInt() != text.length()) throw new AssertionError("NBT 字符串或流偏移错误");
            if (expected.equals(previous) && text != previous) throw new AssertionError("重复键未复用");
            previous = text;
        }
        for (byte[] broken : new byte[][] {{0}, {0, 2, 1}, {0, 1, -64}, {0, 2, -62, 1}}) {
            var raw = new DataInputStream(new ByteArrayInputStream(broken));
            var optimized = new ChunkNbtInput(new DataInputStream(new ByteArrayInputStream(broken)));
            try {
                raw.readUTF();
                throw new AssertionError("损坏样本意外可读");
            } catch (IOException expected) {
                try {
                    optimized.readUTF();
                    throw new AssertionError("吞掉 NBT 读取异常");
                } catch (IOException actual) {
                    if (actual.getClass() != expected.getClass()) throw new AssertionError(actual);
                }
            }
        }
        System.out.println("PASS chunk NBT strings, collisions, modified UTF, truncation, 65535-byte value");
    }

    private static void checkSpawnOpenClPermits() {
        // 实测进档时，C2ME 实际容量是 4，调优程序已经把下次启动配置写成 16。
        if (AdaptiveChunkController.filterOpenClAvailablePermits(4, 16) != 4) {
            throw new AssertionError("没有 Chunky 任务时不能拦住出生点区块");
        }
        var first = new C2MEOpenCLQoS();
        var second = new C2MEOpenCLQoS();
        for (int available : new int[]{4, 3, 2, 1, 0, 1, 4}) {
            if (second.filterAvailablePermits(16) != 16 || first.filterAvailablePermits(available) != available) {
                throw new AssertionError("空闲限流器必须透传每个设备的实际可用名额 " + available);
            }
        }
    }

    private static void checkTurboPressure() throws InterruptedException {
        long second = TimeUnit.SECONDS.toNanos(1);
        var budget = new TurboBudget(8L << 30);
        int[] expectedChunks = {28, 21, 14, 4};
        int[] expectedOpenCl = {16, 12, 8, 2};
        for (int pressure = 0; pressure <= 3; pressure++) {
            budget.adjust(second * (pressure + 1), 0.75, pressure);
            int chunks = budget.limit(4, 28);
            int openCl = budget.limit(1, 16);
            if (chunks != expectedChunks[pressure] || openCl != expectedOpenCl[pressure]) {
                throw new AssertionError("同一压力下区块和 OpenCL 额度不符 " + chunks + "/" + openCl);
            }
        }
        budget.adjust(5 * second, 0.94, 3);
        if (!budget.suspended(7 * second) || budget.chunkLimit(4, 28) != 0 || budget.limit(1, 16) != 1) {
            throw new AssertionError("堆临界时只允许已提交任务使用 OpenCL 排空");
        }
        if (budget.waitingForHeap() || budget.claimColdCacheTrim(6 * second) || !budget.claimColdCacheTrim(7 * second)
                || !budget.waitingForHeap() || budget.claimColdCacheTrim(8 * second)) {
            throw new AssertionError("一次持续高压只能领取一次冷缓存清理");
        }
        budget.adjust(8 * second, 0.69, 0);
        if (budget.waitingForHeap() || budget.suspended(8 * second) || budget.limit(4, 28) != 4) {
            throw new AssertionError("排空后应低并发恢复");
        }
        for (int i = 1; i <= 7; i++) budget.adjust((8 + i) * second, 0.63, 0);
        if (budget.limit(4, 28) != 28) throw new AssertionError("压力解除后未恢复全部额度");
        if (TurboBudget.fallbackPressure(0.67, 0.01) != 0 || TurboBudget.fallbackPressure(0.80, 0.03) != 2
                || TurboBudget.fallbackPressure(0.72, 0.22) != 3) throw new AssertionError("独立小堆压力判断错误");

        String heap = "plaincraft.autotune.heapPressure";
        String frame = "plaincraft.autotune.framePressure";
        String retained = "plaincraft.autotune.afterGcPercent";
        String oldHeap = System.setProperty(heap, "0");
        String oldFrame = System.setProperty(frame, "3");
        String oldRetained = System.clearProperty(retained);
        try {
            var large = new TurboBudget(16L << 30);
            large.sample(second, 0.75, false, true);
            if (large.limit(4, 32) != 32) throw new AssertionError("手动预生成误读了帧率压力");
            large.sample(2 * second, 0.75, true, false);
            if (large.limit(4, 32) != 16) throw new AssertionError("自动后台预生成未让路");
            System.setProperty(heap, "2");
            var manual = new TurboBudget(10L << 30);
            System.setProperty(retained, "74");
            manual.sample(second, 0.86, false, true);
            if (manual.chunkLimit(4, 28) != 28 || manual.limit(1, 16) != 8) {
                throw new AssertionError("回收后有充分余量时仅恢复 CPU 在途额度");
            }
            manual.sample(2 * second, 0.92, false, true);
            if (manual.chunkLimit(4, 28) != 28) throw new AssertionError("单次 Eden 峰值不应降档");
            manual.sample(2 * second + second / 4, 0.93, false, true);
            if (manual.chunkLimit(4, 28) != 7) throw new AssertionError("持续逼近暂停线仍在满速投递");
            manual.sample(2 * second + second / 2, 0.81, false, true);
            manual.sample(2 * second + second * 3 / 4, 0.80, false, true);
            if (manual.chunkLimit(4, 28) != 28) throw new AssertionError("有回收余量但预生成吞吐恢复过慢");
            System.clearProperty(retained);
            var generation = new TurboBudget(8L << 30);
            generation.sample(second, 0.80, false, true);
            if (generation.chunkLimit(4, 28) != 14) throw new AssertionError("缺少回收读数时不应扩大窗口");
            System.setProperty(retained, "81");
            generation.sample(2 * second, 0.81, false, true);
            if (generation.chunkLimit(4, 28) != 21 || generation.limit(1, 16) != 8) {
                throw new AssertionError("有可用余量时仅应恢复 CPU 在途额度");
            }
            for (int i = 1; i <= 20; i++) {
                System.setProperty(retained, i % 2 == 0 ? "81" : "82");
                generation.sample(2 * second + i * 100_000_000L, i % 2 == 0 ? 0.83 : 0.92, false, true);
                if (generation.chunkLimit(4, 28) != 21) throw new AssertionError("短暂的 Eden 抬升造成窗口振荡");
            }
            System.setProperty(retained, "83");
            generation.sample(5 * second, 0.85, false, true);
            if (generation.chunkLimit(4, 28) != 14) throw new AssertionError("回收后余量不足时应收回额外额度");
            generation.sample(5 * second + 1, 0.94, false, true);
            if (!generation.suspended(5 * second + 1)) throw new AssertionError("采样间隔内达到临界值仍应暂停");
            generation.sample(6 * second, 0.91, false, true);
            if (!generation.suspended(6 * second)) throw new AssertionError("临界区间内提前放行");
            generation.sample(8 * second, 0.91, false, true);
            var probe = new AtomicInteger();
            if (!generation.tryAcquire(probe, 0, 4, 28, 8 * second)) throw new AssertionError("回收后有余量时应允许探测");
            probe.decrementAndGet();
            if (generation.tryAcquire(probe, 0, 4, 28, 8 * second) || !generation.suspended(9 * second)) {
                throw new AssertionError("多个维度重复取得同一探测额度");
            }
            generation.sample(10 * second, 0.96, false, true);
            if (generation.tryAcquire(probe, 0, 4, 28, 10 * second)) throw new AssertionError("旧回收读数掩盖了临界堆用量");
            System.setProperty(heap, "3");
            checkLongPressure(8, 93, 89);
            checkLongPressure(10, 94, 90);
            checkLongPressure(16, 96, 92);
            System.clearProperty(retained);
            System.setProperty(heap, "0");
            AdaptiveChunkController.worldStarting(true);
            try {
                if (!AdaptiveChunkController.generationPriorityActive()
                        || AdaptiveChunkController.recommendedRoadWorkerThreads(14) != 14) {
                    throw new AssertionError("开局预热未取得可用预算");
                }
                System.setProperty(heap, "2");
                if (AdaptiveChunkController.recommendedRoadWorkerThreads(14) != 7) {
                    throw new AssertionError("预热未响应堆压力");
                }
            } finally {
                AdaptiveChunkController.worldStarting(false);
            }
            if (ThreeStageResourceCoordinator.gameplayBuilders(16, 1, 0) != 16
                    || ThreeStageResourceCoordinator.gameplayBuilders(16, 2, 0) != 8
                    || ThreeStageResourceCoordinator.gameplayBuilders(16, 3, 0) != 5
                    || ThreeStageResourceCoordinator.gameplayBuilders(16, 1, 3) != 2) {
                throw new AssertionError("跑图帧率和堆限制未独立生效");
            }
            System.setProperty(heap, "0");
            AdaptiveChunkController.onServerTick(200_000_000L);
            AdaptiveChunkController.onTaskStart();
            try {
                for (String phase : new String[]{"manual-whole", "startup", "line-erdtree-whole", "greatwall-whole", "default"}) {
                    AdaptiveChunkController.configureTask(4, phase);
                    if (!AdaptiveChunkController.generationPriorityActive()
                            || AdaptiveChunkController.generationSamplerThreads(14) != 14
                            || AdaptiveChunkController.filterOpenClAvailablePermits(1, 4) != 1) {
                        throw new AssertionError("帧率或刻耗时影响预生成 " + phase);
                    }
                }
                AdaptiveChunkController.configureTask(4, "teleport-auto");
                if (AdaptiveChunkController.generationPriorityActive()) throw new AssertionError("自动传送误占满速档");
                if (AdaptiveChunkController.generationSamplerThreads(14) != -1) throw new AssertionError("后台任务误占河流预算");
            } finally {
                AdaptiveChunkController.onTaskEnd();
            }
            if (AdaptiveChunkController.generationPriorityActive()) throw new AssertionError("任务结束后未切回跑图");
            if (AdaptiveChunkController.generationSamplerThreads(14) != -1) throw new AssertionError("未释放河流生成预算");
            System.setProperty(heap, "3");
            AdaptiveChunkController.onTaskStart();
            try {
                int expected = Math.max(4, (AdaptiveChunkController.maximumWorkingCount() + 7) / 8);
                for (int i = 0; i < expected; i++) {
                    if (!tryOnce()) throw new AssertionError("紧急信号下仍须允许最低并发");
                }
                if (tryOnce()) throw new AssertionError("Turbo 实际提交路径绕过堆压力");
                if (AdaptiveChunkController.filterOpenClAvailablePermits(4, 4) != 4
                        || AdaptiveChunkController.filterOpenClAvailablePermits(3, 4) != 0) {
                    throw new AssertionError("Turbo 应保留首个设备名额并限制后续借用");
                }
                for (int i = 0; i < expected; i++) AdaptiveChunkController.releasePermit();
            } finally {
                AdaptiveChunkController.onTaskEnd();
            }
        } finally {
            if (oldHeap == null) System.clearProperty(heap);
            else System.setProperty(heap, oldHeap);
            if (oldFrame == null) System.clearProperty(frame);
            else System.setProperty(frame, oldFrame);
            if (oldRetained == null) System.clearProperty(retained);
            else System.setProperty(retained, oldRetained);
        }
        if (VoxyMemoryTuning.dedicatedThreads(1, true) != 1 || !VoxyMemoryTuning.sharedWorkers()) {
            throw new AssertionError("共享模式应尊重 Voxy 扣除 Sodium 后的专用额度");
        }
        VoxyMemoryTuning.dedicatedThreads(1, false);
        if (VoxyMemoryTuning.sharedWorkers()) throw new AssertionError("切回独立模式后应恢复动态调度");
        System.out.println("PASS Turbo: 28/16 -> 21/12 -> 14/8 -> 4/2, probe, recovery, actual admission, Voxy sharing");
    }

    private static void checkLongPressure(int heapGiB, int stop, int resume) {
        var budget = new TurboBudget((long) heapGiB << 30);
        var inFlight = new AtomicInteger(1);
        long second = TimeUnit.SECONDS.toNanos(1);
        System.setProperty("plaincraft.autotune.afterGcPercent", Integer.toString(resume));
        budget.sample(second, stop / 100.0, false, true);
        inFlight.decrementAndGet();
        // 重放四小时内的每个旧探测期限，包含回差区与逐步升高的回收后占用。
        for (int elapsed = 2; elapsed <= 14_400; elapsed += 2) {
            long now = (elapsed + 1) * second;
            int retained = Math.min(98, resume + elapsed / 1_440);
            System.setProperty("plaincraft.autotune.afterGcPercent", Integer.toString(retained));
            budget.sample(now, (retained + 1) / 100.0, false, true);
            if (budget.chunkLimit(4, 32) != 0 || !budget.suspended(now)
                    || budget.tryAcquire(inFlight, 0, 4, 32, now)) {
                throw new AssertionError("持续堆压力下重新发放了区块，elapsed=" + elapsed);
            }
        }
        long recovered = 14_402 * second;
        budget.sample(recovered, (resume - 1) / 100.0, false, true);
        if (budget.chunkLimit(4, 32) != 4 || !budget.tryAcquire(inFlight, 0, 4, 32, recovered)) {
            throw new AssertionError("实际堆已恢复，过期回收读数阻止了低并发恢复");
        }
    }

    private static void checkSparseDeliveries() {
        var deliveries = new VoxyChunkyBackpressure.RecentDeliveries();
        long now = 1;
        for (int i = 0; i < 15; i++) {
            now += 35_000_000;
            deliveries.record(12, 136, now);
            deliveries.drained(now);
        }
        window(false, 0, 15, deliveries.credit(2048, 136, 2, now, false));
        window(true, 0, 20, deliveries.credit(2048, 136, 2, now, true));
        window(false, 0, 21, deliveries.credit(2048, 136, 2, now, true));
        deliveries.record(12, 136, now);
        int credit = deliveries.credit(2048, 136, 2, now, true);
        window(true, 0, 27, credit);
        window(false, 0, 28, credit);
        window(false, 100, 27, deliveries.credit(1948, 136, 2, now, true));
        window(false, 800, 10, deliveries.credit(1248, 136, 2, now, true));
        window(false, 0, 15, deliveries.credit(2048, 136, 2, now + 251_000_000, true));
        deliveries.record(136, 136, now);
        window(false, 0, 15, deliveries.credit(2048, 136, 2, now, true));
        for (int i = 0; i < 16; i++) deliveries.record(12, 136, now);
        window(false, 0, 15, deliveries.credit(2048, 136, 2, now, true));
        deliveries.drained(now);
        window(true, 0, 27, deliveries.credit(2048, 136, 2, now, true));
        deliveries.reset();
        window(false, 0, 15, deliveries.credit(2048, 136, 2, now, true));
        System.out.println("PASS ingest window (2048/136, 2 workers): cold=15, sustained sparse=28, stale/heavy/no drain=15");
    }

    private static void checkCancelledAdmission() throws InterruptedException {
        var owner = new VoxyIngestProgress();
        var blocked = new CountDownLatch(1);
        var stop = new AtomicBoolean();
        var admitted = new AtomicReference<Boolean>();
        AdaptiveChunkController.onTaskStart();
        VoxyChunkyBackpressure.registerIngest(owner, () -> {
            blocked.countDown();
            return 77_069;
        });
        Thread worker = Thread.ofPlatform().daemon().start(() -> {
            try {
                admitted.set(AdaptiveChunkController.awaitPermitUnlessStopped(stop::get));
            } catch (InterruptedException unexpected) {
                throw new AssertionError(unexpected);
            }
        });
        if (!blocked.await(2, TimeUnit.SECONDS)) throw new AssertionError("提交线程未进入回压等待");
        stop.set(true);
        worker.join(2000);
        if (!Boolean.FALSE.equals(admitted.get())) throw new AssertionError("取消后仍在等待或投递了额外区块");
        VoxyIngestBatchScheduler.shutdown(owner, 0);
        if (!AdaptiveChunkController.awaitPermitUnlessStopped(() -> false)) throw new AssertionError("旧任务未取得额度");
        var late = AdaptiveChunkController.chunkCompletion();
        AdaptiveChunkController.onTaskEnd();
        AdaptiveChunkController.onTaskStart();
        int ceiling = AdaptiveChunkController.maximumWorkingCount();
        for (int i = 0; i < ceiling; i++) {
            if (!tryOnce()) throw new AssertionError("新任务缺失额度 " + i);
        }
        late.accept(null);
        if (tryOnce()) throw new AssertionError("旧任务回调归还了新任务额度");
        AdaptiveChunkController.releasePermit();
        if (!tryOnce()) throw new AssertionError("当前任务无法重新申请刚归还的额度");
        for (int i = 0; i < ceiling; i++) AdaptiveChunkController.releasePermit();
        AdaptiveChunkController.onTaskEnd();
        System.out.println("PASS stopped while waiting, late release isolated, hard ceiling=" + ceiling);
    }

    private static boolean tryOnce() throws InterruptedException {
        var attempted = new AtomicBoolean();
        return AdaptiveChunkController.awaitPermitUnlessStopped(() -> attempted.getAndSet(true));
    }

    private static void checkJobTiming() throws InterruptedException {
        var ingest = new VoxyJobTimer();
        var save = new VoxyJobTimer();
        ingest.start(10);
        save.start(11);
        for (int i = 0; i < 32; i++) ingest.start(12 + i);
        var other = new AtomicReference<Long>();
        Thread worker = Thread.ofPlatform().start(() -> other.set(ingest.finish(50)));
        worker.join();
        if (other.get() != -1 || save.finish(51) != 40) {
            throw new AssertionError("其他线程或另一条计时路径取走当前任务");
        }
        for (int i = 31; i >= 0; i--) {
            if (ingest.finish(60) != 60 - (12 + i)) throw new AssertionError("嵌套计时次序错误");
        }
        if (ingest.finish(70) != 60 || ingest.finish(71) != -1) throw new AssertionError("外层计时未清空");
        ingest.start(80);
        if (ingest.finish(80) != 0) throw new AssertionError("相同起止时刻应记作零耗时");
        ingest.start(81);
        ingest.claimed(41);
        ingest.start(82);
        if (ingest.discard() != 0 || ingest.discard() != 41 || ingest.discard() != 0) {
            throw new AssertionError("内层空队列不能结算外层已取出的任务");
        }

        long completed = VoxyIngestBatchScheduler.completedWatermark();
        var owner = new VoxyIngestProgress();
        VoxyIngestBatchScheduler.processStarted();
        VoxySaveBatchScheduler.saveStarted();
        VoxyIngestBatchScheduler.processFinished(owner, () -> {});
        VoxySaveBatchScheduler.saveFinished();
        VoxyIngestBatchScheduler.processFinished(owner, () -> {});
        if (VoxyIngestBatchScheduler.completedWatermark() != completed + 2) {
            throw new AssertionError("缺少开始回调时仍需归还一次摄取额度");
        }
        System.out.println("PASS Voxy job timers: nested, separate workers, save and ingest, unmatched completion");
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
        var owner = new VoxyIngestProgress();
        owner.activate();
        var queue = new ConcurrentLinkedDeque<>();
        Runnable take = () -> owner.pop(queue);
        var service = new Object() {
            private boolean stolen;
            public void execute() {}
            public int numJobs() { return 0; }
            public boolean steal() {
                if (stolen) return false;
                stolen = true;
                return true;
            }
        };
        Runnable submit = () -> {
            owner.add(queue, service);
            VoxyIngestBatchScheduler.submit(owner, service);
        };
        submit.run();
        var error = new IllegalStateException("区块加载失败");
        complete.accept(null, error);
        if (releases.get() != 2 || cause.get() != error) throw new AssertionError("失败时应直接传回原异常");
        complete.accept(null, null);
        if (releases.get() != 2 || !server.isEmpty()) throw new AssertionError("仍有摄取任务时提前释放");

        submit.run();
        VoxyIngestBatchScheduler.runJob(owner, take, () -> {});
        Runnable callback = server.poll(2, TimeUnit.SECONDS);
        if (callback == null || releases.get() != 2) throw new AssertionError("首批完成后应交给服务器执行");
        callback.run();
        VoxyIngestBatchScheduler.runJob(owner, take, () -> {});
        if (releases.get() != 3 || cause.get() != null || !server.isEmpty()) throw new AssertionError("区块票重复释放");
        System.out.println("PASS Chunky ticket release: immediate, failed, deferred, original executor, once");

        long completed = VoxyIngestBatchScheduler.completedWatermark();
        submit.run();
        long target = owner.submitted();
        complete.accept(null, null);
        var failure = new IllegalStateException("Voxy 工作线程失败");
        Runnable fail = () -> { throw failure; };
        Runnable unexpected = () -> { throw new AssertionError("异常退出后不应继续批量处理"); };
        expectFailure(failure, () -> VoxyIngestBatchScheduler.runJob(owner, fail, unexpected));
        if (VoxyIngestBatchScheduler.outstanding() != 1 || owner.settled(target)) {
            throw new AssertionError("取任务失败不能归还额度");
        }
        Runnable claimedFailure = () -> VoxyIngestBatchScheduler.runJob(owner, () -> {
            take.run();
            throw failure;
        }, unexpected);
        expectFailure(failure, claimedFailure);
        if (VoxyIngestBatchScheduler.outstanding() != 0 || !owner.settled(target)
                || VoxyIngestBatchScheduler.completedWatermark() != completed) {
            throw new AssertionError("已出队的异常任务应结清额度，不能计为成功");
        }
        callback = server.poll(2, TimeUnit.SECONDS);
        if (callback == null) throw new AssertionError("已出队的失败任务仍阻塞区块票");
        callback.run();
        if (releases.get() != 4 || !server.isEmpty()) throw new AssertionError("异常路径重复释放区块票");

        // 外层已正常完成，批量取出的下一项失败。第三项仍应占用额度。
        for (int i = 0; i < 3; i++) submit.run();
        VoxyIngestBatchScheduler.setInitialDrainActive(true);
        try {
            expectFailure(failure, () -> VoxyIngestBatchScheduler.runJob(owner, take, claimedFailure));
        } finally {
            VoxyIngestBatchScheduler.setInitialDrainActive(false);
        }
        if (VoxyIngestBatchScheduler.outstanding() != 1
                || VoxyIngestBatchScheduler.completedWatermark() != completed + 1) {
            throw new AssertionError("批量重入异常导致重复结算或漏记外层完成");
        }
        VoxyIngestBatchScheduler.runJob(owner, take, unexpected);
        double saveLatency = SystemPressureMonitor.voxySaveLatencyMillis();
        expectFailure(failure, () -> VoxySaveBatchScheduler.runJob(owner, fail, unexpected));
        VoxySaveBatchScheduler.saveFinished();
        if (SystemPressureMonitor.voxySaveLatencyMillis() != saveLatency) {
            throw new AssertionError("失败保存留下了耗时样本或未收尾的计时");
        }
        VoxySaveBatchScheduler.runJob(owner, () -> {}, unexpected);
        VoxyIngestBatchScheduler.shutdown(owner, 0);
        System.out.println("PASS Voxy job failures: before/after pop, deferred ticket, batch reentry and save");
    }

    private static void checkOutOfOrderAndShutdown() throws InterruptedException {
        var old = new VoxyIngestProgress();
        var current = new VoxyIngestProgress();
        var queue = new ConcurrentLinkedDeque<>();
        var newQueue = new ConcurrentLinkedDeque<>();
        var server = new LinkedBlockingQueue<Runnable>();
        var releases = new AtomicInteger();
        var release = VoxyChunkReleaseGate.afterIngest((v, e) -> releases.incrementAndGet(), server::add);
        var service = new Object() {
            public void execute() {}
            public int numJobs() { return 0; }
        };
        long cancelled = VoxyIngestBatchScheduler.cancelledWatermark();
        VoxyChunkyBackpressure.registerIngest(old, () -> 0);
        old.add(queue, "A");
        release.accept(null, null);
        long first = old.submitted();
        // A 先入队，但 B 先发 execute。领取、完成和取消必须按原队列归属。
        old.add(queue, "B");
        VoxyIngestBatchScheduler.submit(old, service);
        VoxyIngestBatchScheduler.runJob(old, () -> {
            if (!old.pop(queue).equals("A")) throw new AssertionError("领取顺序错误");
            VoxyIngestBatchScheduler.submit(old, service);
            var failure = new IllegalStateException("B 处理失败");
            expectFailure(failure, () -> VoxyIngestBatchScheduler.runJob(old, () -> {
                if (!old.pop(queue).equals("B")) throw new AssertionError("第二次领取顺序错误");
                throw failure;
            }, () -> {}));
            old.add(queue, "C");
            VoxyIngestBatchScheduler.runJob(old, () -> old.pop(queue), () -> {});
            if (old.settled(first) || !server.isEmpty() || old.completed() != 1) {
                throw new AssertionError("后续成功或失败的任务提前放行了 A");
            }
            old.add(queue, "有执行许可");
            VoxyIngestBatchScheduler.submit(old, service);
            old.add(queue, "尚未通知执行器");
            VoxyChunkyBackpressure.registerIngest(current, () -> 0);
            current.add(newQueue, "新服务");
            VoxyIngestBatchScheduler.shutdown(old, 1);
            VoxyIngestBatchScheduler.submit(old, service);
            if (old.settled(first) || old.outstanding() != 1 || old.completed() != 1
                    || VoxyIngestBatchScheduler.cancelledWatermark() != cancelled + 2) {
                throw new AssertionError("关服应只取消未领取任务，保留旧服务仍执行的 A");
            }
        }, () -> {});
        if (!old.settled(old.submitted()) || old.outstanding() != 0 || current.completed() != 0
                || VoxyIngestBatchScheduler.outstanding() != 1 || current.settled(current.submitted())) {
            throw new AssertionError("旧服务尾部完成污染了新服务");
        }
        Runnable callback = server.poll(2, TimeUnit.SECONDS);
        if (callback == null) throw new AssertionError("新服务积压拖延旧票释放");
        callback.run();
        release.accept(null, null);
        if (releases.get() != 1 || !server.isEmpty()) throw new AssertionError("新票提前放行");
        VoxyIngestBatchScheduler.shutdown(current, 1);
        callback = server.poll(2, TimeUnit.SECONDS);
        if (callback == null) throw new AssertionError("关服后的排队任务拖延票释放");
        callback.run();
        if (releases.get() != 2 || current.completed() != 0 || VoxyIngestBatchScheduler.outstanding() != 0) {
            throw new AssertionError("关服错误归还、重复释放或遗留额度");
        }
        System.out.println("PASS Voxy FIFO tickets: out-of-order success/failure, delayed dispatch, closure and replacement");
    }

    private static void checkShutdownBetweenStealAndPop() {
        var jobs = new VoxyIngestProgress();
        var queue = new ConcurrentLinkedDeque<>();
        var service = new Object() {
            public void execute() {}
            public int numJobs() { return 0; }
            public boolean steal() { return true; }
        };
        for (int i = 0; i < 3; i++) {
            jobs.add(queue, i);
            VoxyIngestBatchScheduler.submit(jobs, service);
        }
        long before = VoxyIngestBatchScheduler.cancelledWatermark();
        VoxyIngestBatchScheduler.setInitialDrainActive(true);
        try {
            VoxyIngestBatchScheduler.runJob(jobs, () -> jobs.pop(queue), () -> {
                VoxyIngestBatchScheduler.shutdown(jobs, 1);
                if (jobs.settled(2) || jobs.outstanding() != 1) {
                    throw new AssertionError("排空线程已取得的许可被关服提前取消");
                }
                VoxyIngestBatchScheduler.runJob(jobs, () -> jobs.pop(queue), () -> {});
            });
        } finally {
            VoxyIngestBatchScheduler.setInitialDrainActive(false);
        }
        if (!jobs.settled(3) || jobs.completed() != 2 || jobs.outstanding() != 0
                || VoxyIngestBatchScheduler.cancelledWatermark() != before + 1) {
            throw new AssertionError("关服重复结算排空线程持有的许可");
        }
        System.out.println("PASS Voxy shutdown after steal: 2 completed, 1 cancelled, no leaked or double credit");
    }

    private static void checkIndependentReleaseAndFailedShutdown() throws InterruptedException {
        var old = new VoxyIngestProgress();
        var current = new VoxyIngestProgress();
        var server = new LinkedBlockingQueue<Runnable>();
        var released = new StringBuilder();
        var service = new Object() {
            public void execute() {}
            public int numJobs() { return 0; }
        };
        VoxyChunkyBackpressure.registerIngest(old, () -> 1);
        old.add(new ConcurrentLinkedDeque<>(), "old");
        VoxyIngestBatchScheduler.submit(old, service);
        VoxyChunkReleaseGate.afterIngest((v, e) -> released.append('A'), server::add).accept(null, null);

        var queue = new ConcurrentLinkedDeque<>();
        VoxyChunkyBackpressure.registerIngest(current, () -> 17);
        current.add(queue, "new");
        VoxyIngestBatchScheduler.submit(current, service);
        VoxyChunkReleaseGate.afterIngest((v, e) -> released.append('B'), server::add).accept(null, null);
        VoxyIngestBatchScheduler.runJob(current, () -> current.pop(queue), () -> {});
        Runnable next = server.poll(2, TimeUnit.SECONDS);
        if (next == null) throw new AssertionError("新世界已就绪的票仍在等待旧服务超时");
        next.run();
        if (!"B".contentEquals(released) || old.settled(1)) {
            throw new AssertionError("两个服务的票据未独立放行");
        }

        var failure = new IllegalStateException("Service.shutdown 退出异常");
        long cancelled = VoxyIngestBatchScheduler.cancelledWatermark();
        Runnable close = () -> VoxyIngestBatchScheduler.runShutdown(old, () -> { throw failure; });
        expectFailure(failure, close);
        expectFailure(failure, close);
        next = server.poll(2, TimeUnit.SECONDS);
        if (next == null) throw new AssertionError("异常停机遗留区块票");
        next.run();
        if (!"BA".contentEquals(released) || !server.isEmpty() || !old.closed() || old.outstanding() != 0
                || VoxyIngestBatchScheduler.cancelledWatermark() != cancelled + 1
                || VoxyIngestProgress.current() != current || VoxyChunkyBackpressure.currentBacklog() != 17) {
            throw new AssertionError("异常退出重复取消、污染替代服务或遗留未完成任务");
        }
        VoxyIngestBatchScheduler.runShutdown(current, () -> VoxyIngestBatchScheduler.shutdown(current, 0));
        if (VoxyIngestProgress.current() != null || VoxyChunkyBackpressure.currentBacklog() != 0) {
            throw new AssertionError("正常停机后仍持有摄取服务");
        }
        System.out.println("PASS Voxy service-local tickets: new before old, failed shutdown twice, cancelled once");
    }

    private static void checkIngestPressureReplacement() {
        var old = new VoxyIngestProgress();
        var current = new VoxyIngestProgress();
        var queue = new ConcurrentLinkedDeque<>();
        int high = VoxyChunkyBackpressure.highWatermarkSections();
        var service = new Object() {
            boolean switchDuringRead;
            public void execute() {}
            public int numJobs() {
                if (switchDuringRead) VoxyChunkyBackpressure.registerIngest(current, () -> 0);
                return queue.size();
            }
        };
        VoxyChunkyBackpressure.registerIngest(old, service::numJobs);
        for (int i = 0; i <= high; i++) {
            old.add(queue, service);
            VoxyIngestBatchScheduler.submit(old, service);
        }
        Runnable finishOne = () -> VoxyIngestBatchScheduler.runJob(old, () -> old.pop(queue), () -> {});
        finishOne.run();
        if (!VoxyIngestProgress.backlogHigh() || VoxyIngestBatchScheduler.pressureRatio() != 1.0) {
            throw new AssertionError("旧服务未达到高水位");
        }

        VoxyChunkyBackpressure.registerIngest(current, () -> 0);
        double inherited = VoxyIngestBatchScheduler.pressureRatio();
        // 在旧服务读取积压的中途再切换一次，覆盖取数后才返回的旧样本。
        VoxyChunkyBackpressure.registerIngest(old, service::numJobs);
        service.switchDuringRead = true;
        for (int i = 1; i < 32; i++) finishOne.run();
        VoxyIngestBatchScheduler.shutdown(old, queue.size());
        double late = VoxyIngestBatchScheduler.pressureRatio();
        if (VoxyIngestProgress.current() != current || VoxyIngestProgress.backlogHigh() || inherited != 0 || late != 0) {
            throw new AssertionError("Idle ingest pressure: inherited=" + inherited + ", late=" + late);
        }
        VoxyIngestBatchScheduler.shutdown(current, 0);
        System.out.println("PASS Voxy ingest pressure: high=" + high + ", inherited=" + inherited + ", late=" + late);
    }

    private static void checkSaveShutdown() {
        var calls = new AtomicInteger();
        var service = new Object() {
            public void execute() { calls.incrementAndGet(); }
            public int numJobs() { return 0; }
        };
        var failure = new IllegalStateException("保存退出异常");
        for (boolean failRead : new boolean[]{false, true}) {
            var old = new VoxySaveBatchScheduler.Session();
            var current = new VoxySaveBatchScheduler.Session();
            old.register(() -> {
                current.register(() -> 23);
                if (failRead) throw failure;
                return 8192;
            });
            VoxySaveBatchScheduler.submit(old, service, () -> {});
            if (VoxySaveBackpressure.currentBacklog() != 0 || VoxySaveBackpressure.currentBacklog() != 23) {
                throw new AssertionError("旧保存服务的读数或异常覆盖了新服务");
            }
            expectFailure(failure, () -> old.runShutdown(() -> { throw failure; }));
            int before = calls.get();
            old.register(() -> 999);
            VoxySaveBatchScheduler.submit(old, service, () -> {});
            old.runShutdown(() -> {});
            if (calls.get() != before || VoxySaveBackpressure.currentBacklog() != 23) {
                throw new AssertionError("已关闭的保存服务重新注册或注销了新世界");
            }
            VoxySaveBatchScheduler.submit(current, service, () -> {});
            current.runShutdown(() -> {});
            if (VoxySaveBackpressure.currentBacklog() != 0 || VoxySaveBackpressure.pressureRatio() != 0) {
                throw new AssertionError("保存服务退出后仍保留积压供应器或压力读数");
            }
        }
        System.out.println("PASS Voxy save cleanup: replacement during read, stale failure, late dispatch, closure");
    }

    private static void checkDispatchDuringSaveDrain() throws InterruptedException {
        var old = new VoxySaveBatchScheduler.Session();
        var current = new VoxySaveBatchScheduler.Session();
        var reading = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        var dispatched = new CountDownLatch(1);
        var slow = new Object() {
            public void execute() {}
            public int numJobs() throws InterruptedException {
                reading.countDown();
                resume.await();
                return 0;
            }
        };
        var foreground = new Object() {
            public void execute() { dispatched.countDown(); }
        };
        VoxySaveBatchScheduler.submit(old, slow, () -> {});
        VoxySaveBatchScheduler.setInitialDrainActive(true);
        Thread sample = Thread.ofPlatform().daemon().start(VoxySaveBatchScheduler::requestEmergencyDrain);
        try {
            if (!reading.await(2, TimeUnit.SECONDS)) throw new AssertionError("旧保存队列未进入排空采样");
            VoxySaveBatchScheduler.setInitialDrainActive(false);
            Thread.ofPlatform().daemon().start(() -> VoxySaveBatchScheduler.submit(current, foreground, () -> {}));
            if (!dispatched.await(2, TimeUnit.SECONDS) || VoxySaveBatchScheduler.pending(current) != 0) {
                throw new AssertionError("普通跑图提交等待了其他服务的积压采样");
            }
        } finally {
            VoxySaveBatchScheduler.setInitialDrainActive(false);
            resume.countDown();
            sample.join(2000);
            old.runShutdown(() -> {});
            current.runShutdown(() -> {});
        }
        System.out.println("PASS Voxy foreground dispatch while another save service is blocked");
    }

    private static void expectFailure(RuntimeException expected, Runnable action) {
        try {
            action.run();
            throw new AssertionError("任务异常被吞掉");
        } catch (RuntimeException failure) {
            if (failure != expected) throw failure;
        }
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
