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

public final class VoxySaveBackpressure {
   private static final long BACKLOG_SAMPLE_INTERVAL_NANOS = 50000000L;
   private static final long BACKLOG_TREND_MAX_AGE_NANOS = 250000000L;
   private static volatile VoxySaveBackpressure.Settings SETTINGS = VoxySaveBackpressure.Settings.load();
   private static volatile IntSupplier backlogSupplier;
   private static volatile int currentBacklog;
   private static volatile int previousBacklog;
   private static volatile long previousBacklogNanos;
   private static volatile double backlogSlopePerSecond;
   private static volatile long lastLogNanos;

   private VoxySaveBackpressure() {
   }

   static synchronized void reloadSettings() {
      SETTINGS = VoxySaveBackpressure.Settings.load();
      resetSamples();
   }

   private static void resetSamples() {
      currentBacklog = 0;
      previousBacklog = 0;
      previousBacklogNanos = 0L;
      backlogSlopePerSecond = 0.0;
   }

   public static synchronized void register(IntSupplier supplier) {
      if (supplier == null || backlogSupplier == supplier) return;
      resetSamples();
      backlogSupplier = supplier;
   }

   static synchronized void unregister(IntSupplier supplier) {
      if (supplier == null || backlogSupplier != supplier) return;
      resetSamples();
      backlogSupplier = null;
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
      return VoxyChunkyBackpressure.pressureRatioForTest(currentBacklog, SETTINGS.highWatermarkSections);
   }

   public static double predictedPressureRatio() {
      int var0 = VoxyChunkyBackpressure.cappedPredictedBacklogForTest(currentBacklog, predictedBacklog(), SETTINGS.highWatermarkSections);
      return VoxyChunkyBackpressure.pressureRatioForTest(var0, SETTINGS.highWatermarkSections);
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

   public static int refreshPressure() {
      return currentBacklog();
   }

   public static void awaitInitialDrain() {
      awaitInitialDrain(() -> false);
   }

   static void awaitInitialDrain(BooleanSupplier stopping) {
      if (SETTINGS.enabled) {
         IntSupplier var0 = backlogSupplier;
         if (var0 != null) {
            int var1 = readBacklog(var0);
            if (var1 > SETTINGS.resumeWatermarkSections) {
               long var2 = System.nanoTime();
               System.out
                  .println(
                     "[PlainCraft Chunky AutoGen] Draining initial Voxy save backlog "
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
                     System.out.println("[PlainCraft Chunky AutoGen] Initial Voxy save drain timed out at " + var1 + ".");
                     return;
                  }

                  LockSupport.parkNanos(SETTINGS.pollNanos);
                  var1 = readBacklog(var0);
               }
            }
         }
      }
   }

   public static void awaitCapacity() {
      int var0 = refreshPressure();
      if (SETTINGS.enabled && var0 >= SETTINGS.highWatermarkSections) {
         logThrottled("Voxy save backlog is " + var0 + " sections; token-bucket throttling remains active without fully pausing Chunky.");
      }
   }

   public static void awaitFinalDrain() {
      if (SETTINGS.enabled && SETTINGS.finalDrainEnabled) {
         IntSupplier var0 = backlogSupplier;
         if (var0 != null) {
            int var1 = readBacklog(var0);
            if (var1 > SETTINGS.resumeWatermarkSections) {
               long var2 = System.nanoTime();
               logThrottled("Waiting for final Voxy save drain from " + var1 + " to " + SETTINGS.resumeWatermarkSections + " sections.");

               while (var1 > SETTINGS.resumeWatermarkSections) {
                  if (Thread.interrupted()) {
                     Thread.currentThread().interrupt();
                     return;
                  }

                  if (System.nanoTime() - var2 >= SETTINGS.finalDrainMaxWaitNanos) {
                     logThrottled("Final Voxy save drain timed out with " + var1 + " sections queued.");
                     return;
                  }

                  LockSupport.parkNanos(SETTINGS.pollNanos);
                  var1 = readBacklog(var0);
               }
            }
         }
      }
   }

   private static int readBacklog(IntSupplier supplier) {
      if (backlogSupplier != supplier) return 0;
      try {
         // 调用服务时不持有采样锁，旧服务的迟到读数和异常都不能影响新服务。
         return recordBacklog(supplier, Math.max(0, supplier.getAsInt()));
      } catch (RuntimeException stopped) {
         unregister(supplier);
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

   private static synchronized int recordBacklog(IntSupplier supplier, int var0) {
      if (backlogSupplier != supplier) return 0;
      long var1 = System.nanoTime();
      long var3 = previousBacklogNanos;
      if (var0 <= SETTINGS.resumeWatermarkSections && var0 <= previousBacklog) {
         backlogSlopePerSecond = 0.0;
      }

      if (var3 != 0L && var1 > var3) {
         double var5 = (double)(var1 - var3) / 1.0E9;
         if (var1 - var3 >= 50000000L) {
            double var7 = (double)(var0 - previousBacklog) / var5;
            backlogSlopePerSecond = backlogSlopePerSecond == 0.0 ? var7 : backlogSlopePerSecond + 0.25 * (var7 - backlogSlopePerSecond);
            if (var0 <= SETTINGS.resumeWatermarkSections && var7 <= 0.0) {
               backlogSlopePerSecond = 0.0;
            }
         }
      }

      previousBacklog = var0;
      previousBacklogNanos = var1;
      currentBacklog = var0;
      return var0;
   }

   private static int predictedBacklog() {
      long var0 = previousBacklogNanos == 0L ? Long.MAX_VALUE : Math.max(0L, System.nanoTime() - previousBacklogNanos);
      double var2 = Math.max(0.0, backlogSlopePerSecond);
      return currentBacklog > SETTINGS.resumeWatermarkSections && var0 <= 250000000L
         ? currentBacklog + (int)Math.ceil(var2 * (double)SETTINGS.trendLookaheadNanos / 1.0E9)
         : currentBacklog;
   }

   private static void logThrottled(String var0) {
      long var1 = System.nanoTime();
      if (var1 - lastLogNanos >= SETTINGS.logIntervalNanos) {
         synchronized (VoxySaveBackpressure.class) {
            if (var1 - lastLogNanos >= SETTINGS.logIntervalNanos) {
               lastLogNanos = var1;
               System.out.println("[PlainCraft Chunky AutoGen] " + var0);
            }
         }
      }
   }

   private static record Settings(
      boolean enabled,
      int highWatermarkSections,
      int resumeWatermarkSections,
      long pollNanos,
      long maxWaitNanos,
      long logIntervalNanos,
      long trendLookaheadNanos,
      boolean finalDrainEnabled,
      long finalDrainMaxWaitNanos
   ) {
      private static VoxySaveBackpressure.Settings load() {
         Properties var0 = loadProperties();
         int var1 = readInt(var0, "voxySaveBackpressureHighSections", 2048, 256, 5000);
         int var2 = readInt(var0, "voxySaveBackpressureResumeSections", 1024, 128, var1);
         int var3 = readInt(var0, "voxySaveBackpressurePollMicros", 500, 100, 10000);
         int var4 = readInt(var0, "voxySaveBackpressureMaxWaitSeconds", 30, 5, 300);
         int var5 = readInt(var0, "voxySaveBackpressureLogSeconds", 5, 1, 60);
         int var6 = readInt(var0, "voxyFinalDrainMaxWaitSeconds", 90, 5, 600);
         return new VoxySaveBackpressure.Settings(
            readBoolean(var0, "voxySaveBackpressureEnabled", true),
            var1,
            var2,
            (long)var3 * 1000L,
            (long)var4 * 1000000000L,
            (long)var5 * 1000000000L,
            (long)readInt(var0, "voxyBacklogTrendLookaheadMillis", 2000, 0, 10000) * 1000000L,
            readBoolean(var0, "voxyFinalDrainEnabled", true),
            (long)var6 * 1000000000L
         );
      }

      private static Properties loadProperties() {
         Properties var0 = new Properties();
         Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
         if (!Files.isRegularFile(var1)) {
            return var0;
         } else {
            try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
               var0.load(var2);
            } catch (IOException var7) {
               System.err.println("[PlainCraft Chunky AutoGen] Failed to read Voxy save settings: " + var7.getMessage());
            }

            return var0;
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
