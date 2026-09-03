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
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;

public final class VoxyIngestBatchScheduler {
    private static final int MINIMUM_BATCH_SIZE = 8;
    private static final int MAXIMUM_BATCH_SIZE = 64;
    private static final long MAX_DELAY_MICROS = 500L;
    private static final int NORMAL_EMERGENCY_MAX_JOBS = Integer.MAX_VALUE;
    private static final long NORMAL_EMERGENCY_SUSTAIN_NANOS = 250000000L;
    private static final long NORMAL_EMERGENCY_RESTART_COOLDOWN_NANOS = 750000000L;
    private static final long DRAIN_EMERGENCY_RESTART_COOLDOWN_NANOS = 250000000L;
    private static final long NORMAL_EMERGENCY_RECHECK_MILLIS = 100L;
    private static final long DRAIN_EMERGENCY_RECHECK_MILLIS = 50L;
    private static final Map<Object, State> STATES = Collections.synchronizedMap(new WeakHashMap());
    private static final ScheduledExecutorService FLUSHER = Executors.newSingleThreadScheduledExecutor(new DaemonFactory());
    private static final ExecutorService EMERGENCY_DRAINERS = Executors.newFixedThreadPool(3, new EmergencyDaemonFactory());
    private static final ThreadLocal<Boolean> DRAINING = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<ArrayDeque<Long>> TIMINGS = ThreadLocal.withInitial(ArrayDeque::new);
    private static final AtomicLong SUBMITTED = new AtomicLong();
    private static final AtomicLong COMPLETED = new AtomicLong();
    private static final AtomicLong EMERGENCY_ACTIVATIONS = new AtomicLong();
    private static final AtomicLong NORMAL_EMERGENCY_ACTIVATIONS = new AtomicLong();
    private static final AtomicLong DRAIN_EMERGENCY_ACTIVATIONS = new AtomicLong();
    private static final AtomicLong NORMAL_EMERGENCY_QUOTA_STOPS = new AtomicLong();
    private static final AtomicLong EMERGENCY_DRAINED = new AtomicLong();
    private static final AtomicLong EMERGENCY_ACTIVE_NANOS = new AtomicLong();
    private static final AtomicLong EMERGENCY_HYSTERESIS_HOLDS = new AtomicLong();
    private static final AtomicLong EMERGENCY_RESTART_SUPPRESSED = new AtomicLong();
    private static final AtomicLong BURST_EVENTS = new AtomicLong();
    private static final AtomicLong PROCESS_CALLS = new AtomicLong();
    private static final AtomicLong PROCESS_NANOS = new AtomicLong();
    private static final AtomicLong TASK_BASE_SUBMITTED = new AtomicLong();
    private static final AtomicLong TASK_BASE_COMPLETED = new AtomicLong();
    private static final AtomicInteger OBSERVED_JOBS = new AtomicInteger();
    private static final AtomicInteger PEAK_JOBS = new AtomicInteger();
    private static final AtomicInteger PEAK_OUTSTANDING = new AtomicInteger();
    private static final AtomicBoolean BURST_ACTIVE = new AtomicBoolean();
    private static volatile Method executeMethod;
    private static volatile Method stealMethod;
    private static volatile Method numJobsMethod;
    private static volatile int currentBatchSize;
    private static volatile long lastAdjustmentNanos;
    private static volatile boolean initialDrainActive;
    private static volatile boolean finalDrainActive;

    private VoxyIngestBatchScheduler() {
    }

    public static void submit(Object object, Object object2) {
        SUBMITTED.incrementAndGet();
        State state = VoxyIngestBatchScheduler.state(object, object2);
        if (!VoxyIngestBatchScheduler.accelerated()) {
            VoxyIngestBatchScheduler.invokeExecute(object2, 1);
            return;
        }
        int n = state.pending.incrementAndGet();
        VoxyIngestBatchScheduler.updatePressure(state);
        if (n >= VoxyIngestBatchScheduler.batchSize(object2)) {
            VoxyIngestBatchScheduler.flush(state);
        } else if (state.scheduled.compareAndSet(false, true)) {
            FLUSHER.schedule(() -> {
                state.scheduled.set(false);
                VoxyIngestBatchScheduler.flush(state);
            }, 500L, TimeUnit.MICROSECONDS);
        }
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
            VoxyIngestBatchScheduler.flush(state);
        }
    }

    public static void processStarted() {
        TIMINGS.get().push(System.nanoTime());
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void processFinished(Object object, Runnable runnable) {
        State state;
        ArrayDeque<Long> arrayDeque = TIMINGS.get();
        if (!arrayDeque.isEmpty()) {
            long l = System.nanoTime() - arrayDeque.pop();
            PROCESS_CALLS.incrementAndGet();
            PROCESS_NANOS.addAndGet(l);
            SystemPressureMonitor.recordVoxyIngestLatency(l);
        }
        if (arrayDeque.isEmpty()) {
            TIMINGS.remove();
        }
        COMPLETED.incrementAndGet();
        Map<Object, State> map = STATES;
        synchronized (map) {
            state = STATES.get(object);
        }
        if (state != null) {
            state.processJob = runnable;
            VoxyIngestBatchScheduler.updatePressure(state);
        }
        VoxyIngestBatchScheduler.drainBatch(object, runnable);
        if (state != null) {
            VoxyIngestBatchScheduler.updateEmergencyWorkers(state);
        }
    }

    public static long submittedWatermark() {
        return SUBMITTED.get();
    }

    public static boolean completed(long l) {
        return COMPLETED.get() >= l;
    }

    public static void setInitialDrainActive(boolean bl) {
        initialDrainActive = bl;
        VoxyIngestBatchScheduler.refreshEmergencyWorkers();
    }

    public static void setFinalDrainActive(boolean bl) {
        finalDrainActive = bl;
        VoxyIngestBatchScheduler.refreshEmergencyWorkers();
    }

    public static int currentBatchSize() {
        return currentBatchSize;
    }

    public static double pressureRatio() {
        return VoxyIngestBatchScheduler.pressureRatioForTest(OBSERVED_JOBS.get(), VoxyChunkyBackpressure.highWatermarkSections());
    }

    static double pressureRatioForTest(int n, int n2) {
        return Math.max(0.0, (double)Math.max(0, n) / (double)Math.max(1, n2));
    }

    public static int outstanding() {
        long l = SUBMITTED.get() - COMPLETED.get();
        return (int)Math.max(0L, Math.min(Integer.MAX_VALUE, l));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void requestEmergencyDrain() {
        if (!VoxyIngestBatchScheduler.accelerated()) {
            return;
        }
        Map<Object, State> map = STATES;
        synchronized (map) {
            for (State state : STATES.values()) {
                VoxyIngestBatchScheduler.updateEmergencyWorkers(state);
            }
        }
    }

    public static void resetTelemetry() {
        TASK_BASE_SUBMITTED.set(SUBMITTED.get());
        TASK_BASE_COMPLETED.set(COMPLETED.get());
        EMERGENCY_ACTIVATIONS.set(0L);
        NORMAL_EMERGENCY_ACTIVATIONS.set(0L);
        DRAIN_EMERGENCY_ACTIVATIONS.set(0L);
        NORMAL_EMERGENCY_QUOTA_STOPS.set(0L);
        EMERGENCY_DRAINED.set(0L);
        EMERGENCY_ACTIVE_NANOS.set(0L);
        EMERGENCY_HYSTERESIS_HOLDS.set(0L);
        EMERGENCY_RESTART_SUPPRESSED.set(0L);
        BURST_EVENTS.set(0L);
        PEAK_JOBS.set(0);
        PEAK_OUTSTANDING.set(VoxyIngestBatchScheduler.outstanding());
        BURST_ACTIVE.set(false);
        PROCESS_CALLS.set(0L);
        PROCESS_NANOS.set(0L);
    }

    public static void logTelemetry() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Voxy ingest telemetry: submitted=%d, completed=%d, process=%d/%.1fms, peakOutstanding=%d, peakJobs=%d, bursts=%d, emergency=%d activations/%d drained (%d chunky/%d drain), hysteresis=%d holds/%d restarts suppressed, quotaStops=%d, active=%.1fms, finalPressure=%.2f.%n", Math.max(0L, SUBMITTED.get() - TASK_BASE_SUBMITTED.get()), Math.max(0L, COMPLETED.get() - TASK_BASE_COMPLETED.get()), PROCESS_CALLS.get(), (double)PROCESS_NANOS.get() / 1000000.0, PEAK_OUTSTANDING.get(), PEAK_JOBS.get(), BURST_EVENTS.get(), EMERGENCY_ACTIVATIONS.get(), EMERGENCY_DRAINED.get(), NORMAL_EMERGENCY_ACTIVATIONS.get(), DRAIN_EMERGENCY_ACTIVATIONS.get(), EMERGENCY_HYSTERESIS_HOLDS.get(), EMERGENCY_RESTART_SUPPRESSED.get(), NORMAL_EMERGENCY_QUOTA_STOPS.get(), (double)EMERGENCY_ACTIVE_NANOS.get() / 1000000.0, VoxyIngestBatchScheduler.pressureRatio());
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void drainBatch(Object object, Runnable runnable) {
        State state;
        if (!VoxyIngestBatchScheduler.accelerated() || DRAINING.get().booleanValue()) {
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
            int n = VoxyIngestBatchScheduler.batchSize(state.service);
            for (int i = 1; i < n && VoxyIngestBatchScheduler.steal(state.service); ++i) {
                runnable.run();
            }
        }
        finally {
            DRAINING.remove();
        }
    }

    private static boolean accelerated() {
        return !AdaptiveChunkController.foregroundActivityForScheduling() && (initialDrainActive || finalDrainActive || AdaptiveChunkController.turboModeActive());
    }

    private static boolean drainPhaseActive() {
        return initialDrainActive || finalDrainActive;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void refreshEmergencyWorkers() {
        Map<Object, State> map = STATES;
        synchronized (map) {
            for (State state : STATES.values()) {
                VoxyIngestBatchScheduler.updateEmergencyWorkers(state);
            }
        }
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

    private static void flush(State state) {
        int n = state.pending.getAndSet(0);
        if (n > 0) {
            VoxyIngestBatchScheduler.invokeExecute(state.service, n);
        }
    }

    private static void updatePressure(State state) {
        boolean bl;
        int n = VoxyIngestBatchScheduler.numJobs(state.service) + state.pending.get();
        OBSERVED_JOBS.set(n);
        PEAK_JOBS.accumulateAndGet(n, Math::max);
        int n2 = VoxyIngestBatchScheduler.outstanding();
        PEAK_OUTSTANDING.accumulateAndGet(n2, Math::max);
        int n3 = VoxyChunkyBackpressure.highWatermarkSections();
        int n4 = VoxyChunkyBackpressure.resumeWatermarkSections();
        int n5 = Math.max(n, n2);
        boolean bl2 = bl = n5 >= n3;
        if (bl && BURST_ACTIVE.compareAndSet(false, true)) {
            BURST_EVENTS.incrementAndGet();
        } else if (!bl && n5 <= n4) {
            BURST_ACTIVE.set(false);
        }
        long l = System.nanoTime();
        if (n5 >= n3) {
            state.highPressureSinceNanos.compareAndSet(0L, l);
        } else if (n5 <= n4) {
            state.highPressureSinceNanos.set(0L);
        }
    }

    private static void updateEmergencyWorkers(State state) {
        int n;
        state.targetEmergencyWorkers = n = VoxyIngestBatchScheduler.emergencyWorkerTarget(state);
        int n2 = state.activeEmergencyWorkers.get();
        if (n != state.lastLoggedEmergencyTarget) {
            state.lastLoggedEmergencyTarget = n;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Voxy emergency ingest workers=%d, jobs=%d, outstanding=%d, slope=%.1f/s, ingest-ewma=%.2fms.%n", n, OBSERVED_JOBS.get(), VoxyIngestBatchScheduler.outstanding(), VoxyChunkyBackpressure.backlogSlopePerSecond(), SystemPressureMonitor.voxyIngestLatencyMillis());
        }
        if (n2 >= n) {
            return;
        }
        long l = System.nanoTime();
        boolean bl = VoxyIngestBatchScheduler.drainPhaseActive();
        long l2 = bl ? 250000000L : 750000000L;
        long l3 = state.nextEmergencyStartNanos.get();
        if (l < l3 || !state.nextEmergencyStartNanos.compareAndSet(l3, l + l2)) {
            EMERGENCY_RESTART_SUPPRESSED.incrementAndGet();
            return;
        }
        while (n2 < n) {
            if (!state.activeEmergencyWorkers.compareAndSet(n2, n2 + 1)) {
                n2 = state.activeEmergencyWorkers.get();
                continue;
            }
            EMERGENCY_ACTIVATIONS.incrementAndGet();
            if (bl) {
                DRAIN_EMERGENCY_ACTIVATIONS.incrementAndGet();
            } else {
                NORMAL_EMERGENCY_ACTIVATIONS.incrementAndGet();
            }
            EMERGENCY_DRAINERS.execute(() -> VoxyIngestBatchScheduler.emergencyDrain(state, bl));
            ++n2;
        }
    }

    private static int emergencyWorkerTarget(State state) {
        if (state.processJob == null || !VoxyIngestBatchScheduler.accelerated()) {
            return 0;
        }
        VoxyIngestBatchScheduler.updatePressure(state);
        int n = Math.max(OBSERVED_JOBS.get(), VoxyIngestBatchScheduler.outstanding());
        int n2 = VoxyChunkyBackpressure.highWatermarkSections();
        double d = SystemPressureMonitor.voxyIngestLatencyMillis();
        double d2 = SystemPressureMonitor.cpuLoad();
        long l = state.highPressureSinceNanos.get();
        long l2 = l == 0L ? 0L : Math.max(0L, System.nanoTime() - l);
        int n3 = VoxyIngestBatchScheduler.emergencyWorkerTargetForTest(n, n2, VoxyChunkyBackpressure.resumeWatermarkSections(), d, d2, VoxyIngestBatchScheduler.drainPhaseActive(), l2);
        int n4 = state.activeEmergencyWorkers.get();
        if (n3 == 0 && n4 > 0 && n > VoxyChunkyBackpressure.resumeWatermarkSections()) {
            EMERGENCY_HYSTERESIS_HOLDS.incrementAndGet();
            return n4;
        }
        return n3;
    }

    static int emergencyWorkerTargetForTest(int n, int n2, int n3, double d, double d2, boolean bl, long l) {
        if (n <= n3) {
            return 0;
        }
        if (d >= 45.0 || d2 >= 0.995) {
            return 0;
        }
        if (!bl) {
            if (n < n2 || l < 250000000L) {
                return 0;
            }
            if (d >= 18.0 || d2 >= 0.94) {
                return 1;
            }
            return n >= n2 * 2 ? 3 : 2;
        }
        if (n < n2) {
            return 0;
        }
        if (d >= 18.0 || d2 >= 0.94) {
            return 1;
        }
        if (n >= n2 * 2) {
            return 3;
        }
        return 2;
    }

    static int emergencyWorkerTargetForTest(int n, int n2, int n3, double d, double d2, double d3, int n4) {
        if (n < n3 && d3 <= 0.0) {
            return 0;
        }
        if (d >= 45.0 || d2 >= 0.995) {
            return 0;
        }
        if (d >= 18.0 || d2 >= 0.94) {
            return n >= n2 ? 1 : 0;
        }
        if (n >= n2 * 2) {
            return 3;
        }
        if (n >= n2) {
            return 2;
        }
        return n4 >= n2 ? 1 : 0;
    }

    static int normalEmergencyJobLimitForTest() {
        return Integer.MAX_VALUE;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void emergencyDrain(State state, boolean bl) {
        DRAINING.set(true);
        int n = 0;
        long l = System.nanoTime();
        try {
            VoxyIngestBatchScheduler.flush(state);
            while (VoxyIngestBatchScheduler.accelerated() && state.processJob != null && state.activeEmergencyWorkers.get() <= state.targetEmergencyWorkers && Math.max(VoxyIngestBatchScheduler.numJobs(state.service) + state.pending.get(), VoxyIngestBatchScheduler.outstanding()) > VoxyChunkyBackpressure.resumeWatermarkSections() && (bl || n < Integer.MAX_VALUE) && VoxyIngestBatchScheduler.steal(state.service)) {
                state.processJob.run();
                if ((++n & 7) != 0) continue;
                VoxyIngestBatchScheduler.updatePressure(state);
                state.targetEmergencyWorkers = VoxyIngestBatchScheduler.emergencyWorkerTarget(state);
            }
            EMERGENCY_DRAINED.addAndGet(n);
        }
        catch (Throwable throwable) {
            boolean bl2;
            long l2 = System.nanoTime();
            EMERGENCY_ACTIVE_NANOS.addAndGet(Math.max(0L, l2 - l));
            if (!bl && n >= Integer.MAX_VALUE && Math.max(VoxyIngestBatchScheduler.numJobs(state.service) + state.pending.get(), VoxyIngestBatchScheduler.outstanding()) > VoxyChunkyBackpressure.resumeWatermarkSections()) {
                NORMAL_EMERGENCY_QUOTA_STOPS.incrementAndGet();
            }
            DRAINING.remove();
            state.activeEmergencyWorkers.decrementAndGet();
            if (!VoxyIngestBatchScheduler.drainPhaseActive() && !bl && n > 0) {
                state.highPressureSinceNanos.set(0L);
                VoxyIngestBatchScheduler.updatePressure(state);
            }
            long l3 = (bl2 = VoxyIngestBatchScheduler.drainPhaseActive()) ? 250000000L : 750000000L;
            state.nextEmergencyStartNanos.accumulateAndGet(System.nanoTime() + l3, Math::max);
            FLUSHER.schedule(() -> VoxyIngestBatchScheduler.updateEmergencyWorkers(state), bl2 ? 50L : 100L, TimeUnit.MILLISECONDS);
            throw throwable;
        }
        long l4 = System.nanoTime();
        EMERGENCY_ACTIVE_NANOS.addAndGet(Math.max(0L, l4 - l));
        if (!bl && n >= Integer.MAX_VALUE && Math.max(VoxyIngestBatchScheduler.numJobs(state.service) + state.pending.get(), VoxyIngestBatchScheduler.outstanding()) > VoxyChunkyBackpressure.resumeWatermarkSections()) {
            NORMAL_EMERGENCY_QUOTA_STOPS.incrementAndGet();
        }
        DRAINING.remove();
        state.activeEmergencyWorkers.decrementAndGet();
        if (!VoxyIngestBatchScheduler.drainPhaseActive() && !bl && n > 0) {
            state.highPressureSinceNanos.set(0L);
            VoxyIngestBatchScheduler.updatePressure(state);
        }
        boolean bl3 = VoxyIngestBatchScheduler.drainPhaseActive();
        long l5 = bl3 ? 250000000L : 750000000L;
        state.nextEmergencyStartNanos.accumulateAndGet(System.nanoTime() + l5, Math::max);
        FLUSHER.schedule(() -> VoxyIngestBatchScheduler.updateEmergencyWorkers(state), bl3 ? 50L : 100L, TimeUnit.MILLISECONDS);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static int batchSize(Object object) {
        long l = System.nanoTime();
        if (lastAdjustmentNanos != 0L && l - lastAdjustmentNanos < 1000000000L) {
            return currentBatchSize;
        }
        Class<VoxyIngestBatchScheduler> clazz = VoxyIngestBatchScheduler.class;
        synchronized (VoxyIngestBatchScheduler.class) {
            if (lastAdjustmentNanos != 0L && l - lastAdjustmentNanos < 1000000000L) {
                // ** MonitorExit[var3_2] (shouldn't be in output)
                return currentBatchSize;
            }
            int n = VoxyIngestBatchScheduler.numJobs(object);
            if (n == 0) {
                // ** MonitorExit[var3_2] (shouldn't be in output)
                return currentBatchSize;
            }
            double d = SystemPressureMonitor.voxyIngestLatencyMillis();
            double d2 = SystemPressureMonitor.cpuLoad();
            int n2 = VoxyIngestBatchScheduler.adjustedBatchSizeForTest(currentBatchSize, n, d2, d);
            if (n2 != currentBatchSize || lastAdjustmentNanos == 0L) {
                currentBatchSize = n2;
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Voxy ingest batch=%d, jobs=%d, cpu=%.0f%%, ingest-ewma=%.2fms.%n", n2, n, d2 * 100.0, d);
            }
            lastAdjustmentNanos = l;
            // ** MonitorExit[var3_2] (shouldn't be in output)
            return currentBatchSize;
        }
    }

    static int adjustedBatchSizeForTest(int n, int n2, double d, double d2) {
        if (n2 == 0) {
            return n;
        }
        int n3 = n;
        if (d >= 0.95 || d2 >= 18.0) {
            n3 -= 8;
        } else if (d >= 0.87 || d2 >= 10.0) {
            n3 -= 4;
        } else if (n2 >= 4096 && d2 < 8.0) {
            n3 += 8;
        } else if (n2 >= 1024 && d2 < 10.0) {
            n3 += 4;
        } else if (n2 >= 256 && d < 0.78 && d2 < 6.0) {
            n3 += 2;
        } else if (n2 < 64 && n3 > 16) {
            --n3;
        }
        return Math.max(8, Math.min(64, n3));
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
            throw new IllegalStateException("Unable to dispatch Voxy ingest batch", reflectiveOperationException);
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
            throw new IllegalStateException("Unable to steal a queued Voxy ingest job", reflectiveOperationException);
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
        currentBatchSize = 16;
    }

    private static final class State {
        private final Object service;
        private final AtomicInteger pending = new AtomicInteger();
        private final AtomicBoolean scheduled = new AtomicBoolean();
        private final AtomicInteger activeEmergencyWorkers = new AtomicInteger();
        private final AtomicLong nextEmergencyStartNanos = new AtomicLong();
        private final AtomicLong highPressureSinceNanos = new AtomicLong();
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
            Thread thread = new Thread(runnable, "PlainCraft Voxy ingest batch dispatcher");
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
            Thread thread = new Thread(runnable, "PlainCraft Voxy emergency ingest #" + this.sequence.incrementAndGet());
            thread.setDaemon(true);
            thread.setPriority(5);
            return thread;
        }
    }
}

