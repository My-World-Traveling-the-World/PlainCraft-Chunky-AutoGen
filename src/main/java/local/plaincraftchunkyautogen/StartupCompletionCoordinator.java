package local.plaincraftchunkyautogen;

import java.io.BufferedWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;

public final class StartupCompletionCoordinator {
   private static final AtomicReference<StartupCompletionCoordinator.Pending> PENDING = new AtomicReference<>();
   private static final AtomicReference<StartupCompletionCoordinator.AutomaticSchedulerState> AUTOMATIC_SCHEDULER_STATE = new AtomicReference<>();
   private static volatile StartupCompletionCoordinator.Reflection reflection;

   private StartupCompletionCoordinator() {
   }

   static void onServerStopping(Object server) {
      PENDING.updateAndGet(pending -> pending != null && pending.server == server ? null : pending);
      AUTOMATIC_SCHEDULER_STATE.updateAndGet(state -> state != null && state.server == server ? null : state);
   }

   public static void defer(Object var0, Object var1, String var2) {
      if (ChunkyRoadAwareCoordinator.hasPendingStartupQueue(var1, var2)) {
         StartupCompletionCoordinator.Pending var10 = new StartupCompletionCoordinator.Pending(var0, var1, var2);

         try {
            StartupCompletionCoordinator.Reflection var13 = reflection();
            var13.markCompleted.invoke(var0, var1, var2);
            if (!var13.isStartupCompleted(var1)) {
               writeFallbackMarker(var13, var10);
            }

            PENDING.set(var10);
            AUTOMATIC_SCHEDULER_STATE.set(new StartupCompletionCoordinator.AutomaticSchedulerState(var1, true));
            disarm(var13, var0);
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] Startup completion released after RoadWeaver planning; the RoadWeaver-ready Chunky region queue continues in background: %s.%n",
               var2
            );
         } catch (Throwable var7) {
            Throwable var12 = var7;

            try {
               StartupCompletionCoordinator.Reflection var14 = reflection();
               writeFallbackMarker(var14, var10);
               PENDING.set(var10);
               AUTOMATIC_SCHEDULER_STATE.set(new StartupCompletionCoordinator.AutomaticSchedulerState(var1, true));
               disarm(var14, var0);
               System.err
                  .println(
                     "[PlainCraft Chunky AutoGen] Startup completion released with fallback marker; the RoadWeaver queue continues in background: " + var12
                  );
            } catch (Throwable var6) {
               var6.addSuppressed(var7);
               System.err.println("[PlainCraft Chunky AutoGen] Could not release startup completion while the RoadWeaver queue is pending: " + var6);
            }
         }
      } else {
         StartupCompletionCoordinator.Pending var3 = new StartupCompletionCoordinator.Pending(var0, var1, var2);
         PENDING.set(var3);

         try {
            StartupCompletionCoordinator.Reflection var11 = reflection();
            var11.markCompleted.invoke(var0, var1, var2);
            if (!var11.isStartupCompleted(var1)) {
               writeFallbackMarker(var11, var3);
            }

            AUTOMATIC_SCHEDULER_STATE.set(null);
            disarm(var11, var0);
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] Startup Chunky permanently consumed after successful scheduling: %s. Cancellation or shutdown will not trigger another automatic run.%n",
               var2
            );
         } catch (Throwable var9) {
            Throwable var4 = var9;

            try {
               StartupCompletionCoordinator.Reflection var5 = reflection();
               writeFallbackMarker(var5, var3);
               AUTOMATIC_SCHEDULER_STATE.set(null);
               disarm(var5, var0);
               System.err.println("[PlainCraft Chunky AutoGen] Original startup marker path failed; the fallback permanent marker was written: " + var4);
            } catch (Throwable var8) {
               var8.addSuppressed(var9);
               System.err
                  .println(
                     "[PlainCraft Chunky AutoGen] Could not persist the permanent startup marker; the current task remains active, but this save may retry after restart: "
                        + var8
                  );
            }
         }
      }
   }

   public static void onTaskFinished(Object var0, int var1) {
      StartupCompletionCoordinator.Pending var2 = PENDING.get();
      if (var2 != null) {
         PENDING.compareAndSet(var2, null);
         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Startup Chunky ended; permanent marker retained. stopped=%s, callbacks=%d.%n", stoppedForLog(var0), var1
         );
      }
   }

   public static boolean disableAutomaticSchedulerIfConsumed(Object var0, Object var1) {
      HugeTreeCachePrewarmer.prewarmCurrentConfigAsync();
      StartupCompletionCoordinator.AutomaticSchedulerState var2 = AUTOMATIC_SCHEDULER_STATE.get();
      if (var2 != null && var2.server == var1) {
         return var2.disabled;
      } else {
         try {
            StartupCompletionCoordinator.Reflection var3 = reflection();
            boolean var4 = ChunkyRoadAwareCoordinator.hasPendingQueue(var1);
            boolean var5 = var4 || automaticSchedulerDisabledForTest(var3.isStartupCompleted(var1));
            AUTOMATIC_SCHEDULER_STATE.set(new StartupCompletionCoordinator.AutomaticSchedulerState(var1, var5));
            if (var5) {
               disarm(var3, var0);
               if (var4) {
                  DiagnosticLog.infof(
                     "[PlainCraft Chunky AutoGen] A persisted RoadWeaver-ready Chunky queue owns startup scheduling for this save; duplicate automatic scheduling is disabled.%n"
                  );
               } else {
                  DiagnosticLog.infof(
                     "[PlainCraft Chunky AutoGen] Startup Chunky already consumed for this save; automatic scheduler disabled. Manual Chunky commands and normal exploration remain available.%n"
                  );
               }
            }

            return var5;
         } catch (Throwable var6) {
            AUTOMATIC_SCHEDULER_STATE.set(new StartupCompletionCoordinator.AutomaticSchedulerState(var1, false));
            System.err
               .println("[PlainCraft Chunky AutoGen] Could not check the startup marker; automatic scheduling remains enabled for this session: " + var6);
            return false;
         }
      }
   }

   public static void rearmStartupAfterBlockedTask(Object var0, int var1) {
      try {
         StartupCompletionCoordinator.Reflection var2 = reflection();
         long var3 = var2.ticksSinceStart.getLong(var0);
         long var5 = Math.max(20L, (long)Math.max(1, var1) * 20L);
         var2.startupTaskPending.setBoolean(var0, true);
         var2.lastTask.set(var0, null);
         var2.nextRunTick.setLong(var0, var3 + var5);
         AUTOMATIC_SCHEDULER_STATE.set(null);
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Startup Chunky deferred because another active Chunky task owns the generator; retrying in "
                  + Math.max(1, var1)
                  + "s."
            );
      } catch (Throwable var7) {
         System.err.println("[PlainCraft Chunky AutoGen] Could not rearm deferred startup Chunky; it will remain pending until the next server start: " + var7);
      }
   }

   public static void completeCoordinatedStartup(Object var0, String var1) {
      if (var0 != null) {
         StartupCompletionCoordinator.Pending var2 = new StartupCompletionCoordinator.Pending(null, var0, var1 == null ? "minecraft:overworld" : var1);

         try {
            StartupCompletionCoordinator.Reflection var7 = reflection();
            var7.markCompleted.invoke(var7.activeInstance(), var0, var2.worldId);
            if (!var7.isStartupCompleted(var0)) {
               writeFallbackMarker(var7, var2);
            }

            AUTOMATIC_SCHEDULER_STATE.set(new StartupCompletionCoordinator.AutomaticSchedulerState(var0, true));
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] RoadWeaver-ready startup queue completed and the save marker was persisted: %s.%n", var2.worldId);
         } catch (Throwable var6) {
            Throwable var3 = var6;

            try {
               StartupCompletionCoordinator.Reflection var4 = reflection();
               writeFallbackMarker(var4, var2);
               AUTOMATIC_SCHEDULER_STATE.set(new StartupCompletionCoordinator.AutomaticSchedulerState(var0, true));
               System.err.println("[PlainCraft Chunky AutoGen] Startup completion used the fallback save marker: " + var3);
            } catch (Throwable var5) {
               var5.addSuppressed(var6);
               System.err.println("[PlainCraft Chunky AutoGen] Could not persist coordinated startup completion: " + var5);
            }
         }
      }
   }

   static boolean successfulForTest(boolean var0, int var1) {
      return !var0 && var1 == 0;
   }

   static boolean shouldRetryForTest(boolean var0, int var1) {
      return false;
   }

   static boolean automaticSchedulerDisabledForTest(boolean var0) {
      return var0;
   }

   private static void disarm(StartupCompletionCoordinator.Reflection var0, Object var1) throws IllegalAccessException {
      var0.startupTaskPending.setBoolean(var1, false);
      var0.lastTask.set(var1, null);
   }

   private static boolean stoppedForLog(Object var0) {
      try {
         return reflection().stopped.getBoolean(var0);
      } catch (Throwable var2) {
         return false;
      }
   }

   private static void writeFallbackMarker(StartupCompletionCoordinator.Reflection var0, StartupCompletionCoordinator.Pending var1) throws Exception {
      Path var2 = (Path)var0.startupStatePath.invoke(null, var1.server);
      if (var2 == null) {
         throw new IllegalStateException("Startup state path is unavailable");
      } else {
         Properties var3 = new Properties();
         var3.setProperty("startupDone", "true");
         var3.setProperty("scheduledAt", Instant.now().toString());
         var3.setProperty("worldId", var1.worldId);
         Files.createDirectories(var2.getParent());

         try (BufferedWriter var4 = Files.newBufferedWriter(var2, StandardCharsets.UTF_8)) {
            var4.write("# PlainCraft Chunky AutoGen startup marker\n");
            var4.write("# Delete this file if you want this save to run the startup Chunky task again.\n");
            var3.store(var4, null);
         }
      }
   }

   private static StartupCompletionCoordinator.Reflection reflection() throws ReflectiveOperationException {
      StartupCompletionCoordinator.Reflection var0 = reflection;
      if (var0 != null) {
         return var0;
      } else {
         synchronized (StartupCompletionCoordinator.class) {
            var0 = reflection;
            if (var0 == null) {
               var0 = new StartupCompletionCoordinator.Reflection();
               reflection = var0;
            }

            return var0;
         }
      }
   }

   private static record AutomaticSchedulerState(Object server, boolean disabled) {
   }

   private static record Pending(Object instance, Object server, String worldId) {
   }

   private static final class Reflection {
      private final Field stopped;
      private final Field startupTaskPending;
      private final Field lastTask;
      private final Field ticksSinceStart;
      private final Field nextRunTick;
      private final Method markCompleted;
      private final Method isCompleted;
      private final Method startupStatePath;
      private final Field activeInstance;

      private Reflection() throws ReflectiveOperationException {
         Class var1 = Class.forName("org.popcraft.chunky.GenerationTask");
         Class var2 = Class.forName("local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen");
         this.stopped = field(var1, "stopped");
         this.startupTaskPending = field(var2, "startupTaskPending");
         this.lastTask = field(var2, "lastTask");
         this.ticksSinceStart = field(var2, "ticksSinceStart");
         this.nextRunTick = field(var2, "nextRunTick");
         this.markCompleted = method(var2, "markStartupCompletedForSave", 2);
         this.isCompleted = method(var2, "isStartupCompletedForSave", 1);
         this.startupStatePath = method(var2, "startupStatePath", 1);
         this.activeInstance = field(var2, "activeInstance");
      }

      private boolean isStartupCompleted(Object var1) throws ReflectiveOperationException {
         return (Boolean)this.isCompleted.invoke(null, var1);
      }

      private Object activeInstance() throws IllegalAccessException {
         Object var1 = this.activeInstance.get(null);
         if (var1 == null) {
            throw new IllegalStateException("AutoGen active instance is unavailable");
         } else {
            return var1;
         }
      }

      private static Field field(Class<?> var0, String var1) throws NoSuchFieldException {
         Field var2 = var0.getDeclaredField(var1);
         var2.setAccessible(true);
         return var2;
      }

      private static Method method(Class<?> var0, String var1, int var2) throws NoSuchMethodException {
         for (Method var6 : var0.getDeclaredMethods()) {
            if (var6.getName().equals(var1) && var6.getParameterCount() == var2) {
               var6.setAccessible(true);
               return var6;
            }
         }

         throw new NoSuchMethodException(var0.getName() + "." + var1);
      }
   }
}
