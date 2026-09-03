/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.locks.LockSupport;
import java.util.function.IntSupplier;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;

public final class VoxySaveBackpressure {
    private static final long BACKLOG_SAMPLE_INTERVAL_NANOS = 50000000L;
    private static final long BACKLOG_TREND_MAX_AGE_NANOS = 250000000L;
    private static volatile Settings SETTINGS = Settings.load();
    private static volatile IntSupplier backlogSupplier;
    private static volatile int currentBacklog;
    private static volatile int previousBacklog;
    private static volatile long previousBacklogNanos;
    private static volatile double backlogSlopePerSecond;
    private static volatile long lastLogNanos;

    private VoxySaveBackpressure() {
    }

    static synchronized void reloadSettings() {
        SETTINGS = Settings.load();
        currentBacklog = 0;
        previousBacklog = 0;
        previousBacklogNanos = 0L;
        backlogSlopePerSecond = 0.0;
    }

    public static void register(IntSupplier intSupplier) {
        if (intSupplier != null) {
            backlogSupplier = intSupplier;
        }
    }

    public static int limitWorkingCount(int n, int n2) {
        return VoxySaveBackpressure.scaleLimit(n, n2, currentBacklog);
    }

    public static int limitOpenClTasks(int n, int n2) {
        return VoxySaveBackpressure.scaleLimit(n, n2, currentBacklog);
    }

    public static double pressureRatio() {
        return VoxySaveBackpressure.actualPressureRatio();
    }

    public static double actualPressureRatio() {
        return VoxyChunkyBackpressure.pressureRatioForTest(currentBacklog, VoxySaveBackpressure.SETTINGS.highWatermarkSections);
    }

    public static double predictedPressureRatio() {
        int n = VoxyChunkyBackpressure.cappedPredictedBacklogForTest(currentBacklog, VoxySaveBackpressure.predictedBacklog(), VoxySaveBackpressure.SETTINGS.highWatermarkSections);
        return VoxyChunkyBackpressure.pressureRatioForTest(n, VoxySaveBackpressure.SETTINGS.highWatermarkSections);
    }

    public static int currentBacklog() {
        IntSupplier intSupplier = backlogSupplier;
        return intSupplier == null ? currentBacklog : VoxySaveBackpressure.readBacklog(intSupplier);
    }

    public static int highWatermarkSections() {
        return VoxySaveBackpressure.SETTINGS.highWatermarkSections;
    }

    public static int resumeWatermarkSections() {
        return VoxySaveBackpressure.SETTINGS.resumeWatermarkSections;
    }

    public static int refreshPressure() {
        return VoxySaveBackpressure.currentBacklog();
    }

    public static void awaitInitialDrain() {
        if (!VoxySaveBackpressure.SETTINGS.enabled) {
            return;
        }
        IntSupplier intSupplier = backlogSupplier;
        if (intSupplier == null) {
            return;
        }
        int n = VoxySaveBackpressure.readBacklog(intSupplier);
        if (n <= VoxySaveBackpressure.SETTINGS.resumeWatermarkSections) {
            return;
        }
        long l = System.nanoTime();
        System.out.println("[PlainCraft Chunky AutoGen] Draining initial Voxy save backlog " + n + " -> " + VoxySaveBackpressure.SETTINGS.resumeWatermarkSections + " before starting Chunky timing.");
        while (n > VoxySaveBackpressure.SETTINGS.resumeWatermarkSections) {
            if (Thread.interrupted()) {
                Thread.currentThread().interrupt();
                return;
            }
            if (System.nanoTime() - l >= VoxySaveBackpressure.SETTINGS.finalDrainMaxWaitNanos) {
                System.out.println("[PlainCraft Chunky AutoGen] Initial Voxy save drain timed out at " + n + ".");
                return;
            }
            LockSupport.parkNanos(VoxySaveBackpressure.SETTINGS.pollNanos);
            n = VoxySaveBackpressure.readBacklog(intSupplier);
        }
    }

    public static void awaitCapacity() {
        int n = VoxySaveBackpressure.refreshPressure();
        if (VoxySaveBackpressure.SETTINGS.enabled && n >= VoxySaveBackpressure.SETTINGS.highWatermarkSections) {
            VoxySaveBackpressure.logThrottled("Voxy save backlog is " + n + " sections; token-bucket throttling remains active without fully pausing Chunky.");
        }
    }

    public static void awaitFinalDrain() {
        if (!VoxySaveBackpressure.SETTINGS.enabled || !VoxySaveBackpressure.SETTINGS.finalDrainEnabled) {
            return;
        }
        IntSupplier intSupplier = backlogSupplier;
        if (intSupplier == null) {
            return;
        }
        int n = VoxySaveBackpressure.readBacklog(intSupplier);
        if (n <= VoxySaveBackpressure.SETTINGS.resumeWatermarkSections) {
            return;
        }
        long l = System.nanoTime();
        VoxySaveBackpressure.logThrottled("Waiting for final Voxy save drain from " + n + " to " + VoxySaveBackpressure.SETTINGS.resumeWatermarkSections + " sections.");
        while (n > VoxySaveBackpressure.SETTINGS.resumeWatermarkSections) {
            if (Thread.interrupted()) {
                Thread.currentThread().interrupt();
                return;
            }
            if (System.nanoTime() - l >= VoxySaveBackpressure.SETTINGS.finalDrainMaxWaitNanos) {
                VoxySaveBackpressure.logThrottled("Final Voxy save drain timed out with " + n + " sections queued.");
                return;
            }
            LockSupport.parkNanos(VoxySaveBackpressure.SETTINGS.pollNanos);
            n = VoxySaveBackpressure.readBacklog(intSupplier);
        }
    }

    private static int readBacklog(IntSupplier intSupplier) {
        try {
            int n = Math.max(0, intSupplier.getAsInt());
            VoxySaveBackpressure.recordBacklog(n);
            currentBacklog = n;
            return n;
        }
        catch (Throwable throwable) {
            backlogSupplier = null;
            currentBacklog = 0;
            return 0;
        }
    }

    private static int scaleLimit(int n, int n2, int n3) {
        if (!VoxySaveBackpressure.SETTINGS.enabled || n3 <= VoxySaveBackpressure.SETTINGS.resumeWatermarkSections) {
            return n;
        }
        if (n3 >= VoxySaveBackpressure.SETTINGS.highWatermarkSections) {
            return n2;
        }
        int n4 = VoxySaveBackpressure.SETTINGS.highWatermarkSections - VoxySaveBackpressure.SETTINGS.resumeWatermarkSections;
        int n5 = VoxySaveBackpressure.SETTINGS.highWatermarkSections - n3;
        int n6 = n2 + (n - n2) * n5 / Math.max(1, n4);
        return Math.max(n2, Math.min(n, n6));
    }

    private static synchronized void recordBacklog(int n) {
        long l = System.nanoTime();
        long l2 = previousBacklogNanos;
        if (n <= VoxySaveBackpressure.SETTINGS.resumeWatermarkSections && n <= previousBacklog) {
            backlogSlopePerSecond = 0.0;
        }
        if (l2 != 0L && l > l2) {
            double d = (double)(l - l2) / 1.0E9;
            if (l - l2 >= 50000000L) {
                double d2 = (double)(n - previousBacklog) / d;
                double d3 = backlogSlopePerSecond = backlogSlopePerSecond == 0.0 ? d2 : backlogSlopePerSecond + 0.25 * (d2 - backlogSlopePerSecond);
                if (n <= VoxySaveBackpressure.SETTINGS.resumeWatermarkSections && d2 <= 0.0) {
                    backlogSlopePerSecond = 0.0;
                }
            }
        }
        previousBacklog = n;
        previousBacklogNanos = l;
    }

    private static int predictedBacklog() {
        long l = previousBacklogNanos == 0L ? Long.MAX_VALUE : Math.max(0L, System.nanoTime() - previousBacklogNanos);
        double d = Math.max(0.0, backlogSlopePerSecond);
        if (currentBacklog <= VoxySaveBackpressure.SETTINGS.resumeWatermarkSections || l > 250000000L) {
            return currentBacklog;
        }
        return currentBacklog + (int)Math.ceil(d * (double)VoxySaveBackpressure.SETTINGS.trendLookaheadNanos / 1.0E9);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void logThrottled(String string) {
        long l = System.nanoTime();
        if (l - lastLogNanos < VoxySaveBackpressure.SETTINGS.logIntervalNanos) {
            return;
        }
        Class<VoxySaveBackpressure> clazz = VoxySaveBackpressure.class;
        synchronized (VoxySaveBackpressure.class) {
            if (l - lastLogNanos < VoxySaveBackpressure.SETTINGS.logIntervalNanos) {
                // ** MonitorExit[var3_2] (shouldn't be in output)
                return;
            }
            lastLogNanos = l;
            System.out.println("[PlainCraft Chunky AutoGen] " + string);
            // ** MonitorExit[var3_2] (shouldn't be in output)
            return;
        }
    }

    private record Settings(boolean enabled, int highWatermarkSections, int resumeWatermarkSections, long pollNanos, long maxWaitNanos, long logIntervalNanos, long trendLookaheadNanos, boolean finalDrainEnabled, long finalDrainMaxWaitNanos) {
        private static Settings load() {
            Properties properties = Settings.loadProperties();
            int n = Settings.readInt(properties, "voxySaveBackpressureHighSections", 2048, 256, 5000);
            int n2 = Settings.readInt(properties, "voxySaveBackpressureResumeSections", 1024, 128, n);
            int n3 = Settings.readInt(properties, "voxySaveBackpressurePollMicros", 500, 100, 10000);
            int n4 = Settings.readInt(properties, "voxySaveBackpressureMaxWaitSeconds", 30, 5, 300);
            int n5 = Settings.readInt(properties, "voxySaveBackpressureLogSeconds", 5, 1, 60);
            int n6 = Settings.readInt(properties, "voxyFinalDrainMaxWaitSeconds", 90, 5, 600);
            return new Settings(Settings.readBoolean(properties, "voxySaveBackpressureEnabled", true), n, n2, (long)n3 * 1000L, (long)n4 * 1000000000L, (long)n5 * 1000000000L, (long)Settings.readInt(properties, "voxyBacklogTrendLookaheadMillis", 2000, 0, 10000) * 1000000L, Settings.readBoolean(properties, "voxyFinalDrainEnabled", true), (long)n6 * 1000000000L);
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
                System.err.println("[PlainCraft Chunky AutoGen] Failed to read Voxy save settings: " + iOException.getMessage());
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

