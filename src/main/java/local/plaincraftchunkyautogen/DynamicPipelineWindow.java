package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicLong;

public final class DynamicPipelineWindow {
   private static final long STARTUP_RESEED_COMPLETIONS = 64L;
   private static final long OPENCL_CONGESTION_MIN_COMPLETIONS = 32L;
   private static final double OPENCL_CONGESTION_MAX_AVAILABLE_RATIO = 0.08;
   private static final double OPENCL_CONGESTION_LATENCY_RATIO = 1.45;
   private static final double OPENCL_CONGESTION_MIN_DELTA_NANOS = 4.0E7;
   private static final double VOXY_ACTUAL_HIGH_RATIO = 1.0;
   private static final double VOXY_PREDICTED_TRIGGER_RATIO = 0.82;
   private static final double VOXY_PREDICTED_RESET_RATIO = 0.7;
   private static final double VOXY_RECOVERY_ACTUAL_RATIO = 0.55;
   private static final double VOXY_RECOVERY_PREDICTED_RATIO = 0.65;
   private static final long VOXY_PREDICTED_SUSTAIN_NANOS = 750000000L;
   private static final long VOXY_REARM_STABLE_NANOS = 1500000000L;
   private static final AtomicLong CHUNK_COMPLETIONS = new AtomicLong();
   private static final AtomicLong OPENCL_COMPLETIONS = new AtomicLong();
   private static final AtomicLong CHUNK_INCREASES = new AtomicLong();
   private static final AtomicLong CHUNK_DECREASES = new AtomicLong();
   private static final AtomicLong CONGESTION_CHECKS = new AtomicLong();
   private static final AtomicLong LATENCY_SIGNALS = new AtomicLong();
   private static final AtomicLong THROUGHPUT_SIGNALS = new AtomicLong();
   private static final AtomicLong OVERSIZED_SIGNALS = new AtomicLong();
   private static final AtomicLong OPENCL_CONGESTION_SIGNALS = new AtomicLong();
   private static final AtomicLong CONFIRMED_CONGESTION_SIGNALS = new AtomicLong();
   private static final AtomicLong VOXY_SAFETY_DECREASES = new AtomicLong();
   private static final AtomicLong VOXY_ACTUAL_DECREASES = new AtomicLong();
   private static final AtomicLong VOXY_PREDICTED_DECREASES = new AtomicLong();
   private static final AtomicLong VOXY_PREDICTED_SUSTAINED_SIGNALS = new AtomicLong();
   private static final AtomicLong VOXY_SAFETY_REARMS = new AtomicLong();
   private static final AtomicLong PIPELINE_CONGESTION_DECREASES = new AtomicLong();
   private static volatile double chunkLatencyNanos;
   private static volatile double chunkLatencyFloorNanos;
   private static volatile double completionRatePerSecond;
   private static volatile double completionRatePeak;
   private static volatile double openClDispatchNanos;
   private static volatile double openClCompletionNanos;
   private static volatile double openClCompletionFloorNanos;
   private static volatile double openClCompletionBaselineNanos;
   private static volatile double openClAvailableRatio = 1.0;
   private static volatile double smoothedVoxyPressure;
   private static volatile double voxyActualPressure;
   private static volatile double voxyPredictedPressure;
   private static volatile long voxyPredictedPressureSinceNanos;
   private static volatile long voxyRecoverySinceNanos;
   private static volatile boolean voxyPredictionSustained;
   private static volatile boolean voxySafetyArmed;
   private static volatile long rateWindowStartNanos;
   private static volatile int rateWindowCompletions;
   private static volatile long lastChunkIncreaseNanos;
   private static volatile long lastChunkDecreaseNanos;
   private static volatile long chunkCapUntilNanos;
   private static volatile long lastOpenClIncreaseNanos;
   private static volatile long lastOpenClDecreaseNanos;
   private static volatile int chunkWindow;
   private static volatile int openClWindow;
   private static volatile int littleWindow;
   private static volatile int chunkAnomalyScore;
   private static volatile int observedOpenClMaximum;
   private static volatile int startupReleaseWindow;
   private static volatile int startupReleaseMaximum;
   private static volatile int startupReseeds;
   private static volatile boolean startupReseedPending;

   private DynamicPipelineWindow() {
   }

   public static synchronized void reset(int var0, int var1) {
      CHUNK_COMPLETIONS.set(0L);
      OPENCL_COMPLETIONS.set(0L);
      CHUNK_INCREASES.set(0L);
      CHUNK_DECREASES.set(0L);
      CONGESTION_CHECKS.set(0L);
      LATENCY_SIGNALS.set(0L);
      THROUGHPUT_SIGNALS.set(0L);
      OVERSIZED_SIGNALS.set(0L);
      OPENCL_CONGESTION_SIGNALS.set(0L);
      CONFIRMED_CONGESTION_SIGNALS.set(0L);
      VOXY_SAFETY_DECREASES.set(0L);
      VOXY_ACTUAL_DECREASES.set(0L);
      VOXY_PREDICTED_DECREASES.set(0L);
      VOXY_PREDICTED_SUSTAINED_SIGNALS.set(0L);
      VOXY_SAFETY_REARMS.set(0L);
      PIPELINE_CONGESTION_DECREASES.set(0L);
      chunkLatencyNanos = 0.0;
      chunkLatencyFloorNanos = 0.0;
      completionRatePerSecond = 0.0;
      completionRatePeak = 0.0;
      openClDispatchNanos = 0.0;
      openClCompletionNanos = 0.0;
      openClCompletionFloorNanos = 0.0;
      openClCompletionBaselineNanos = 0.0;
      openClAvailableRatio = 1.0;
      smoothedVoxyPressure = 0.0;
      voxyActualPressure = 0.0;
      voxyPredictedPressure = 0.0;
      voxyPredictedPressureSinceNanos = 0L;
      voxyRecoverySinceNanos = 0L;
      voxyPredictionSustained = false;
      voxySafetyArmed = true;
      long var2 = System.nanoTime();
      rateWindowStartNanos = var2;
      rateWindowCompletions = 0;
      lastChunkIncreaseNanos = var2;
      lastChunkDecreaseNanos = var2;
      chunkCapUntilNanos = 0L;
      lastOpenClIncreaseNanos = var2;
      lastOpenClDecreaseNanos = var2;
      chunkWindow = Math.max(1, var0);
      openClWindow = Math.max(1, var1);
      littleWindow = chunkWindow;
      chunkAnomalyScore = 0;
      observedOpenClMaximum = Math.max(1, var1);
      startupReleaseWindow = 0;
      startupReleaseMaximum = chunkWindow;
      startupReseeds = 0;
      startupReseedPending = false;
   }

   public static synchronized void onChunkCompleted(long var0) {
      if (var0 > 0L) {
         long var2 = System.nanoTime();
         chunkLatencyNanos = ewma(chunkLatencyNanos, (double)var0, 0.12);
         chunkLatencyFloorNanos = slowFloor(chunkLatencyFloorNanos, chunkLatencyNanos);
         rateWindowCompletions++;
         long var4 = var2 - rateWindowStartNanos;
         if (var4 >= 1000000000L) {
            double var6 = (double)rateWindowCompletions * 1.0E9 / (double)var4;
            completionRatePerSecond = ewma(completionRatePerSecond, var6, 0.3);
            completionRatePeak = slowPeak(completionRatePeak, completionRatePerSecond);
            rateWindowStartNanos = var2;
            rateWindowCompletions = 0;
         }

         CHUNK_COMPLETIONS.incrementAndGet();
         updateLittleWindow();
      }
   }

   public static synchronized int recommendChunkWindow(
      int var0, int var1, int var2, boolean var3, boolean var4, boolean var5, PipelinePhaseController.Phase var6
   ) {
      int var7 = Math.max(1, var1);
      int var8 = Math.max(var7, var2);
      if (chunkWindow < var7 || chunkWindow > var8) {
         chunkWindow = clamp(var0, var7, var8);
      }

      long var9 = System.nanoTime();
      voxyActualPressure = Math.max(VoxyChunkyBackpressure.actualPressureRatio(), VoxySaveBackpressure.actualPressureRatio());
      voxyPredictedPressure = Math.max(VoxyChunkyBackpressure.predictedPressureRatio(), VoxySaveBackpressure.predictedPressureRatio());
      smoothedVoxyPressure = ewma(smoothedVoxyPressure, Math.max(voxyActualPressure, voxyPredictedPressure), 0.1);
      updateVoxySafetyGate(var9);
      long var11 = CHUNK_COMPLETIONS.get();
      boolean var13 = var11 >= 64L && chunkLatencyFloorNanos > 0.0 && chunkLatencyNanos >= chunkLatencyFloorNanos * 1.38;
      boolean var14 = var11 >= 256L && completionRatePeak > 0.0 && completionRatePerSecond < completionRatePeak * 0.72;
      boolean var15 = littleWindow + 2 < chunkWindow;
      boolean var16 = openClCongestedForTest(OPENCL_COMPLETIONS.get(), openClAvailableRatio, openClCompletionNanos, openClCompletionBaselineNanos);
      if (var11 >= 256L) {
         CONGESTION_CHECKS.incrementAndGet();
         if (var13) {
            LATENCY_SIGNALS.incrementAndGet();
         }

         if (var14) {
            THROUGHPUT_SIGNALS.incrementAndGet();
         }

         if (var15) {
            OVERSIZED_SIGNALS.incrementAndGet();
         }

         if (var16) {
            OPENCL_CONGESTION_SIGNALS.incrementAndGet();
         }
      }

      boolean var17 = shouldCongestionDecreaseForTest(var13, var14, var15, var16);
      if (var17) {
         CONFIRMED_CONGESTION_SIGNALS.incrementAndGet();
         chunkAnomalyScore = Math.min(4, chunkAnomalyScore + 1);
      } else {
         chunkAnomalyScore = Math.max(0, chunkAnomalyScore - 1);
      }

      boolean var18 = voxyActualPressure >= 1.0;
      boolean var19 = voxySafetyArmed;
      boolean var20 = voxySafetyArmed && (var18 || voxyPredictionSustained);
      boolean var21 = chunkAnomalyScore >= 2;
      boolean var22 = shouldDeferredStartupReseedForTest(startupReseedPending, var11, var3, var4, var5, smoothedVoxyPressure, var6);
      long var23 = var20 ? 1000000000L : 2000000000L;
      if ((var20 || var21) && var9 - lastChunkDecreaseNanos >= var23) {
         int var28 = chunkWindow;
         chunkWindow = stabilizedReductionForTest(chunkWindow, littleWindow, var7, var20);
         lastChunkDecreaseNanos = var9;
         lastChunkIncreaseNanos = var9;
         chunkCapUntilNanos = var9 + (var20 ? 2000000000L : 1500000000L);
         chunkAnomalyScore = 0;
         CHUNK_DECREASES.incrementAndGet();
         if (var20) {
            VOXY_SAFETY_DECREASES.incrementAndGet();
            if (var18) {
               VOXY_ACTUAL_DECREASES.incrementAndGet();
            } else {
               VOXY_PREDICTED_DECREASES.incrementAndGet();
            }

            voxySafetyArmed = false;
            voxyPredictedPressureSinceNanos = 0L;
            voxyRecoverySinceNanos = 0L;
            voxyPredictionSustained = false;
         } else {
            PIPELINE_CONGESTION_DECREASES.incrementAndGet();
         }

         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Dynamic chunk decrease: reason=%s, window=%d->%d, little=%d, latency=%.1f/%.1fms, rate=%.2f/%.2f, openclAvailable=%.2f, openclComplete=%.1f/%.1fms, voxyActual=%.2f, voxyPredicted=%.2f, sustained=%s, armedBefore=%s.%n",
            var20 ? (var18 ? "voxy-actual" : "voxy-predicted") : "pipeline",
            var28,
            chunkWindow,
            littleWindow,
            chunkLatencyNanos / 1000000.0,
            chunkLatencyFloorNanos / 1000000.0,
            completionRatePerSecond,
            completionRatePeak,
            openClAvailableRatio,
            openClCompletionNanos / 1000000.0,
            openClCompletionBaselineNanos / 1000000.0,
            voxyActualPressure,
            voxyPredictedPressure,
            var20 && !var18,
            var19
         );
      } else if (var22) {
         int var25 = chunkWindow;
         int var26 = deferredStartupReleaseTargetForTest(var25, littleWindow, var8);
         startupReseedPending = false;
         if (var26 > var25) {
            chunkWindow = var26;
            startupReleaseWindow = var26;
            startupReseeds++;
            lastChunkIncreaseNanos = var9;
            chunkCapUntilNanos = 0L;
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] Deferred startup reseed: completions=%d, little=%d, window=%d->%d, phase=%s, voxy=%.2f.%n",
               var11,
               littleWindow,
               var25,
               var26,
               var6,
               smoothedVoxyPressure
            );
         }
      } else if (var9 >= chunkCapUntilNanos
         && !var4
         && var5
         && smoothedVoxyPressure < 0.55
         && var6 != PipelinePhaseController.Phase.VOXY_SAVE
         && var9 - lastChunkIncreaseNanos >= 400000000L) {
         int var27 = littleWindow > 0 ? Math.min(var8, littleWindow + 2) : var8;
         if (chunkWindow < var27) {
            chunkWindow++;
            lastChunkIncreaseNanos = var9;
            CHUNK_INCREASES.incrementAndGet();
         }
      }

      return clamp(chunkWindow, var7, var8);
   }

   public static synchronized int releaseStartupRamp(int var0, int var1) {
      int var2 = Math.max(1, var1);
      int var3 = startupReleaseTargetForTest(var0, littleWindow, var2);
      chunkWindow = var3;
      startupReleaseWindow = var3;
      startupReleaseMaximum = var2;
      startupReseedPending = var3 < var2;
      lastChunkIncreaseNanos = System.nanoTime();
      return var3;
   }

   public static synchronized void observeOpenClPermits(int var0, int var1) {
      int var2 = Math.max(1, var1);
      observedOpenClMaximum = var2;
      double var3 = Math.max(0.0, Math.min(1.0, (double)Math.max(0, var0) / (double)var2));
      openClAvailableRatio = ewma(openClAvailableRatio, var3, 0.16);
   }

   public static synchronized void onOpenClDispatched(long var0) {
      openClDispatchNanos = ewma(openClDispatchNanos, (double)var0, 0.12);
   }

   public static synchronized void onOpenClCompleted(long var0) {
      if (var0 > 0L) {
         openClCompletionNanos = ewma(openClCompletionNanos, (double)var0, 0.12);
         openClCompletionFloorNanos = slowFloor(openClCompletionFloorNanos, openClCompletionNanos);
         openClCompletionBaselineNanos = updateOpenClBaselineForTest(openClCompletionBaselineNanos, openClCompletionNanos, OPENCL_COMPLETIONS.get());
         OPENCL_COMPLETIONS.incrementAndGet();
      }
   }

   public static synchronized int recommendOpenClWindow(int var0, int var1, int var2, boolean var3, boolean var4, boolean var5) {
      int var6 = Math.max(1, var1);
      int var7 = Math.max(var6, var2);
      if (openClWindow < var6 || openClWindow > var7) {
         openClWindow = clamp(var0, var6, var7);
      }

      long var8 = System.nanoTime();
      boolean var10 = openClCongestedForTest(OPENCL_COMPLETIONS.get(), openClAvailableRatio, openClCompletionNanos, openClCompletionBaselineNanos);
      if ((var3 || var10) && var8 - lastOpenClDecreaseNanos >= 300000000L) {
         openClWindow = Math.max(var6, Math.min(openClWindow - 2, (int)Math.floor((double)openClWindow * 0.75)));
         lastOpenClDecreaseNanos = var8;
         lastOpenClIncreaseNanos = var8;
      } else if (!var4 && var5 && smoothedVoxyPressure < 0.6 && openClAvailableRatio >= 0.12 && var8 - lastOpenClIncreaseNanos >= 800000000L) {
         openClWindow = Math.min(var7, openClWindow + 1);
         lastOpenClIncreaseNanos = var8;
      }

      return clamp(openClWindow, var6, var7);
   }

   public static double smoothedVoxyPressure() {
      return smoothedVoxyPressure;
   }

   public static boolean chunkCapActive() {
      return System.nanoTime() < chunkCapUntilNanos;
   }

   public static void logTelemetry() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Dynamic pipeline window: chunks=%d, latency=%.1fms, rate=%.2f/%.2f peak, little=%d, startup=%d/%d, reseeds=%d, pending=%s, aimd=%d, changes=%d up/%d down (%d voxy=%d actual/%d predicted, %d pipeline), cap=%s, voxy=%.2f actual/%.2f predicted/%s sustained/%d sustainedSignals/%s armed/%d rearms, voxyEwma=%.2f, congestion=%d/%d, signals=%d latency/%d throughput/%d oversized/%d opencl, opencl=%d, dispatch=%.1fms, complete=%.1f/%.1fms, available=%.2f, gpuWindow=%d/%d.%n",
         CHUNK_COMPLETIONS.get(),
         chunkLatencyNanos / 1000000.0,
         completionRatePerSecond,
         completionRatePeak,
         littleWindow,
         startupReleaseWindow,
         startupReleaseMaximum,
         startupReseeds,
         startupReseedPending,
         chunkWindow,
         CHUNK_INCREASES.get(),
         CHUNK_DECREASES.get(),
         VOXY_SAFETY_DECREASES.get(),
         VOXY_ACTUAL_DECREASES.get(),
         VOXY_PREDICTED_DECREASES.get(),
         PIPELINE_CONGESTION_DECREASES.get(),
         chunkCapActive(),
         voxyActualPressure,
         voxyPredictedPressure,
         voxyPredictionSustained,
         VOXY_PREDICTED_SUSTAINED_SIGNALS.get(),
         voxySafetyArmed,
         VOXY_SAFETY_REARMS.get(),
         smoothedVoxyPressure,
         CONFIRMED_CONGESTION_SIGNALS.get(),
         CONGESTION_CHECKS.get(),
         LATENCY_SIGNALS.get(),
         THROUGHPUT_SIGNALS.get(),
         OVERSIZED_SIGNALS.get(),
         OPENCL_CONGESTION_SIGNALS.get(),
         OPENCL_COMPLETIONS.get(),
         openClDispatchNanos / 1000000.0,
         openClCompletionNanos / 1000000.0,
         openClCompletionBaselineNanos / 1000000.0,
         openClAvailableRatio,
         openClWindow,
         observedOpenClMaximum
      );
   }

   private static void updateVoxySafetyGate(long var0) {
      boolean var2 = voxyPredictedPressure >= 0.82 && voxyActualPressure < 1.0;
      if (var2) {
         if (voxyPredictedPressureSinceNanos == 0L) {
            voxyPredictedPressureSinceNanos = var0;
         }
      } else if (voxyPredictedPressure <= 0.7 || voxyActualPressure >= 1.0) {
         voxyPredictedPressureSinceNanos = 0L;
      }

      voxyPredictionSustained = predictedSafetySustainedForTest(
         voxySafetyArmed, voxyActualPressure, voxyPredictedPressure, voxyPredictedPressureSinceNanos, var0
      );
      if (voxyPredictionSustained) {
         VOXY_PREDICTED_SUSTAINED_SIGNALS.incrementAndGet();
      }

      if (voxySafetyArmed) {
         voxyRecoverySinceNanos = 0L;
      } else {
         boolean var3 = voxyActualPressure <= 0.55 && voxyPredictedPressure <= 0.65;
         if (!var3) {
            voxyRecoverySinceNanos = 0L;
         } else if (voxyRecoverySinceNanos == 0L) {
            voxyRecoverySinceNanos = var0;
         } else {
            if (recoveryStableForTest(voxyActualPressure, voxyPredictedPressure, voxyRecoverySinceNanos, var0)) {
               voxySafetyArmed = true;
               voxyRecoverySinceNanos = 0L;
               VOXY_SAFETY_REARMS.incrementAndGet();
            }
         }
      }
   }

   static int littleWindowForTest(double var0, double var2, double var4, int var6, int var7) {
      return !(var0 <= 0.0) && !(var2 <= 0.0) ? clamp((int)Math.ceil(var0 * var2 * var4), var6, var7) : var6;
   }

   static int stabilizedReductionForTest(int var0, int var1, int var2, boolean var3) {
      int var4 = (int)Math.floor((double)var0 * (var3 ? 0.72 : 0.82));
      int var5 = Math.min(var0 - 2, var4);
      int var6 = var3 ? var2 : Math.max(var2, var1 - 2);
      return Math.max(var6, var5);
   }

   static boolean shouldCongestionDecreaseForTest(boolean var0, boolean var1, boolean var2, boolean var3) {
      return var0 && var1 && var2 && var3;
   }

   static boolean predictedSafetySustainedForTest(boolean var0, double var1, double var3, long var5, long var7) {
      return var0 && var1 < 1.0 && var3 >= 0.82 && var5 > 0L && var7 - var5 >= 750000000L;
   }

   static boolean recoveryStableForTest(double var0, double var2, long var4, long var6) {
      return var0 <= 0.55 && var2 <= 0.65 && var4 > 0L && var6 - var4 >= 1500000000L;
   }

   static boolean openClCongestedForTest(long var0, double var2, double var4, double var6) {
      return var0 >= 32L && var2 <= 0.08 && var6 > 0.0 && var4 >= var6 * 1.45 && var4 - var6 >= 4.0E7;
   }

   static double updateOpenClBaselineForTest(double var0, double var2, long var4) {
      if (var2 <= 0.0) {
         return var0;
      } else if (var0 <= 0.0) {
         return var2;
      } else {
         double var6;
         if (var4 < 16L) {
            var6 = 0.25;
         } else if (var2 <= var0 * 1.15) {
            var6 = 0.08;
         } else {
            var6 = 0.01;
         }

         return var0 + var6 * (var2 - var0);
      }
   }

   static int startupReleaseTargetForTest(int var0, int var1, int var2) {
      int var3 = Math.max(1, var2);
      int var4 = clamp(var0, 1, var3);
      return clamp(Math.max(var4, var1), 1, var3);
   }

   static int deferredStartupReleaseTargetForTest(int var0, int var1, int var2) {
      int var3 = Math.max(1, var2);
      int var4 = clamp(var0, 1, var3);
      int var5 = Math.min(var3, Math.max(24, var1));
      return Math.max(var4, var5);
   }

   static boolean shouldDeferredStartupReseedForTest(
      boolean var0, long var1, boolean var3, boolean var4, boolean var5, double var6, PipelinePhaseController.Phase var8
   ) {
      return var0
         && var1 >= 64L
         && !var3
         && !var4
         && var5
         && var6 < 0.55
         && var8 != PipelinePhaseController.Phase.HUGE_TREE
         && var8 != PipelinePhaseController.Phase.VOXY_INGEST
         && var8 != PipelinePhaseController.Phase.VOXY_SAVE;
   }

   private static void updateLittleWindow() {
      if (!(completionRatePerSecond <= 0.0) && !(chunkLatencyNanos <= 0.0)) {
         double var0 = chunkLatencyNanos / 1.0E9;
         littleWindow = littleWindowForTest(completionRatePerSecond, var0, 1.12, 1, 64);
      }
   }

   private static double slowFloor(double var0, double var2) {
      if (var2 <= 0.0) {
         return var0;
      } else {
         return var0 != 0.0 && !(var2 < var0) ? var0 + 0.005 * (var2 - var0) : var2;
      }
   }

   private static double slowPeak(double var0, double var2) {
      if (var2 <= 0.0) {
         return var0;
      } else {
         return var0 != 0.0 && !(var2 > var0) ? var0 + 0.01 * (var2 - var0) : var2;
      }
   }

   private static double ewma(double var0, double var2, double var4) {
      if (var2 < 0.0) {
         return var0;
      } else {
         return var0 == 0.0 ? var2 : var0 + var4 * (var2 - var0);
      }
   }

   private static int clamp(int var0, int var1, int var2) {
      return Math.max(var1, Math.min(var2, var0));
   }
}
