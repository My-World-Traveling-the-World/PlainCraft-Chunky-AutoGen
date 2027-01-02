package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

public final class VoxyBackgroundMode {
   private static volatile VoxyBackgroundMode.Settings SETTINGS = VoxyBackgroundMode.Settings.load();
   private static final AtomicBoolean UPDATE_RUNNING = new AtomicBoolean();
   private static volatile long lastUpdateNanos;
   private static volatile long lastAppliedNanos;
   private static volatile long pendingSinceNanos;
   private static volatile int lastTarget = -1;
   private static volatile int pendingTarget = -1;
   private static volatile Method getInstanceMethod;
   private static volatile Method setNumThreadsMethod;

   private VoxyBackgroundMode() {
   }

   static void reloadSettings() {
      SETTINGS = VoxyBackgroundMode.Settings.load();
   }

   public static boolean shouldSkipRendering() {
      return SETTINGS.pauseRenderingWhenUnfocused && AdaptiveChunkController.backgroundAccelerationActive();
   }

   public static void onClientFrame() {
      if (SETTINGS.dynamicThreadsEnabled) {
         long var0 = System.nanoTime();
         if (var0 - lastUpdateNanos >= SETTINGS.updateIntervalNanos) {
            lastUpdateNanos = var0;
            if (VoxyMemoryTuning.sharedWorkers()) {
               lastTarget = pendingTarget = -1;
               return;
            }
            int var2 = targetThreads();
            if (var2 == lastTarget) {
               pendingTarget = -1;
               pendingSinceNanos = 0L;
            } else if (var2 != pendingTarget) {
               pendingTarget = var2;
               pendingSinceNanos = var0;
            } else if (var0 - pendingSinceNanos >= SETTINGS.stableTargetNanos
               && (lastAppliedNanos == 0L || var0 - lastAppliedNanos >= SETTINGS.minimumDwellNanos)
               && UPDATE_RUNNING.compareAndSet(false, true)) {
               Thread.ofPlatform().daemon(true).name("PlainCraft Voxy Thread Tuner").start(() -> {
                  try {
                     applyTarget(var2);
                     lastTarget = var2;
                     lastAppliedNanos = System.nanoTime();
                     pendingTarget = -1;
                     pendingSinceNanos = 0L;
                  } catch (ReflectiveOperationException var5) {
                  } finally {
                     UPDATE_RUNNING.set(false);
                  }
               });
            }
         }
      }
   }

   private static int targetThreads() {
      int var0;
      if (!AdaptiveChunkController.hasActiveTasks()) {
         var0 = SETTINGS.idleThreads;
      } else if (!AdaptiveChunkController.backgroundAccelerationActive() && !AdaptiveChunkController.turboModeActive()) {
         var0 = SETTINGS.activeThreads;
      } else {
         var0 = SETTINGS.backgroundThreads;
      }

      double var1 = Math.max(VoxyChunkyBackpressure.pressureRatio(), VoxySaveBackpressure.pressureRatio());
      if (var1 >= 0.75) {
         var0++;
      }

      return Math.max(1, Math.min(SETTINGS.maximumThreads, var0));
   }

   private static void applyTarget(int var0) throws ReflectiveOperationException {
      Class var1 = Class.forName("me.cortex.voxy.commonImpl.VoxyCommon");
      Method var2 = getInstanceMethod;
      if (var2 == null) {
         var2 = var1.getDeclaredMethod("getInstance");
         var2.setAccessible(true);
         getInstanceMethod = var2;
      }

      Object var3 = var2.invoke(null);
      if (var3 != null) {
         Method var4 = setNumThreadsMethod;
         if (var4 == null || !var4.getDeclaringClass().isAssignableFrom(var3.getClass())) {
            for (Class var5 = var3.getClass(); var5 != null; var5 = var5.getSuperclass()) {
               try {
                  var4 = var5.getDeclaredMethod("setNumThreads", int.class);
                  var4.setAccessible(true);
                  break;
               } catch (NoSuchMethodException var7) {
               }
            }

            if (var4 == null) {
               return;
            }

            setNumThreadsMethod = var4;
         }

         if (!VoxyMemoryTuning.sharedWorkers()) var4.invoke(var3, var0);
      }
   }

   private static record Settings(
      boolean pauseRenderingWhenUnfocused,
      boolean dynamicThreadsEnabled,
      int idleThreads,
      int activeThreads,
      int backgroundThreads,
      int maximumThreads,
      long updateIntervalNanos,
      long minimumDwellNanos,
      long stableTargetNanos
   ) {
      private static VoxyBackgroundMode.Settings load() {
         Properties var0 = loadProperties();
         return new VoxyBackgroundMode.Settings(
            readBoolean(var0, "backgroundPauseVoxyRendering", true),
            readBoolean(var0, "voxyDynamicThreadsEnabled", true),
            readInt(var0, "voxyIdleThreads", 4, 1, 8),
            readInt(var0, "voxyActiveThreads", 5, 1, 8),
            readInt(var0, "voxyBackgroundThreads", 6, 1, 8),
            readInt(var0, "voxyMaximumDynamicThreads", 7, 1, 8),
            (long)readInt(var0, "voxyDynamicThreadUpdateMillis", 2000, 500, 30000) * 1000000L,
            (long)readInt(var0, "voxyDynamicThreadMinimumDwellMillis", 10000, 1000, 60000) * 1000000L,
            (long)readInt(var0, "voxyDynamicThreadStableMillis", 4000, 500, 30000) * 1000000L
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
               System.err.println("[PlainCraft Chunky AutoGen] Failed to read background mode settings: " + var7.getMessage());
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
