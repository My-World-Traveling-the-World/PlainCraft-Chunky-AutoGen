/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.time.Instant;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.HugeTreeCachePrewarmer;

public final class StartupCompletionCoordinator {
    private static final AtomicReference<Pending> PENDING = new AtomicReference();
    private static final AtomicReference<AutomaticSchedulerState> AUTOMATIC_SCHEDULER_STATE = new AtomicReference();
    private static volatile Reflection reflection;

    private StartupCompletionCoordinator() {
    }

    public static void defer(Object object, Object object2, String string) {
        if (ChunkyRoadAwareCoordinator.hasPendingStartupQueue(object2, string)) {
            Pending pending = new Pending(object, object2, string);
            try {
                Reflection reflection = StartupCompletionCoordinator.reflection();
                reflection.markCompleted.invoke(object, object2, string);
                if (!reflection.isStartupCompleted(object2)) {
                    StartupCompletionCoordinator.writeFallbackMarker(reflection, pending);
                }
                PENDING.set(pending);
                AUTOMATIC_SCHEDULER_STATE.set(new AutomaticSchedulerState(object2, true));
                StartupCompletionCoordinator.disarm(reflection, object);
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Startup completion released after RoadWeaver planning; the RoadWeaver-ready Chunky region queue continues in background: %s.%n", string);
            }
            catch (Throwable throwable) {
                try {
                    Reflection reflection = StartupCompletionCoordinator.reflection();
                    StartupCompletionCoordinator.writeFallbackMarker(reflection, pending);
                    PENDING.set(pending);
                    AUTOMATIC_SCHEDULER_STATE.set(new AutomaticSchedulerState(object2, true));
                    StartupCompletionCoordinator.disarm(reflection, object);
                    System.err.println("[PlainCraft Chunky AutoGen] Startup completion released with fallback marker; the RoadWeaver queue continues in background: " + String.valueOf(throwable));
                }
                catch (Throwable throwable2) {
                    throwable2.addSuppressed(throwable);
                    System.err.println("[PlainCraft Chunky AutoGen] Could not release startup completion while the RoadWeaver queue is pending: " + String.valueOf(throwable2));
                }
            }
            return;
        }
        Pending pending = new Pending(object, object2, string);
        PENDING.set(pending);
        try {
            Reflection reflection = StartupCompletionCoordinator.reflection();
            reflection.markCompleted.invoke(object, object2, string);
            if (!reflection.isStartupCompleted(object2)) {
                StartupCompletionCoordinator.writeFallbackMarker(reflection, pending);
            }
            AUTOMATIC_SCHEDULER_STATE.set(null);
            StartupCompletionCoordinator.disarm(reflection, object);
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Startup Chunky permanently consumed after successful scheduling: %s. Cancellation or shutdown will not trigger another automatic run.%n", string);
        }
        catch (Throwable throwable) {
            try {
                Reflection reflection = StartupCompletionCoordinator.reflection();
                StartupCompletionCoordinator.writeFallbackMarker(reflection, pending);
                AUTOMATIC_SCHEDULER_STATE.set(null);
                StartupCompletionCoordinator.disarm(reflection, object);
                System.err.println("[PlainCraft Chunky AutoGen] Original startup marker path failed; the fallback permanent marker was written: " + String.valueOf(throwable));
            }
            catch (Throwable throwable3) {
                throwable3.addSuppressed(throwable);
                System.err.println("[PlainCraft Chunky AutoGen] Could not persist the permanent startup marker; the current task remains active, but this save may retry after restart: " + String.valueOf(throwable3));
            }
        }
    }

    public static void onTaskFinished(Object object, int n) {
        Pending pending = PENDING.get();
        if (pending == null) {
            return;
        }
        PENDING.compareAndSet(pending, null);
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Startup Chunky ended; permanent marker retained. stopped=%s, callbacks=%d.%n", StartupCompletionCoordinator.stoppedForLog(object), n);
    }

    public static boolean disableAutomaticSchedulerIfConsumed(Object object, Object object2) {
        HugeTreeCachePrewarmer.prewarmCurrentConfigAsync();
        AutomaticSchedulerState automaticSchedulerState = AUTOMATIC_SCHEDULER_STATE.get();
        if (automaticSchedulerState != null && automaticSchedulerState.server == object2) {
            return automaticSchedulerState.disabled;
        }
        try {
            Reflection reflection = StartupCompletionCoordinator.reflection();
            boolean bl = ChunkyRoadAwareCoordinator.hasPendingQueue(object2);
            boolean bl2 = bl || StartupCompletionCoordinator.automaticSchedulerDisabledForTest(reflection.isStartupCompleted(object2));
            AUTOMATIC_SCHEDULER_STATE.set(new AutomaticSchedulerState(object2, bl2));
            if (bl2) {
                StartupCompletionCoordinator.disarm(reflection, object);
                if (bl) {
                    DiagnosticLog.infof("[PlainCraft Chunky AutoGen] A persisted RoadWeaver-ready Chunky queue owns startup scheduling for this save; duplicate automatic scheduling is disabled.%n", new Object[0]);
                } else {
                    DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Startup Chunky already consumed for this save; automatic scheduler disabled. Manual Chunky commands and normal exploration remain available.%n", new Object[0]);
                }
            }
            return bl2;
        }
        catch (Throwable throwable) {
            AUTOMATIC_SCHEDULER_STATE.set(new AutomaticSchedulerState(object2, false));
            System.err.println("[PlainCraft Chunky AutoGen] Could not check the startup marker; automatic scheduling remains enabled for this session: " + String.valueOf(throwable));
            return false;
        }
    }

    public static void rearmStartupAfterBlockedTask(Object object, int n) {
        try {
            Reflection reflection = StartupCompletionCoordinator.reflection();
            long l = reflection.ticksSinceStart.getLong(object);
            long l2 = Math.max(20L, (long)Math.max(1, n) * 20L);
            reflection.startupTaskPending.setBoolean(object, true);
            reflection.lastTask.set(object, null);
            reflection.nextRunTick.setLong(object, l + l2);
            AUTOMATIC_SCHEDULER_STATE.set(null);
            System.out.println("[PlainCraft Chunky AutoGen] Startup Chunky deferred because another active Chunky task owns the generator; retrying in " + Math.max(1, n) + "s.");
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Could not rearm deferred startup Chunky; it will remain pending until the next server start: " + String.valueOf(throwable));
        }
    }

    public static void completeCoordinatedStartup(Object object, String string) {
        if (object == null) {
            return;
        }
        Pending pending = new Pending(null, object, string == null ? "minecraft:overworld" : string);
        try {
            Reflection reflection = StartupCompletionCoordinator.reflection();
            reflection.markCompleted.invoke(reflection.activeInstance(), object, pending.worldId);
            if (!reflection.isStartupCompleted(object)) {
                StartupCompletionCoordinator.writeFallbackMarker(reflection, pending);
            }
            AUTOMATIC_SCHEDULER_STATE.set(new AutomaticSchedulerState(object, true));
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] RoadWeaver-ready startup queue completed and the save marker was persisted: %s.%n", pending.worldId);
        }
        catch (Throwable throwable) {
            try {
                Reflection reflection = StartupCompletionCoordinator.reflection();
                StartupCompletionCoordinator.writeFallbackMarker(reflection, pending);
                AUTOMATIC_SCHEDULER_STATE.set(new AutomaticSchedulerState(object, true));
                System.err.println("[PlainCraft Chunky AutoGen] Startup completion used the fallback save marker: " + String.valueOf(throwable));
            }
            catch (Throwable throwable2) {
                throwable2.addSuppressed(throwable);
                System.err.println("[PlainCraft Chunky AutoGen] Could not persist coordinated startup completion: " + String.valueOf(throwable2));
            }
        }
    }

    static boolean successfulForTest(boolean bl, int n) {
        return !bl && n == 0;
    }

    static boolean shouldRetryForTest(boolean bl, int n) {
        return false;
    }

    static boolean automaticSchedulerDisabledForTest(boolean bl) {
        return bl;
    }

    private static void disarm(Reflection reflection, Object object) throws IllegalAccessException {
        reflection.startupTaskPending.setBoolean(object, false);
        reflection.lastTask.set(object, null);
    }

    private static boolean stoppedForLog(Object object) {
        try {
            return StartupCompletionCoordinator.reflection().stopped.getBoolean(object);
        }
        catch (Throwable throwable) {
            return false;
        }
    }

    private static void writeFallbackMarker(Reflection reflection, Pending pending) throws Exception {
        Path path = (Path)reflection.startupStatePath.invoke(null, pending.server);
        if (path == null) {
            throw new IllegalStateException("Startup state path is unavailable");
        }
        Properties properties = new Properties();
        properties.setProperty("startupDone", "true");
        properties.setProperty("scheduledAt", Instant.now().toString());
        properties.setProperty("worldId", pending.worldId);
        Files.createDirectories(path.getParent(), new FileAttribute[0]);
        try (BufferedWriter bufferedWriter = Files.newBufferedWriter(path, StandardCharsets.UTF_8, new OpenOption[0]);){
            bufferedWriter.write("# PlainCraft Chunky AutoGen startup marker\n");
            bufferedWriter.write("# Delete this file if you want this save to run the startup Chunky task again.\n");
            properties.store(bufferedWriter, null);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection() throws ReflectiveOperationException {
        Reflection reflection = StartupCompletionCoordinator.reflection;
        if (reflection != null) {
            return reflection;
        }
        Class<StartupCompletionCoordinator> clazz = StartupCompletionCoordinator.class;
        synchronized (StartupCompletionCoordinator.class) {
            reflection = StartupCompletionCoordinator.reflection;
            if (reflection == null) {
                StartupCompletionCoordinator.reflection = reflection = new Reflection();
            }
            // ** MonitorExit[var1_1] (shouldn't be in output)
            return reflection;
        }
    }

    private record Pending(Object instance, Object server, String worldId) {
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
            Class<?> clazz = Class.forName("org.popcraft.chunky.GenerationTask");
            Class<?> clazz2 = Class.forName("local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen");
            this.stopped = Reflection.field(clazz, "stopped");
            this.startupTaskPending = Reflection.field(clazz2, "startupTaskPending");
            this.lastTask = Reflection.field(clazz2, "lastTask");
            this.ticksSinceStart = Reflection.field(clazz2, "ticksSinceStart");
            this.nextRunTick = Reflection.field(clazz2, "nextRunTick");
            this.markCompleted = Reflection.method(clazz2, "markStartupCompletedForSave", 2);
            this.isCompleted = Reflection.method(clazz2, "isStartupCompletedForSave", 1);
            this.startupStatePath = Reflection.method(clazz2, "startupStatePath", 1);
            this.activeInstance = Reflection.field(clazz2, "activeInstance");
        }

        private boolean isStartupCompleted(Object object) throws ReflectiveOperationException {
            return (Boolean)this.isCompleted.invoke(null, object);
        }

        private Object activeInstance() throws IllegalAccessException {
            Object object = this.activeInstance.get(null);
            if (object == null) {
                throw new IllegalStateException("AutoGen active instance is unavailable");
            }
            return object;
        }

        private static Field field(Class<?> clazz, String string) throws NoSuchFieldException {
            Field field = clazz.getDeclaredField(string);
            field.setAccessible(true);
            return field;
        }

        private static Method method(Class<?> clazz, String string, int n) throws NoSuchMethodException {
            for (Method method : clazz.getDeclaredMethods()) {
                if (!method.getName().equals(string) || method.getParameterCount() != n) continue;
                method.setAccessible(true);
                return method;
            }
            throw new NoSuchMethodException(clazz.getName() + "." + string);
        }
    }

    private record AutomaticSchedulerState(Object server, boolean disabled) {
    }
}

