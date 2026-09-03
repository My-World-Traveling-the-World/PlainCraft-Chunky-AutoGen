/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.DetailedDetectionStateIndex;
import local.plaincraftchunkyautogen.HugeTreeRegionCoordinator;
import local.plaincraftchunkyautogen.TreePlacerRegionIndex;

public final class HugeTreeRegionPrewarmer {
    private static final int MAXIMUM_QUEUE = 64;
    private static final Set<String> OBSERVED = ConcurrentHashMap.newKeySet();
    private static final Set<String> COMPLETED_REGIONS = ConcurrentHashMap.newKeySet();
    private static final AtomicLong SCHEDULED = new AtomicLong();
    private static final AtomicLong COMPLETED = new AtomicLong();
    private static final AtomicLong PREWARM_NANOS = new AtomicLong();
    private static final ThreadPoolExecutor EXECUTOR = new ThreadPoolExecutor(1, 1, 30L, TimeUnit.SECONDS, new ArrayBlockingQueue<Runnable>(64), runnable -> {
        Thread thread = new Thread(runnable, "PlainCraft Huge Trees region prewarmer");
        thread.setDaemon(true);
        thread.setPriority(4);
        return thread;
    }, new ThreadPoolExecutor.AbortPolicy());

    private HugeTreeRegionPrewarmer() {
    }

    public static void observe(String string, String string2, int n, int n2) {
        int n3 = n >> 5;
        int n4 = n2 >> 5;
        for (int i = -1; i <= 1; ++i) {
            for (int j = -1; j <= 1; ++j) {
                HugeTreeRegionPrewarmer.schedule(string, string2, n3 + i, n4 + j);
            }
        }
    }

    public static void observeChunkySubmission(Object object) {
    }

    static void observeChunkySubmission(int n, int n2) {
    }

    public static void clear() {
        OBSERVED.clear();
        COMPLETED_REGIONS.clear();
        EXECUTOR.getQueue().clear();
    }

    public static void resetTelemetry() {
        SCHEDULED.set(0L);
        COMPLETED.set(0L);
        PREWARM_NANOS.set(0L);
        COMPLETED_REGIONS.clear();
    }

    public static long scheduled() {
        return SCHEDULED.get();
    }

    public static long completed() {
        return COMPLETED.get();
    }

    public static long prewarmNanos() {
        return PREWARM_NANOS.get();
    }

    public static int uniqueCompletedRegions() {
        return COMPLETED_REGIONS.size();
    }

    public static void recordUse(String string, String string2, int n, int n2) {
    }

    static void awaitIdleForTest() throws InterruptedException {
        long l = System.nanoTime() + 5000000000L;
        while (!(EXECUTOR.getQueue().isEmpty() && EXECUTOR.getActiveCount() == 0 || System.nanoTime() >= l)) {
            Thread.sleep(5L);
        }
    }

    private static boolean schedule(String string, String string2, int n, int n2) {
        String string3 = HugeTreeRegionPrewarmer.key(string, string2, n, n2);
        if (!OBSERVED.add(string3)) {
            return false;
        }
        try {
            EXECUTOR.execute(() -> HugeTreeRegionPrewarmer.prewarm(string3, string, string2, n, n2));
            SCHEDULED.incrementAndGet();
            return true;
        }
        catch (RuntimeException runtimeException) {
            OBSERVED.remove(string3);
            return false;
        }
    }

    private static String key(String string, String string2, int n, int n2) {
        return string + "|" + string2 + "|" + n + "," + n2;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void prewarm(String string, String string2, String string3, int n, int n2) {
        long l = System.nanoTime();
        try {
            Path path = Path.of(string2, new String[0]);
            HugeTreeRegionCoordinator.preloadRegion(path, string3, n, n2);
            TreePlacerRegionIndex.prewarmRegion(path, string3, n, n2);
            DetailedDetectionStateIndex.prewarmRegion(path, string3, n, n2);
            if (COMPLETED_REGIONS.add(string)) {
                COMPLETED.incrementAndGet();
            }
        }
        catch (Throwable throwable) {
            OBSERVED.remove(string);
            System.err.println("[PlainCraft Chunky AutoGen] Huge Trees region prewarm deferred for " + string3 + " " + n + "," + n2 + ": " + String.valueOf(throwable));
        }
        finally {
            PREWARM_NANOS.addAndGet(System.nanoTime() - l);
        }
    }
}

