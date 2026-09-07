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
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.IntSupplier;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;

public final class VoxyChunkyBackpressure {
    private static final long BACKLOG_SAMPLE_INTERVAL_NANOS = 50000000L;
    private static final long BACKLOG_TREND_MAX_AGE_NANOS = 250000000L;
    private static final double PREDICTED_PRESSURE_CAP = 1.25;
    private static final StackWalker STACK_WALKER = StackWalker.getInstance();
    private static volatile Settings SETTINGS = Settings.load();
    private static final Semaphore CHUNKY_INGEST_ADMISSION = new Semaphore(VoxyChunkyBackpressure.SETTINGS.ingestParallelism, true);
    private static final ThreadLocal<Boolean> CHUNKY_INGEST_ADMITTED = new ThreadLocal();
    private static final ThreadLocal<Integer> CHUNKY_SECTION_RESERVATION = new ThreadLocal();
    private static final AtomicInteger RESERVED_SECTIONS = new AtomicInteger();
    private static volatile IntSupplier backlogSupplier;
    private static volatile int currentBacklog;
    private static volatile int previousBacklog;
    private static volatile long previousBacklogNanos;
    private static volatile double backlogSlopePerSecond;
    private static volatile long lastLogNanos;

    private VoxyChunkyBackpressure() {
    }

    static synchronized void reloadSettings() {
        SETTINGS = Settings.load();
        currentBacklog = 0;
        previousBacklog = 0;
        previousBacklogNanos = 0L;
        backlogSlopePerSecond = 0.0;
    }

    public static int clampWorkingCount(int n) {
        return Math.max(1, Math.min(n, VoxyChunkyBackpressure.SETTINGS.chunkyHardMaxWorkingCount));
    }

    public static int limitWorkingCount(int n, int n2) {
        return VoxyChunkyBackpressure.scaleLimit(n, n2, currentBacklog);
    }

    public static int limitOpenClTasks(int n, int n2) {
        return VoxyChunkyBackpressure.scaleLimit(n, n2, currentBacklog);
    }

    public static double pressureRatio() {
        return VoxyChunkyBackpressure.actualPressureRatio();
    }

    public static double actualPressureRatio() {
        return VoxyChunkyBackpressure.pressureRatioForTest(currentBacklog, VoxyChunkyBackpressure.SETTINGS.highWatermarkSections);
    }

    public static double predictedPressureRatio() {
        int n = VoxyChunkyBackpressure.cappedPredictedBacklogForTest(currentBacklog, VoxyChunkyBackpressure.predictedBacklog(), VoxyChunkyBackpressure.SETTINGS.highWatermarkSections);
        return VoxyChunkyBackpressure.pressureRatioForTest(n, VoxyChunkyBackpressure.SETTINGS.highWatermarkSections);
    }

    public static int currentBacklog() {
        IntSupplier intSupplier = backlogSupplier;
        return intSupplier == null ? currentBacklog : VoxyChunkyBackpressure.readBacklog(intSupplier);
    }

    public static int highWatermarkSections() {
        return VoxyChunkyBackpressure.SETTINGS.highWatermarkSections;
    }

    public static int resumeWatermarkSections() {
        return VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections;
    }

    public static double backlogSlopePerSecond() {
        return backlogSlopePerSecond;
    }

    public static int predictedBacklogSections() {
        return VoxyChunkyBackpressure.predictedBacklog();
    }

    public static void awaitInitialDrain() {
        if (!VoxyChunkyBackpressure.SETTINGS.enabled) {
            return;
        }
        IntSupplier intSupplier = backlogSupplier;
        if (intSupplier == null) {
            return;
        }
        int n = VoxyChunkyBackpressure.readBacklog(intSupplier);
        if (n <= VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections) {
            return;
        }
        long l = System.nanoTime();
        System.out.println("[PlainCraft Chunky AutoGen] Draining initial Voxy ingest backlog " + n + " -> " + VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections + " before starting Chunky timing.");
        while (n > VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections) {
            if (Thread.interrupted()) {
                Thread.currentThread().interrupt();
                return;
            }
            if (System.nanoTime() - l >= VoxyChunkyBackpressure.SETTINGS.finalDrainMaxWaitNanos) {
                System.out.println("[PlainCraft Chunky AutoGen] Initial Voxy ingest drain timed out at " + n + ".");
                return;
            }
            LockSupport.parkNanos(VoxyChunkyBackpressure.SETTINGS.pollNanos);
            n = VoxyChunkyBackpressure.readBacklog(intSupplier);
        }
    }

    public static void beforeChunkyIngest(IntSupplier intSupplier) {
        if (!VoxyChunkyBackpressure.SETTINGS.enabled || !VoxyChunkyBackpressure.isChunkyIngestCall()) {
            return;
        }
        backlogSupplier = intSupplier;
        long l = System.nanoTime();
        while (!CHUNKY_INGEST_ADMISSION.tryAcquire()) {
            if (Thread.interrupted()) {
                Thread.currentThread().interrupt();
                return;
            }
            if (System.nanoTime() - l >= VoxyChunkyBackpressure.SETTINGS.maxWaitNanos) {
                VoxyChunkyBackpressure.logThrottled("Timed out waiting for exclusive Voxy ingest admission; continuing without admission lock.");
                return;
            }
            LockSupport.parkNanos(VoxyChunkyBackpressure.SETTINGS.pollNanos);
        }
        CHUNKY_INGEST_ADMITTED.set(Boolean.TRUE);
        int n = VoxyChunkyBackpressure.readBacklog(intSupplier);
        int n2 = VoxyChunkyBackpressure.SETTINGS.estimatedSectionsPerChunk;
        while (n + RESERVED_SECTIONS.get() + n2 > VoxyChunkyBackpressure.SETTINGS.sectionCreditLimit) {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            if (System.nanoTime() - l >= VoxyChunkyBackpressure.SETTINGS.maxWaitNanos) {
                VoxyChunkyBackpressure.logThrottled("Section credit wait timed out with backlog=" + n + ", reserved=" + RESERVED_SECTIONS.get() + ".");
                break;
            }
            LockSupport.parkNanos(VoxyChunkyBackpressure.SETTINGS.pollNanos);
            n = VoxyChunkyBackpressure.readBacklog(intSupplier);
        }
        RESERVED_SECTIONS.addAndGet(n2);
        CHUNKY_SECTION_RESERVATION.set(n2);
        if (n < VoxyChunkyBackpressure.SETTINGS.highWatermarkSections) {
            return;
        }
        VoxyChunkyBackpressure.logThrottled("Voxy ingest backlog reached " + n + " sections; pausing Chunky until it drains below " + VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections + ".");
        while (n > VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections) {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            long l2 = System.nanoTime() - l;
            if (l2 >= VoxyChunkyBackpressure.SETTINGS.maxWaitNanos) {
                VoxyChunkyBackpressure.logThrottled("Voxy ingest backpressure timed out after " + VoxyChunkyBackpressure.SETTINGS.maxWaitSeconds + " seconds with " + n + " sections queued.");
                return;
            }
            LockSupport.parkNanos(VoxyChunkyBackpressure.SETTINGS.pollNanos);
            n = VoxyChunkyBackpressure.readBacklog(intSupplier);
        }
    }

    public static void afterChunkyIngest() {
        Integer n = CHUNKY_SECTION_RESERVATION.get();
        if (n != null) {
            CHUNKY_SECTION_RESERVATION.remove();
            RESERVED_SECTIONS.addAndGet(-n.intValue());
        }
        if (Boolean.TRUE.equals(CHUNKY_INGEST_ADMITTED.get())) {
            CHUNKY_INGEST_ADMITTED.remove();
            CHUNKY_INGEST_ADMISSION.release();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void awaitFinalDrain() {
        if (!VoxyChunkyBackpressure.SETTINGS.enabled || !VoxyChunkyBackpressure.SETTINGS.finalDrainEnabled) {
            return;
        }
        IntSupplier intSupplier = backlogSupplier;
        if (intSupplier == null) {
            return;
        }
        int n = VoxyChunkyBackpressure.readBacklog(intSupplier);
        if (n <= VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections) {
            return;
        }
        long l = System.nanoTime();
        VoxyIngestBatchScheduler.setFinalDrainActive(true);
        try {
            VoxyIngestBatchScheduler.requestEmergencyDrain();
            VoxyChunkyBackpressure.logThrottled("Waiting for final Voxy ingest drain from " + n + " to " + VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections + " sections.");
            while (n > VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections) {
                if (Thread.interrupted()) {
                    Thread.currentThread().interrupt();
                    return;
                }
                if (System.nanoTime() - l >= VoxyChunkyBackpressure.SETTINGS.finalDrainMaxWaitNanos) {
                    VoxyChunkyBackpressure.logThrottled("Final Voxy ingest drain timed out with " + n + " sections queued.");
                    return;
                }
                LockSupport.parkNanos(VoxyChunkyBackpressure.SETTINGS.pollNanos);
                n = VoxyChunkyBackpressure.readBacklog(intSupplier);
            }
        }
        finally {
            VoxyIngestBatchScheduler.setFinalDrainActive(false);
        }
    }

    public static boolean isChunkyIngestCall() {
        return STACK_WALKER.walk(stream -> stream.limit(24L).anyMatch(stackFrame -> stackFrame.getClassName().equals("org.popcraft.chunky.platform.FabricWorld")));
    }

    private static int readBacklog(IntSupplier intSupplier) {
        try {
            int n = Math.max(0, intSupplier.getAsInt());
            VoxyChunkyBackpressure.recordBacklog(n);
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
        if (!VoxyChunkyBackpressure.SETTINGS.enabled || n3 <= VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections) {
            return n;
        }
        if (n3 >= VoxyChunkyBackpressure.SETTINGS.highWatermarkSections) {
            return n2;
        }
        int n4 = VoxyChunkyBackpressure.SETTINGS.highWatermarkSections - VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections;
        int n5 = VoxyChunkyBackpressure.SETTINGS.highWatermarkSections - n3;
        int n6 = n2 + (n - n2) * n5 / Math.max(1, n4);
        return Math.max(n2, Math.min(n, n6));
    }

    private static synchronized void recordBacklog(int n) {
        long l = System.nanoTime();
        BacklogTrend backlogTrend = VoxyChunkyBackpressure.updateBacklogTrendForTest(previousBacklog, previousBacklogNanos, backlogSlopePerSecond, n, l, VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections);
        previousBacklog = backlogTrend.backlog;
        previousBacklogNanos = backlogTrend.sampleNanos;
        backlogSlopePerSecond = backlogTrend.slopePerSecond;
    }

    private static int predictedBacklog() {
        long l = previousBacklogNanos == 0L ? Long.MAX_VALUE : Math.max(0L, System.nanoTime() - previousBacklogNanos);
        return VoxyChunkyBackpressure.predictedBacklogForTest(currentBacklog, backlogSlopePerSecond, VoxyChunkyBackpressure.SETTINGS.resumeWatermarkSections, VoxyChunkyBackpressure.SETTINGS.trendLookaheadNanos, l);
    }

    static BacklogTrend updateBacklogTrendForTest(int n, long l, double d, int n2, long l2, int n3) {
        double d2;
        long l3;
        if (l == 0L || l2 <= l) {
            return new BacklogTrend(n2, l2, n2 <= n3 ? 0.0 : d);
        }
        if (n2 <= n3 && n2 <= n) {
            d = 0.0;
        }
        if ((l3 = l2 - l) < 50000000L) {
            return new BacklogTrend(n, l, d);
        }
        double d3 = (double)l3 / 1.0E9;
        double d4 = (double)(n2 - n) / d3;
        double d5 = d2 = d == 0.0 ? d4 : d + 0.25 * (d4 - d);
        if (n2 <= n3 && d4 <= 0.0) {
            d2 = 0.0;
        }
        return new BacklogTrend(n2, l2, d2);
    }

    static int predictedBacklogForTest(int n, double d, int n2, long l, long l2) {
        int n3 = Math.max(0, n);
        if (n3 <= n2 || d <= 0.0 || l2 > 250000000L) {
            return n3;
        }
        double d2 = d * (double)Math.max(0L, l) / 1.0E9;
        long l3 = (long)n3 + (long)Math.ceil(d2);
        return (int)Math.min(Integer.MAX_VALUE, Math.max((long)n3, l3));
    }

    static int cappedPredictedBacklogForTest(int n, int n2, int n3) {
        int n4 = Math.max(0, n);
        int n5 = Math.max(1, n3);
        long l = Math.max((long)n4, (long)Math.ceil((double)n5 * 1.25));
        return (int)Math.min(Integer.MAX_VALUE, Math.max((long)n4, Math.min((long)Math.max(0, n2), l)));
    }

    static double pressureRatioForTest(int n, int n2) {
        return Math.max(0.0, (double)Math.max(0, n) / (double)Math.max(1, n2));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void logThrottled(String string) {
        long l = System.nanoTime();
        if (l - lastLogNanos < VoxyChunkyBackpressure.SETTINGS.logIntervalNanos) {
            return;
        }
        Class<VoxyChunkyBackpressure> clazz = VoxyChunkyBackpressure.class;
        synchronized (VoxyChunkyBackpressure.class) {
            if (l - lastLogNanos < VoxyChunkyBackpressure.SETTINGS.logIntervalNanos) {
                // ** MonitorExit[var3_2] (shouldn't be in output)
                return;
            }
            lastLogNanos = l;
            System.out.println("[PlainCraft Chunky AutoGen] " + string);
            // ** MonitorExit[var3_2] (shouldn't be in output)
            return;
        }
    }

    private record Settings(boolean enabled, int highWatermarkSections, int resumeWatermarkSections, long pollNanos, int maxWaitSeconds, long maxWaitNanos, long logIntervalNanos, int chunkyHardMaxWorkingCount, int ingestParallelism, int sectionCreditLimit, int estimatedSectionsPerChunk, long trendLookaheadNanos, boolean finalDrainEnabled, long finalDrainMaxWaitNanos) {
        private static Settings load() {
            Properties properties = new Properties();
            Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
            if (Files.isRegularFile(path, new LinkOption[0])) {
                try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
                    properties.load(bufferedReader);
                }
                catch (IOException iOException) {
                    System.err.println("[PlainCraft Chunky AutoGen] Failed to read streaming settings: " + iOException.getMessage());
                }
            }
            boolean bl = Settings.readBoolean(properties, "voxyBackpressureEnabled", true);
            int n = Settings.readInt(properties, "voxyBackpressureHighSections", 768, 128, 8192);
            int n2 = Settings.readInt(properties, "voxyBackpressureResumeSections", 384, 64, n);
            int n3 = Settings.readInt(properties, "voxyBackpressurePollMicros", 500, 100, 10000);
            int n4 = Settings.readInt(properties, "voxyBackpressureMaxWaitSeconds", 30, 5, 300);
            int n5 = Settings.readInt(properties, "voxyBackpressureLogSeconds", 5, 1, 60);
            int n6 = Settings.readInt(properties, "chunkyHardMaxWorkingCount", 28, 4, 64);
            int n7 = Settings.readInt(properties, "voxyFinalDrainMaxWaitSeconds", 90, 5, 600);
            return new Settings(bl, n, n2, (long)n3 * 1000L, n4, (long)n4 * 1000000000L, (long)n5 * 1000000000L, n6, Settings.ingestParallelism(properties), Settings.readInt(properties, "voxySectionCreditLimit", n, 128, 8192), Settings.readInt(properties, "voxyEstimatedSectionsPerChunk", 136, 16, 512), (long)Settings.readInt(properties, "voxyBacklogTrendLookaheadMillis", 2000, 0, 10000) * 1000000L, Settings.readBoolean(properties, "voxyFinalDrainEnabled", true), (long)n7 * 1000000000L);
        }

        private static int ingestParallelism(Properties properties) {
            String string = properties.getProperty("voxyIngestParallelism");
            if (string != null) {
                try {
                    int n = Integer.parseInt(string.trim());
                    if (n >= 1 && n <= 8) {
                        return n;
                    }
                }
                catch (NumberFormatException numberFormatException) {
                    // 显式值非法时回落到自动推导
                }
            }
            int n2 = Math.max(1, Runtime.getRuntime().availableProcessors());
            if (n2 <= 4) {
                return 2;
            }
            if (n2 <= 8) {
                return 3;
            }
            if (n2 <= 16) {
                return 4;
            }
            if (n2 <= 32) {
                return 6;
            }
            return 8;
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

    record BacklogTrend(int backlog, long sampleNanos, double slopePerSecond) {
    }
}

