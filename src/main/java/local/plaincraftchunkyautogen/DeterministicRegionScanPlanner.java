/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

public final class DeterministicRegionScanPlanner {
    private static final int REGION_SIZE = 32;
    private static final int CHUNK_COUNT = 1024;
    private static final int WORKERS = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 4));
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(WORKERS, runnable -> {
        Thread thread = new Thread(runnable, "PlainCraft Huge Trees deterministic filter");
        thread.setDaemon(true);
        thread.setPriority(4);
        return thread;
    });
    private static final AtomicLong PLANS = new AtomicLong();
    private static final AtomicLong CANDIDATES = new AtomicLong();
    private static final AtomicLong SELECTED = new AtomicLong();
    private static final AtomicLong PLAN_NANOS = new AtomicLong();

    private DeterministicRegionScanPlanner() {
    }

    public static boolean[] prepare(long l, int n, int n2, int n3, SeedSampler seedSampler) {
        int n4 = Math.max(0, Math.min(100, n3));
        boolean[] blArray = new boolean[1024];
        long l2 = System.nanoTime();
        if (WORKERS == 1) {
            DeterministicRegionScanPlanner.fill(blArray, l, n, n2, n4, seedSampler, 0, 1024);
        } else {
            int n5;
            int n6;
            int n7 = (1024 + WORKERS - 1) / WORKERS;
            ArrayList<CompletableFuture<Void>> arrayList = new ArrayList<CompletableFuture<Void>>(WORKERS);
            for (int i = 0; i < WORKERS && (n6 = i * n7) < (n5 = Math.min(1024, n6 + n7)); ++i) {
                arrayList.add(CompletableFuture.runAsync(() -> DeterministicRegionScanPlanner.fill(blArray, l, n, n2, n4, seedSampler, n6, n5), EXECUTOR));
            }
            CompletableFuture.allOf((CompletableFuture[])arrayList.toArray(CompletableFuture[]::new)).join();
        }
        long l3 = 0L;
        for (boolean bl : blArray) {
            if (!bl) continue;
            ++l3;
        }
        PLANS.incrementAndGet();
        CANDIDATES.addAndGet(1024L);
        SELECTED.addAndGet(l3);
        PLAN_NANOS.addAndGet(System.nanoTime() - l2);
        return blArray;
    }

    static boolean[] prepareSequential(long l, int n, int n2, int n3, SeedSampler seedSampler) {
        boolean[] blArray = new boolean[1024];
        DeterministicRegionScanPlanner.fill(blArray, l, n, n2, Math.max(0, Math.min(100, n3)), seedSampler, 0, 1024);
        return blArray;
    }

    public static int chunkX(int n, int n2) {
        return n * 32 + n2 / 32;
    }

    public static int chunkZ(int n, int n2) {
        return n * 32 + n2 % 32;
    }

    public static long plans() {
        return PLANS.get();
    }

    public static long candidates() {
        return CANDIDATES.get();
    }

    public static long selected() {
        return SELECTED.get();
    }

    public static long planNanos() {
        return PLAN_NANOS.get();
    }

    public static void resetTelemetry() {
        PLANS.set(0L);
        CANDIDATES.set(0L);
        SELECTED.set(0L);
        PLAN_NANOS.set(0L);
    }

    private static void fill(boolean[] blArray, long l, int n, int n2, int n3, SeedSampler seedSampler, int n4, int n5) {
        double d = (double)n3 * 0.01;
        for (int i = n4; i < n5; ++i) {
            int n6;
            int n7 = DeterministicRegionScanPlanner.chunkX(n, i);
            long l2 = l ^ (long)n7 * 341873128712L + (long)(n6 = DeterministicRegionScanPlanner.chunkZ(n2, i)) * 132897987541L;
            blArray[i] = seedSampler.sample(l2) < d;
        }
    }

    @FunctionalInterface
    public static interface SeedSampler {
        public double sample(long var1);
    }
}

