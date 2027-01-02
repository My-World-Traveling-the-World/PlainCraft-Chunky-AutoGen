package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

public final class VoxyChunkyBackpressure {
   private static final long BACKLOG_SAMPLE_INTERVAL_NANOS = 50000000L;
   private static final long BACKLOG_TREND_MAX_AGE_NANOS = 250000000L;
   private static final double PREDICTED_PRESSURE_CAP = 1.25;
   private static final StackWalker STACK_WALKER = StackWalker.getInstance();
   private static volatile VoxyChunkyBackpressure.Settings SETTINGS = VoxyChunkyBackpressure.Settings.load();
   private static VoxyIngestProgress ingestOwner;
   private static long suspendedSince;
   private static long previousCompleted;
   private static int consumedPerTick;
   private static int previousRate;
   private static final RecentDeliveries DELIVERIES = new RecentDeliveries();
   private static long measuredChunks;
   private static long measuredSections;
   private static int peakSparseCredit;
   private static volatile IntSupplier backlogSupplier;
   private static volatile int currentBacklog;
   private static volatile int previousBacklog;
   private static volatile long previousBacklogNanos;
   private static volatile double backlogSlopePerSecond;
   private static volatile long lastLogNanos;

   private VoxyChunkyBackpressure() {
   }

   static synchronized void reloadSettings() {
      SETTINGS = VoxyChunkyBackpressure.Settings.load();
      resetSamples();
   }

   public static int clampWorkingCount(int var0) {
      return Math.max(1, Math.min(var0, SETTINGS.chunkyHardMaxWorkingCount));
   }

   public static int limitWorkingCount(int var0, int var1) {
      return scaleLimit(var0, var1, currentBacklog);
   }

   public static int limitOpenClTasks(int var0, int var1) {
      return scaleLimit(var0, var1, currentBacklog);
   }

   public static double pressureRatio() {
      return actualPressureRatio();
   }

   public static double actualPressureRatio() {
      return pressureRatioForTest(currentBacklog, SETTINGS.highWatermarkSections);
   }

   public static double predictedPressureRatio() {
      int var0 = cappedPredictedBacklogForTest(currentBacklog, predictedBacklog(), SETTINGS.highWatermarkSections);
      return pressureRatioForTest(var0, SETTINGS.highWatermarkSections);
   }

   public static int currentBacklog() {
      IntSupplier var0 = backlogSupplier;
      // Raw or vanilla ingest may precede the first Chunky chunk in this world.
      return var0 == null ? VoxyIngestBatchScheduler.outstanding() : readBacklog(var0);
   }

   public static int highWatermarkSections() {
      return SETTINGS.highWatermarkSections;
   }

   public static int resumeWatermarkSections() {
      return SETTINGS.resumeWatermarkSections;
   }

   public static double backlogSlopePerSecond() {
      return backlogSlopePerSecond;
   }

   public static int predictedBacklogSections() {
      return predictedBacklog();
   }

   public static void awaitInitialDrain() {
      awaitInitialDrain(() -> false);
   }

   static void awaitInitialDrain(BooleanSupplier stopping) {
      if (SETTINGS.enabled) {
         IntSupplier var0 = backlogSupplier;
         if (var0 != null || VoxyIngestBatchScheduler.outstanding() > 0) {
            int var1 = currentBacklog();
            if (var1 > SETTINGS.resumeWatermarkSections) {
               long var2 = System.nanoTime();
               System.out
                  .println(
                     "[PlainCraft Chunky AutoGen] Draining initial Voxy ingest backlog "
                        + var1
                        + " -> "
                        + SETTINGS.resumeWatermarkSections
                        + " before starting Chunky timing."
                  );

               while (var1 > SETTINGS.resumeWatermarkSections && !stopping.getAsBoolean()) {
                  if (Thread.interrupted()) {
                     Thread.currentThread().interrupt();
                     return;
                  }

                  if (System.nanoTime() - var2 >= SETTINGS.finalDrainMaxWaitNanos) {
                     System.out.println("[PlainCraft Chunky AutoGen] Initial Voxy ingest drain timed out at " + var1 + ".");
                     return;
                  }

                  LockSupport.parkNanos(Math.max(SETTINGS.pollNanos, 10_000_000L));
                  var1 = currentBacklog();
               }
            }
         }
      }
   }

   /** 已生成的区块在服务端线程交给 Voxy。此处只登记队列，既不丢区块也不等待空位。 */
   public static long beginChunkyIngest(VoxyIngestProgress owner, IntSupplier jobs) {
      return beginChunkyIngest(owner, jobs, isChunkyIngestCall());
   }

   public static long beginChunkyIngest(VoxyIngestProgress owner, IntSupplier jobs, boolean fromChunky) {
      if (!fromChunky || !SETTINGS.enabled) return -1L;
      registerIngest(owner, jobs);
      return owner.submitted();
   }

   public static void observeChunkyIngest(VoxyIngestProgress owner, IntSupplier jobs) {
      beginChunkyIngest(owner, jobs);
   }

   /** 只计入本次 enqueueIngest 真正追加的节。同期其他提交最多让估计偏保守。 */
   public static synchronized void finishChunkyIngest(VoxyIngestProgress owner, long before) {
      if (before < 0 || owner != ingestOwner || owner.closed()) return;
      long sections = owner.submitted() - before;
      measuredChunks++;
      measuredSections += sections;
      DELIVERIES.record(sections, SETTINGS.estimatedSectionsPerChunk, System.nanoTime());
   }

   static synchronized void logDeliveries() {
      if (measuredChunks == 0) return;
      DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Voxy 区块回交 chunks=%d sections=%d peakSparseCredit=%d",
         measuredChunks, measuredSections, peakSparseCredit);
   }

   // 回交与采样错开时，小批次可能在下一次 50 ms 采样前已排空。
   static synchronized void drained(VoxyIngestProgress owner) {
      if (owner == ingestOwner && !owner.closed()) DELIVERIES.drained(System.nanoTime());
   }

   static synchronized void registerIngest(VoxyIngestProgress owner, IntSupplier jobs) {
      if (owner.closed() || (ingestOwner == owner && backlogSupplier != null)) return;
      owner.activate();
      ingestOwner = owner;
      backlogSupplier = jobs;
      resetSamples();
   }

   public static synchronized void onIngestShutdown(Object owner) {
      if (ingestOwner != owner) return;
      ingestOwner = null;
      backlogSupplier = null;
      resetSamples();
   }

   static synchronized void resetSamples() {
      currentBacklog = 0;
      previousBacklog = 0;
      previousBacklogNanos = 0L;
      consumedPerTick = 0;
      previousRate = 0;
      DELIVERIES.reset();
      measuredChunks = 0;
      measuredSections = 0;
      peakSparseCredit = 0;
      backlogSlopePerSecond = 0.0;
      suspendedSince = 0L;
   }

   /** 只由 Chunky 提交线程调用。为即将交付的并行区块留出空间，积压时让现有请求先完成。 */
   static synchronized boolean allowSubmission(int backlog, int inFlight, long now) {
      Settings settings = SETTINGS;
      if (!settings.enabled || backlogSupplier == null && backlog == 0) return true;
      int unit = settings.estimatedSectionsPerChunk;
      long room = (long) settings.sectionCreditLimit - backlog;
      boolean full = backlog > 0 && (backlog >= settings.highWatermarkSections || room < unit);
      if (full || backlog > settings.resumeWatermarkSections || VoxySaveBackpressure.pressureRatio() >= 1.0) {
         DELIVERIES.reset();
      }
      if (!full && (suspendedSince == 0L || backlog <= settings.resumeWatermarkSections)) {
         suspendedSince = 0L;
         int drain = drainCredit(previousRate, consumedPerTick, now - previousBacklogNanos,
            settings.sectionCreditLimit);
         int sparse = DELIVERIES.credit(room, unit, settings.ingestParallelism, now,
               AdaptiveChunkController.generationPriorityActive());
         peakSparseCredit = Math.max(peakSparseCredit, sparse);
         return fitsWindow(backlog, inFlight, room, unit, settings.ingestParallelism,
            settings.resumeWatermarkSections, Math.max(drain, sparse));
      }
      if (suspendedSince == 0L) {
         suspendedSince = now;
         logThrottled("Voxy 积压 " + backlog + " 节，Chunky 暂缓提交新区块，等待在途 " + inFlight + " 块回交。");
      }
      // 上游计数卡住时每个超时周期只探测一块，避免所有生产线程一起放行。
      if (inFlight == 0 && now - suspendedSince >= settings.maxWaitNanos) {
         suspendedSince = now;
         logThrottled("Voxy 等待 " + settings.maxWaitSeconds + " 秒后试投一块，剩余 " + backlog + " 节。");
         return true;
      }
      return false;
   }

   /** 连续两次有实际回交时，按两次较低值多预支一刻。停滞、读数过期立即撤回额外额度。 */
   static int drainCredit(int previous, int current, long age, int limit) {
      if (age < 0 || age > BACKLOG_TREND_MAX_AGE_NANOS || current <= 0) return 0;
      int extra = age <= 2 * BACKLOG_SAMPLE_INTERVAL_NANOS ? Math.min(previous, current) : 0;
      return (int) Math.min(limit, (long) current + extra);
   }

   static boolean fitsWindow(int backlog, int inFlight, long room, int unit, int parallelism, int resume, int drain) {
      if (inFlight == 0) return backlog == 0 || room >= unit;
      long deliveries = (long) inFlight + 1L;
      long reserved = Math.min(deliveries, parallelism) * unit;
      long credit = backlog <= resume ? drain : 0L;
      return room >= reserved && room + credit >= deliveries * unit;
   }

   /** 连续一批轻量区块才降低远期预留。近期并行回交保留全额，其余每块至少保留一半。 */
   static final class RecentDeliveries {
      private static final int REQUIRED_CHUNKS = 16;
      private int lightChunks;
      private long lastChunkNanos;
      private long lastDrainNanos;

      void reset() {
         lightChunks = 0;
         lastChunkNanos = 0;
         lastDrainNanos = 0;
      }

      void record(long sections, int unit, long now) {
         if (sections <= 0 || sections > unit / 4) {
            reset();
            return;
         }
         if (!fresh(lastChunkNanos, now)) lightChunks = 0;
         lightChunks = Math.min(REQUIRED_CHUNKS, lightChunks + 1);
         lastChunkNanos = now;
      }

      void drained(long now) {
         lastDrainNanos = now;
      }

      int credit(long room, int unit, int parallelism, long now, boolean generation) {
         if (!fresh(lastChunkNanos, now) || !fresh(lastDrainNanos, now)) return 0;
         int credit = (int) Math.max(0L, room - (long) parallelism * unit);
         if (lightChunks >= REQUIRED_CHUNKS) return credit;
         // With 2048 credits and 136 sections per cold chunk, the 16th chunk
         // used to wait behind a 15-slot ceiling. Grant half the extra credit
         // after eight confirmed light deliveries, with the same drain guard.
         return generation && lightChunks >= REQUIRED_CHUNKS / 2 ? credit / 2 : 0;
      }

      private boolean fresh(long sample, long now) {
         return sample != 0 && now - sample >= 0 && now - sample <= BACKLOG_TREND_MAX_AGE_NANOS;
      }
   }

   public static void awaitFinalDrain() {
      if (SETTINGS.enabled && SETTINGS.finalDrainEnabled) {
         IntSupplier var0 = backlogSupplier;
         if (var0 != null) {
            int var1 = readBacklog(var0);
            if (var1 > SETTINGS.resumeWatermarkSections) {
               long var2 = System.nanoTime();
               VoxyIngestBatchScheduler.setFinalDrainActive(true);

               try {
                  VoxyIngestBatchScheduler.requestEmergencyDrain();
                  logThrottled("Waiting for final Voxy ingest drain from " + var1 + " to " + SETTINGS.resumeWatermarkSections + " sections.");

                  while (var1 > SETTINGS.resumeWatermarkSections) {
                     if (Thread.interrupted()) {
                        Thread.currentThread().interrupt();
                        return;
                     }

                     if (System.nanoTime() - var2 >= SETTINGS.finalDrainMaxWaitNanos) {
                        logThrottled("Final Voxy ingest drain timed out with " + var1 + " sections queued.");
                        return;
                     }

                     LockSupport.parkNanos(SETTINGS.pollNanos);
                     var1 = readBacklog(var0);
                  }
               } finally {
                  VoxyIngestBatchScheduler.setFinalDrainActive(false);
               }
            }
         }
      }
   }

   public static boolean isChunkyIngestCall() {
      // GenerationTask 在首个投递前登记，回交和排空后注销。普通跑图无需遍历调用栈。
      if (!AdaptiveChunkController.hasActiveTasks()) return false;
      return STACK_WALKER.walk(var0 -> var0.limit(24L).anyMatch(var0x -> var0x.getClassName().equals("org.popcraft.chunky.platform.FabricWorld")));
   }

   /** 取数时不占用调度锁。切换世界后返回的旧读数或异常都不能覆盖新队列。 */
   private static int readBacklog(IntSupplier jobs) {
      if (backlogSupplier != jobs) return 0;
      int backlog;
      try {
         backlog = Math.max(0, jobs.getAsInt());
      } catch (RuntimeException closed) {
         synchronized (VoxyChunkyBackpressure.class) {
            if (backlogSupplier == jobs) onIngestShutdown(ingestOwner);
         }
         return 0;
      }
      return recordBacklog(jobs, backlog);
   }

   private static int scaleLimit(int var0, int var1, int var2) {
      if (!SETTINGS.enabled || var2 <= SETTINGS.resumeWatermarkSections) {
         return var0;
      } else if (var2 >= SETTINGS.highWatermarkSections) {
         return var1;
      } else {
         int var3 = SETTINGS.highWatermarkSections - SETTINGS.resumeWatermarkSections;
         int var4 = SETTINGS.highWatermarkSections - var2;
         int var5 = var1 + (var0 - var1) * var4 / Math.max(1, var3);
         return Math.max(var1, Math.min(var0, var5));
      }
   }

   private static synchronized int recordBacklog(IntSupplier jobs, int backlog) {
      if (backlogSupplier != jobs) return 0;
      long now = System.nanoTime();
      BacklogTrend sample = updateBacklogTrendForTest(
         previousBacklog, previousBacklogNanos, backlogSlopePerSecond, backlog, now, SETTINGS.resumeWatermarkSections
      );
      if (sample.sampleNanos != previousBacklogNanos) {
         long interval = now - previousBacklogNanos;
         long completed = ingestOwner.completed();
         previousRate = consumedPerTick;
         consumedPerTick = previousBacklogNanos == 0L || interval <= 0 || interval > BACKLOG_TREND_MAX_AGE_NANOS ? 0
            : (int) Math.min(SETTINGS.sectionCreditLimit, (completed - previousCompleted) * BACKLOG_SAMPLE_INTERVAL_NANOS / interval);
         if (consumedPerTick > 0) DELIVERIES.drained(now);
         previousCompleted = completed;
      }
      previousBacklog = sample.backlog;
      previousBacklogNanos = sample.sampleNanos;
      backlogSlopePerSecond = sample.slopePerSecond;
      currentBacklog = backlog;
      return backlog;
   }

   private static int predictedBacklog() {
      long var0 = previousBacklogNanos == 0L ? Long.MAX_VALUE : Math.max(0L, System.nanoTime() - previousBacklogNanos);
      return predictedBacklogForTest(currentBacklog, backlogSlopePerSecond, SETTINGS.resumeWatermarkSections, SETTINGS.trendLookaheadNanos, var0);
   }

   static VoxyChunkyBackpressure.BacklogTrend updateBacklogTrendForTest(int var0, long var1, double var3, int var5, long var6, int var8) {
      if (var1 != 0L && var6 > var1) {
         if (var5 <= var8 && var5 <= var0) {
            var3 = 0.0;
         }

         long var11;
         if ((var11 = var6 - var1) < 50000000L) {
            return new VoxyChunkyBackpressure.BacklogTrend(var0, var1, var3);
         } else {
            double var13 = (double)var11 / 1.0E9;
            double var15 = (double)(var5 - var0) / var13;
            double var9 = var3 == 0.0 ? var15 : var3 + 0.25 * (var15 - var3);
            if (var5 <= var8 && var15 <= 0.0) {
               var9 = 0.0;
            }

            return new VoxyChunkyBackpressure.BacklogTrend(var5, var6, var9);
         }
      } else {
         return new VoxyChunkyBackpressure.BacklogTrend(var5, var6, var5 <= var8 ? 0.0 : var3);
      }
   }

   static int predictedBacklogForTest(int var0, double var1, int var3, long var4, long var6) {
      int var8 = Math.max(0, var0);
      if (var8 > var3 && !(var1 <= 0.0) && var6 <= 250000000L) {
         double var9 = var1 * (double)Math.max(0L, var4) / 1.0E9;
         long var11 = (long)var8 + (long)Math.ceil(var9);
         return (int)Math.min(2147483647L, Math.max((long)var8, var11));
      } else {
         return var8;
      }
   }

   static int cappedPredictedBacklogForTest(int var0, int var1, int var2) {
      int var3 = Math.max(0, var0);
      int var4 = Math.max(1, var2);
      long var5 = Math.max((long)var3, (long)Math.ceil((double)var4 * 1.25));
      return (int)Math.min(2147483647L, Math.max((long)var3, Math.min((long)Math.max(0, var1), var5)));
   }

   static double pressureRatioForTest(int var0, int var1) {
      return Math.max(0.0, (double)Math.max(0, var0) / (double)Math.max(1, var1));
   }

   private static void logThrottled(String var0) {
      long var1 = System.nanoTime();
      if (var1 - lastLogNanos >= SETTINGS.logIntervalNanos) {
         Class<VoxyChunkyBackpressure> var4 = VoxyChunkyBackpressure.class;
         synchronized (VoxyChunkyBackpressure.class) {
            if (var1 - lastLogNanos >= SETTINGS.logIntervalNanos) {
               lastLogNanos = var1;
               System.out.println("[PlainCraft Chunky AutoGen] " + var0);
            }
         }
      }
   }

   static record BacklogTrend(int backlog, long sampleNanos, double slopePerSecond) {
   }

   private static record Settings(
      boolean enabled,
      int highWatermarkSections,
      int resumeWatermarkSections,
      long pollNanos,
      int maxWaitSeconds,
      long maxWaitNanos,
      long logIntervalNanos,
      int chunkyHardMaxWorkingCount,
      int ingestParallelism,
      int sectionCreditLimit,
      int estimatedSectionsPerChunk,
      long trendLookaheadNanos,
      boolean finalDrainEnabled,
      long finalDrainMaxWaitNanos
   ) {
      private static VoxyChunkyBackpressure.Settings load() {
         Properties var0 = new Properties();
         Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
         if (Files.isRegularFile(var1)) {
            try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
               var0.load(var2);
            } catch (IOException var12) {
               System.err.println("[PlainCraft Chunky AutoGen] Failed to read streaming settings: " + var12.getMessage());
            }
         }

         boolean var13 = readBoolean(var0, "voxyBackpressureEnabled", true);
         int var3 = readInt(var0, "voxyBackpressureHighSections", 768, 128, 8192);
         int var4 = readInt(var0, "voxyBackpressureResumeSections", 384, 64, var3);
         int var5 = readInt(var0, "voxyBackpressurePollMicros", 500, 100, 10000);
         int var6 = readInt(var0, "voxyBackpressureMaxWaitSeconds", 30, 5, 300);
         int var7 = readInt(var0, "voxyBackpressureLogSeconds", 5, 1, 60);
         int var8 = readInt(var0, "chunkyHardMaxWorkingCount", 28, 4, 64);
         int var9 = readInt(var0, "voxyFinalDrainMaxWaitSeconds", 90, 5, 600);
         return new VoxyChunkyBackpressure.Settings(
            var13,
            var3,
            var4,
            (long)var5 * 1000L,
            var6,
            (long)var6 * 1000000000L,
            (long)var7 * 1000000000L,
            var8,
            ingestParallelism(var0),
            readInt(var0, "voxySectionCreditLimit", var3, 128, 8192),
            readInt(var0, "voxyEstimatedSectionsPerChunk", 136, 16, 512),
            (long)readInt(var0, "voxyBacklogTrendLookaheadMillis", 2000, 0, 10000) * 1000000L,
            readBoolean(var0, "voxyFinalDrainEnabled", true),
            (long)var9 * 1000000000L
         );
      }

      private static int ingestParallelism(Properties var0) {
         String var1 = var0.getProperty("voxyIngestParallelism");
         if (var1 != null) {
            try {
               int var2 = Integer.parseInt(var1.trim());
               if (var2 >= 1 && var2 <= 8) {
                  return var2;
               }
            } catch (NumberFormatException var3) {
            }
         }

         int var4 = Math.max(1, Runtime.getRuntime().availableProcessors());
         if (var4 <= 4) {
            return 2;
         } else if (var4 <= 8) {
            return 3;
         } else if (var4 <= 16) {
            return 4;
         } else {
            return var4 <= 32 ? 6 : 8;
         }
      }

      private static boolean readBoolean(Properties var0, String var1, boolean var2) {
         String var3 = var0.getProperty(var1);
         return var3 == null ? var2 : Boolean.parseBoolean(var3.trim());
      }

      private static int readInt(Properties var0, String var1, int var2, int var3, int var4) {
         String var5 = var0.getProperty(var1);
         if (var5 == null) {
            return var2;
         } else {
            try {
               return Math.max(var3, Math.min(var4, Integer.parseInt(var5.trim())));
            } catch (NumberFormatException var7) {
               return var2;
            }
         }
      }
   }
}
