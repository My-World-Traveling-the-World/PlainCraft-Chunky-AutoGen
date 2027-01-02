package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class ThreeStageResourceCoordinator {
   private static final String VOXY_COMMON_CLASS = "me.cortex.voxy.commonImpl.VoxyCommon";
   private static final AtomicBoolean VOXY_UPDATE_RUNNING = new AtomicBoolean();
   private static final AtomicBoolean VOXY_UNAVAILABLE_LOGGED = new AtomicBoolean();
   private static final AtomicInteger VOXY_UPDATER_STARTS = new AtomicInteger();
   private static volatile ThreeStageResourceCoordinator.Phase phase = ThreeStageResourceCoordinator.Phase.NORMAL;
   private static volatile int lastVoxyTarget = -1;
   private static volatile int requestedVoxyTarget = 8;
   private static volatile boolean voxyUnavailable;
   private static volatile Class<?> voxyCommonClass;
   private static volatile Method getInstanceMethod;
   private static volatile Method setNumThreadsMethod;

   private ThreeStageResourceCoordinator() {
   }

   public static void enterInitialImport() {
      setPhase(ThreeStageResourceCoordinator.Phase.INITIAL_IMPORT, 8);
   }

   public static void enterChunky() {
      setPhase(ThreeStageResourceCoordinator.Phase.CHUNKY, 8);
   }

   public static void enterFinalDrain() {
      setPhase(ThreeStageResourceCoordinator.Phase.FINAL_DRAIN, 8);
   }

   public static void enterNormal() {
      setPhase(ThreeStageResourceCoordinator.Phase.NORMAL, 8);
   }

   public static int sodiumActiveLimit() {
      int limit = phase == Phase.NORMAL || phase == Phase.FINAL_DRAIN
            ? gameplayBuilders(Runtime.getRuntime().availableProcessors(),
                  Integer.getInteger("plaincraft.autotune.framePressure", 0),
                  Integer.getInteger("plaincraft.autotune.heapPressure", 0))
            : 3;
      return Math.max(1, Math.min(limit, HyperSpeedCruiseBridge.sodiumBuilderThreadLimit()));
   }

   static int gameplayBuilders(int processors, int frame, int heap) {
      int limit = 16;
      if (frame >= 3) limit = Math.clamp(processors / 3, 2, 8);
      else if (frame == 2) limit = Math.clamp(processors / 2, 2, 12);
      if (heap >= 3) return Math.min(limit, 2);
      if (heap == 2) return Math.min(limit, 4);
      return limit;
   }

   public static int targetVoxyThreads() {
      return 8;
   }

   static String phaseNameForTest() {
      return phase.name();
   }

   private static void setPhase(ThreeStageResourceCoordinator.Phase var0, int var1) {
      ThreeStageResourceCoordinator.Phase var2 = phase;
      phase = var0;
      applyVoxyAsync(var1);
      if (var2 != var0) {
         int maximum = var0 == Phase.CHUNKY ? AdaptiveChunkController.maximumWorkingCount() : 0;
         String var5 = voxyUnavailable ? "unavailable" : "8";
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Resource phase "
                  + var2
                  + " -> "
                  + var0
                  + ": ChunkyMax="
                  + maximum
                  + ", Sodium="
                  + sodiumActiveLimit()
                  + " (active="
                  + SodiumPhaseLimiter.activeCount()
                  + ", waiting="
                  + SodiumPhaseLimiter.waitingCount()
                  + ", HyperSpeedStage="
                  + HyperSpeedCruiseBridge.resourceStageName()
                  + "), Voxy="
                  + var5
                  + "."
            );
      }
   }

   private static void applyVoxyAsync(int var0) {
      requestedVoxyTarget = Math.max(1, Math.min(8, var0));
      if (ensureVoxyAvailable()) {
         startVoxyUpdater();
      }
   }

   private static boolean ensureVoxyAvailable() {
      if (voxyUnavailable) {
         return false;
      } else if (voxyCommonClass != null) {
         return true;
      } else {
         synchronized (ThreeStageResourceCoordinator.class) {
            if (voxyUnavailable) {
               return false;
            } else if (voxyCommonClass != null) {
               return true;
            } else {
               boolean var10000;
               try {
                  voxyCommonClass = Class.forName("me.cortex.voxy.commonImpl.VoxyCommon", false, ThreeStageResourceCoordinator.class.getClassLoader());
                  var10000 = true;
               } catch (LinkageError | RuntimeException | ClassNotFoundException var3) {
                  disableVoxyTuning(var3);
                  return false;
               }

               return var10000;
            }
         }
      }
   }

   private static void startVoxyUpdater() {
      if (!voxyUnavailable && lastVoxyTarget != requestedVoxyTarget && VOXY_UPDATE_RUNNING.compareAndSet(false, true)) {
         VOXY_UPDATER_STARTS.incrementAndGet();
         Thread.ofPlatform().daemon(true).name("PlainCraft phase Voxy tuner").start(() -> {
            try {
               while (!voxyUnavailable && lastVoxyTarget != requestedVoxyTarget) {
                  int var0 = requestedVoxyTarget;

                  try {
                     applyVoxy(var0);
                     lastVoxyTarget = var0;
                  } catch (LinkageError | RuntimeException | ReflectiveOperationException var5) {
                     disableVoxyTuning(var5);
                     break;
                  }
               }
            } finally {
               VOXY_UPDATE_RUNNING.set(false);
               if (!voxyUnavailable && lastVoxyTarget != requestedVoxyTarget) {
                  startVoxyUpdater();
               }
            }
         });
      }
   }

   private static void disableVoxyTuning(Throwable var0) {
      voxyUnavailable = true;
      lastVoxyTarget = requestedVoxyTarget;
      if (VOXY_UNAVAILABLE_LOGGED.compareAndSet(false, true)) {
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Voxy runtime unavailable; dynamic Voxy thread tuning disabled for this process ("
                  + var0.getClass().getSimpleName()
                  + ")."
            );
      }
   }

   private static void applyVoxy(int var0) throws ReflectiveOperationException {
      Class var1 = voxyCommonClass;
      if (var1 == null) {
         throw new ClassNotFoundException("me.cortex.voxy.commonImpl.VoxyCommon");
      } else {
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
   }

   static void requestVoxyThreadsForTest(int var0) {
      applyVoxyAsync(var0);
   }

   static boolean voxyUnavailableForTest() {
      return voxyUnavailable;
   }

   static int voxyUpdaterStartsForTest() {
      return VOXY_UPDATER_STARTS.get();
   }

   private static enum Phase {
      NORMAL,
      INITIAL_IMPORT,
      CHUNKY,
      FINAL_DRAIN;
   }
}
