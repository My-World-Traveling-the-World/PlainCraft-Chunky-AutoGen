/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.SystemPressureMonitor;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;

public final class VoxySaveBatchScheduler {
    private static final int MINIMUM_BATCH_SIZE = 4;
    private static final int MAXIMUM_BATCH_SIZE = 32;
    private static final long MAX_DELAY_MICROS = 1500L;
    private static final Map<Object, State> STATES = Collections.synchronizedMap(new WeakHashMap());
    private static final ScheduledExecutorService FLUSHER = Executors.newSingleThreadScheduledExecutor(new DaemonFactory());
    private static final ExecutorService EMERGENCY_DRAINERS = Executors.newFixedThreadPool(4, new EmergencyDaemonFactory());
    private static final ThreadLocal<Boolean> DRAINING = ThreadLocal.withInitial(() -> false);
    private static volatile Method executeMethod;
    private static volatile Method stealMethod;
    private static volatile Method numJobsMethod;
    private static volatile int currentBatchSize;
    private static volatile long lastBatchAdjustmentNanos;
    private static volatile boolean initialDrainActive;
    private static final ThreadLocal<ArrayDeque<Long>> SAVE_TIMINGS;
    private static final AtomicLong SAVE_CALLS;
    private static final AtomicLong SAVE_NANOS;

    private VoxySaveBatchScheduler() {
    }

    public static void submit(Object object, Object object2, Runnable runnable) {
        int n;
        State state = VoxySaveBatchScheduler.state(object, object2);
        state.processJob = runnable;
        if (!VoxySaveBatchScheduler.accelerated()) {
            VoxySaveBatchScheduler.invokeExecute(object2, 1);
            return;
        }
        int n2 = state.pending.incrementAndGet();
        if (n2 >= (n = VoxySaveBatchScheduler.batchSize(state.service))) {
            VoxySaveBatchScheduler.flush(state);
        } else if (state.scheduled.compareAndSet(false, true)) {
            FLUSHER.schedule(() -> {
                state.scheduled.set(false);
                VoxySaveBatchScheduler.flush(state);
            }, 1500L, TimeUnit.MICROSECONDS);
        }
        VoxySaveBatchScheduler.updateEmergencyWorkers(state);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static int pending(Object object) {
        Map<Object, State> map = STATES;
        synchronized (map) {
            State state = STATES.get(object);
            return state == null ? 0 : state.pending.get();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void flushOwner(Object object) {
        State state;
        Map<Object, State> map = STATES;
        synchronized (map) {
            state = STATES.get(object);
        }
        if (state != null) {
            VoxySaveBatchScheduler.flush(state);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void drainBatch(Object object, Runnable runnable) {
        State state;
        if (!VoxySaveBatchScheduler.accelerated() || DRAINING.get().booleanValue()) {
            return;
        }
        Map<Object, State> map = STATES;
        synchronized (map) {
            state = STATES.get(object);
        }
        if (state == null) {
            return;
        }
        DRAINING.set(true);
        try {
            int n = VoxySaveBatchScheduler.batchSize(state.service);
            for (int i = 1; i < n && VoxySaveBatchScheduler.steal(state.service); ++i) {
                runnable.run();
            }
        }
        finally {
            DRAINING.remove();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void requestEmergencyDrain() {
        if (!VoxySaveBatchScheduler.accelerated()) {
            return;
        }
        Map<Object, State> map = STATES;
        synchronized (map) {
            for (State state : STATES.values()) {
                VoxySaveBatchScheduler.updateEmergencyWorkers(state);
            }
        }
    }

    public static void saveStarted() {
        SAVE_TIMINGS.get().push(System.nanoTime());
    }

    public static void saveFinished() {
        ArrayDeque<Long> arrayDeque = SAVE_TIMINGS.get();
        if (!arrayDeque.isEmpty()) {
            long l = System.nanoTime() - arrayDeque.pop();
            SAVE_CALLS.incrementAndGet();
            SAVE_NANOS.addAndGet(l);
            SystemPressureMonitor.recordVoxySaveLatency(l);
        }
        if (arrayDeque.isEmpty()) {
            SAVE_TIMINGS.remove();
        }
        VoxySaveBatchScheduler.requestEmergencyDrain();
    }

    public static int currentBatchSize() {
        return currentBatchSize;
    }

    public static void resetTelemetry() {
        SAVE_CALLS.set(0L);
        SAVE_NANOS.set(0L);
    }

    public static void logTelemetry() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Voxy save telemetry: jobs=%d/%.1fms, batch=%d, finalPressure=%.2f.%n", SAVE_CALLS.get(), (double)SAVE_NANOS.get() / 1000000.0, currentBatchSize, VoxySaveBackpressure.pressureRatio());
    }

    public static void setInitialDrainActive(boolean bl) {
        initialDrainActive = bl;
    }

    private static boolean accelerated() {
        return !AdaptiveChunkController.foregroundActivityForScheduling() && (initialDrainActive || AdaptiveChunkController.turboModeActive());
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static State state(Object object, Object object3) {
        Map<Object, State> map = STATES;
        synchronized (map) {
            return STATES.computeIfAbsent(object, object2 -> new State(object3));
        }
    }

    private static void updateEmergencyWorkers(State state) {
        int n;
        state.targetEmergencyWorkers = n = VoxySaveBatchScheduler.emergencyWorkerTarget(state);
        int n2 = state.activeEmergencyWorkers.get();
        if (n != state.lastLoggedEmergencyTarget) {
            state.lastLoggedEmergencyTarget = n;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Voxy emergency save workers=%d, jobs=%d, save-ewma=%.2fms.%n", n, VoxySaveBatchScheduler.numJobs(state.service) + state.pending.get(), SystemPressureMonitor.voxySaveLatencyMillis());
        }
        while (n2 < n) {
            if (!state.activeEmergencyWorkers.compareAndSet(n2, n2 + 1)) {
                n2 = state.activeEmergencyWorkers.get();
                continue;
            }
            EMERGENCY_DRAINERS.execute(() -> VoxySaveBatchScheduler.emergencyDrain(state));
            ++n2;
        }
    }

    private static int emergencyWorkerTarget(State state) {
        int n;
        Runnable runnable = state.processJob;
        if (runnable == null || !VoxySaveBatchScheduler.accelerated()) {
            return 0;
        }
        int n2 = VoxySaveBatchScheduler.numJobs(state.service) + state.pending.get();
        if (n2 < (n = VoxySaveBackpressure.highWatermarkSections())) {
            return 0;
        }
        double d = SystemPressureMonitor.voxySaveLatencyMillis();
        double d2 = SystemPressureMonitor.cpuLoad();
        if (d >= 45.0 || d2 >= 0.98) {
            return 0;
        }
        if (d >= 25.0 || d2 >= 0.94) {
            return 1;
        }
        if (n2 >= n * 2 && d < 10.0 && d2 < 0.88) {
            return 4;
        }
        if (n2 >= n * 3 / 2 && d < 15.0 && d2 < 0.92) {
            return 3;
        }
        return 2;
    }

    private static void emergencyDrain(State state) {
        DRAINING.set(true);
        try {
            VoxySaveBatchScheduler.flush(state);
            int n = 0;
            while (VoxySaveBatchScheduler.accelerated() && state.processJob != null && state.activeEmergencyWorkers.get() <= state.targetEmergencyWorkers && VoxySaveBatchScheduler.numJobs(state.service) + state.pending.get() > VoxySaveBackpressure.resumeWatermarkSections() && VoxySaveBatchScheduler.steal(state.service)) {
                state.processJob.run();
                if ((++n & 7) != 0) continue;
                state.targetEmergencyWorkers = VoxySaveBatchScheduler.emergencyWorkerTarget(state);
            }
        }
        finally {
            DRAINING.remove();
            state.activeEmergencyWorkers.decrementAndGet();
            FLUSHER.schedule(() -> VoxySaveBatchScheduler.updateEmergencyWorkers(state), 1L, TimeUnit.MILLISECONDS);
        }
    }

    private static void flush(State state) {
        int n = state.pending.getAndSet(0);
        if (n > 0) {
            VoxySaveBatchScheduler.invokeExecute(state.service, n);
        }
    }

    private static void invokeExecute(Object object, int n) {
        try {
            Method method = executeMethod;
            if (method == null || !method.getDeclaringClass().isInstance(object)) {
                method = object.getClass().getMethod("execute", new Class[0]);
                method.setAccessible(true);
                executeMethod = method;
            }
            for (int i = 0; i < n; ++i) {
                method.invoke(object, new Object[0]);
            }
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            throw new IllegalStateException("Unable to dispatch Voxy save batch", reflectiveOperationException);
        }
    }

    private static boolean steal(Object object) {
        try {
            Method method = stealMethod;
            if (method == null || !method.getDeclaringClass().isInstance(object)) {
                method = object.getClass().getMethod("steal", new Class[0]);
                method.setAccessible(true);
                stealMethod = method;
            }
            return (Boolean)method.invoke(object, new Object[0]);
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            throw new IllegalStateException("Unable to steal a queued Voxy save job", reflectiveOperationException);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static int batchSize(Object object) {
        long l = System.nanoTime();
        if (lastBatchAdjustmentNanos != 0L && l - lastBatchAdjustmentNanos < 1000000000L) {
            return currentBatchSize;
        }
        Class<VoxySaveBatchScheduler> clazz = VoxySaveBatchScheduler.class;
        synchronized (VoxySaveBatchScheduler.class) {
            if (lastBatchAdjustmentNanos != 0L && l - lastBatchAdjustmentNanos < 1000000000L) {
                // ** MonitorExit[var3_2] (shouldn't be in output)
                return currentBatchSize;
            }
            int n = VoxySaveBatchScheduler.numJobs(object);
            double d = SystemPressureMonitor.voxySaveLatencyMillis();
            double d2 = SystemPressureMonitor.cpuLoad();
            int n2 = currentBatchSize;
            if (d2 >= 0.94 || d >= 35.0) {
                n2 -= 4;
            } else if (d2 >= 0.86 || d >= 18.0) {
                n2 -= 2;
            } else if (n >= 2048 && d < 12.0) {
                n2 += 4;
            } else if (n >= 512 && d < 18.0) {
                n2 += 2;
            } else if (n < 64 && n2 > 12) {
                --n2;
            } else if (n >= 128 && d2 < 0.72 && d < 8.0) {
                ++n2;
            }
            n2 = Math.max(4, Math.min(32, n2));
            if (n2 != currentBatchSize || lastBatchAdjustmentNanos == 0L) {
                currentBatchSize = n2;
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Voxy save batch=%d, jobs=%d, cpu=%.0f%%, save-ewma=%.2fms.%n", n2, n, d2 * 100.0, d);
            }
            lastBatchAdjustmentNanos = l;
            // ** MonitorExit[var3_2] (shouldn't be in output)
            return currentBatchSize;
        }
    }

    private static int numJobs(Object object) {
        try {
            Method method = numJobsMethod;
            if (method == null || !method.getDeclaringClass().isInstance(object)) {
                method = object.getClass().getMethod("numJobs", new Class[0]);
                method.setAccessible(true);
                numJobsMethod = method;
            }
            return Math.max(0, (Integer)method.invoke(object, new Object[0]));
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            return 0;
        }
    }

    static {
        currentBatchSize = 12;
        SAVE_TIMINGS = ThreadLocal.withInitial(ArrayDeque::new);
        SAVE_CALLS = new AtomicLong();
        SAVE_NANOS = new AtomicLong();
    }

    private static final class State {
        private final Object service;
        private final AtomicInteger pending = new AtomicInteger();
        private final AtomicBoolean scheduled = new AtomicBoolean();
        private final AtomicInteger activeEmergencyWorkers = new AtomicInteger();
        private volatile Runnable processJob;
        private volatile int targetEmergencyWorkers;
        private volatile int lastLoggedEmergencyTarget = -1;

        private State(Object object) {
            this.service = object;
        }
    }

    private static final class DaemonFactory
    implements ThreadFactory {
        private DaemonFactory() {
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "PlainCraft Voxy save batch dispatcher");
            thread.setDaemon(true);
            thread.setPriority(6);
            return thread;
        }
    }

    private static final class EmergencyDaemonFactory
    implements ThreadFactory {
        private final AtomicInteger sequence = new AtomicInteger();

        private EmergencyDaemonFactory() {
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "PlainCraft Voxy emergency save drainer-" + this.sequence.incrementAndGet());
            thread.setDaemon(true);
            thread.setPriority(6);
            return thread;
        }
    }
}

