package local.plaincraftchunkyautogen;

import com.sun.management.OperatingSystemMXBean;
import java.io.BufferedReader;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class AdaptiveChunkController {
   private static final long COORDINATED_CARRY_TTL_NANOS = 30000000000L;
   private static final long BACKGROUND_BUDGET_INCREASE_NANOS = 1500000000L;
   private static final long BACKGROUND_BUDGET_DECREASE_NANOS = 2000000000L;
   private static final long BACKGROUND_BUDGET_LOG_NANOS = 5000000000L;
   private static final long MEMORY_GATE_ESCAPE_NANOS = 5000000000L;
   private static final AtomicLong MEMORY_GATE_SUSPEND_SINCE = new AtomicLong();
   private static final AtomicLong MEMORY_GATE_ESCAPES = new AtomicLong();
   private static final AtomicInteger MEMORY_GATE_ESCAPE_CREDITS = new AtomicInteger();
   private static volatile AdaptiveChunkController.Settings SETTINGS = AdaptiveChunkController.Settings.load();
   private static volatile AdmissionWaits waits = new AdmissionWaits();
   private static volatile int activeTasks;
   private static final ConcurrentHashMap<String, AtomicInteger> ACTIVE_TASK_DIMENSIONS = new ConcurrentHashMap<>();
   private static volatile boolean roadReadinessPreflightActive;
   private static volatile boolean worldStarting;
   private static volatile int requestedWorkingCount = SETTINGS.minimumWorkingCount;
   private static volatile int currentWorkingCount = SETTINGS.minimumWorkingCount;
   private static volatile double frameTimeEwmaNanos;
   private static volatile double idleFrameTimeEwmaNanos;
   private static volatile double taskBaselineFrameTimeNanos;
   private static volatile double serverTickEwmaNanos;
   private static volatile long lastFrameNanos;
   private static volatile long lastAdjustmentNanos;
   private static volatile long lastIncreaseNanos;
   private static volatile long lastStatusLogNanos;
   private static volatile long taskStartNanos;
   private static volatile long lastStartupRampNanos;
   private static volatile long startupRampAdvanceUntilNanos;
   private static volatile long lastStartupRampLogNanos;
   private static volatile long lastStartupRampWaitLogNanos;
   private static volatile long lastGuaranteedFloorLogNanos;
   private static volatile int lastGuaranteedFloor;
   private static volatile int startupRampWorkingCount = startupStartWorkingCount();
   private static volatile int startupRampAdvanceFloor = startupStartWorkingCount();
   private static volatile long lastFocusCheckNanos;
   private static volatile long openClBusyUntilNanos;
   private static volatile long lastOpenClAdjustmentNanos;
   private static volatile long lastOpenClIncreaseNanos;
   private static volatile long lastOpenClStatusLogNanos;
   private static volatile int currentOpenClLimit;
   private static volatile boolean clientFocused = true;
   private static volatile Method focusMethod;
   private static volatile Field optionsField;
   private static volatile Field currentScreenField;
   private static volatile Field maxFpsField;
   private static volatile Method optionGetMethod;
   private static volatile Method optionSetMethod;
   private static volatile Object maxFpsOption;
   private static volatile int savedMaxFps = -1;
   private static volatile boolean turboFpsApplied;
   private static volatile boolean activeTaskCoordinated;
   private static volatile boolean coordinatedContinuationAllowed;
   private static volatile long carriedStateExpiresNanos;
   private static volatile int carriedWorkingCount;
   private static volatile int carriedStartupRampWorkingCount;
   private static volatile int carriedOpenClLimit;
   private static volatile int roadBackgroundBudget = 1;
   private static volatile int streamsBackgroundBudget = 1;
   private static volatile long lastRoadBackgroundIncreaseNanos;
   private static volatile long lastStreamsBackgroundIncreaseNanos;
   private static volatile int pendingRoadBackgroundDecrease = Integer.MAX_VALUE;
   private static volatile int pendingStreamsBackgroundDecrease = Integer.MAX_VALUE;
   private static volatile long pendingRoadBackgroundDecreaseSinceNanos;
   private static volatile long pendingStreamsBackgroundDecreaseSinceNanos;
   private static volatile long lastBackgroundBudgetLogNanos;

   private AdaptiveChunkController() {
   }

   public static boolean enabled() {
      return SETTINGS.enabled;
   }

   static synchronized void reloadSettings() {
      SETTINGS = AdaptiveChunkController.Settings.load();
      configurePressureGuardian();
      configurePlayerChunkPriority();
      requestedWorkingCount = SETTINGS.minimumWorkingCount;
      currentWorkingCount = SETTINGS.minimumWorkingCount;
      startupRampWorkingCount = startupStartWorkingCount();
      lastGuaranteedFloor = SETTINGS.minimumWorkingCount;
      taskStartNanos = 0L;
      lastStartupRampNanos = 0L;
      startupRampAdvanceUntilNanos = 0L;
      lastStartupRampWaitLogNanos = 0L;
      startupRampAdvanceFloor = startupStartWorkingCount();
      currentOpenClLimit = 0;
      roadBackgroundBudget = 1;
      streamsBackgroundBudget = 1;
      lastRoadBackgroundIncreaseNanos = 0L;
      lastStreamsBackgroundIncreaseNanos = 0L;
      pendingRoadBackgroundDecrease = Integer.MAX_VALUE;
      pendingStreamsBackgroundDecrease = Integer.MAX_VALUE;
      pendingRoadBackgroundDecreaseSinceNanos = 0L;
      pendingStreamsBackgroundDecreaseSinceNanos = 0L;
      lastBackgroundBudgetLogNanos = 0L;
      roadReadinessPreflightActive = false;
      activeTaskCoordinated = false;
      coordinatedContinuationAllowed = false;
      clearCoordinatedCarry();
      System.out.println("[PlainCraft Chunky AutoGen] Reloaded adaptive streaming settings after AutoTune.");
   }

   public static int maximumWorkingCount() {
      return SETTINGS.maximumWorkingCount;
   }

   static int currentTurboChunkLimit() {
      return waits.turbo.chunkLimit(SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount);
   }

   public static boolean hasActiveTasks() {
      return activeTasks > 0;
   }

   static boolean waitingForHeap() {
      return hasActiveTasks() && waits.turbo.waitingForHeap();
   }

   static void worldStarting(boolean active) {
      worldStarting = active;
   }

   /** C2ME needs the loading phase before the first player or Chunky task exists. */
   public static boolean generationPriorityActive() {
      return worldStarting || roadReadinessPreflightActive || (activeTasks > 0 && !waits.automaticBackground);
   }

   public static boolean chunkyExclusiveActive() {
      return activeTasks > 0;
   }

   static boolean playerProtectionApplies() {
      return !chunkyExclusiveActive();
   }

   static boolean foregroundActivityForScheduling() {
      return playerProtectionApplies() && PlayerChunkPriorityGuard.isForegroundActivityActive();
   }

   public static boolean hasActiveTaskForDimension(String var0) {
      if (var0 != null && !var0.isBlank()) {
         AtomicInteger var1 = ACTIVE_TASK_DIMENSIONS.get(var0);
         return var1 != null && var1.get() > 0;
      } else {
         return activeTasks > 0;
      }
   }

   public static String activeTaskDimensions() {
      return ACTIVE_TASK_DIMENSIONS.keySet().toString();
   }

   public static void setRoadReadinessPreflightActive(boolean var0) {
      roadReadinessPreflightActive = var0;
   }

   static int preflightSamplerThreads(int maximum) {
      return roadReadinessPreflightActive && activeTasks == 0 ? generationLimit(maximum) : -1;
   }

   // 结构避河可能在正式生成时触及选区外的板块。河流端统一套用 AutoTune 的堆预算。
   static int generationSamplerThreads(int maximum) {
      return activeTasks > 0 && !waits.automaticBackground ? maximum : -1;
   }

   static boolean backgroundChunkyWorkActive() {
      return activeTasks > 0 || roadReadinessPreflightActive;
   }

   public static boolean isClientFocused() {
      return clientFocused;
   }

   public static boolean backgroundAccelerationActive() {
      return activeTasks > 0 && !clientFocused && SETTINGS.fullSpeedWhenUnfocused;
   }

   public static boolean turboModeActive() {
      return activeTasks > 0 && SETTINGS.turboModeEnabled;
   }

   public static boolean openClActive() {
      return System.nanoTime() < openClBusyUntilNanos;
   }

   public static boolean shouldPauseHugeTreeLivingMechanics() {
      return turboModeActive() && SETTINGS.pauseHugeTreeLivingMechanics;
   }

   public static boolean shouldPauseAuxiliaryWorldgen() {
      if (backgroundChunkyWorkActive()) {
         return true;
      } else if (foregroundActivityForScheduling()) {
         return true;
      } else {
         AdaptiveChunkController.Pressure var0 = readPressure();
         return var0.critical || var0.pressured;
      }
   }

   public static boolean shouldPauseRoadCoordinator() {
      return false;
   }

   public static int recommendedRoadWorkerThreads(int var0) {
      return recommendedBackgroundWorkers(AdaptiveChunkController.BackgroundWork.ROAD, var0);
   }

   public static int recommendedStreamsWorkerThreads(int var0) {
      return recommendedBackgroundWorkers(AdaptiveChunkController.BackgroundWork.STREAMS, var0);
   }

   public static int recommendedRoadPlanningLanes(int var0, int var1, int var2) {
      if (var0 <= 0) {
         return 0;
      } else if (worldStarting || roadReadinessPreflightActive) {
         return Math.min(var0, generationLimit(4));
      } else {
         PlayerChunkPriorityGuard.Snapshot var3 = PlayerChunkPriorityGuard.snapshot();
         if (playerProtectionApplies()) {
            if (var3.interacting()) {
               return 1;
            }

            if (var3.movingPlayers() > 0) {
               return Math.min(2, var0);
            }
         }

         AdaptiveChunkController.Pressure var4 = readPressure();
         if (var4.critical) {
            return 1;
         } else if (var4.pressured) {
            return 1;
         } else {
            int var5 = clamp(var2, 1, 4);
            if (var1 >= 2) {
               return 1;
            } else if (var1 == 1) {
               return var0 >= 3 ? 2 : 1;
            } else if (var5 >= 4 && var0 >= 8) {
               return 4;
            } else if (var5 >= 3 && var0 >= 5) {
               return 3;
            } else if (var5 >= 2 && var0 >= 2) {
               return 2;
            } else if (var0 >= 12) {
               return 4;
            } else if (var0 >= 8) {
               return 3;
            } else {
               return var0 >= 3 ? 2 : 1;
            }
         }
      }
   }

   private static synchronized int recommendedBackgroundWorkers(AdaptiveChunkController.BackgroundWork var0, int var1) {
      int var3 = Math.max(1, var1);
      if (worldStarting || roadReadinessPreflightActive) return generationLimit(var3);
      PlayerChunkPriorityGuard.Snapshot var4 = PlayerChunkPriorityGuard.snapshot();
      AdaptiveChunkController.Pressure var5 = readPressure();
      boolean var6 = backgroundChunkyWorkActive();
      boolean var7 = playerProtectionApplies();
      int var8 = targetBackgroundWorkers(var0, var3, var6, var7 && var4.movingPlayers() > 0, var7 && var4.interacting(), var5.critical, var5.pressured);
      long var10 = System.nanoTime();
      int var12 = var0 == AdaptiveChunkController.BackgroundWork.ROAD ? roadBackgroundBudget : streamsBackgroundBudget;
      long var13 = var0 == AdaptiveChunkController.BackgroundWork.ROAD ? lastRoadBackgroundIncreaseNanos : lastStreamsBackgroundIncreaseNanos;
      int var15 = var0 == AdaptiveChunkController.BackgroundWork.ROAD ? pendingRoadBackgroundDecrease : pendingStreamsBackgroundDecrease;
      long var16 = var0 == AdaptiveChunkController.BackgroundWork.ROAD ? pendingRoadBackgroundDecreaseSinceNanos : pendingStreamsBackgroundDecreaseSinceNanos;
      boolean var18 = backgroundDecreaseImmediate(
         var7 && var4.interacting(), var5.tickMillis, var5.heapRatio, SETTINGS.criticalTickMillis, SETTINGS.criticalHeapRatio
      );
      int var2;
      if (var8 < var12) {
         if (var18) {
            var2 = var8;
            var15 = Integer.MAX_VALUE;
            var16 = 0L;
         } else {
            if (var15 != var8) {
               var15 = var8;
               var16 = var10;
            }

            var2 = backgroundDecreaseReady(var15, var8, var16, var10) ? var8 : var12;
            if (var2 == var8) {
               var15 = Integer.MAX_VALUE;
               var16 = 0L;
            }
         }
      } else if (var12 < Math.min(2, var8)) {
         var15 = Integer.MAX_VALUE;
         var16 = 0L;
         var2 = Math.min(2, var8);
      } else if (var8 > var12 && var10 - var13 >= 1500000000L) {
         var15 = Integer.MAX_VALUE;
         var16 = 0L;
         var2 = var12 + 1;
         var13 = var10;
      } else {
         if (var8 >= var12) {
            var15 = Integer.MAX_VALUE;
            var16 = 0L;
         }

         var2 = var12;
      }

      var2 = clamp(var2, 1, var3);
      if (var0 == AdaptiveChunkController.BackgroundWork.ROAD) {
         roadBackgroundBudget = var2;
         lastRoadBackgroundIncreaseNanos = var13;
         pendingRoadBackgroundDecrease = var15;
         pendingRoadBackgroundDecreaseSinceNanos = var16;
      } else {
         streamsBackgroundBudget = var2;
         lastStreamsBackgroundIncreaseNanos = var13;
         pendingStreamsBackgroundDecrease = var15;
         pendingStreamsBackgroundDecreaseSinceNanos = var16;
      }

      if (var2 != var12 && var10 - lastBackgroundBudgetLogNanos >= 5000000000L) {
         lastBackgroundBudgetLogNanos = var10;
         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Background QoS subsystem=%s workers=%d->%d target=%d max=%d chunky=%s moving=%s interaction=%s critical=%s pressured=%s.%n",
            var0.name().toLowerCase(),
            var12,
            var2,
            var8,
            var3,
            var6,
            var4.movingPlayers() > 0,
            var4.interacting(),
            var5.critical,
            var5.pressured
         );
      }

      return var2;
   }

   static boolean backgroundDecreaseReady(int var0, int var1, long var2, long var4) {
      return var0 == var1 && var2 > 0L && var4 - var2 >= 2000000000L;
   }

   static int generationLimit(int maximum) {
      return switch (Integer.getInteger("plaincraft.autotune.heapPressure", 0)) {
         case 3 -> 1;
         case 2 -> Math.max(1, maximum / 2);
         case 1 -> Math.max(1, maximum * 3 / 4);
         default -> maximum;
      };
   }

   static boolean backgroundDecreaseImmediate(boolean var0, double var1, double var3, double var5, double var7) {
      return var0 || var3 >= var7 || var1 >= var5 * 1.5;
   }

   static int targetBackgroundWorkers(
      AdaptiveChunkController.BackgroundWork var0, int var1, boolean var2, boolean var3, boolean var4, boolean var5, boolean var6
   ) {
      int var7 = Math.max(1, var1);
      if (var4) {
         return 1;
      } else if (var5) {
         return var0 == AdaptiveChunkController.BackgroundWork.STREAMS ? Math.max(SETTINGS.playerChunkPriorityMovingCap / 2, 2) : 1;
      } else if (var3) {
         return Math.min(var7, Math.max(SETTINGS.playerChunkPriorityMovingCap, 2));
      } else if (var6) {
         return Math.min(var7, var2 ? 1 : Math.max(SETTINGS.playerChunkPriorityMovingCap, 2));
      } else {
         return var2 && !roadReadinessPreflightActive ? Math.min(var7, var0 == AdaptiveChunkController.BackgroundWork.ROAD ? 4 : 3) : var7;
      }
   }

   public static int filterOpenClAvailablePermits(int available, int capacity) {
      if (!SETTINGS.openClAdaptiveEnabled || available <= 0 || capacity <= 1) return available;
      long now = System.nanoTime();
      openClBusyUntilNanos = now + SETTINGS.openClBusyGraceNanos;
      if (activeTasks <= 0) return available;

      int maximum = Math.min(capacity, SETTINGS.openClMaximumTasks);
      int minimum = Math.min(maximum, SETTINGS.openClMinimumTasks);
      int limit = adjustedOpenClLimit(now, minimum, maximum);
      int inUse = capacity - available;
      return inUse < limit ? available : 0;
   }

   public static synchronized void configureTask(int var0, String var1) {
      if (activeTasks > 0) {
         boolean background = var1 != null && (var1.startsWith("steady") || var1.startsWith("teleport-"));
         // Concurrent dimensions share one window. Keep a running manual task at generation priority.
         boolean protect = background && (activeTasks == 1 || waits.automaticBackground);
         if (protect != waits.automaticBackground) {
            waits.automaticBackground = protect;
            waits.turbo.invalidate();
         }
      }
      requestedWorkingCount = clamp(var0, SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount);
      long var3 = System.nanoTime();
      boolean var2;
      activeTaskCoordinated = var2 = var1 != null && var1.endsWith("-region");
      coordinatedContinuationAllowed = false;
      if (activeTasks > 0 && var2 && carriedWorkingCount > 0 && var3 <= carriedStateExpiresNanos) {
         int var5 = clamp(carriedWorkingCount, SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount);
         int var6 = clamp(Math.max(var5, carriedStartupRampWorkingCount), SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount);
         int var7 = Math.max(1, SETTINGS.openClMaximumTasks);
         int var8 = Math.max(1, Math.min(var7, SETTINGS.openClMinimumTasks));
         int var9 = clamp(carriedOpenClLimit, var8, var7);
         currentWorkingCount = var5;
         startupRampWorkingCount = var6;
         startupRampAdvanceFloor = var5;
         lastStartupRampNanos = var3;
         currentOpenClLimit = var9;
         lastOpenClAdjustmentNanos = var3;
         lastOpenClIncreaseNanos = var3;
         DynamicPipelineWindow.reset(var5, var9);
         clearCoordinatedCarry();
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Continued coordinated region at healthy adaptive state: workingCount="
                  + var5
                  + ", startupLimit="
                  + var6
                  + ", opencl="
                  + var9
                  + "/"
                  + var7
                  + "."
            );
      } else {
         if (!var2 || var3 > carriedStateExpiresNanos) {
            clearCoordinatedCarry();
         }

         currentWorkingCount = activeTasks > 0 ? SETTINGS.minimumWorkingCount : requestedWorkingCount;
      }

      lastAdjustmentNanos = var3;
      lastIncreaseNanos = var3;
      double var10 = idleFrameTimeEwmaNanos > 0.0 ? idleFrameTimeEwmaNanos : frameTimeEwmaNanos;
      taskBaselineFrameTimeNanos = var10 > 0.0 ? var10 : 1.0E9 / SETTINGS.minimumTargetFps;
      System.out
         .println(
            "[PlainCraft Chunky AutoGen] Adaptive QoS prepared: baseline="
               + requestedWorkingCount
               + ", range="
               + SETTINGS.minimumWorkingCount
               + "-"
               + SETTINGS.maximumWorkingCount
               + "."
         );
   }

   public static synchronized void onTaskStart() {
      onTaskStart(null);
   }

   public static synchronized void onTaskStart(Object var0) {
      activeTasks++;
      String var1 = BenchmarkMetadata.dimensionOf(var0);
      if (var1 != null) {
         ACTIVE_TASK_DIMENSIONS.computeIfAbsent(var1, var0x -> new AtomicInteger()).incrementAndGet();
         System.out
            .println("[PlainCraft Chunky AutoGen] Chunky task dimension registered: " + var1 + ", activeDimensions=" + ACTIVE_TASK_DIMENSIONS.keySet() + ".");
      }

      if (activeTasks == 1) {
         waits = new AdmissionWaits();
         TaskMemoryTelemetry.onTaskStart();
         VoxyChunkyBackpressure.resetSamples();
         long var2 = System.nanoTime();
         boolean var4 = turboModeActive();
         if (!var4) {
            configurePressureGuardian();
         }

         configurePlayerChunkPriority();
         if (var4) {
            ChunkyPressureGuardian.stop();
            sampleTurboBudget(waits, var2);
         } else {
            ChunkyPressureGuardian.start();
         }

         taskStartNanos = var2;
         lastStartupRampNanos = var2;
         startupRampAdvanceUntilNanos = 0L;
         lastStartupRampWaitLogNanos = 0L;
         startupRampAdvanceFloor = startupRampWorkingCount = var4
            ? currentTurboChunkLimit()
            : clamp(SETTINGS.startupInitialWorkingCount, SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount);
         lastGuaranteedFloor = SETTINGS.minimumWorkingCount;
         currentWorkingCount = startupRampWorkingCount;
         int var5 = Math.max(1, SETTINGS.openClMaximumTasks);
         int var6 = Math.max(1, Math.min(var5, SETTINGS.openClMinimumTasks));
         currentOpenClLimit = var4 ? waits.turbo.limit(var6, var5) : clamp(SETTINGS.openClInitialTasks, var6, var5);
         lastOpenClAdjustmentNanos = var2;
         lastOpenClIncreaseNanos = var2;
         lastOpenClStatusLogNanos = 0L;
         ChunkyPressureTokenBucket.reset(SETTINGS.maximumWorkingCount);
         DynamicPipelineWindow.reset(startupRampWorkingCount, currentOpenClLimit);
         activeTaskCoordinated = false;
         coordinatedContinuationAllowed = false;
         if (var4) {
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Turbo Chunky active: workingCount="
                     + startupRampWorkingCount
                     + "/"
                     + SETTINGS.maximumWorkingCount
                     + ", OpenCL="
                     + currentOpenClLimit
                     + "/"
                     + var5
                     + "."
               );
         } else {
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Staged startup active: workingCount="
                     + startupRampWorkingCount
                     + ", sequence=4->6->8->10->12->dynamic every "
                     + SETTINGS.startupRampIntervalNanos / 1000000L
                     + "ms while pipeline pressure is stable."
               );
            System.out
               .println("[PlainCraft Chunky AutoGen] OpenCL task epoch reset: player-view tuning ignored, initial=" + currentOpenClLimit + "/" + var5 + ".");
         }
      }

      if (activeTasks == 1 && SETTINGS.turboModeEnabled) {
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Pregeneration turbo active: render cap="
                  + SETTINGS.turboTargetFps
                  + " FPS only while paused or unfocused, manual and startup tasks use heap and pipeline limits."
            );
      }

      if (taskBaselineFrameTimeNanos <= 0.0) {
         double var7 = idleFrameTimeEwmaNanos > 0.0 ? idleFrameTimeEwmaNanos : frameTimeEwmaNanos;
         taskBaselineFrameTimeNanos = var7 > 0.0 ? var7 : 1.0E9 / SETTINGS.minimumTargetFps;
      }
   }

   public static synchronized void onTaskEnd() {
      onTaskEnd(null);
   }

   public static synchronized void onTaskEnd(Object var0) {
      if (activeTasks == 0) return;
      String var1 = BenchmarkMetadata.dimensionOf(var0);
      if (var1 != null) {
         ACTIVE_TASK_DIMENSIONS.computeIfPresent(var1, (var0x, var1x) -> (AtomicInteger)(var1x.decrementAndGet() <= 0 ? null : var1x));
         System.out
            .println("[PlainCraft Chunky AutoGen] Chunky task dimension released: " + var1 + ", activeDimensions=" + ACTIVE_TASK_DIMENSIONS.keySet() + ".");
      }

      if (--activeTasks == 0) {
         waits.log("end");
         if (SETTINGS.turboModeEnabled) waits.turbo.log();
         VoxyChunkyBackpressure.logDeliveries();
         if (activeTaskCoordinated && coordinatedContinuationAllowed) {
            carriedWorkingCount = clamp(currentWorkingCount, SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount);
            carriedStartupRampWorkingCount = clamp(
               Math.max(carriedWorkingCount, startupRampWorkingCount), SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount
            );
            int var2 = Math.max(1, SETTINGS.openClMaximumTasks);
            int var3 = Math.max(1, Math.min(var2, SETTINGS.openClMinimumTasks));
            carriedOpenClLimit = clamp(currentOpenClLimit, var3, var2);
            carriedStateExpiresNanos = System.nanoTime() + 30000000000L;
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Preserved healthy adaptive state for the next coordinated region: workingCount="
                     + carriedWorkingCount
                     + ", startupLimit="
                     + carriedStartupRampWorkingCount
                     + ", opencl="
                     + carriedOpenClLimit
                     + "/"
                     + var2
                     + "."
               );
         } else {
            clearCoordinatedCarry();
         }

         ChunkyPressureGuardian.stop();
         PlayerChunkPriorityGuard.reset();
         MEMORY_GATE_SUSPEND_SINCE.set(0L);
         MEMORY_GATE_ESCAPE_CREDITS.set(0);
         currentWorkingCount = requestedWorkingCount;
         startupRampWorkingCount = startupStartWorkingCount();
         lastGuaranteedFloor = SETTINGS.minimumWorkingCount;
         taskStartNanos = 0L;
         lastStartupRampNanos = 0L;
         startupRampAdvanceUntilNanos = 0L;
         lastStartupRampWaitLogNanos = 0L;
         startupRampAdvanceFloor = startupStartWorkingCount();
         taskBaselineFrameTimeNanos = 0.0;
         waits.inFlight.set(0);
         waits.signalRelease();
         activeTaskCoordinated = false;
         coordinatedContinuationAllowed = false;
         ACTIVE_TASK_DIMENSIONS.clear();
         TaskMemoryCleanup.releaseAfterTask();
         TaskMemoryTelemetry.onTaskEnd();
         if (SETTINGS.turboModeEnabled) {
            System.out.println("[PlainCraft Chunky AutoGen] Pregeneration turbo ended; normal rendering and frame protection restored.");
         }
      }
   }

   static synchronized void allowCoordinatedContinuation(boolean var0) {
      coordinatedContinuationAllowed = activeTaskCoordinated && var0;
      if (!coordinatedContinuationAllowed) {
         clearCoordinatedCarry();
      }
   }

   private static void clearCoordinatedCarry() {
      carriedStateExpiresNanos = 0L;
      carriedWorkingCount = 0;
      carriedStartupRampWorkingCount = 0;
      carriedOpenClLimit = 0;
   }

   public static void onClientFrame(Object var0) {
      long var3 = System.nanoTime();
      long var5 = lastFrameNanos;
      lastFrameNanos = var3;
      long var1;
      if (var5 != 0L && (var1 = var3 - var5) > 0L && var1 < 1000000000L) {
         frameTimeEwmaNanos = ewma(frameTimeEwmaNanos, (double)var1, 0.12);
         if (activeTasks == 0 && var3 >= openClBusyUntilNanos) {
            idleFrameTimeEwmaNanos = ewma(idleFrameTimeEwmaNanos, (double)var1, 0.025);
         }
      }

      if (var3 - lastFocusCheckNanos >= 500000000L) {
         lastFocusCheckNanos = var3;
         clientFocused = readClientFocused(var0);
      }

      updateTurboFrameLimit(var0);
   }

   public static void onServerTick(long var0) {
      if (var0 > 0L && var0 < 5000000000L) {
         serverTickEwmaNanos = ewma(serverTickEwmaNanos, (double)var0, 0.18);
      }
   }

   public static boolean awaitPermit(Semaphore semaphore) throws InterruptedException {
      return awaitPermitUnlessStopped(() -> false);
   }

   private static void sampleTurboBudget(AdmissionWaits task, long now) {
      double heap = heapRatio();
      if (!task.turbo.needsSample(now) && !task.turbo.emergency(heap)) return;
      boolean protect = task.automaticBackground && clientFocused && !turboFpsApplied && !IntegratedServerPauseBridge.active();
      task.turbo.sample(now, heap, protect, !task.automaticBackground);
   }

   public static boolean awaitPermitUnlessStopped(BooleanSupplier stopping) throws InterruptedException {
      AdmissionWaits taskWaits = waits;
      while (activeTasks > 0 && taskWaits == waits && !stopping.getAsBoolean()) {
         long slotsVersion = taskWaits.slots.version();
         TaskMemoryTelemetry.maybeSamplePeriodic();
         boolean turbo = turboModeActive();
         boolean guardianPaused = !turbo && ChunkyPressureGuardian.shouldSuspendAdmissions();
         long now = System.nanoTime();
         // 普通模式的超时放行也必须遵守堆上限。只暂停生产者，保留已提交任务的排空路径。
         sampleTurboBudget(taskWaits, now);
         if (taskWaits.turbo.suspended(now)) {
            // 回交完成前区块仍可能持票。暂停新任务时也让两条远景队列释放在途数据。
            VoxySaveBatchScheduler.requestEmergencyDrain();
            VoxyIngestBatchScheduler.requestEmergencyDrain();
            if (taskWaits.inFlight.get() == 0 && taskWaits.turbo.claimColdCacheTrim(now)) {
               TaskMemoryCleanup.releaseColdCaches();
            }
            parkForPermit(taskWaits, AdmissionWaits.Reason.PRESSURE, slotsVersion);
            continue;
         }
         if (turbo) {
            int limit = currentTurboChunkLimit();
            if (taskWaits.inFlight.get() >= limit) {
               parkForPermit(taskWaits, fullWindowReason(limit), slotsVersion);
               continue;
            }
         }
         long ingestVersion = taskWaits.ingest.version();
         VoxySaveBackpressure.refreshPressure();
         int ingestBacklog = VoxyChunkyBackpressure.currentBacklog();
         boolean protectPlayer = playerProtectionApplies();
         boolean interacting = protectPlayer && PlayerChunkPriorityGuard.isInteractionActive();
         if (interacting || guardianPaused) {
            if (Thread.interrupted()) {
               throw new InterruptedException();
            }

            long var6 = System.nanoTime();
            long var8 = MEMORY_GATE_SUSPEND_SINCE.compareAndExchange(0L, var6);
            boolean var10 = false;
            if (var8 != 0L) {
               long var11 = var6 - var8;
               if (var11 >= 5000000000L && MEMORY_GATE_SUSPEND_SINCE.compareAndSet(var8, var6)) {
                  int var13 = SETTINGS.maximumWorkingCount;
                  int var14 = Math.max(1, var13 / 4);
                  MEMORY_GATE_ESCAPE_CREDITS.set(var14);
                  long var15 = MEMORY_GATE_ESCAPES.incrementAndGet();
                  DiagnosticLog.infof(
                     "[PlainCraft Chunky AutoGen] Admission gate escape #%d engaged after %.1fs of continuous suspension; releasing %d batches (heap=%.0f%%).%n",
                     var15,
                     (double)var11 / 1.0E9,
                     var14,
                     heapRatio() * 100.0
                  );
               }

               var10 = MEMORY_GATE_ESCAPE_CREDITS.getAndUpdate(var0x -> var0x > 0 ? var0x - 1 : 0) > 0;
            }

            if (!var10) {
               parkForPermit(taskWaits, interacting ? AdmissionWaits.Reason.PLAYER : AdmissionWaits.Reason.PRESSURE, slotsVersion);
               continue;
            }
         } else if (!turbo) {
            MEMORY_GATE_SUSPEND_SINCE.set(0L);
         }

         boolean generation = turbo && !taskWaits.automaticBackground;
         PipelinePhaseController.Phase phase = generation ? PipelinePhaseController.Phase.BALANCED : PipelinePhaseController.currentPhase();
         VoxySaveBatchScheduler.requestEmergencyDrain();
         VoxyIngestBatchScheduler.requestEmergencyDrain();
         int limit = turbo || SETTINGS.enabled ? adjustedWorkingCount(phase) : SETTINGS.maximumWorkingCount;
         if (generation && VoxySaveBackpressure.pressureRatio() >= 1.0) {
            limit = VoxySaveBackpressure.limitWorkingCount(limit, Math.min(limit, SETTINGS.minimumWorkingCount));
         }
         if (!turbo) limit = ChunkyPressureGuardian.limit(limit);
         if (protectPlayer) {
            limit = PlayerChunkPriorityGuard.limitWorkingCount(limit);
         }

         int inFlight = taskWaits.inFlight.get();
         AdmissionWaits.Reason reason;
         if (protectPlayer && PlayerChunkPriorityGuard.shouldHoldNewAdmissions(inFlight)) {
            reason = AdmissionWaits.Reason.PLAYER;
         } else if (inFlight >= limit) {
            reason = turbo ? fullWindowReason(limit) : AdmissionWaits.Reason.WORKERS;
         } else if (!VoxyChunkyBackpressure.allowSubmission(ingestBacklog, inFlight, now)) {
            reason = AdmissionWaits.Reason.INGEST;
         } else if (!generation && !ChunkyPressureTokenBucket.tryAcquire(inFlight, guaranteedWorkingCount(limit), limit, phase)) {
            reason = AdmissionWaits.Reason.RATE;
         } else if (tryReserve(taskWaits, inFlight, turbo, now)) {
            taskWaits.admitted(inFlight + 1);
            return true;
         } else {
            reason = AdmissionWaits.Reason.CONTENTION;
         }
         parkForPermit(taskWaits, reason, reason == AdmissionWaits.Reason.INGEST ? ingestVersion : slotsVersion);
      }

      return false;
   }

   private static boolean tryReserve(AdmissionWaits task, int inFlight, boolean turbo, long now) {
      if (task != waits || activeTasks <= 0) return false;
      if (!turbo && !task.turbo.windowClosed()) return task.inFlight.compareAndSet(inFlight, inFlight + 1);
      return task.turbo.tryAcquire(task.inFlight, inFlight, SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount, now);
   }

   static void logAdmissionWaits() {
      waits.log("during");
      if (turboModeActive()) waits.turbo.log();
   }

   private static AdmissionWaits.Reason fullWindowReason(int limit) {
      return limit < SETTINGS.maximumWorkingCount ? AdmissionWaits.Reason.PRESSURE : AdmissionWaits.Reason.WORKERS;
   }

   public static void signalTaskStop() {
      waits.signalRelease();
   }

   static void signalIngestProgress() {
      if (activeTasks > 0) waits.ingest.advance();
   }

   private static void parkForPermit(AdmissionWaits task, AdmissionWaits.Reason reason, long version) throws InterruptedException {
      if (Thread.interrupted()) throw new InterruptedException();
      if (reason == AdmissionWaits.Reason.CONTENTION) return;
      // Capacity changes also happen without callbacks (heap recovery, stop,
      // optional services). Bound that fallback by one server tick.
      long delay = switch (reason) {
         case RATE -> SETTINGS.permitPollNanos;
         case INGEST -> 25_000_000L;
         default -> 50_000_000L;
      };
      AdmissionWaits.Progress progress = reason == AdmissionWaits.Reason.INGEST ? task.ingest : task.slots;
      long started = System.nanoTime();
      if (progress.await(version, delay)) task.record(reason, System.nanoTime() - started);
   }

   public static void releasePermit() {
      releasePermit(waits);
   }

   public static Consumer<Object> chunkCompletion() {
      return waits.completion;
   }

   static void finishChunk(AdmissionWaits owner, Object chunk) {
      if (owner != waits) return;
      try {
         PipelineTelemetry.finishChunkFuture(chunk);
      } finally {
         releasePermit(owner);
      }
   }

   private static void releasePermit(AdmissionWaits owner) {
      int var0;
      while ((var0 = owner.inFlight.get()) > 0) {
         if (owner.inFlight.compareAndSet(var0, var0 - 1)) {
            if (owner != waits) return;
            if (!turboModeActive() || owner.automaticBackground) ChunkyPressureTokenBucket.onCompletion();
            owner.signalRelease();
            return;
         }
      }
   }

   private static int adjustedWorkingCount(PipelinePhaseController.Phase var0) {
      if (turboModeActive()) {
         int limit = currentTurboChunkLimit();
         currentWorkingCount = limit;
         return limit;
      } else {
         long var1 = System.nanoTime();
         if (var1 - lastAdjustmentNanos < SETTINGS.adjustmentIntervalNanos) {
            return applyStartupBounds(currentWorkingCount, var1, var0);
         } else {
            Class<AdaptiveChunkController> var4 = AdaptiveChunkController.class;
            synchronized (AdaptiveChunkController.class) {
               if (var1 - lastAdjustmentNanos < SETTINGS.adjustmentIntervalNanos) {
                  return applyStartupBounds(currentWorkingCount, var1, var0);
               } else {
                  lastAdjustmentNanos = var1;
                  int var6 = currentWorkingCount;
                  int var7 = currentWorkingCount;
                  double var8 = frameTimeEwmaNanos;
                  double var10 = serverTickEwmaNanos / 1000000.0;
                  if (!clientFocused && SETTINGS.fullSpeedWhenUnfocused) {
                     var7 = SETTINGS.maximumWorkingCount;
                  } else {
                     double var35 = taskBaselineFrameTimeNanos > 0.0 ? 1.0E9 / taskBaselineFrameTimeNanos : SETTINGS.minimumTargetFps;
                     double var37 = Math.min(var35, Math.max(SETTINGS.minimumTargetFps, var35 * SETTINGS.preserveFpsRatio));
                     double var17 = 1.0E9 / Math.max(1.0, var37);
                     double var19 = var8 > 0.0 ? var8 / var17 : 0.0;
                     boolean var21 = var19 >= 1.35 || var10 >= SETTINGS.criticalTickMillis;
                     boolean var22 = var19 >= 1.1 || var10 >= SETTINGS.targetTickMillis;
                     boolean var33 = (var19 == 0.0 || var19 <= 0.94) && (var10 == 0.0 || var10 <= SETTINGS.targetTickMillis - 5.0);
                     if (var21) {
                        var7 = Math.max(SETTINGS.minimumWorkingCount, Math.min(var6 - 3, var6 / 2));
                     } else if (var22) {
                        var7 = Math.max(SETTINGS.minimumWorkingCount, var6 - Math.max(1, var6 / 4));
                     } else if (var33 && var1 - lastIncreaseNanos >= SETTINGS.increaseIntervalNanos) {
                        lastIncreaseNanos = var1;
                        var7 = Math.min(SETTINGS.maximumWorkingCount, var6 + 1);
                     }
                  }

                  AdaptiveChunkController.Pressure var34 = readPressure();
                  int var36 = DynamicPipelineWindow.recommendChunkWindow(
                     var6, SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount, var34.critical, var34.pressured, var34.healthy, var0
                  );
                  var7 = !var34.pressured && !DynamicPipelineWindow.chunkCapActive() ? Math.max(var7, var36) : Math.min(var7, var36);
                  var7 = VoxyChunkyBackpressure.limitWorkingCount(var7, SETTINGS.minimumWorkingCount);
                  var7 = VoxySaveBackpressure.limitWorkingCount(var7, SETTINGS.minimumWorkingCount);
                  var7 = PipelinePhaseController.limitWorkingCount(var7, SETTINGS.minimumWorkingCount, var0);
                  var7 = TreeBodyBudget.limitWorkingCount(var7, SETTINGS.minimumWorkingCount);
                  var7 = applyStartupBounds(var7, var1, var0);
                  int var26 = playerProtectionApplies() ? PlayerChunkPriorityGuard.limitWorkingCount(var7) : var7;
                  currentWorkingCount = clamp(var26, SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount);
                  if (var1 - lastStatusLogNanos >= SETTINGS.statusLogIntervalNanos) {
                     lastStatusLogNanos = var1;
                     double var14 = frameTimeEwmaNanos > 0.0 ? 1.0E9 / frameTimeEwmaNanos : 0.0;
                     PlayerChunkPriorityGuard.Snapshot var16 = PlayerChunkPriorityGuard.snapshot();
                     DiagnosticLog.infof(
                        "[PlainCraft Chunky AutoGen] Adaptive QoS workingCount=%d, guardianCap=%d, playerCap=%d, playerGuard=%s, playerPriority=%s, interaction=%s, players=%d, movingPlayers=%d, inFlight=%d, fps=%.1f, tick=%.1fms, ingest=%.2f, save=%.2f, phase=%s, focused=%s.%n",
                        currentWorkingCount,
                        ChunkyPressureGuardian.cap(),
                        var16.cap(),
                        playerProtectionApplies() ? "enabled" : "disabled",
                        var16.active(),
                        var16.interacting(),
                        var16.players(),
                        var16.movingPlayers(),
                        waits.inFlight.get(),
                        var14,
                        var10,
                        VoxyChunkyBackpressure.pressureRatio(),
                        VoxySaveBackpressure.pressureRatio(),
                        var0,
                        clientFocused
                     );
                  }

                  return currentWorkingCount;
               }
            }
         }
      }
   }

   private static int applyStartupBounds(int var0, long var1, PipelinePhaseController.Phase var3) {
      int var4 = startupRampLimit(var1, var3);
      int var5 = startupGuaranteedFloor(var1);
      int var6 = Math.max(Math.min(var0, var4), var5);
      if (var1 <= startupRampAdvanceUntilNanos) {
         var6 = Math.max(var6, Math.min(startupRampAdvanceFloor, var4));
      }

      return clamp(var6, SETTINGS.minimumWorkingCount, SETTINGS.maximumWorkingCount);
   }

   private static int startupRampLimit(long var0, PipelinePhaseController.Phase var2) {
      if (taskStartNanos != 0L && startupRampWorkingCount < SETTINGS.maximumWorkingCount) {
         double var4 = Math.max(VoxySaveBackpressure.pressureRatio(), VoxyChunkyBackpressure.pressureRatio());
         double var6 = serverTickEwmaNanos / 1000000.0;
         boolean var3 = var4 < 0.65
            && var2 != PipelinePhaseController.Phase.VOXY_SAVE
            && var2 != PipelinePhaseController.Phase.VOXY_INGEST
            && SystemPressureMonitor.voxySaveLatencyMillis() < 25.0
            && (var6 == 0.0 || var6 < SETTINGS.targetTickMillis)
            && heapRatio() < SETTINGS.targetHeapRatio;
         if (var3 && var0 - lastStartupRampNanos >= SETTINGS.startupRampIntervalNanos) {
            Class<AdaptiveChunkController> var10 = AdaptiveChunkController.class;
            synchronized (AdaptiveChunkController.class) {
               if (var0 - lastStartupRampNanos >= SETTINGS.startupRampIntervalNanos) {
                  int var12 = startupRampWorkingCount;
                  int var11;
                  startupRampWorkingCount = var11 = nextStartupRampLimitForTest(var12, SETTINGS.maximumWorkingCount);
                  lastStartupRampNanos = var0;
                  startupRampAdvanceUntilNanos = var0 + Math.max(500000000L, SETTINGS.adjustmentIntervalNanos * 2L);
                  if (var11 >= SETTINGS.maximumWorkingCount) {
                     startupRampAdvanceFloor = DynamicPipelineWindow.releaseStartupRamp(
                        Math.min(var12, SETTINGS.maximumWorkingCount), SETTINGS.maximumWorkingCount
                     );
                     DiagnosticLog.infof(
                        "[PlainCraft Chunky AutoGen] Startup ramp released to dynamic target=%d, hardMax=%d, phase=%s, ingest=%.2f, save=%.2f.%n",
                        startupRampAdvanceFloor,
                        SETTINGS.maximumWorkingCount,
                        var2,
                        VoxyChunkyBackpressure.pressureRatio(),
                        VoxySaveBackpressure.pressureRatio()
                     );
                  } else {
                     startupRampAdvanceFloor = var11;
                     DiagnosticLog.infof(
                        "[PlainCraft Chunky AutoGen] Startup ramp step %d->%d, phase=%s, ingest=%.2f, save=%.2f.%n",
                        var12,
                        var11,
                        var2,
                        VoxyChunkyBackpressure.pressureRatio(),
                        VoxySaveBackpressure.pressureRatio()
                     );
                  }
               }
            }
         } else if (!var3 && var0 - lastStartupRampWaitLogNanos >= SETTINGS.statusLogIntervalNanos) {
            lastStartupRampWaitLogNanos = var0;
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] Startup ramp waiting: workingCount=%d, phase=%s, pipeline=%.2f, saveLatency=%.1fms, tick=%.1fms, heap=%.2f.%n",
               startupRampWorkingCount,
               var2,
               var4,
               SystemPressureMonitor.voxySaveLatencyMillis(),
               var6,
               heapRatio()
            );
         }

         return startupRampWorkingCount;
      } else {
         return SETTINGS.maximumWorkingCount;
      }
   }

   static int nextStartupRampLimitForTest(int var0, int var1) {
      int var2 = Math.max(1, var1);
      return Math.min(var2, Math.max(1, var0) + 2);
   }

   private static int startupGuaranteedFloor(long var0) {
      if (taskStartNanos == 0L) {
         return SETTINGS.minimumWorkingCount;
      } else {
         double var2 = Math.max(VoxySaveBackpressure.pressureRatio(), VoxyChunkyBackpressure.pressureRatio());
         double var4 = serverTickEwmaNanos / 1000000.0;
         double var6 = heapRatio();
         if (!(var2 >= 0.9) && !(var4 >= SETTINGS.criticalTickMillis * 1.5) && !(var6 >= Math.min(0.96, SETTINGS.criticalHeapRatio + 0.05))) {
            long var8 = var0 - taskStartNanos;
            if (var8 >= 10000000000L && var2 < 0.75) {
               return reportStartupGuaranteedFloor(Math.min(SETTINGS.maximumWorkingCount, Math.max(SETTINGS.minimumWorkingCount, 12)), var2, var4, var6);
            } else {
               return var8 >= 3000000000L
                  ? reportStartupGuaranteedFloor(Math.min(SETTINGS.maximumWorkingCount, Math.max(SETTINGS.minimumWorkingCount, 8)), var2, var4, var6)
                  : reportStartupGuaranteedFloor(SETTINGS.minimumWorkingCount, var2, var4, var6);
            }
         } else {
            return reportStartupGuaranteedFloor(SETTINGS.minimumWorkingCount, var2, var4, var6);
         }
      }
   }

   private static int reportStartupGuaranteedFloor(int var0, double var1, double var3, double var5) {
      int var7 = lastGuaranteedFloor;
      if (var0 != var7) {
         lastGuaranteedFloor = var0;
         long var8 = System.nanoTime();
         if (var8 - lastGuaranteedFloorLogNanos >= 1000000000L) {
            lastGuaranteedFloorLogNanos = var8;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Startup guaranteed floor=%d, pipeline=%.2f, tick=%.1fms, heap=%.2f.%n", var0, var1, var3, var5);
         }
      }

      return var0;
   }

   private static int guaranteedWorkingCount(int var0) {
      double var1 = Math.max(VoxySaveBackpressure.pressureRatio(), VoxyChunkyBackpressure.pressureRatio());
      int var3 = SETTINGS.minimumWorkingCount;
      if (var1 >= 1.0) {
         var3 = Math.max(var3, 4);
      } else if (var1 >= 0.75) {
         var3 = Math.max(var3, 5);
      } else if (var1 >= 0.5) {
         var3 = Math.max(var3, 6);
      }

      return Math.min(var0, Math.min(8, var3));
   }

   private static int adjustedOpenClLimit(long var0, int var2, int var3) {
      if (turboModeActive()) {
         int limit = waits.turbo.limit(var2, var3);
         currentOpenClLimit = limit;
         return limit;
      } else {
         int var4 = currentOpenClLimit;
         if (var4 >= var2 && var4 <= var3) {
            if (var0 - lastOpenClAdjustmentNanos < SETTINGS.openClAdjustmentIntervalNanos) {
               return var4;
            } else {
               Class<AdaptiveChunkController> var16 = AdaptiveChunkController.class;
               synchronized (AdaptiveChunkController.class) {
                  if (var0 - lastOpenClAdjustmentNanos < SETTINGS.openClAdjustmentIntervalNanos) {
                     return currentOpenClLimit;
                  } else {
                     lastOpenClAdjustmentNanos = var0;
                     int var7;
                     int var8 = var7 = clamp(currentOpenClLimit, var2, var3);
                     AdaptiveChunkController.Pressure var9 = readPressure();
                     if (!clientFocused && SETTINGS.fullSpeedWhenUnfocused) {
                        var8 = var3;
                     } else if (var9.critical) {
                        var8 = Math.max(var2, Math.min(var7 - 2, Math.max(1, var7 / 2)));
                     } else if (var9.pressured) {
                        var8 = Math.max(var2, var7 - Math.max(1, var7 / 4));
                     } else if (var9.healthy && var0 - lastOpenClIncreaseNanos >= SETTINGS.openClIncreaseIntervalNanos) {
                        lastOpenClIncreaseNanos = var0;
                        var8 = Math.min(var3, var7 + 1);
                     }

                     int var10 = DynamicPipelineWindow.recommendOpenClWindow(var7, var2, var3, var9.critical, var9.pressured, var9.healthy);
                     var8 = var9.pressured ? Math.min(var8, var10) : Math.max(var8, var10);
                     var8 = VoxyChunkyBackpressure.limitOpenClTasks(var8, var2);
                     var8 = VoxySaveBackpressure.limitOpenClTasks(var8, var2);
                     var8 = PipelinePhaseController.limitOpenClTasks(var8, var2);
                     var8 = TreeBodyBudget.limitOpenClTasks(var8, var2);
                     currentOpenClLimit = clamp(var8, var2, var3);
                     if (currentOpenClLimit != var7 && var0 - lastOpenClStatusLogNanos >= SETTINGS.statusLogIntervalNanos) {
                        lastOpenClStatusLogNanos = var0;
                        DiagnosticLog.infof(
                           "[PlainCraft Chunky AutoGen] Adaptive OpenCL limit=%d/%d, fps=%.1f, tick=%.1fms, heap=%.0f%%, focused=%s.%n",
                           currentOpenClLimit,
                           var3,
                           var9.fps,
                           var9.tickMillis,
                           var9.heapRatio * 100.0,
                           clientFocused
                        );
                     }

                     return currentOpenClLimit;
                  }
               }
            }
         } else {
            Class<AdaptiveChunkController> var6 = AdaptiveChunkController.class;
            synchronized (AdaptiveChunkController.class) {
               var4 = currentOpenClLimit;
               if (var4 < var2 || var4 > var3) {
                  currentOpenClLimit = clamp(SETTINGS.openClInitialTasks, var2, var3);
                  lastOpenClAdjustmentNanos = var0;
                  lastOpenClIncreaseNanos = var0;
               }

               return currentOpenClLimit;
            }
         }
      }
   }

   private static AdaptiveChunkController.Pressure readPressure() {
      double var0 = taskBaselineFrameTimeNanos > 0.0
         ? taskBaselineFrameTimeNanos
         : (idleFrameTimeEwmaNanos > 0.0 ? idleFrameTimeEwmaNanos : frameTimeEwmaNanos);
      double var2 = var0 > 0.0 ? 1.0E9 / var0 : SETTINGS.minimumTargetFps;
      double var4 = Math.min(var2, Math.max(SETTINGS.minimumTargetFps, var2 * SETTINGS.preserveFpsRatio));
      double var6 = 1.0E9 / Math.max(1.0, var4);
      double var8 = frameTimeEwmaNanos;
      double var10 = var8 > 0.0 ? var8 / var6 : 0.0;
      double var12 = serverTickEwmaNanos / 1000000.0;
      Runtime var14 = Runtime.getRuntime();
      long var15 = var14.maxMemory();
      long var17 = var14.totalMemory() - var14.freeMemory();
      double var19 = var15 > 0L ? (double)var17 / (double)var15 : 0.0;
      boolean generation = generationPriorityActive();
      int frame = generation ? 0 : Integer.getInteger("plaincraft.autotune.framePressure", 0);
      int heap = Integer.getInteger("plaincraft.autotune.heapPressure", 0);
      boolean var22 = heap >= 3 || var19 >= SETTINGS.criticalHeapRatio
         || !generation && (frame >= 3 || var10 >= 1.3 || var12 >= SETTINGS.criticalTickMillis);
      boolean var23 = var22 || heap >= 2 || var19 >= SETTINGS.targetHeapRatio
         || !generation && (frame >= 2 || var10 >= 1.08 || var12 >= SETTINGS.targetTickMillis);
      boolean var24 = !var23 && (generation || var10 == 0.0 || var10 <= 0.94)
         && (generation || var12 == 0.0 || var12 <= SETTINGS.targetTickMillis - 5.0)
         && var19 <= SETTINGS.healthyHeapRatio;
      double var25 = var8 > 0.0 ? 1.0E9 / var8 : 0.0;
      return new AdaptiveChunkController.Pressure(var22, var23, var24, var25, var12, var19);
   }

   /**
    * PlainCraft 0.7.42：启动并发的起点，改成随核数走。
    *
    * <p>原来这里一律是 {@code SETTINGS.minimumWorkingCount}（autotune 给 4），于是 16 核机器
    * 也从 4 个并发起步。真机一局启动的能量分配是：{@code 起点 4 → 每步 +1 → 目标 46}，
    * 而爬升间隔被 {@code Math.max(5000, config)} 固定在 5 秒，所以爬满要
    * {@code (46-4)*5s = 210 秒} —— 整段 Chunky 启动都在慢爬。
    *
    * <p>同一局的压力读数 {@code heap=60%、tick=7.2ms} 说明三条阈值（帧时间比 1.08、
    * serverTick 40ms、堆 0.85）一条都没触发：它不是被压住，是起点太低。
    *
    * <p>起点取 {@code 核数-4}，再夹在 {@code [minimumWorkingCount, maximumWorkingCount]}：
    * 16 核 → 12、8 核 → 4、6 核 → 2。弱机仍然拿自己的 min，没有任何写死的机器参数。
    */
   private static int startupStartWorkingCount() {
      int byCores = Runtime.getRuntime().availableProcessors() - 4;
      return Math.min(SETTINGS.maximumWorkingCount, Math.max(SETTINGS.minimumWorkingCount, byCores));
   }

   private static double heapRatio() {
      Runtime var0 = Runtime.getRuntime();
      long var1 = var0.maxMemory();
      long var3 = var0.totalMemory() - var0.freeMemory();
      return var1 > 0L ? (double)var3 / (double)var1 : 0.0;
   }

   static double serverTickMillisForGuardian() {
      return serverTickEwmaNanos / 1000000.0;
   }

   public static double startupTickMillis() {
      return serverTickEwmaNanos / 1000000.0;
   }

   public static double startupHeapRatio() {
      return heapRatio();
   }

   public static boolean postTaskStabilizationActive() {
      return false;
   }

   public static void reloadEscPausedFpsLimit() {
   }

   static int liveWorkingCountForGuardian() {
      return Math.max(currentWorkingCount, waits.inFlight.get());
   }

   private static void configurePressureGuardian() {
      ChunkyPressureGuardian.configure(
         SETTINGS.enabled,
         SETTINGS.minimumWorkingCount,
         SETTINGS.maximumWorkingCount,
         SETTINGS.targetTickMillis,
         SETTINGS.criticalTickMillis,
         SETTINGS.targetHeapRatio,
         SETTINGS.criticalHeapRatio
      );
   }

   private static void configurePlayerChunkPriority() {
      PlayerChunkPriorityGuard.configure(
         SETTINGS.playerChunkPriorityEnabled,
         SETTINGS.maximumWorkingCount,
         SETTINGS.playerChunkPriorityMovingCap,
         (long)SETTINGS.playerChunkPrioritySampleMillis,
         (long)SETTINGS.playerChunkPrioritySettleMillis,
         (long)SETTINGS.playerInteractionGraceMillis
      );
   }

   private static void updateTurboFrameLimit(Object var0) {
      try {
         Object var3 = maxFpsOption;
         if (var3 == null) {
            Field var2 = optionsField;
            if (var2 == null) {
               Field var4 = var0.getClass().getDeclaredField("field_1690");
               var4.setAccessible(true);
               optionsField = var4;
               var2 = var4;
            }

            Object var1 = var2.get(var0);
            Field var10 = maxFpsField;
            if (var10 == null) {
               var10 = var1.getClass().getDeclaredField("field_1909");
               var10.setAccessible(true);
               maxFpsField = var10;
            }

            maxFpsOption = var3 = var10.get(var1);
            Method var5 = var3.getClass().getDeclaredMethod("method_41753");
            var5.setAccessible(true);
            optionGetMethod = var5;
            Method var6 = var3.getClass().getDeclaredMethod("method_41748", Object.class);
            var6.setAccessible(true);
            optionSetMethod = var6;
         }

         if (shouldApplyTurboFrameLimit(var0)) {
            if (!turboFpsApplied) {
               int var11;
               if (optionGetMethod.invoke(var3) instanceof Number var8) {
                  var11 = var8.intValue();
               } else {
                  var11 = 260;
               }

               savedMaxFps = var11;
               int var12 = savedMaxFps > 0 ? Math.min(savedMaxFps, SETTINGS.turboTargetFps) : SETTINGS.turboTargetFps;
               optionSetMethod.invoke(var3, var12);
               turboFpsApplied = true;
            }
         } else if (turboFpsApplied) {
            optionSetMethod.invoke(var3, savedMaxFps > 0 ? savedMaxFps : 260);
            turboFpsApplied = false;
            savedMaxFps = -1;
         }
      } catch (RuntimeException | ReflectiveOperationException var7) {
      }
   }

   private static boolean shouldApplyTurboFrameLimit(Object var0) throws ReflectiveOperationException {
      if (!turboModeActive()) {
         return false;
      } else if (!clientFocused || IntegratedServerPauseBridge.active()) {
         return true;
      } else {
         Field var2 = currentScreenField;
         if (var2 == null) {
            var2 = var0.getClass().getDeclaredField("field_1755");
            var2.setAccessible(true);
            currentScreenField = var2;
         }

         Object var1;
         return (var1 = var2.get(var0)) != null && "net.minecraft.class_442".equals(var1.getClass().getName());
      }
   }

   private static boolean readClientFocused(Object var0) {
      if (var0 == null) {
         return true;
      } else {
         try {
            Method var2 = focusMethod;
            if (var2 == null || !var2.getDeclaringClass().isAssignableFrom(var0.getClass())) {
               focusMethod = var2 = findNoArgMethod(var0.getClass(), "method_1569", "isWindowFocused");
            }

            if (var2 == null) {
               return true;
            } else {
               Object var3 = var2.invoke(var0);
               Boolean var1;
               if (!(var3 instanceof Boolean)) {
                  return true;
               }
               var1 = (Boolean)var3;
               return var1;
            }
         } catch (ReflectiveOperationException var4) {
            return true;
         }
      }
   }

   private static Method findNoArgMethod(Class<?> var0, String... var1) {
      for (String var5 : var1) {
         for (Class var6 = var0; var6 != null; var6 = var6.getSuperclass()) {
            try {
               Method var7 = var6.getDeclaredMethod(var5);
               var7.setAccessible(true);
               return var7;
            } catch (NoSuchMethodException var8) {
            }
         }
      }

      return null;
   }

   private static double ewma(double var0, double var2, double var4) {
      return var0 <= 0.0 ? var2 : var0 + var4 * (var2 - var0);
   }

   private static int clamp(int var0, int var1, int var2) {
      return Math.max(var1, Math.min(var2, var0));
   }

   static enum BackgroundWork {
      ROAD,
      STREAMS;
   }

   private static record Pressure(boolean critical, boolean pressured, boolean healthy, double fps, double tickMillis, double heapRatio) {
   }

   private static record Settings(
      boolean enabled,
      int minimumWorkingCount,
      int maximumWorkingCount,
      double minimumTargetFps,
      double preserveFpsRatio,
      double targetTickMillis,
      double criticalTickMillis,
      boolean fullSpeedWhenUnfocused,
      boolean turboModeEnabled,
      int turboTargetFps,
      boolean pauseHugeTreeLivingMechanics,
      long adjustmentIntervalNanos,
      long increaseIntervalNanos,
      int startupInitialWorkingCount,
      long startupRampIntervalNanos,
      long permitPollNanos,
      long statusLogIntervalNanos,
      boolean openClAdaptiveEnabled,
      int openClMinimumTasks,
      int openClMaximumTasks,
      int openClInitialTasks,
      long openClAdjustmentIntervalNanos,
      long openClIncreaseIntervalNanos,
      long openClBusyGraceNanos,
      double targetHeapRatio,
      double criticalHeapRatio,
      double healthyHeapRatio,
      boolean playerChunkPriorityEnabled,
      int playerChunkPriorityMovingCap,
      int playerChunkPrioritySampleMillis,
      int playerChunkPrioritySettleMillis,
      int playerInteractionGraceMillis
   ) {
      private static AdaptiveChunkController.Settings load() {
         Properties var0 = loadProperties();
         int var1 = readInt(var0, "adaptiveChunkyMinWorkingCount", 4, 1, 64);
         boolean var2 = readBoolean(var0, "performanceManualOverridesEnabled", false)
            && "manual".equalsIgnoreCase(var0.getProperty("performanceC2meParallelismMode", "auto").trim());
         int var3 = hardwareWorkingCeiling();
         int var4 = var2 ? readInt(var0, "chunkyHardMaxWorkingCount", var3, var1, 512) : var3;
         var4 = Math.max(var1, var4);
         return new AdaptiveChunkController.Settings(
            readBoolean(var0, "adaptiveChunkyEnabled", true),
            var1,
            var4,
            readDouble(var0, "adaptiveChunkyMinimumTargetFps", 60.0, 20.0, 240.0),
            readDouble(var0, "adaptiveChunkyPreserveFpsPercent", 80.0, 50.0, 100.0) / 100.0,
            readDouble(var0, "adaptiveChunkyTargetTickMillis", 40.0, 20.0, 50.0),
            readDouble(var0, "adaptiveChunkyCriticalTickMillis", 50.0, 30.0, 100.0),
            readBoolean(var0, "adaptiveChunkyFullSpeedWhenUnfocused", true),
            readBoolean(var0, "chunkyTurboModeEnabled", true),
            readInt(var0, "chunkyTurboTargetFps", 15, 5, 60),
            readBoolean(var0, "chunkyTurboPauseHugeTreeLiving", true),
            (long)readInt(var0, "adaptiveChunkyAdjustmentMillis", 250, 50, 2000) * 1000000L,
            // PlainCraft 0.1.x：去掉外层 Math.max(5000, ...)。
            // 原写法声明范围是 [100, 10000]，但外面套了 max(5000) ⇒ 填 100~4999 全部被
            // 静默抬成 5000，「范围」和「实际生效范围」不一致，是一个假旋钮。
            // 真机后果：配置里写 adaptiveChunkyIncreaseMillis=2000 实际按 5000 跑，
            // 起点 4 爬到 46 要 (46-4)*5s = 210 秒，Chunky 整段启动都在慢爬。
            // 现在按声明范围生效，默认给 500ms（34 步 ≈ 17 秒爬满）。
            (long)readInt(var0, "adaptiveChunkyIncreaseMillis", 500, 100, 10000) * 1000000L,
            readInt(var0, "adaptiveChunkyStartupInitialWorkingCount", 4, var1, var4),
            (long)readInt(var0, "adaptiveChunkyStartupRampMillis", 5000, 250, 10000) * 1000000L,
            (long)readInt(var0, "adaptiveChunkyPermitPollMicros", 250, 50, 10000) * 1000L,
            (long)readInt(var0, "adaptiveChunkyStatusLogSeconds", 5, 1, 60) * 1000000000L,
            readBoolean(var0, "adaptiveOpenclEnabled", true),
            readInt(var0, "adaptiveOpenclMinTasks", 1, 1, 16),
            readInt(var0, "adaptiveOpenclMaxTasks", 8, 1, 128),
            readInt(var0, "adaptiveOpenclInitialTasks", 4, 1, 128),
            (long)readInt(var0, "adaptiveOpenclAdjustmentMillis", 200, 50, 2000) * 1000000L,
            (long)readInt(var0, "adaptiveOpenclIncreaseMillis", 1000, 100, 10000) * 1000000L,
            (long)readInt(var0, "adaptiveOpenclBusyGraceMillis", 1000, 100, 10000) * 1000000L,
            readDouble(var0, "adaptiveTargetHeapPercent", 80.0, 50.0, 95.0) / 100.0,
            readDouble(var0, "adaptiveCriticalHeapPercent", 90.0, 60.0, 99.0) / 100.0,
            readDouble(var0, "adaptiveHealthyHeapPercent", 72.0, 30.0, 90.0) / 100.0,
            readBoolean(var0, "playerChunkPriorityEnabled", true),
            readInt(var0, "playerChunkPriorityMovingCap", 4, 1, var4),
            readInt(var0, "playerChunkPrioritySampleMillis", 250, 100, 2000),
            readInt(var0, "playerChunkPrioritySettleMillis", 4000, 250, 30000),
            readInt(var0, "playerInteractionGraceMillis", 5000, 500, 30000)
         );
      }

      private static int hardwareWorkingCeiling() {
         int var0 = Math.max(1, Runtime.getRuntime().availableProcessors());
         int var1 = var0 <= 4 ? 1 : Math.max(2, var0 / 6);
         int var2 = Math.max(1, var0 - var1);
         int var3 = (int)Math.min(2147483647L, Runtime.getRuntime().maxMemory() / 1024L / 1024L);
         int var4 = Math.max(8, var3 / 256);
         int var5 = readPhysicalMemoryMb();
         int var6 = var5 > 0 ? Math.max(8, var5 / 512) : var4;
         int var7 = Math.max(var2 * 2, var2 + 8);
         return Math.max(4, Math.min(var7, Math.min(var4, var6)));
      }

      private static int readPhysicalMemoryMb() {
         try {
            if (ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean var1) {
               long var2 = var1.getTotalMemorySize();
               return (int)Math.min(2147483647L, var2 / 1024L / 1024L);
            }
         } catch (RuntimeException | LinkageError var4) {
         }

         return 0;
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
               System.err.println("[PlainCraft Chunky AutoGen] Failed to read adaptive settings: " + var7.getMessage());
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
               return AdaptiveChunkController.clamp(Integer.parseInt(var5.trim()), var3, var4);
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
