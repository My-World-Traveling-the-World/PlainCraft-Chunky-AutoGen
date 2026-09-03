/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.IntegratedServerPauseBridge;

public final class ChunkyHeapEmergencyGate {
    private static final double ENTER_HEAP_RATIO = 0.91;
    private static final double RECOVERY_HEAP_RATIO = 0.84;
    private static final long POLL_NANOS = 50000000L;
    private static final long LOADED_SAMPLE_NANOS = 500000000L;
    private static final long LOG_INTERVAL_NANOS = 5000000000L;
    private static final MemoryMXBean MEMORY = ManagementFactory.getMemoryMXBean();
    private static final AtomicBoolean ACTIVE = new AtomicBoolean();
    private static volatile long activeSinceNanos;
    private static volatile long lastLogNanos;
    private static volatile long lastLoadedSampleNanos;
    private static volatile int entryLoadedChunks;
    private static volatile int currentLoadedChunks;

    private ChunkyHeapEmergencyGate() {
    }

    public static void awaitRecovery() {
        double d = ChunkyHeapEmergencyGate.heapRatio();
        if (!ACTIVE.get()) {
            if (!ChunkyHeapEmergencyGate.shouldEnterForTest(AdaptiveChunkController.hasActiveTasks(), d)) {
                return;
            }
            ChunkyHeapEmergencyGate.enter(d);
        }
        while (AdaptiveChunkController.hasActiveTasks() && ACTIVE.get()) {
            int n;
            long l = System.nanoTime();
            d = ChunkyHeapEmergencyGate.heapRatio();
            if (ChunkyHeapEmergencyGate.canRecoverForTest(d, entryLoadedChunks, n = ChunkyHeapEmergencyGate.sampleLoadedChunks(l))) {
                ChunkyHeapEmergencyGate.release(d, n, l, "heap and loaded chunks recovered");
                return;
            }
            if (l - lastLogNanos >= 5000000000L) {
                lastLogNanos = l;
                ChunkyHeapEmergencyGate.logState("waiting", d, n, l);
            }
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            LockSupport.parkNanos(50000000L);
        }
        if (!AdaptiveChunkController.hasActiveTasks()) {
            ChunkyHeapEmergencyGate.release(ChunkyHeapEmergencyGate.heapRatio(), currentLoadedChunks, System.nanoTime(), "Chunky task ended");
        }
    }

    static boolean shouldEnterForTest(boolean bl, double d) {
        return bl && d >= 0.91;
    }

    static boolean canRecoverForTest(double d, int n, int n2) {
        if (d > 0.84) {
            return false;
        }
        return n < 0 || n2 < 0 || n2 <= n;
    }

    private static void enter(double d) {
        long l;
        if (!ACTIVE.compareAndSet(false, true)) {
            return;
        }
        activeSinceNanos = l = System.nanoTime();
        lastLogNanos = l;
        lastLoadedSampleNanos = 0L;
        currentLoadedChunks = entryLoadedChunks = ChunkyHeapEmergencyGate.loadedChunks();
        ChunkyHeapEmergencyGate.logState("entered; new Chunky admissions=0", d, entryLoadedChunks, l);
    }

    private static void release(double d, int n, long l, String string) {
        if (!ACTIVE.compareAndSet(true, false)) {
            return;
        }
        double d2 = (double)Math.max(0L, l - activeSinceNanos) / 1.0E9;
        System.out.printf(Locale.ROOT, "[PlainCraft Chunky AutoGen] Heap emergency gate released: reason=%s, heap=%.1f%%, loadedChunks=%d, held=%.1fs.%n", string, d * 100.0, n, d2);
        entryLoadedChunks = -1;
        currentLoadedChunks = -1;
        activeSinceNanos = 0L;
        lastLoadedSampleNanos = 0L;
    }

    private static void logState(String string, double d, int n, long l) {
        double d2 = activeSinceNanos == 0L ? 0.0 : (double)Math.max(0L, l - activeSinceNanos) / 1.0E9;
        System.out.printf(Locale.ROOT, "[PlainCraft Chunky AutoGen] Heap emergency gate %s: heap=%.1f%%, loadedChunks=%d, entryLoaded=%d, ESC-keepalive=%s, held=%.1fs; recovery<=%.0f%%.%n", string, d * 100.0, n, entryLoadedChunks, IntegratedServerPauseBridge.active(), d2, 84.0);
    }

    private static int sampleLoadedChunks(long l) {
        if (lastLoadedSampleNanos == 0L || l - lastLoadedSampleNanos >= 500000000L) {
            lastLoadedSampleNanos = l;
            currentLoadedChunks = ChunkyHeapEmergencyGate.loadedChunks();
        }
        return currentLoadedChunks;
    }

    private static double heapRatio() {
        MemoryUsage memoryUsage = MEMORY.getHeapMemoryUsage();
        long l = memoryUsage.getMax() > 0L ? memoryUsage.getMax() : memoryUsage.getCommitted();
        return l > 0L ? (double)Math.max(0L, memoryUsage.getUsed()) / (double)l : 0.0;
    }

    private static int loadedChunks() {
        try {
            Class<?> clazz = Class.forName("net.minecraft.class_310");
            Object object = clazz.getMethod("method_1551", new Class[0]).invoke(null, new Object[0]);
            if (object == null) {
                return -1;
            }
            Object object2 = clazz.getMethod("method_1576", new Class[0]).invoke(object, new Object[0]);
            if (object2 == null) {
                return -1;
            }
            Object object3 = object2.getClass().getMethod("method_3738", new Class[0]).invoke(object2, new Object[0]);
            if (!(object3 instanceof Iterable)) {
                return -1;
            }
            Iterable iterable = (Iterable)object3;
            int n = 0;
            for (Object t : iterable) {
                Object object4;
                Method method;
                Object object5;
                if (t == null || (object5 = (method = t.getClass().getMethod("method_14178", new Class[0])).invoke(t, new Object[0])) == null || !((object4 = object5.getClass().getMethod("method_14151", new Class[0]).invoke(object5, new Object[0])) instanceof Number)) continue;
                Number number = (Number)object4;
                n += Math.max(0, number.intValue());
            }
            return n;
        }
        catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
            return -1;
        }
    }

    static {
        entryLoadedChunks = -1;
        currentLoadedChunks = -1;
    }
}

