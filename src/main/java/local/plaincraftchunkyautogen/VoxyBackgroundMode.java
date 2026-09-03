/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;

public final class VoxyBackgroundMode {
    private static volatile Settings SETTINGS = Settings.load();
    private static final AtomicBoolean UPDATE_RUNNING = new AtomicBoolean();
    private static volatile long lastUpdateNanos;
    private static volatile long lastAppliedNanos;
    private static volatile long pendingSinceNanos;
    private static volatile int lastTarget;
    private static volatile int pendingTarget;
    private static volatile Method getInstanceMethod;
    private static volatile Method setNumThreadsMethod;

    private VoxyBackgroundMode() {
    }

    static void reloadSettings() {
        SETTINGS = Settings.load();
    }

    public static boolean shouldSkipRendering() {
        return VoxyBackgroundMode.SETTINGS.pauseRenderingWhenUnfocused && AdaptiveChunkController.backgroundAccelerationActive();
    }

    public static void onClientFrame() {
        if (!VoxyBackgroundMode.SETTINGS.dynamicThreadsEnabled) {
            return;
        }
        long l = System.nanoTime();
        if (l - lastUpdateNanos < VoxyBackgroundMode.SETTINGS.updateIntervalNanos) {
            return;
        }
        lastUpdateNanos = l;
        int n = VoxyBackgroundMode.targetThreads();
        if (n == lastTarget) {
            pendingTarget = -1;
            pendingSinceNanos = 0L;
            return;
        }
        if (n != pendingTarget) {
            pendingTarget = n;
            pendingSinceNanos = l;
            return;
        }
        if (l - pendingSinceNanos < VoxyBackgroundMode.SETTINGS.stableTargetNanos || lastAppliedNanos != 0L && l - lastAppliedNanos < VoxyBackgroundMode.SETTINGS.minimumDwellNanos || !UPDATE_RUNNING.compareAndSet(false, true)) {
            return;
        }
        Thread.ofPlatform().daemon(true).name("PlainCraft Voxy Thread Tuner").start(() -> {
            try {
                VoxyBackgroundMode.applyTarget(n);
                lastTarget = n;
                lastAppliedNanos = System.nanoTime();
                pendingTarget = -1;
                pendingSinceNanos = 0L;
            }
            catch (ReflectiveOperationException reflectiveOperationException) {
            }
            finally {
                UPDATE_RUNNING.set(false);
            }
        });
    }

    private static int targetThreads() {
        int n = !AdaptiveChunkController.hasActiveTasks() ? VoxyBackgroundMode.SETTINGS.idleThreads : (AdaptiveChunkController.backgroundAccelerationActive() || AdaptiveChunkController.turboModeActive() ? VoxyBackgroundMode.SETTINGS.backgroundThreads : VoxyBackgroundMode.SETTINGS.activeThreads);
        double d = Math.max(VoxyChunkyBackpressure.pressureRatio(), VoxySaveBackpressure.pressureRatio());
        if (d >= 0.75) {
            ++n;
        }
        return Math.max(1, Math.min(VoxyBackgroundMode.SETTINGS.maximumThreads, n));
    }

    private static void applyTarget(int n) throws ReflectiveOperationException {
        Object object;
        Class<?> clazz = Class.forName("me.cortex.voxy.commonImpl.VoxyCommon");
        Method method = getInstanceMethod;
        if (method == null) {
            method = clazz.getDeclaredMethod("getInstance", new Class[0]);
            method.setAccessible(true);
            getInstanceMethod = method;
        }
        if ((object = method.invoke(null, new Object[0])) == null) {
            return;
        }
        Method method2 = setNumThreadsMethod;
        if (method2 == null || !method2.getDeclaringClass().isAssignableFrom(object.getClass())) {
            for (Class<?> clazz2 = object.getClass(); clazz2 != null; clazz2 = clazz2.getSuperclass()) {
                try {
                    method2 = clazz2.getDeclaredMethod("setNumThreads", Integer.TYPE);
                    method2.setAccessible(true);
                    break;
                }
                catch (NoSuchMethodException noSuchMethodException) {
                    continue;
                }
            }
            if (method2 == null) {
                return;
            }
            setNumThreadsMethod = method2;
        }
        method2.invoke(object, n);
    }

    static {
        lastTarget = -1;
        pendingTarget = -1;
    }

    private record Settings(boolean pauseRenderingWhenUnfocused, boolean dynamicThreadsEnabled, int idleThreads, int activeThreads, int backgroundThreads, int maximumThreads, long updateIntervalNanos, long minimumDwellNanos, long stableTargetNanos) {
        private static Settings load() {
            Properties properties = Settings.loadProperties();
            return new Settings(Settings.readBoolean(properties, "backgroundPauseVoxyRendering", true), Settings.readBoolean(properties, "voxyDynamicThreadsEnabled", true), Settings.readInt(properties, "voxyIdleThreads", 4, 1, 8), Settings.readInt(properties, "voxyActiveThreads", 5, 1, 8), Settings.readInt(properties, "voxyBackgroundThreads", 6, 1, 8), Settings.readInt(properties, "voxyMaximumDynamicThreads", 7, 1, 8), (long)Settings.readInt(properties, "voxyDynamicThreadUpdateMillis", 2000, 500, 30000) * 1000000L, (long)Settings.readInt(properties, "voxyDynamicThreadMinimumDwellMillis", 10000, 1000, 60000) * 1000000L, (long)Settings.readInt(properties, "voxyDynamicThreadStableMillis", 4000, 500, 30000) * 1000000L);
        }

        private static Properties loadProperties() {
            Properties properties = new Properties();
            Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
            if (!Files.isRegularFile(path, new LinkOption[0])) {
                return properties;
            }
            try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
                properties.load(bufferedReader);
            }
            catch (IOException iOException) {
                System.err.println("[PlainCraft Chunky AutoGen] Failed to read background mode settings: " + iOException.getMessage());
            }
            return properties;
        }

        private static boolean readBoolean(Properties properties, String string, boolean bl) {
            String string2 = properties.getProperty(string);
            return string2 == null ? bl : Boolean.parseBoolean(string2.trim());
        }

        private static int readInt(Properties properties, String string, int n, int n2, int n3) {
            String string2 = properties.getProperty(string);
            if (string2 == null) {
                return n;
            }
            try {
                return Math.max(n2, Math.min(n3, Integer.parseInt(string2.trim())));
            }
            catch (NumberFormatException numberFormatException) {
                return n;
            }
        }
    }
}

