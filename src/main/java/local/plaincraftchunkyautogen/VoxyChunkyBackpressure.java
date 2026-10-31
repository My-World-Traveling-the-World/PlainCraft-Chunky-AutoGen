package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.IntSupplier;

public final class VoxyChunkyBackpressure {
   private static final long BACKLOG_SAMPLE_INTERVAL_NANOS = 50000000L;
   private static final long BACKLOG_TREND_MAX_AGE_NANOS = 250000000L;
   private static final double PREDICTED_PRESSURE_CAP = 1.25;
   private static final StackWalker STACK_WALKER = StackWalker.getInstance();
   private static volatile VoxyChunkyBackpressure.Settings SETTINGS = VoxyChunkyBackpressure.Settings.load();
   private static final Semaphore CHUNKY_INGEST_ADMISSION = new Semaphore(SETTINGS.ingestParallelism, true);
   private static final ThreadLocal<Boolean> CHUNKY_INGEST_ADMITTED = new ThreadLocal<>();
   private static final ThreadLocal<Integer> CHUNKY_SECTION_RESERVATION = new ThreadLocal<>();
   private static final AtomicInteger RESERVED_SECTIONS = new AtomicInteger();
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
      currentBacklog = 0;
      previousBacklog = 0;
      previousBacklogNanos = 0L;
      backlogSlopePerSecond = 0.0;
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
      return var0 == null ? currentBacklog : readBacklog(var0);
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
      if (SETTINGS.enabled) {
         IntSupplier var0 = backlogSupplier;
         if (var0 != null) {
            int var1 = readBacklog(var0);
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

               while (var1 > SETTINGS.resumeWatermarkSections) {
                  if (Thread.interrupted()) {
                     Thread.currentThread().interrupt();
                     return;
                  }

                  if (System.nanoTime() - var2 >= SETTINGS.finalDrainMaxWaitNanos) {
                     System.out.println("[PlainCraft Chunky AutoGen] Initial Voxy ingest drain timed out at " + var1 + ".");
                     return;
                  }

                  LockSupport.parkNanos(SETTINGS.pollNanos);
                  var1 = readBacklog(var0);
               }
            }
         }
      }
   }

   public static void beforeChunkyIngest(IntSupplier var0) {
      if (SETTINGS.enabled && isChunkyIngestCall()) {
         backlogSupplier = var0;
         long var1 = System.nanoTime();

         while (!CHUNKY_INGEST_ADMISSION.tryAcquire()) {
            if (Thread.interrupted()) {
               Thread.currentThread().interrupt();
               return;
            }

            if (System.nanoTime() - var1 >= SETTINGS.maxWaitNanos) {
               logThrottled("Timed out waiting for exclusive Voxy ingest admission; continuing without admission lock.");
               return;
            }

            LockSupport.parkNanos(SETTINGS.pollNanos);
         }

         CHUNKY_INGEST_ADMITTED.set(Boolean.TRUE);
         int var3 = readBacklog(var0);

         int var4;
         for (var4 = SETTINGS.estimatedSectionsPerChunk; var3 + RESERVED_SECTIONS.get() + var4 > SETTINGS.sectionCreditLimit; var3 = readBacklog(var0)) {
            if (Thread.currentThread().isInterrupted()) {
               return;
            }

            if (System.nanoTime() - var1 >= SETTINGS.maxWaitNanos) {
               logThrottled("Section credit wait timed out with backlog=" + var3 + ", reserved=" + RESERVED_SECTIONS.get() + ".");
               break;
            }

            LockSupport.parkNanos(SETTINGS.pollNanos);
         }

         RESERVED_SECTIONS.addAndGet(var4);
         CHUNKY_SECTION_RESERVATION.set(var4);
         if (var3 >= SETTINGS.highWatermarkSections) {
            logThrottled("Voxy ingest backlog reached " + var3 + " sections; pausing Chunky until it drains below " + SETTINGS.resumeWatermarkSections + ".");

            while (var3 > SETTINGS.resumeWatermarkSections) {
               if (Thread.currentThread().isInterrupted()) {
                  return;
               }

               long var5 = System.nanoTime() - var1;
               if (var5 >= SETTINGS.maxWaitNanos) {
                  logThrottled("Voxy ingest backpressure timed out after " + SETTINGS.maxWaitSeconds + " seconds with " + var3 + " sections queued.");
                  return;
               }

               LockSupport.parkNanos(SETTINGS.pollNanos);
               var3 = readBacklog(var0);
            }
         }
      }
   }

   public static void afterChunkyIngest() {
      Integer var0 = CHUNKY_SECTION_RESERVATION.get();
      if (var0 != null) {
         CHUNKY_SECTION_RESERVATION.remove();
         RESERVED_SECTIONS.addAndGet(-var0);
      }

      if (Boolean.TRUE.equals(CHUNKY_INGEST_ADMITTED.get())) {
         CHUNKY_INGEST_ADMITTED.remove();
         CHUNKY_INGEST_ADMISSION.release();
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
      return STACK_WALKER.walk(var0 -> var0.limit(24L).anyMatch(var0x -> var0x.getClassName().equals("org.popcraft.chunky.platform.FabricWorld")));
   }

   private static int readBacklog(IntSupplier var0) {
      try {
         int var1 = Math.max(0, var0.getAsInt());
         recordBacklog(var1);
         currentBacklog = var1;
         return var1;
      } catch (Throwable var2) {
         backlogSupplier = null;
         currentBacklog = 0;
         return 0;
      }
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

   private static synchronized void recordBacklog(int var0) {
      long var1 = System.nanoTime();
      VoxyChunkyBackpressure.BacklogTrend var3 = updateBacklogTrendForTest(
         previousBacklog, previousBacklogNanos, backlogSlopePerSecond, var0, var1, SETTINGS.resumeWatermarkSections
      );
      previousBacklog = var3.backlog;
      previousBacklogNanos = var3.sampleNanos;
      backlogSlopePerSecond = var3.slopePerSecond;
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
