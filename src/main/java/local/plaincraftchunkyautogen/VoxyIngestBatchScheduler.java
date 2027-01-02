package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
   private static final Map<VoxyIngestProgress, State> STATES = new ConcurrentHashMap<>();
   private static final ScheduledExecutorService FLUSHER = Executors.newSingleThreadScheduledExecutor(new VoxyIngestBatchScheduler.DaemonFactory());
   private static final ExecutorService EMERGENCY_DRAINERS = Executors.newFixedThreadPool(3, new VoxyIngestBatchScheduler.EmergencyDaemonFactory());
   private static final ThreadLocal<Boolean> DRAINING = ThreadLocal.withInitial(() -> false);
   private static final VoxyJobTimer TIMINGS = new VoxyJobTimer();
   private static final AtomicLong SUBMITTED = new AtomicLong();
   private static final AtomicLong COMPLETED = new AtomicLong();
   private static final AtomicLong FAILED_AFTER_CLAIM = new AtomicLong();
   private static final AtomicLong CANCELLED = new AtomicLong();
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
   private static final AtomicLong TASK_BASE_FAILED = new AtomicLong();
   private static final AtomicLong TASK_BASE_CANCELLED = new AtomicLong();
   private static final AtomicInteger PEAK_JOBS = new AtomicInteger();
   private static final AtomicInteger PEAK_OUTSTANDING = new AtomicInteger();
   private static volatile Method executeMethod;
   private static volatile Method stealMethod;
   private static volatile Method numJobsMethod;
   private static volatile int currentBatchSize = 16;
   private static volatile long lastAdjustmentNanos;
   private static volatile boolean initialDrainActive;
   private static volatile boolean finalDrainActive;

   private VoxyIngestBatchScheduler() {
   }

   static void recordSubmission() {
      SUBMITTED.incrementAndGet();
   }

   // 只有首次注册与注销要互斥。渲染线程提交后续区块节时无需等待其他服务排空。
   private static State stateFor(VoxyIngestProgress jobs, Object service) {
      State state = STATES.get(jobs);
      if (state != null) return state;
      synchronized (jobs) {
         if (jobs.closed()) return null;
         return STATES.computeIfAbsent(jobs, key -> new State(key, service));
      }
   }

   public static void submit(VoxyIngestProgress jobs, Object service) {
      State state = stateFor(jobs, service);
      if (state == null || jobs.closed()) return;
      if (!accelerated()) {
         invokeExecute(service, 1);
      } else {
         int pending = state.pending.incrementAndGet();
         updatePressure(state);
         if (pending >= batchSize(service)) {
            flush(state);
         } else if (state.scheduled.compareAndSet(false, true)) {
            FLUSHER.schedule(() -> {
               state.scheduled.set(false);
               flush(state);
            }, MAX_DELAY_MICROS, TimeUnit.MICROSECONDS);
         }
      }
   }

   public static int pending(Object owner) {
      State state = owner == null ? null : STATES.get(owner);
      return state == null ? 0 : state.pending.get();
   }

   public static void flushOwner(Object owner) {
      State state = owner == null ? null : STATES.get(owner);
      if (state != null) flush(state);
   }

   public static void runShutdown(VoxyIngestProgress jobs, Runnable shutdown) {
      try {
         flushOwner(jobs);
         shutdown.run();
      } finally {
         // 正常路径在取得 Service.shutdown 的许可数时已注销。抛错时也须解除强引用。
         if (!jobs.closed()) detach(jobs);
      }
   }

   private static long detach(VoxyIngestProgress jobs) {
      long cancelled = jobs.close();
      CANCELLED.addAndGet(cancelled);
      State state = STATES.remove(jobs);
      if (state != null) {
         state.pending.set(0);
         state.targetEmergencyWorkers = 0;
      }
      VoxyChunkyBackpressure.onIngestShutdown(jobs);
      AdaptiveChunkController.signalIngestProgress();
      return cancelled;
   }

   public static void shutdown(VoxyIngestProgress jobs, int drainedPermits) {
      long cancelled = detach(jobs);
      if (cancelled != 0 || drainedPermits != 0) {
         DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Voxy ingest shutdown: cancelled=%d, drainedPermits=%d.%n",
            cancelled, drainedPermits);
      }
   }

   public static void processStarted() {
      TIMINGS.start(System.nanoTime());
   }

   static void processClaimed(long sequence) {
      TIMINGS.claimed(sequence);
   }

   public static void runJob(VoxyIngestProgress owner, Runnable job, Runnable next) {
      processStarted();
      try {
         job.run();
      } catch (Throwable failure) {
         // 空队列抛错时没有任务可归还。已出队的失败只结清在途额度，不能计入成功吞吐。
         long sequence = TIMINGS.discard();
         if (sequence != 0) {
            owner.finish(sequence, false);
            FAILED_AFTER_CLAIM.incrementAndGet();
            AdaptiveChunkController.signalIngestProgress();
         }
         throw failure;
      }
      // 继续取下一项可能再次进入本方法。其异常只能结算自己的任务。
      processFinished(owner, next);
   }

   public static void processFinished(VoxyIngestProgress var0, Runnable var1) {
      long sequence = TIMINGS.sequence();
      long elapsed = TIMINGS.finish(System.nanoTime());
      if (sequence != 0) var0.finish(sequence, true);
      if (var0.closed() && sequence == 0) return;
      if (elapsed >= 0L) {
         PROCESS_CALLS.incrementAndGet();
         PROCESS_NANOS.addAndGet(elapsed);
         SystemPressureMonitor.recordVoxyIngestLatency(elapsed);
      }

      COMPLETED.incrementAndGet();
      // A delivered chunk can contain hundreds of sections. Wake only the
      // ingest waiters, in small groups or as the final section drains.
      int outstanding = var0.outstanding();
      if (outstanding == 0 && sequence != 0 && AdaptiveChunkController.hasActiveTasks()) {
         VoxyChunkyBackpressure.drained(var0);
      }
      if ((sequence & 15) == 0 || outstanding == 0) AdaptiveChunkController.signalIngestProgress();
      // 批量重入已逐节归还额度，外层在本批结束时统一核对队列和应急线程。
      if (DRAINING.get()) return;
      State state = STATES.get(var0);
      if (state != null) {
         state.processJob = var1;
         if (!accelerated()) {
            // In normal play dispatch directly. The published count includes
            // work already claimed, so no reflective query is needed per section.
            if ((sequence & 31) == 0 || outstanding == 0
                  || outstanding <= VoxyChunkyBackpressure.resumeWatermarkSections() && var0.burstActive.get()
                  || outstanding >= VoxyChunkyBackpressure.highWatermarkSections() && !var0.burstActive.get()) {
               updatePressure(state);
            }
            return;
         }
         drainBatch(state, var1);
         updateEmergencyWorkers(state);
      }
   }

   static long completedWatermark() {
      return COMPLETED.get();
   }

   static long cancelledWatermark() {
      return CANCELLED.get();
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
      return pressureRatioForTest(outstanding(), VoxyChunkyBackpressure.highWatermarkSections());
   }

   static double pressureRatioForTest(int var0, int var1) {
      return Math.max(0.0, (double)Math.max(0, var0) / (double)Math.max(1, var1));
   }

   public static int outstanding() {
      VoxyIngestProgress current = VoxyIngestProgress.current();
      return current == null ? 0 : current.outstanding();
   }

   public static void requestEmergencyDrain() {
      if (accelerated()) refreshEmergencyWorkers();
   }

   public static void resetTelemetry() {
      TASK_BASE_SUBMITTED.set(SUBMITTED.get());
      TASK_BASE_COMPLETED.set(COMPLETED.get());
      TASK_BASE_FAILED.set(FAILED_AFTER_CLAIM.get());
      TASK_BASE_CANCELLED.set(CANCELLED.get());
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
      VoxyIngestProgress current = VoxyIngestProgress.current();
      PEAK_OUTSTANDING.set(current == null ? 0 : current.outstanding());
      if (current != null) current.burstActive.set(false);
      PROCESS_CALLS.set(0L);
      PROCESS_NANOS.set(0L);
   }

   public static void logTelemetry() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Voxy ingest telemetry: submitted=%d, completed=%d, process=%d/%.1fms, peakOutstanding=%d, peakJobs=%d, bursts=%d, emergency=%d activations/%d drained (%d chunky/%d drain), hysteresis=%d holds/%d restarts suppressed, quotaStops=%d, active=%.1fms, finalPressure=%.2f, failedAfterClaim=%d, cancelled=%d.%n",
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
         pressureRatio(),
         Math.max(0L, FAILED_AFTER_CLAIM.get() - TASK_BASE_FAILED.get()),
         Math.max(0L, CANCELLED.get() - TASK_BASE_CANCELLED.get())
      );
   }

   private static void drainBatch(State state, Runnable next) {
      if (!accelerated() || DRAINING.get()) return;
      DRAINING.set(true);
      try {
         int limit = batchSize(state.service);
         for (int i = 1; i < limit && state.jobs.steal(state.service); i++) {
            next.run();
         }
      } finally {
         DRAINING.remove();
      }
   }

   private static boolean accelerated() {
      return (initialDrainActive || finalDrainActive
         || AdaptiveChunkController.turboModeActive() && AdaptiveChunkController.generationPriorityActive())
         && !AdaptiveChunkController.foregroundActivityForScheduling();
   }

   private static boolean drainPhaseActive() {
      return initialDrainActive || finalDrainActive;
   }

   private static void refreshEmergencyWorkers() {
      for (State state : STATES.values()) {
         updateEmergencyWorkers(state);
      }
   }

   private static void flush(VoxyIngestBatchScheduler.State var0) {
      int var1 = var0.pending.getAndSet(0);
      if (var1 > 0 && !var0.jobs.closed()) {
         invokeExecute(var0.service, var1);
      }
   }

   private static void updatePressure(State state) {
      VoxyIngestProgress jobs = state.jobs;
      int queued = numJobs(state.service) + state.pending.get();
      jobs.observedJobs = queued;
      if (jobs != VoxyIngestProgress.current()) return;
      int outstanding = jobs.outstanding();
      PEAK_JOBS.accumulateAndGet(queued, Math::max);
      PEAK_OUTSTANDING.accumulateAndGet(outstanding, Math::max);
      int pressure = Math.max(queued, outstanding);
      if (pressure >= VoxyChunkyBackpressure.highWatermarkSections()) {
         if (jobs.burstActive.compareAndSet(false, true)) BURST_EVENTS.incrementAndGet();
         state.highPressureSinceNanos.compareAndSet(0L, System.nanoTime());
      } else if (pressure <= VoxyChunkyBackpressure.resumeWatermarkSections()) {
         jobs.burstActive.set(false);
         state.highPressureSinceNanos.set(0L);
      }
   }

   private static void updateEmergencyWorkers(VoxyIngestBatchScheduler.State var0) {
      if (var0.jobs.closed()) return;
      int var1 = emergencyWorkerTarget(var0);
      var0.targetEmergencyWorkers = var1;
      int var2 = var0.activeEmergencyWorkers.get();
      if (var1 != var0.lastLoggedEmergencyTarget) {
         var0.lastLoggedEmergencyTarget = var1;
         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Voxy emergency ingest workers=%d, jobs=%d, outstanding=%d, slope=%.1f/s, ingest-ewma=%.2fms.%n",
            var1,
            var0.jobs.observedJobs,
            var0.jobs.outstanding(),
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
      if (var0.processJob != null && var0.jobs == VoxyIngestProgress.current() && accelerated()) {
         updatePressure(var0);
         if (var0.jobs != VoxyIngestProgress.current()) return 0;
         int var1 = Math.max(var0.jobs.observedJobs, var0.jobs.outstanding());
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
               && !var0.jobs.closed()
               && var0.jobs == VoxyIngestProgress.current()
               && var0.processJob != null
               && var0.activeEmergencyWorkers.get() <= var0.targetEmergencyWorkers
               && Math.max(numJobs(var0.service) + var0.pending.get(), var0.jobs.outstanding()) > VoxyChunkyBackpressure.resumeWatermarkSections()
               && (var1 || var2 < Integer.MAX_VALUE)
               && var0.jobs.steal(var0.service)
         ) {
            var0.processJob.run();
            if ((++var2 & 7) == 0) {
               var0.targetEmergencyWorkers = emergencyWorkerTarget(var0);
            }
         }

         EMERGENCY_DRAINED.addAndGet((long)var2);
      } finally {
         long var11 = System.nanoTime();
         EMERGENCY_ACTIVE_NANOS.addAndGet(Math.max(0L, var11 - var3));
         if (!var1
            && var2 >= Integer.MAX_VALUE
            && Math.max(numJobs(var0.service) + var0.pending.get(), var0.jobs.outstanding()) > VoxyChunkyBackpressure.resumeWatermarkSections()) {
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
                  double schedulingLoad = AdaptiveChunkController.generationPriorityActive() ? 0.0 : var7;
                  int var9 = adjustedBatchSizeForTest(currentBatchSize, var4, schedulingLoad, var5);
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

   static boolean draining() {
      return DRAINING.get();
   }

   static boolean steal(Object var0) {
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
      private final VoxyIngestProgress jobs;
      private final Object service;
      private final AtomicInteger pending = new AtomicInteger();
      private final AtomicBoolean scheduled = new AtomicBoolean();
      private final AtomicInteger activeEmergencyWorkers = new AtomicInteger();
      private final AtomicLong nextEmergencyStartNanos = new AtomicLong();
      private final AtomicLong highPressureSinceNanos = new AtomicLong();
      private volatile Runnable processJob;
      private volatile int targetEmergencyWorkers;
      private volatile int lastLoggedEmergencyTarget = -1;

      private State(VoxyIngestProgress jobs, Object var1) {
         this.jobs = jobs;
         this.service = var1;
      }
   }
}
