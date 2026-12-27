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
   private static final Map<Object, VoxyIngestBatchScheduler.State> STATES = Collections.synchronizedMap(new WeakHashMap<>());
   private static final ScheduledExecutorService FLUSHER = Executors.newSingleThreadScheduledExecutor(new VoxyIngestBatchScheduler.DaemonFactory());
   private static final ExecutorService EMERGENCY_DRAINERS = Executors.newFixedThreadPool(3, new VoxyIngestBatchScheduler.EmergencyDaemonFactory());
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
   private static volatile int currentBatchSize = 16;
   private static volatile long lastAdjustmentNanos;
   private static volatile boolean initialDrainActive;
   private static volatile boolean finalDrainActive;

   private VoxyIngestBatchScheduler() {
   }

   public static void submit(Object var0, Object var1) {
      SUBMITTED.incrementAndGet();
      VoxyIngestBatchScheduler.State var2 = state(var0, var1);
      if (!accelerated()) {
         invokeExecute(var1, 1);
      } else {
         int var3 = var2.pending.incrementAndGet();
         updatePressure(var2);
         if (var3 >= batchSize(var1)) {
            flush(var2);
         } else if (var2.scheduled.compareAndSet(false, true)) {
            FLUSHER.schedule(() -> {
               var2.scheduled.set(false);
               flush(var2);
            }, 500L, TimeUnit.MICROSECONDS);
         }
      }
   }

   public static int pending(Object var0) {
      synchronized (STATES) {
         VoxyIngestBatchScheduler.State var2 = STATES.get(var0);
         return var2 == null ? 0 : var2.pending.get();
      }
   }

   public static void flushOwner(Object var0) {
      VoxyIngestBatchScheduler.State var1;
      synchronized (STATES) {
         var1 = STATES.get(var0);
      }

      if (var1 != null) {
         flush(var1);
      }
   }

   public static void processStarted() {
      TIMINGS.get().push(System.nanoTime());
   }

   public static void processFinished(Object var0, Runnable var1) {
      ArrayDeque var2 = TIMINGS.get();
      if (!var2.isEmpty()) {
         long var3 = System.nanoTime() - (Long)var2.pop();
         PROCESS_CALLS.incrementAndGet();
         PROCESS_NANOS.addAndGet(var3);
         SystemPressureMonitor.recordVoxyIngestLatency(var3);
      }

      if (var2.isEmpty()) {
         TIMINGS.remove();
      }

      COMPLETED.incrementAndGet();
      VoxyIngestBatchScheduler.State var7;
      synchronized (STATES) {
         var7 = STATES.get(var0);
      }

      if (var7 != null) {
         var7.processJob = var1;
         updatePressure(var7);
      }

      drainBatch(var0, var1);
      if (var7 != null) {
         updateEmergencyWorkers(var7);
      }
   }

   public static long submittedWatermark() {
      return SUBMITTED.get();
   }

   static long completedWatermark() {
      return COMPLETED.get();
   }

   public static boolean completed(long var0) {
      return COMPLETED.get() >= var0;
   }

   public static void setInitialDrainActive(boolean var0) {
      initialDrainActive = var0;
      refreshEmergencyWorkers();
   }

   public static void setFinalDrainActive(boolean var0) {
      finalDrainActive = var0;
      refreshEmergencyWorkers();
   }

   public static int currentBatchSize() {
      return currentBatchSize;
   }

   public static double pressureRatio() {
      return pressureRatioForTest(OBSERVED_JOBS.get(), VoxyChunkyBackpressure.highWatermarkSections());
   }

   static double pressureRatioForTest(int var0, int var1) {
      return Math.max(0.0, (double)Math.max(0, var0) / (double)Math.max(1, var1));
   }

   public static int outstanding() {
      long var0 = SUBMITTED.get() - COMPLETED.get();
      return (int)Math.max(0L, Math.min(2147483647L, var0));
   }

   public static void requestEmergencyDrain() {
      if (accelerated()) {
         synchronized (STATES) {
            for (VoxyIngestBatchScheduler.State var2 : STATES.values()) {
               updateEmergencyWorkers(var2);
            }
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
      PEAK_OUTSTANDING.set(outstanding());
      BURST_ACTIVE.set(false);
      PROCESS_CALLS.set(0L);
      PROCESS_NANOS.set(0L);
   }

   public static void logTelemetry() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Voxy ingest telemetry: submitted=%d, completed=%d, process=%d/%.1fms, peakOutstanding=%d, peakJobs=%d, bursts=%d, emergency=%d activations/%d drained (%d chunky/%d drain), hysteresis=%d holds/%d restarts suppressed, quotaStops=%d, active=%.1fms, finalPressure=%.2f.%n",
         Math.max(0L, SUBMITTED.get() - TASK_BASE_SUBMITTED.get()),
         Math.max(0L, COMPLETED.get() - TASK_BASE_COMPLETED.get()),
         PROCESS_CALLS.get(),
         (double)PROCESS_NANOS.get() / 1000000.0,
         PEAK_OUTSTANDING.get(),
         PEAK_JOBS.get(),
         BURST_EVENTS.get(),
         EMERGENCY_ACTIVATIONS.get(),
         EMERGENCY_DRAINED.get(),
         NORMAL_EMERGENCY_ACTIVATIONS.get(),
         DRAIN_EMERGENCY_ACTIVATIONS.get(),
         EMERGENCY_HYSTERESIS_HOLDS.get(),
         EMERGENCY_RESTART_SUPPRESSED.get(),
         NORMAL_EMERGENCY_QUOTA_STOPS.get(),
         (double)EMERGENCY_ACTIVE_NANOS.get() / 1000000.0,
         pressureRatio()
      );
   }

   private static void drainBatch(Object var0, Runnable var1) {
      if (accelerated() && !DRAINING.get()) {
         VoxyIngestBatchScheduler.State var2;
         synchronized (STATES) {
            var2 = STATES.get(var0);
         }

         if (var2 != null) {
            DRAINING.set(true);

            try {
               int var10 = batchSize(var2.service);

               for (int var4 = 1; var4 < var10 && steal(var2.service); var4++) {
                  var1.run();
               }
            } finally {
               DRAINING.remove();
            }
         }
      }
   }

   private static boolean accelerated() {
      return !AdaptiveChunkController.foregroundActivityForScheduling()
         && (initialDrainActive || finalDrainActive || AdaptiveChunkController.turboModeActive());
   }

   private static boolean drainPhaseActive() {
      return initialDrainActive || finalDrainActive;
   }

   private static void refreshEmergencyWorkers() {
      synchronized (STATES) {
         for (VoxyIngestBatchScheduler.State var2 : STATES.values()) {
            updateEmergencyWorkers(var2);
         }
      }
   }

   private static VoxyIngestBatchScheduler.State state(Object var0, Object var1) {
      synchronized (STATES) {
         return STATES.computeIfAbsent(var0, var1x -> new VoxyIngestBatchScheduler.State(var1));
      }
   }

   private static void flush(VoxyIngestBatchScheduler.State var0) {
      int var1 = var0.pending.getAndSet(0);
      if (var1 > 0) {
         invokeExecute(var0.service, var1);
      }
   }

   private static void updatePressure(VoxyIngestBatchScheduler.State var0) {
      int var1 = numJobs(var0.service) + var0.pending.get();
      OBSERVED_JOBS.set(var1);
      PEAK_JOBS.accumulateAndGet(var1, Math::max);
      int var2 = outstanding();
      PEAK_OUTSTANDING.accumulateAndGet(var2, Math::max);
      int var3 = VoxyChunkyBackpressure.highWatermarkSections();
      int var4 = VoxyChunkyBackpressure.resumeWatermarkSections();
      int var5 = Math.max(var1, var2);
      boolean var6 = var5 >= var3;
      if (var6 && BURST_ACTIVE.compareAndSet(false, true)) {
         BURST_EVENTS.incrementAndGet();
      } else if (!var6 && var5 <= var4) {
         BURST_ACTIVE.set(false);
      }

      long var7 = System.nanoTime();
      if (var5 >= var3) {
         var0.highPressureSinceNanos.compareAndSet(0L, var7);
      } else if (var5 <= var4) {
         var0.highPressureSinceNanos.set(0L);
      }
   }

   private static void updateEmergencyWorkers(VoxyIngestBatchScheduler.State var0) {
      int var1 = emergencyWorkerTarget(var0);
      var0.targetEmergencyWorkers = var1;
      int var2 = var0.activeEmergencyWorkers.get();
      if (var1 != var0.lastLoggedEmergencyTarget) {
         var0.lastLoggedEmergencyTarget = var1;
         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Voxy emergency ingest workers=%d, jobs=%d, outstanding=%d, slope=%.1f/s, ingest-ewma=%.2fms.%n",
            var1,
            OBSERVED_JOBS.get(),
            outstanding(),
            VoxyChunkyBackpressure.backlogSlopePerSecond(),
            SystemPressureMonitor.voxyIngestLatencyMillis()
         );
      }

      if (var2 < var1) {
         long var3 = System.nanoTime();
         boolean var5 = drainPhaseActive();
         long var6 = var5 ? 250000000L : 750000000L;
         long var8 = var0.nextEmergencyStartNanos.get();
         if (var3 >= var8 && var0.nextEmergencyStartNanos.compareAndSet(var8, var3 + var6)) {
            while (var2 < var1) {
               if (!var0.activeEmergencyWorkers.compareAndSet(var2, var2 + 1)) {
                  var2 = var0.activeEmergencyWorkers.get();
               } else {
                  EMERGENCY_ACTIVATIONS.incrementAndGet();
                  if (var5) {
                     DRAIN_EMERGENCY_ACTIVATIONS.incrementAndGet();
                  } else {
                     NORMAL_EMERGENCY_ACTIVATIONS.incrementAndGet();
                  }

                  EMERGENCY_DRAINERS.execute(() -> emergencyDrain(var0, var5));
                  var2++;
               }
            }
         } else {
            EMERGENCY_RESTART_SUPPRESSED.incrementAndGet();
         }
      }
   }

   private static int emergencyWorkerTarget(VoxyIngestBatchScheduler.State var0) {
      if (var0.processJob != null && accelerated()) {
         updatePressure(var0);
         int var1 = Math.max(OBSERVED_JOBS.get(), outstanding());
         int var2 = VoxyChunkyBackpressure.highWatermarkSections();
         double var3 = SystemPressureMonitor.voxyIngestLatencyMillis();
         double var5 = SystemPressureMonitor.cpuLoad();
         long var7 = var0.highPressureSinceNanos.get();
         long var9 = var7 == 0L ? 0L : Math.max(0L, System.nanoTime() - var7);
         int var11 = emergencyWorkerTargetForTest(var1, var2, VoxyChunkyBackpressure.resumeWatermarkSections(), var3, var5, drainPhaseActive(), var9);
         int var12 = var0.activeEmergencyWorkers.get();
         if (var11 == 0 && var12 > 0 && var1 > VoxyChunkyBackpressure.resumeWatermarkSections()) {
            EMERGENCY_HYSTERESIS_HOLDS.incrementAndGet();
            return var12;
         } else {
            return var11;
         }
      } else {
         return 0;
      }
   }

   static int emergencyWorkerTargetForTest(int var0, int var1, int var2, double var3, double var5, boolean var7, long var8) {
      if (var0 <= var2) {
         return 0;
      } else if (var3 >= 45.0 || var5 >= 0.995) {
         return 0;
      } else if (!var7) {
         if (var0 < var1 || var8 < 250000000L) {
            return 0;
         } else if (!(var3 >= 18.0) && !(var5 >= 0.94)) {
            return var0 >= var1 * 2 ? 3 : 2;
         } else {
            return 1;
         }
      } else if (var0 < var1) {
         return 0;
      } else if (var3 >= 18.0 || var5 >= 0.94) {
         return 1;
      } else {
         return var0 >= var1 * 2 ? 3 : 2;
      }
   }

   static int emergencyWorkerTargetForTest(int var0, int var1, int var2, double var3, double var5, double var7, int var9) {
      if (var0 < var2 && var7 <= 0.0) {
         return 0;
      } else if (var3 >= 45.0 || var5 >= 0.995) {
         return 0;
      } else if (var3 >= 18.0 || var5 >= 0.94) {
         return var0 >= var1 ? 1 : 0;
      } else if (var0 >= var1 * 2) {
         return 3;
      } else if (var0 >= var1) {
         return 2;
      } else {
         return var9 >= var1 ? 1 : 0;
      }
   }

   static int normalEmergencyJobLimitForTest() {
      return Integer.MAX_VALUE;
   }

   private static void emergencyDrain(VoxyIngestBatchScheduler.State var0, boolean var1) {
      DRAINING.set(true);
      int var2 = 0;
      long var3 = System.nanoTime();

      try {
         flush(var0);

         while (
            accelerated()
               && var0.processJob != null
               && var0.activeEmergencyWorkers.get() <= var0.targetEmergencyWorkers
               && Math.max(numJobs(var0.service) + var0.pending.get(), outstanding()) > VoxyChunkyBackpressure.resumeWatermarkSections()
               && (var1 || var2 < Integer.MAX_VALUE)
               && steal(var0.service)
         ) {
            var0.processJob.run();
            if ((++var2 & 7) == 0) {
               updatePressure(var0);
               var0.targetEmergencyWorkers = emergencyWorkerTarget(var0);
            }
         }

         EMERGENCY_DRAINED.addAndGet((long)var2);
      } finally {
         long var11 = System.nanoTime();
         EMERGENCY_ACTIVE_NANOS.addAndGet(Math.max(0L, var11 - var3));
         if (!var1
            && var2 >= Integer.MAX_VALUE
            && Math.max(numJobs(var0.service) + var0.pending.get(), outstanding()) > VoxyChunkyBackpressure.resumeWatermarkSections()) {
            NORMAL_EMERGENCY_QUOTA_STOPS.incrementAndGet();
         }

         DRAINING.remove();
         var0.activeEmergencyWorkers.decrementAndGet();
         if (!drainPhaseActive() && !var1 && var2 > 0) {
            var0.highPressureSinceNanos.set(0L);
            updatePressure(var0);
         }

         boolean var13 = drainPhaseActive();
         long var14 = var13 ? 250000000L : 750000000L;
         var0.nextEmergencyStartNanos.accumulateAndGet(System.nanoTime() + var14, Math::max);
         FLUSHER.schedule(() -> updateEmergencyWorkers(var0), var13 ? 50L : 100L, TimeUnit.MILLISECONDS);
      }
   }

   private static int batchSize(Object var0) {
      long var1 = System.nanoTime();
      if (lastAdjustmentNanos != 0L && var1 - lastAdjustmentNanos < 1000000000L) {
         return currentBatchSize;
      } else {
         synchronized (VoxyIngestBatchScheduler.class) {
            if (lastAdjustmentNanos != 0L && var1 - lastAdjustmentNanos < 1000000000L) {
               return currentBatchSize;
            } else {
               int var4 = numJobs(var0);
               if (var4 == 0) {
                  return currentBatchSize;
               } else {
                  double var5 = SystemPressureMonitor.voxyIngestLatencyMillis();
                  double var7 = SystemPressureMonitor.cpuLoad();
                  int var9 = adjustedBatchSizeForTest(currentBatchSize, var4, var7, var5);
                  if (var9 != currentBatchSize || lastAdjustmentNanos == 0L) {
                     currentBatchSize = var9;
                     DiagnosticLog.infof(
                        "[PlainCraft Chunky AutoGen] Voxy ingest batch=%d, jobs=%d, cpu=%.0f%%, ingest-ewma=%.2fms.%n", var9, var4, var7 * 100.0, var5
                     );
                  }

                  lastAdjustmentNanos = var1;
                  return currentBatchSize;
               }
            }
         }
      }
   }

   static int adjustedBatchSizeForTest(int var0, int var1, double var2, double var4) {
      if (var1 == 0) {
         return var0;
      } else {
         int var6 = var0;
         if (var2 >= 0.95 || var4 >= 18.0) {
            var6 = var0 - 8;
         } else if (var2 >= 0.87 || var4 >= 10.0) {
            var6 = var0 - 4;
         } else if (var1 >= 4096 && var4 < 8.0) {
            var6 = var0 + 8;
         } else if (var1 >= 1024 && var4 < 10.0) {
            var6 = var0 + 4;
         } else if (var1 >= 256 && var2 < 0.78 && var4 < 6.0) {
            var6 = var0 + 2;
         } else if (var1 < 64 && var0 > 16) {
            var6 = var0 - 1;
         }

         return Math.max(8, Math.min(64, var6));
      }
   }

   private static void invokeExecute(Object var0, int var1) {
      try {
         Method var2 = executeMethod;
         if (var2 == null || !var2.getDeclaringClass().isInstance(var0)) {
            var2 = var0.getClass().getMethod("execute");
            var2.setAccessible(true);
            executeMethod = var2;
         }

         for (int var3 = 0; var3 < var1; var3++) {
            var2.invoke(var0);
         }
      } catch (ReflectiveOperationException var4) {
         throw new IllegalStateException("Unable to dispatch Voxy ingest batch", var4);
      }
   }

   private static boolean steal(Object var0) {
      try {
         Method var1 = stealMethod;
         if (var1 == null || !var1.getDeclaringClass().isInstance(var0)) {
            var1 = var0.getClass().getMethod("steal");
            var1.setAccessible(true);
            stealMethod = var1;
         }

         return (Boolean)var1.invoke(var0);
      } catch (ReflectiveOperationException var2) {
         throw new IllegalStateException("Unable to steal a queued Voxy ingest job", var2);
      }
   }

   private static int numJobs(Object var0) {
      try {
         Method var1 = numJobsMethod;
         if (var1 == null || !var1.getDeclaringClass().isInstance(var0)) {
            var1 = var0.getClass().getMethod("numJobs");
            var1.setAccessible(true);
            numJobsMethod = var1;
         }

         return Math.max(0, (Integer)var1.invoke(var0));
      } catch (ReflectiveOperationException var2) {
         return 0;
      }
   }

   private static final class DaemonFactory implements ThreadFactory {
      @Override
      public Thread newThread(Runnable var1) {
         Thread var2 = new Thread(var1, "PlainCraft Voxy ingest batch dispatcher");
         var2.setDaemon(true);
         var2.setPriority(6);
         return var2;
      }
   }

   private static final class EmergencyDaemonFactory implements ThreadFactory {
      private final AtomicInteger sequence = new AtomicInteger();

      @Override
      public Thread newThread(Runnable var1) {
         Thread var2 = new Thread(var1, "PlainCraft Voxy emergency ingest #" + this.sequence.incrementAndGet());
         var2.setDaemon(true);
         var2.setPriority(5);
         return var2;
      }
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

      private State(Object var1) {
         this.service = var1;
      }
   }
}
