/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.level.ChunkPos
 *  net.minecraft.world.level.chunk.ChunkAccess
 *  net.minecraft.world.level.chunk.status.ChunkStatus
 *  net.minecraft.world.level.chunk.status.ChunkStep
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReferenceArray;
import local.plaincraftchunkyautogen.DiagnosticLog;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;

public final class ChunkStatusStageTelemetry {
    private static final int MAX_STAGES = 32;
    private static final int SAMPLE_MASK = 63;
    private static final ThreadLocal<LocalState> LOCAL = ThreadLocal.withInitial(LocalState::new);
    private static final AtomicInteger ACTIVE_SURFACE_STAGES = new AtomicInteger();
    private static volatile Epoch CURRENT = new Epoch();

    private ChunkStatusStageTelemetry() {
    }

    public static void reset() {
        CURRENT = new Epoch();
        ACTIVE_SURFACE_STAGES.set(0);
    }

    public static void begin(ChunkStep chunkStep, ChunkAccess chunkAccess) {
        boolean bl;
        int n;
        Epoch epoch = CURRENT;
        LocalState localState = LOCAL.get();
        Counters counters = localState.counters(epoch);
        ChunkStatus chunkStatus = chunkStep.comp_2803();
        int n2 = n = ChunkStatusStageTelemetry.stageIndexForTest(chunkStatus.method_16559());
        counters.calls[n2] = counters.calls[n2] + 1L;
        String string = epoch.names.get(n);
        if (string == null) {
            string = chunkStatus.method_60550();
            epoch.names.compareAndSet(n, null, string);
        }
        localState.surfaceStage = bl = "minecraft:surface".equals(string);
        if (bl) {
            ACTIVE_SURFACE_STAGES.incrementAndGet();
        }
        ChunkPos chunkPos = chunkAccess.method_12004();
        if (!ChunkStatusStageTelemetry.sampledForTest(chunkPos.field_9181, chunkPos.field_9180, n)) {
            localState.activeStage = -1;
            localState.startedNanos = 0L;
            return;
        }
        int n3 = n;
        counters.samples[n3] = counters.samples[n3] + 1L;
        localState.activeStage = n;
        localState.startedNanos = System.nanoTime();
    }

    public static void finish(CompletableFuture<?> completableFuture) {
        LocalState localState = LOCAL.get();
        if (localState.surfaceStage) {
            localState.surfaceStage = false;
            ACTIVE_SURFACE_STAGES.decrementAndGet();
        }
        int n = localState.activeStage;
        long l = localState.startedNanos;
        localState.activeStage = -1;
        localState.startedNanos = 0L;
        if (n < 0 || l == 0L) {
            return;
        }
        Counters counters = localState.counters;
        long l2 = Math.max(0L, System.nanoTime() - l);
        int n2 = n;
        counters.dispatchNanos[n2] = counters.dispatchNanos[n2] + l2;
        counters.dispatchMaxNanos[n] = Math.max(counters.dispatchMaxNanos[n], l2);
        if (completableFuture == null) {
            counters.recordCompletion(n, l2, true);
            return;
        }
        completableFuture.whenComplete((object, throwable) -> counters.recordCompletion(n, Math.max(0L, System.nanoTime() - l), throwable != null));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void logTelemetry() {
        Object object;
        Epoch epoch = CURRENT;
        long[] lArray = new long[32];
        long[] lArray2 = new long[32];
        long[] lArray3 = new long[32];
        long[] lArray4 = new long[32];
        long[] lArray5 = new long[32];
        long[] lArray6 = new long[32];
        long[] lArray7 = new long[32];
        int n = 0;
        for (Counters counters : epoch.counters) {
            ++n;
            object = counters;
            synchronized (object) {
                for (int i = 0; i < 32; ++i) {
                    int n2 = i;
                    lArray[n2] = lArray[n2] + counters.calls[i];
                    int n3 = i;
                    lArray2[n3] = lArray2[n3] + counters.samples[i];
                    int n4 = i;
                    lArray3[n4] = lArray3[n4] + counters.dispatchNanos[i];
                    lArray4[i] = Math.max(lArray4[i], counters.dispatchMaxNanos[i]);
                    int n5 = i;
                    lArray5[n5] = lArray5[n5] + counters.completeNanos[i];
                    lArray6[i] = Math.max(lArray6[i], counters.completeMaxNanos[i]);
                    int n6 = i;
                    lArray7[n6] = lArray7[n6] + counters.failures[i];
                }
            }
        }
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Sampled ChunkStatus telemetry: rate=1/64, workerStates=%d.%n", n);
        boolean bl = false;
        for (int i = 0; i < 32; ++i) {
            if (lArray[i] == 0L) continue;
            bl = true;
            object = epoch.names.get(i);
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] chunkStatus=%s calls=%d samples=%d dispatch=%.3fms avg/%.3fms max, complete=%.3fms avg/%.3fms max, failures=%d.%n", object == null ? Integer.toString(i) : object, lArray[i], lArray2[i], ChunkStatusStageTelemetry.averageMillis(lArray3[i], lArray2[i]), ChunkStatusStageTelemetry.millis(lArray4[i]), ChunkStatusStageTelemetry.averageMillis(lArray5[i], lArray2[i]), ChunkStatusStageTelemetry.millis(lArray6[i]), lArray7[i]);
        }
        if (!bl) {
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] ChunkStatus telemetry has no calls; inspect Mixin self-audit.%n", new Object[0]);
        }
    }

    public static boolean surfaceStageActive() {
        return ACTIVE_SURFACE_STAGES.get() > 0;
    }

    static int stageIndexForTest(int n) {
        return Math.max(0, Math.min(31, n));
    }

    static boolean sampledForTest(int n, int n2, int n3) {
        long l = (long)n * 341873128712L ^ (long)n2 * 132897987541L ^ (long)n3 * -7046029254386353131L;
        l ^= l >>> 33;
        l *= -49064778989728563L;
        l ^= l >>> 33;
        l *= -4265267296055464877L;
        return ((l ^= l >>> 33) & 0x3FL) == 0L;
    }

    private static double averageMillis(long l, long l2) {
        return l2 == 0L ? 0.0 : (double)l / 1000000.0 / (double)l2;
    }

    private static double millis(long l) {
        return (double)l / 1000000.0;
    }

    private static final class Epoch {
        final ConcurrentLinkedQueue<Counters> counters = new ConcurrentLinkedQueue();
        final AtomicReferenceArray<String> names = new AtomicReferenceArray(32);

        private Epoch() {
        }
    }

    private static final class LocalState {
        Epoch epoch;
        Counters counters;
        int activeStage = -1;
        long startedNanos;
        boolean surfaceStage;

        private LocalState() {
        }

        Counters counters(Epoch epoch) {
            if (this.epoch != epoch) {
                this.epoch = epoch;
                this.counters = new Counters();
                epoch.counters.add(this.counters);
                this.activeStage = -1;
                this.startedNanos = 0L;
                this.surfaceStage = false;
            }
            return this.counters;
        }
    }

    private static final class Counters {
        final long[] calls = new long[32];
        final long[] samples = new long[32];
        final long[] dispatchNanos = new long[32];
        final long[] dispatchMaxNanos = new long[32];
        final long[] completeNanos = new long[32];
        final long[] completeMaxNanos = new long[32];
        final long[] failures = new long[32];

        private Counters() {
        }

        synchronized void recordCompletion(int n, long l, boolean bl) {
            int n2 = n;
            this.completeNanos[n2] = this.completeNanos[n2] + l;
            this.completeMaxNanos[n] = Math.max(this.completeMaxNanos[n], l);
            if (bl) {
                int n3 = n;
                this.failures[n3] = this.failures[n3] + 1L;
            }
        }
    }
}

