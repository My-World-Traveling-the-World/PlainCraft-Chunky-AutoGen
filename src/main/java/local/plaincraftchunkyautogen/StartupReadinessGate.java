package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

public final class StartupReadinessGate {
   private static final StartupReadinessGate.Settings SETTINGS = StartupReadinessGate.Settings.load();
   private static boolean countdownActive;
   private static boolean readinessActive;
   private static boolean releaseGranted;
   private static long countdownStartedNanos;
   private static long lastCheckNanos;
   private static long lastLogNanos;
   private static int healthyChecks;

   private StartupReadinessGate() {
   }

   public static synchronized boolean shouldDelay(boolean var0, boolean var1) {
      return shouldDelayAt(var0, var1, System.nanoTime(), null);
   }

   static synchronized boolean shouldDelayAt(boolean var0, boolean var1, long var2, StartupReadinessGate.ReadinessSnapshot var4) {
      if (!var0) {
         reset();
         return false;
      } else if (!var1) {
         if (countdownActive || readinessActive || releaseGranted) {
            System.out.println("[PlainCraft Chunky AutoGen] Startup wall-clock timer reset: no players online.");
         }

         reset();
         return true;
      } else if (releaseGranted) {
         return false;
      } else {
         if (!countdownActive) {
            countdownActive = true;
            countdownStartedNanos = var2;
            lastLogNanos = var2;
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] First player joined; waiting "
                     + SETTINGS.minimumDelayNanos / 1000000000L
                     + "s of real time before startup readiness checks. Server TPS does not affect this timer."
               );
         }

         long var5 = Math.max(0L, var2 - countdownStartedNanos);
         if (var5 < SETTINGS.minimumDelayNanos) {
            if (var2 - lastLogNanos >= SETTINGS.countdownLogIntervalNanos) {
               lastLogNanos = var2;
               double var11 = (double)(SETTINGS.minimumDelayNanos - var5) / 1.0E9;
               System.out.println(String.format(Locale.ROOT, "[PlainCraft Chunky AutoGen] Startup wall-clock waiting: %.1fs remaining.", var11));
            }

            return true;
         } else {
            long var7 = var5 - SETTINGS.minimumDelayNanos;
            if (!readinessActive) {
               readinessActive = true;
               lastCheckNanos = 0L;
               lastLogNanos = 0L;
               healthyChecks = 0;
               if (!SETTINGS.enabled) {
                  System.out.println("[PlainCraft Chunky AutoGen] Startup wall-clock delay elapsed; readiness checks are disabled, starting Chunky now.");
                  releaseGranted = true;
                  return false;
               }

               System.out
                  .println(
                     "[PlainCraft Chunky AutoGen] Startup wall-clock delay elapsed; waiting for "
                        + SETTINGS.requiredHealthyChecks
                        + " stable checks, max extra "
                        + SETTINGS.maxExtraNanos / 1000000000L
                        + "s."
                  );
            }

            if (var7 >= SETTINGS.maxExtraNanos) {
               System.out
                  .println(
                     "[PlainCraft Chunky AutoGen] Startup readiness gate timed out after "
                        + formatSeconds(var7)
                        + "s extra; starting Chunky with safety ramp enabled."
                  );
               releaseGranted = true;
               return false;
            } else if (lastCheckNanos != 0L && var2 - lastCheckNanos < SETTINGS.checkIntervalNanos) {
               return true;
            } else {
               lastCheckNanos = var2;
               StartupReadinessGate.ReadinessSnapshot var9 = var4 == null ? captureSnapshot() : var4;
               boolean var10 = (var9.tickMillis == 0.0 || var9.tickMillis <= SETTINGS.maximumTickMillis)
                  && var9.heapRatio <= SETTINGS.maximumHeapRatio
                  && var9.ingestPressure <= SETTINGS.maximumVoxyPressure
                  && var9.savePressure <= SETTINGS.maximumVoxyPressure;
               healthyChecks = var10 ? healthyChecks + 1 : 0;
               if (healthyChecks >= SETTINGS.requiredHealthyChecks) {
                  System.out
                     .println(
                        String.format(
                           Locale.ROOT,
                           "[PlainCraft Chunky AutoGen] Startup readiness gate passed after %.1fs extra: tick=%.1fms, heap=%.0f%%, ingest=%.2f, save=%.2f.",
                           (double)var7 / 1.0E9,
                           var9.tickMillis,
                           var9.heapRatio * 100.0,
                           var9.ingestPressure,
                           var9.savePressure
                        )
                     );
                  releaseGranted = true;
                  return false;
               } else {
                  if (lastLogNanos == 0L || var2 - lastLogNanos >= SETTINGS.logIntervalNanos) {
                     lastLogNanos = var2;
                     System.out
                        .println(
                           String.format(
                              Locale.ROOT,
                              "[PlainCraft Chunky AutoGen] Startup readiness waiting: stable=%d/%d, tick=%.1fms, heap=%.0f%%, ingest=%.2f, save=%.2f.",
                              healthyChecks,
                              SETTINGS.requiredHealthyChecks,
                              var9.tickMillis,
                              var9.heapRatio * 100.0,
                              var9.ingestPressure,
                              var9.savePressure
                           )
                        );
                  }

                  return true;
               }
            }
         }
      }
   }

   static synchronized void resetForTests() {
      reset();
   }

   private static StartupReadinessGate.ReadinessSnapshot captureSnapshot() {
      VoxyChunkyBackpressure.currentBacklog();
      VoxySaveBackpressure.refreshPressure();
      return new StartupReadinessGate.ReadinessSnapshot(
         AdaptiveChunkController.startupTickMillis(),
         AdaptiveChunkController.startupHeapRatio(),
         VoxyChunkyBackpressure.pressureRatio(),
         VoxySaveBackpressure.pressureRatio()
      );
   }

   private static void reset() {
      countdownActive = false;
      readinessActive = false;
      releaseGranted = false;
      countdownStartedNanos = 0L;
      lastCheckNanos = 0L;
      lastLogNanos = 0L;
      healthyChecks = 0;
   }

   private static String formatSeconds(long var0) {
      return String.format(Locale.ROOT, "%.1f", (double)var0 / 1.0E9);
   }

   static record ReadinessSnapshot(double tickMillis, double heapRatio, double ingestPressure, double savePressure) {
   }

   private static record Settings(
      boolean enabled,
      long minimumDelayNanos,
      long countdownLogIntervalNanos,
      long checkIntervalNanos,
      long logIntervalNanos,
      long maxExtraNanos,
      int requiredHealthyChecks,
      double maximumTickMillis,
      double maximumHeapRatio,
      double maximumVoxyPressure
   ) {
      private static StartupReadinessGate.Settings load() {
         Properties var0 = new Properties();
         Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
         if (Files.isRegularFile(var1)) {
            try (BufferedReader var2 = Files.newBufferedReader(var1)) {
               var0.load(var2);
            } catch (IOException var7) {
               System.err.println("[PlainCraft Chunky AutoGen] Failed to read startup readiness settings: " + var7.getMessage());
            }
         }

         return new StartupReadinessGate.Settings(
            readBoolean(var0, "startupReadinessEnabled", true),
            (long)readInt(var0, "startupDelaySeconds", 60, 1, 3600) * 1000000000L,
            (long)readInt(var0, "startupWallClockLogSeconds", 15, 5, 60) * 1000000000L,
            (long)readInt(var0, "startupReadinessCheckMillis", 1000, 250, 5000) * 1000000L,
            (long)readInt(var0, "startupReadinessLogSeconds", 5, 1, 30) * 1000000000L,
            (long)readInt(var0, "startupReadinessMaxExtraSeconds", 30, 5, 120) * 1000000000L,
            readInt(var0, "startupReadinessStableChecks", 3, 1, 10),
            readDouble(var0, "startupReadinessMaxTickMillis", 30.0, 10.0, 50.0),
            readDouble(var0, "startupReadinessMaxHeapPercent", 75.0, 40.0, 95.0) / 100.0,
            readDouble(var0, "startupReadinessMaxVoxyPressurePercent", 5.0, 0.0, 50.0) / 100.0
         );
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

      private static double readDouble(Properties var0, String var1, double var2, double var4, double var6) {
         String var8 = var0.getProperty(var1);
         if (var8 == null) {
            return var2;
         } else {
            try {
               return Math.max(var4, Math.min(var6, Double.parseDouble(var8.trim())));
            } catch (NumberFormatException var10) {
               return var2;
            }
         }
      }
   }
}
