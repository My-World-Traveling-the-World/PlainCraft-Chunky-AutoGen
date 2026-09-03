/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;

public final class VoxyChunkReleaseGate {
    private static final long TIMEOUT_NANOS = 3000000000L;
    private static final ScheduledExecutorService CHECKER = Executors.newSingleThreadScheduledExecutor(new DaemonFactory());
    private static final AtomicInteger PENDING_RELEASES = new AtomicInteger();
    private static volatile Reflection reflection;

    private VoxyChunkReleaseGate() {
    }

    public static void releaseAfterAck(Object object, Object object2) {
        boolean bl = false;
        try {
            Reflection reflection = VoxyChunkReleaseGate.reflection(object);
            Object object3 = reflection.server(object);
            PENDING_RELEASES.incrementAndGet();
            bl = true;
            reflection.execute.invoke(object3, () -> {
                long l = VoxyIngestBatchScheduler.submittedWatermark();
                long l2 = System.nanoTime() + 3000000000L;
                VoxyChunkReleaseGate.check(reflection, object3, object, object2, l, l2);
            });
        }
        catch (Throwable throwable) {
            if (bl) {
                PENDING_RELEASES.decrementAndGet();
            }
            System.err.println("[PlainCraft Chunky AutoGen] Voxy acknowledgement gate failed; releasing Chunky ticket directly: " + String.valueOf(throwable));
            VoxyChunkReleaseGate.directRelease(object, object2);
        }
    }

    public static int pendingReleases() {
        return PENDING_RELEASES.get();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void check(Reflection reflection, Object object, Object object2, Object object3, long l, long l2) {
        if (VoxyIngestBatchScheduler.completed(l) || System.nanoTime() >= l2) {
            try {
                reflection.removeTicket.invoke(object2, reflection.chunkyTicket, object3, 0, reflection.ticketUnit);
            }
            catch (Throwable throwable) {
                System.err.println("[PlainCraft Chunky AutoGen] Failed to remove acknowledged Chunky ticket: " + String.valueOf(throwable));
            }
            finally {
                PENDING_RELEASES.decrementAndGet();
            }
            return;
        }
        CHECKER.schedule(() -> {
            try {
                reflection.execute.invoke(object, () -> VoxyChunkReleaseGate.check(reflection, object, object2, object3, l, l2));
            }
            catch (Throwable throwable) {
                VoxyChunkReleaseGate.directRelease(object2, object3);
                PENDING_RELEASES.decrementAndGet();
            }
        }, 1L, TimeUnit.MILLISECONDS);
    }

    private static void directRelease(Object object, Object object2) {
        try {
            Reflection reflection = VoxyChunkReleaseGate.reflection(object);
            reflection.removeTicket.invoke(object, reflection.chunkyTicket, object2, 0, reflection.ticketUnit);
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Direct Chunky ticket release failed: " + String.valueOf(throwable));
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection(Object object) throws ReflectiveOperationException {
        Reflection reflection = VoxyChunkReleaseGate.reflection;
        if (reflection != null && reflection.managerClass.isInstance(object)) {
            return reflection;
        }
        Class<VoxyChunkReleaseGate> clazz = VoxyChunkReleaseGate.class;
        synchronized (VoxyChunkReleaseGate.class) {
            reflection = VoxyChunkReleaseGate.reflection;
            if (reflection == null || !reflection.managerClass.isInstance(object)) {
                VoxyChunkReleaseGate.reflection = reflection = new Reflection(object.getClass());
            }
            // ** MonitorExit[var2_2] (shouldn't be in output)
            return reflection;
        }
    }

    private static Method findMethod(Class<?> clazz, String string, int n) throws NoSuchMethodException {
        for (Class<?> clazz2 = clazz; clazz2 != null; clazz2 = clazz2.getSuperclass()) {
            for (Method method : clazz2.getDeclaredMethods()) {
                if (!method.getName().equals(string) || method.getParameterCount() != n) continue;
                method.setAccessible(true);
                return method;
            }
        }
        throw new NoSuchMethodException(clazz.getName() + "." + string);
    }

    private static final class Reflection {
        private final Class<?> managerClass;
        private final Field worldField;
        private final Method getServer;
        private final Method execute;
        private final Method removeTicket;
        private final Object chunkyTicket;
        private final Object ticketUnit;

        private Reflection(Class<?> clazz) throws ReflectiveOperationException {
            this.managerClass = clazz;
            this.worldField = clazz.getDeclaredField("field_13945");
            this.worldField.setAccessible(true);
            Class<?> clazz2 = Class.forName("net.minecraft.class_3218");
            this.getServer = VoxyChunkReleaseGate.findMethod(clazz2, "method_8503", 0);
            Class<?> clazz3 = Class.forName("net.minecraft.server.MinecraftServer");
            this.execute = clazz3.getMethod("execute", Runnable.class);
            this.execute.setAccessible(true);
            this.removeTicket = VoxyChunkReleaseGate.findMethod(clazz, "method_17300", 4);
            Class<?> clazz4 = Class.forName("org.popcraft.chunky.platform.FabricWorld");
            Field field = clazz4.getDeclaredField("CHUNKY");
            field.setAccessible(true);
            this.chunkyTicket = field.get(null);
            Class<?> clazz5 = Class.forName("net.minecraft.class_3902");
            Field field2 = clazz5.getDeclaredField("field_17274");
            field2.setAccessible(true);
            this.ticketUnit = field2.get(null);
        }

        private Object server(Object object) throws ReflectiveOperationException {
            Object object2 = this.worldField.get(object);
            return this.getServer.invoke(object2, new Object[0]);
        }
    }

    private static final class DaemonFactory
    implements ThreadFactory {
        private DaemonFactory() {
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "PlainCraft Voxy chunk release gate");
            thread.setDaemon(true);
            return thread;
        }
    }
}

