package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.locks.LockSupport;

public final class ChunkyPressureGuardian {
   private static final Path EXTERNAL_STATE = Path.of("config", "plaincraft-chunky-external-guard.properties");
   private static volatile ChunkyPressureGuardian.Limits limits = ChunkyPressureGuardian.Limits.defaults();
   private static volatile int publishedCap = limits.maximumWorkingCount;
   private static volatile boolean running;
   private static volatile Thread worker;
   private static volatile long lastRecoveryNanos;
   private static volatile long suspensionRecoveryStartedNanos;
   private static volatile boolean admissionsSuspended;
   private static volatile ChunkyPressureGuardian.ExternalState externalState = ChunkyPressureGuardian.ExternalState.healthy();
   private static volatile FileTime externalStateTimestamp = FileTime.fromMillis(-1L);

   private ChunkyPressureGuardian() {
   }

   static synchronized void configure(boolean var0, int var1, int var2, double var3, double var5, double var7, double var9) {
      Properties var11 = loadProperties();
      int var12 = Math.max(1, var1);
      int var13 = Math.max(var12, var2);
      limits = new ChunkyPressureGuardian.Limits(
         var0 && readBoolean(var11, "pressureGuardianEnabled", true),
         var12,
         var13,
         var3,
         var5,
         var7,
         var9,
         readMillis(var11, "pressureGuardianIntervalMillis", 1000L, 500L, 5000L),
         readMillis(var11, "pressureGuardianRecoveryMillis", 2000L, 500L, 30000L),
         readDouble(var11, "pressureGuardianModerateVoxyLatencyMillis", 100.0, 10.0, 10000.0),
         readDouble(var11, "pressureGuardianCriticalVoxyLatencyMillis", 250.0, 25.0, 30000.0)
      );
      publishedCap = clamp(publishedCap, var12, var13);
      admissionsSuspended = false;
      suspensionRecoveryStartedNanos = 0L;
   }

   static synchronized void start() {
      ChunkyPressureGuardian.Limits var0 = limits;
      publishedCap = var0.maximumWorkingCount;
      lastRecoveryNanos = 0L;
      admissionsSuspended = false;
      suspensionRecoveryStartedNanos = 0L;
      if (var0.enabled && !running) {
         running = true;
         Thread var1 = new Thread(ChunkyPressureGuardian::run, "PlainCraft Chunky pressure guardian");
         var1.setDaemon(true);
         var1.setPriority(Math.min(10, 6));
         worker = var1;
         var1.start();
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Pressure guardian started: interval="
                  + var0.intervalMillis
                  + "ms, recovery="
                  + var0.recoveryMillis
                  + "ms, cap="
                  + var0.maximumWorkingCount
                  + "."
            );
      }
   }

   static synchronized void stop() {
      running = false;
      publishedCap = limits.maximumWorkingCount;
      admissionsSuspended = false;
      suspensionRecoveryStartedNanos = 0L;
      Thread var0 = worker;
      worker = null;
      if (var0 != null) {
         LockSupport.unpark(var0);
      }
   }

   static int limit(int var0) {
      ChunkyPressureGuardian.Limits var1 = limits;
      return clamp(Math.min(var0, publishedCap), var1.minimumWorkingCount, var1.maximumWorkingCount);
   }

   static int cap() {
      return publishedCap;
   }

   static boolean shouldSuspendAdmissions() {
      return admissionsSuspended;
   }

   private static void run() {
      try {
         while (running) {
            sample();
            LockSupport.parkNanos(limits.intervalMillis * 1000000L);
            if (!Thread.interrupted()) {
               continue;
            }
            break;
         }
      } catch (Throwable var4) {
         System.err
            .println("[PlainCraft Chunky AutoGen] Pressure guardian stopped after an unexpected error; admission-path QoS remains active: " + var4 + ".");
      } finally {
         running = false;
         worker = null;
      }
   }

   private static void sample() {
      ChunkyPressureGuardian.Limits var0 = limits;
      if (var0.enabled) {
         ChunkyPressureGuardian.ExternalState var1 = readExternalState();
         double var2 = AdaptiveChunkController.serverTickMillisForGuardian();
         double var4 = heapRatio();
         double var6 = VoxyChunkyBackpressure.pressureRatio();
         double var8 = VoxySaveBackpressure.pressureRatio();
         double var10 = Math.max(var6, var8);
         double var12 = SystemPressureMonitor.voxyIngestLatencyMillis();
         double var14 = SystemPressureMonitor.voxySaveLatencyMillis();
         double var16 = Math.max(var12, var14);
         double var18 = SystemPressureMonitor.cpuLoad();
         boolean var20 = var1.level == ChunkyPressureGuardian.Level.CRITICAL
            || var2 >= var0.criticalTickMillis
            || var4 >= var0.criticalHeapRatio
            || var10 >= 1.0
            || var16 >= var0.criticalVoxyLatencyMillis
            || var18 >= 0.985 && (var2 >= var0.targetTickMillis || var10 >= 0.6);
         boolean var21 = var20
            || var1.level == ChunkyPressureGuardian.Level.PRESSURED
            || var2 >= var0.targetTickMillis
            || var4 >= var0.targetHeapRatio
            || var10 >= 0.75
            || var16 >= var0.moderateVoxyLatencyMillis;
         boolean var22 = admissionsSuspended;
         long var23 = System.nanoTime();
         if (var1.level == ChunkyPressureGuardian.Level.CRITICAL || var4 >= var0.criticalHeapRatio) {
            admissionsSuspended = true;
            suspensionRecoveryStartedNanos = 0L;
         } else if (var22) {
            boolean var25 = var1.level == ChunkyPressureGuardian.Level.HEALTHY && var4 <= var0.targetHeapRatio && var2 < var0.criticalTickMillis;
            if (!var25) {
               suspensionRecoveryStartedNanos = 0L;
            } else if (suspensionRecoveryStartedNanos == 0L) {
               suspensionRecoveryStartedNanos = var23;
            } else if (var23 - suspensionRecoveryStartedNanos >= var0.recoveryMillis * 1000000L) {
               admissionsSuspended = false;
               suspensionRecoveryStartedNanos = 0L;
            }
         }

         if (admissionsSuspended != var22) {
            System.err
               .printf(
                  Locale.ROOT,
                  "[PlainCraft Chunky AutoGen] Chunky admission heap circuit breaker %s: heap=%.0f%%, tick=%.1fms, external=%s.%n",
                  admissionsSuspended ? "engaged" : "released",
                  var4 * 100.0,
                  var2,
                  var1.level.name().toLowerCase(Locale.ROOT)
               );
         }

         int var30 = publishedCap;
         int var26 = Math.max(var0.minimumWorkingCount, AdaptiveChunkController.liveWorkingCountForGuardian());
         int var27 = var30;
         String var28 = "healthy";
         if (var20) {
            var27 = Math.max(var0.minimumWorkingCount, Math.min(var30, Math.max(var0.minimumWorkingCount, (var26 + 1) / 2)));
            lastRecoveryNanos = var23;
            var28 = "critical";
         } else if (var21) {
            int var29 = Math.max(var0.minimumWorkingCount, (var26 * 3 + 3) / 4);
            var27 = Math.min(var30, var29);
            lastRecoveryNanos = var23;
            var28 = "pressured";
         } else if (var30 < var0.maximumWorkingCount && var23 - lastRecoveryNanos >= var0.recoveryMillis * 1000000L) {
            var27 = Math.min(var0.maximumWorkingCount, var30 + 1);
            lastRecoveryNanos = var23;
         }

         var27 = clamp(var27, var0.minimumWorkingCount, var0.maximumWorkingCount);
         if (var27 != var30) {
            publishedCap = var27;
            System.err
               .printf(
                  Locale.ROOT,
                  "[PlainCraft Chunky AutoGen] Pressure guardian cap %d->%d, state=%s, tick=%.1fms, heap=%.0f%%, ingest=%.2f/%.1fms, save=%.2f/%.1fms, cpu=%.0f%%, external=%s.%n",
                  var30,
                  var27,
                  var28,
                  var2,
                  var4 * 100.0,
                  var6,
                  var12,
                  var8,
                  var14,
                  var18 * 100.0,
                  var1.level.name().toLowerCase(Locale.ROOT)
               );
         }
      }
   }

   private static ChunkyPressureGuardian.ExternalState readExternalState() {
      try {
         if (!Files.isRegularFile(EXTERNAL_STATE)) {
            externalState = ChunkyPressureGuardian.ExternalState.healthy();
            externalStateTimestamp = FileTime.fromMillis(-1L);
            return externalState;
         } else {
            FileTime var0 = Files.getLastModifiedTime(EXTERNAL_STATE);
            if (!var0.equals(externalStateTimestamp)) {
               Properties var1 = new Properties();

               try (BufferedReader var2 = Files.newBufferedReader(EXTERNAL_STATE, StandardCharsets.UTF_8)) {
                  var1.load(var2);
               }

               externalState = ChunkyPressureGuardian.ExternalState.from(var1);
               externalStateTimestamp = var0;
            }

            return externalState.isFresh() ? externalState : ChunkyPressureGuardian.ExternalState.healthy();
         }
      } catch (RuntimeException | IOException var7) {
         return ChunkyPressureGuardian.ExternalState.healthy();
      }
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
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read pressure guardian settings: " + var7.getMessage());
         }

         return var0;
      }
   }

   private static boolean readBoolean(Properties var0, String var1, boolean var2) {
      String var3 = var0.getProperty(var1);
      return var3 == null ? var2 : Boolean.parseBoolean(var3.trim());
   }

   private static long readMillis(Properties var0, String var1, long var2, long var4, long var6) {
      String var8 = var0.getProperty(var1);
      if (var8 == null) {
         return var2;
      } else {
         try {
            return clamp(Long.parseLong(var8.trim()), var4, var6);
         } catch (NumberFormatException var10) {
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

   private static double heapRatio() {
      Runtime var0 = Runtime.getRuntime();
      long var1 = var0.maxMemory();
      long var3 = var0.totalMemory() - var0.freeMemory();
      return var1 > 0L ? (double)var3 / (double)var1 : 0.0;
   }

   private static int clamp(int var0, int var1, int var2) {
      return Math.max(var1, Math.min(var2, var0));
   }

   private static long clamp(long var0, long var2, long var4) {
      return Math.max(var2, Math.min(var4, var0));
   }

   private static record ExternalState(ChunkyPressureGuardian.Level level, long observedAtMillis) {
      private static ChunkyPressureGuardian.ExternalState healthy() {
         return new ChunkyPressureGuardian.ExternalState(ChunkyPressureGuardian.Level.HEALTHY, System.currentTimeMillis());
      }

      private static ChunkyPressureGuardian.ExternalState from(Properties var0) {
         String var1 = var0.getProperty("state", "healthy").trim().toUpperCase(Locale.ROOT);

         ChunkyPressureGuardian.Level var2;
         try {
            var2 = ChunkyPressureGuardian.Level.valueOf(var1);
         } catch (IllegalArgumentException var7) {
            var2 = ChunkyPressureGuardian.Level.HEALTHY;
         }

         long var3 = System.currentTimeMillis();

         try {
            var3 = Long.parseLong(var0.getProperty("observedAtUnixMillis", "").trim());
         } catch (NumberFormatException var6) {
         }

         return new ChunkyPressureGuardian.ExternalState(var2, var3);
      }

      private boolean isFresh() {
         return System.currentTimeMillis() - this.observedAtMillis <= 5000L;
      }
   }

   private static enum Level {
      HEALTHY,
      PRESSURED,
      CRITICAL;
   }

   private static record Limits(
      boolean enabled,
      int minimumWorkingCount,
      int maximumWorkingCount,
      double targetTickMillis,
      double criticalTickMillis,
      double targetHeapRatio,
      double criticalHeapRatio,
      long intervalMillis,
      long recoveryMillis,
      double moderateVoxyLatencyMillis,
      double criticalVoxyLatencyMillis
   ) {
      private static ChunkyPressureGuardian.Limits defaults() {
         return new ChunkyPressureGuardian.Limits(true, 4, 28, 40.0, 50.0, 0.8, 0.9, 1000L, 2000L, 100.0, 250.0);
      }
   }
}
