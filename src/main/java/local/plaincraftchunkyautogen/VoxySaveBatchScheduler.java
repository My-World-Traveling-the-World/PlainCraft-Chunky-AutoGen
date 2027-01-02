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
import java.util.function.IntSupplier;

public final class VoxySaveBatchScheduler {
   private static final int MINIMUM_BATCH_SIZE = 4;
   private static final int MAXIMUM_BATCH_SIZE = 32;
   private static final long MAX_DELAY_MICROS = 1500L;
   private static final Map<Session, State> STATES = new ConcurrentHashMap<>();
   private static final ScheduledExecutorService FLUSHER = Executors.newSingleThreadScheduledExecutor(new VoxySaveBatchScheduler.DaemonFactory());
   private static final ExecutorService EMERGENCY_DRAINERS = Executors.newFixedThreadPool(4, new VoxySaveBatchScheduler.EmergencyDaemonFactory());
   private static final ThreadLocal<Boolean> DRAINING = ThreadLocal.withInitial(() -> false);
   private static volatile Method executeMethod;
   private static volatile Method stealMethod;
   private static volatile Method numJobsMethod;
   private static volatile int currentBatchSize = 12;
   private static volatile long lastBatchAdjustmentNanos;
   private static volatile boolean initialDrainActive;
   private static final VoxyJobTimer SAVE_TIMINGS = new VoxyJobTimer();
   private static final AtomicLong SAVE_CALLS = new AtomicLong();
   private static final AtomicLong SAVE_NANOS = new AtomicLong();

   private VoxySaveBatchScheduler() {
   }

   /** 与一个保存服务同寿命。关闭后即使迟到的入队回调重入，也不能重新挂到全局调度器。 */
   public static final class Session {
      private volatile IntSupplier supplier;
      private volatile boolean closed;

      public boolean needsRegistration() {
         return supplier == null && !closed;
      }

      public synchronized void register(IntSupplier jobs) {
         if (!needsRegistration()) return;
         supplier = jobs;
         VoxySaveBackpressure.register(jobs);
      }

      public void runShutdown(Runnable shutdown) {
         try {
            flushOwner(this);
            shutdown.run();
         } finally {
            synchronized (this) {
               closed = true;
               State state = STATES.remove(this);
               if (state != null) {
                  state.pending.set(0);
                  state.targetEmergencyWorkers = 0;
               }
               VoxySaveBackpressure.unregister(supplier);
               supplier = null;
            }
         }
      }
   }

   private static State stateFor(Session session, Object service, Runnable processJob) {
      State state = STATES.get(session);
      if (state != null) return state;
      synchronized (session) {
         if (session.closed) return null;
         return STATES.computeIfAbsent(session, key -> new State(key, service, processJob));
      }
   }

   public static void submit(Session session, Object service, Runnable processJob) {
      State state = stateFor(session, service, processJob);
      if (state == null || session.closed) return;
      if (!accelerated()) {
         invokeExecute(service, 1);
      } else {
         int pending = state.pending.incrementAndGet();
         if (pending >= batchSize(service)) {
            flush(state);
         } else if (state.scheduled.compareAndSet(false, true)) {
            FLUSHER.schedule(() -> {
               state.scheduled.set(false);
               flush(state);
            }, MAX_DELAY_MICROS, TimeUnit.MICROSECONDS);
         }

         updateEmergencyWorkers(state);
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

   public static void drainBatch(Object owner, Runnable next) {
      if (!accelerated() || DRAINING.get()) return;
      State state = owner == null ? null : STATES.get(owner);
      if (state == null) return;
      DRAINING.set(true);
      try {
         int limit = batchSize(state.service);
         for (int i = 1; i < limit && !state.session.closed && steal(state.service); i++) {
            next.run();
         }
      } finally {
         DRAINING.remove();
      }
   }

   public static void requestEmergencyDrain() {
      if (accelerated()) {
         for (State state : STATES.values()) {
            updateEmergencyWorkers(state);
         }
      }
   }

   public static void saveStarted() {
      SAVE_TIMINGS.start(System.nanoTime());
   }

   public static void runJob(Object owner, Runnable job, Runnable next) {
      saveStarted();
      try {
         job.run();
      } catch (Throwable failure) {
         SAVE_TIMINGS.discard();
         throw failure;
      }
      saveFinished();
      drainBatch(owner, next);
   }

   public static void saveFinished() {
      long elapsed = SAVE_TIMINGS.finish(System.nanoTime());
      if (elapsed >= 0L) {
         SAVE_CALLS.incrementAndGet();
         SAVE_NANOS.addAndGet(elapsed);
         SystemPressureMonitor.recordVoxySaveLatency(elapsed);
      }

      // 外层每批检查一次，独立排空线程也有自己的八项复查。
      if (!DRAINING.get()) requestEmergencyDrain();
   }

   public static int currentBatchSize() {
      return currentBatchSize;
   }

   public static void resetTelemetry() {
      SAVE_CALLS.set(0L);
      SAVE_NANOS.set(0L);
   }

   public static void logTelemetry() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Voxy save telemetry: jobs=%d/%.1fms, batch=%d, finalPressure=%.2f.%n",
         SAVE_CALLS.get(),
         (double)SAVE_NANOS.get() / 1000000.0,
         currentBatchSize,
         VoxySaveBackpressure.pressureRatio()
      );
   }

   public static void setInitialDrainActive(boolean var0) {
      initialDrainActive = var0;
   }

   private static boolean accelerated() {
      return (initialDrainActive || AdaptiveChunkController.turboModeActive() && AdaptiveChunkController.generationPriorityActive())
         && !AdaptiveChunkController.foregroundActivityForScheduling();
   }

   private static void updateEmergencyWorkers(VoxySaveBatchScheduler.State var0) {
      if (var0.session.closed) return;
      int var1 = emergencyWorkerTarget(var0);
      var0.targetEmergencyWorkers = var1;
      int var2 = var0.activeEmergencyWorkers.get();
      if (var1 != var0.lastLoggedEmergencyTarget) {
         var0.lastLoggedEmergencyTarget = var1;
         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Voxy emergency save workers=%d, jobs=%d, save-ewma=%.2fms.%n",
            var1,
            numJobs(var0.service) + var0.pending.get(),
            SystemPressureMonitor.voxySaveLatencyMillis()
         );
      }

      while (var2 < var1) {
         if (!var0.activeEmergencyWorkers.compareAndSet(var2, var2 + 1)) {
            var2 = var0.activeEmergencyWorkers.get();
         } else {
            EMERGENCY_DRAINERS.execute(() -> emergencyDrain(var0));
            var2++;
         }
      }
   }

   private static int emergencyWorkerTarget(VoxySaveBatchScheduler.State var0) {
      if (!var0.session.closed && accelerated()) {
         int var2 = numJobs(var0.service) + var0.pending.get();
         int var3 = VoxySaveBackpressure.highWatermarkSections();
         if (var2 < var3) {
            return 0;
         } else {
            double var4 = SystemPressureMonitor.voxySaveLatencyMillis();
            double var6 = SystemPressureMonitor.cpuLoad();
            if (var4 >= 45.0 || var6 >= 0.98) {
               return 0;
            } else if (var4 >= 25.0 || var6 >= 0.94) {
               return 1;
            } else if (var2 >= var3 * 2 && var4 < 10.0 && var6 < 0.88) {
               return 4;
            } else {
               return var2 >= var3 * 3 / 2 && var4 < 15.0 && var6 < 0.92 ? 3 : 2;
            }
         }
      } else {
         return 0;
      }
   }

   private static void emergencyDrain(VoxySaveBatchScheduler.State var0) {
      DRAINING.set(true);

      try {
         flush(var0);
         int var1 = 0;

         while (
            accelerated()
               && !var0.session.closed
               && var0.activeEmergencyWorkers.get() <= var0.targetEmergencyWorkers
               && numJobs(var0.service) + var0.pending.get() > VoxySaveBackpressure.resumeWatermarkSections()
               && steal(var0.service)
         ) {
            var0.processJob.run();
            if ((++var1 & 7) == 0) {
               var0.targetEmergencyWorkers = emergencyWorkerTarget(var0);
            }
         }
      } finally {
         DRAINING.remove();
         var0.activeEmergencyWorkers.decrementAndGet();
         FLUSHER.schedule(() -> updateEmergencyWorkers(var0), 1L, TimeUnit.MILLISECONDS);
      }
   }

   private static void flush(VoxySaveBatchScheduler.State var0) {
      int var1 = var0.pending.getAndSet(0);
      if (var1 > 0 && !var0.session.closed) {
         invokeExecute(var0.service, var1);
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
         throw new IllegalStateException("Unable to dispatch Voxy save batch", var4);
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
         throw new IllegalStateException("Unable to steal a queued Voxy save job", var2);
      }
   }

   private static int batchSize(Object var0) {
      long var1 = System.nanoTime();
      if (lastBatchAdjustmentNanos != 0L && var1 - lastBatchAdjustmentNanos < 1000000000L) {
         return currentBatchSize;
      } else {
         synchronized (VoxySaveBatchScheduler.class) {
            if (lastBatchAdjustmentNanos != 0L && var1 - lastBatchAdjustmentNanos < 1000000000L) {
               return currentBatchSize;
            } else {
               int var4 = numJobs(var0);
               double var5 = SystemPressureMonitor.voxySaveLatencyMillis();
               double var7 = SystemPressureMonitor.cpuLoad();
               boolean generation = AdaptiveChunkController.generationPriorityActive();
               int var9 = currentBatchSize;
               if ((!generation && var7 >= 0.94) || var5 >= 35.0) {
                  var9 -= 4;
               } else if ((!generation && var7 >= 0.86) || var5 >= 18.0) {
                  var9 -= 2;
               } else if (var4 >= 2048 && var5 < 12.0) {
                  var9 += 4;
               } else if (var4 >= 512 && var5 < 18.0) {
                  var9 += 2;
               } else if (var4 < 64 && var9 > 12) {
                  var9--;
               } else if (var4 >= 128 && (generation || var7 < 0.72) && var5 < 8.0) {
                  var9++;
               }

               var9 = Math.max(4, Math.min(32, var9));
               if (var9 != currentBatchSize || lastBatchAdjustmentNanos == 0L) {
                  currentBatchSize = var9;
                  DiagnosticLog.infof(
                     "[PlainCraft Chunky AutoGen] Voxy save batch=%d, jobs=%d, cpu=%.0f%%, save-ewma=%.2fms.%n", var9, var4, var7 * 100.0, var5
                  );
               }

               lastBatchAdjustmentNanos = var1;
               return currentBatchSize;
            }
         }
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
         Thread var2 = new Thread(var1, "PlainCraft Voxy save batch dispatcher");
         var2.setDaemon(true);
         var2.setPriority(6);
         return var2;
      }
   }

   private static final class EmergencyDaemonFactory implements ThreadFactory {
      private final AtomicInteger sequence = new AtomicInteger();

      @Override
      public Thread newThread(Runnable var1) {
         Thread var2 = new Thread(var1, "PlainCraft Voxy emergency save drainer-" + this.sequence.incrementAndGet());
         var2.setDaemon(true);
         var2.setPriority(6);
         return var2;
      }
   }

   private static final class State {
      private final Session session;
      private final Object service;
      private final AtomicInteger pending = new AtomicInteger();
      private final AtomicBoolean scheduled = new AtomicBoolean();
      private final AtomicInteger activeEmergencyWorkers = new AtomicInteger();
      private final Runnable processJob;
      private volatile int targetEmergencyWorkers;
      private volatile int lastLoggedEmergencyTarget = -1;

      private State(Session session, Object service, Runnable processJob) {
         this.session = session;
         this.service = service;
         this.processJob = processJob;
      }
   }
}
