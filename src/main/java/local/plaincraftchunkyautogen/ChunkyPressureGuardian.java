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
import java.nio.file.attribute.FileTime;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.locks.LockSupport;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.SystemPressureMonitor;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;

public final class ChunkyPressureGuardian {
    private static final Path EXTERNAL_STATE = Path.of("config", "plaincraft-chunky-external-guard.properties");
    private static volatile Limits limits = Limits.defaults();
    private static volatile int publishedCap = ChunkyPressureGuardian.limits.maximumWorkingCount;
    /** 诊断用：上次打印"为什么压住 cap 不往上爬"的时间。 */
    private static volatile long lastHoldLogNanos = Long.MIN_VALUE;
    private static volatile boolean running;
    private static volatile Thread worker;
    private static volatile long lastRecoveryNanos;
    private static volatile long suspensionRecoveryStartedNanos;
    private static volatile boolean admissionsSuspended;
    private static volatile ExternalState externalState;
    private static volatile FileTime externalStateTimestamp;

    private ChunkyPressureGuardian() {
    }

    static synchronized void configure(boolean bl, int n, int n2, double d, double d2, double d3, double d4) {
        Properties properties = ChunkyPressureGuardian.loadProperties();
        int n3 = Math.max(1, n);
        int n4 = Math.max(n3, n2);
        limits = new Limits(bl && ChunkyPressureGuardian.readBoolean(properties, "pressureGuardianEnabled", true), n3, n4, d, d2, d3, d4, ChunkyPressureGuardian.readMillis(properties, "pressureGuardianIntervalMillis", 1000L, 500L, 5000L), ChunkyPressureGuardian.readMillis(properties, "pressureGuardianRecoveryMillis", 2000L, 500L, 30000L), ChunkyPressureGuardian.readDouble(properties, "pressureGuardianModerateVoxyLatencyMillis", 100.0, 10.0, 10000.0), ChunkyPressureGuardian.readDouble(properties, "pressureGuardianCriticalVoxyLatencyMillis", 250.0, 25.0, 30000.0));
        publishedCap = ChunkyPressureGuardian.clamp(publishedCap, n3, n4);
        admissionsSuspended = false;
        suspensionRecoveryStartedNanos = 0L;
    }

    static synchronized void start() {
        Limits limits = ChunkyPressureGuardian.limits;
        publishedCap = limits.maximumWorkingCount;
        lastRecoveryNanos = 0L;
        admissionsSuspended = false;
        suspensionRecoveryStartedNanos = 0L;
        if (!limits.enabled || running) {
            return;
        }
        running = true;
        Thread thread = new Thread(ChunkyPressureGuardian::run, "PlainCraft Chunky pressure guardian");
        thread.setDaemon(true);
        thread.setPriority(Math.min(10, 6));
        worker = thread;
        thread.start();
        System.out.println("[PlainCraft Chunky AutoGen] Pressure guardian started: interval=" + limits.intervalMillis + "ms, recovery=" + limits.recoveryMillis + "ms, cap=" + limits.maximumWorkingCount + ".");
    }

    static synchronized void stop() {
        running = false;
        publishedCap = ChunkyPressureGuardian.limits.maximumWorkingCount;
        admissionsSuspended = false;
        suspensionRecoveryStartedNanos = 0L;
        Thread thread = worker;
        worker = null;
        if (thread != null) {
            LockSupport.unpark(thread);
        }
    }

    static int limit(int n) {
        Limits limits = ChunkyPressureGuardian.limits;
        return ChunkyPressureGuardian.clamp(Math.min(n, publishedCap), limits.minimumWorkingCount, limits.maximumWorkingCount);
    }

    static int cap() {
        return publishedCap;
    }

    static boolean shouldSuspendAdmissions() {
        return admissionsSuspended;
    }

    private static void run() {
        try {
            while (running) {
                ChunkyPressureGuardian.sample();
                LockSupport.parkNanos(ChunkyPressureGuardian.limits.intervalMillis * 1000000L);
                if (!Thread.interrupted()) continue;
                break;
            }
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Pressure guardian stopped after an unexpected error; admission-path QoS remains active: " + String.valueOf(throwable) + ".");
        }
        finally {
            running = false;
            worker = null;
        }
    }

    private static void sample() {
        int n;
        Limits limits = ChunkyPressureGuardian.limits;
        if (!limits.enabled) {
            return;
        }
        ExternalState externalState = ChunkyPressureGuardian.readExternalState();
        double d = AdaptiveChunkController.serverTickMillisForGuardian();
        double d2 = ChunkyPressureGuardian.heapRatio();
        double d3 = VoxyChunkyBackpressure.pressureRatio();
        double d4 = VoxySaveBackpressure.pressureRatio();
        double d5 = Math.max(d3, d4);
        double d6 = SystemPressureMonitor.voxyIngestLatencyMillis();
        double d7 = SystemPressureMonitor.voxySaveLatencyMillis();
        double d8 = Math.max(d6, d7);
        double d9 = SystemPressureMonitor.cpuLoad();
        boolean bl = externalState.level == Level.CRITICAL || d >= limits.criticalTickMillis || d2 >= limits.criticalHeapRatio || d5 >= 1.0 || d8 >= limits.criticalVoxyLatencyMillis || d9 >= 0.985 && (d >= limits.targetTickMillis || d5 >= 0.6);
        boolean bl2 = bl || externalState.level == Level.PRESSURED || d >= limits.targetTickMillis || d2 >= limits.targetHeapRatio || d5 >= 0.75 || d8 >= limits.moderateVoxyLatencyMillis;
        boolean bl3 = admissionsSuspended;
        long l = System.nanoTime();
        if (externalState.level == Level.CRITICAL || d2 >= limits.criticalHeapRatio) {
            admissionsSuspended = true;
            suspensionRecoveryStartedNanos = 0L;
        } else if (bl3) {
            int n2 = n = externalState.level == Level.HEALTHY && d2 <= limits.targetHeapRatio && d < limits.criticalTickMillis ? 1 : 0;
            if (n == 0) {
                suspensionRecoveryStartedNanos = 0L;
            } else if (suspensionRecoveryStartedNanos == 0L) {
                suspensionRecoveryStartedNanos = l;
            } else if (l - suspensionRecoveryStartedNanos >= limits.recoveryMillis * 1000000L) {
                admissionsSuspended = false;
                suspensionRecoveryStartedNanos = 0L;
            }
        }
        if (admissionsSuspended != bl3) {
            System.err.printf(Locale.ROOT, "[PlainCraft Chunky AutoGen] Chunky admission heap circuit breaker %s: heap=%.0f%%, tick=%.1fms, external=%s.%n", admissionsSuspended ? "engaged" : "released", d2 * 100.0, d, externalState.level.name().toLowerCase(Locale.ROOT));
        }
        n = publishedCap;
        int n3 = Math.max(limits.minimumWorkingCount, AdaptiveChunkController.liveWorkingCountForGuardian());
        int n4 = n;
        String string = "healthy";
        if (bl) {
            n4 = Math.max(limits.minimumWorkingCount, Math.min(n, Math.max(limits.minimumWorkingCount, (n3 + 1) / 2)));
            lastRecoveryNanos = l;
            string = "critical";
        } else if (bl2) {
            int n5 = Math.max(limits.minimumWorkingCount, (n3 * 3 + 3) / 4);
            n4 = Math.min(n, n5);
            lastRecoveryNanos = l;
            string = "pressured";
        } else if (n < limits.maximumWorkingCount && l - lastRecoveryNanos >= limits.recoveryMillis * 1000000L) {
            n4 = Math.min(limits.maximumWorkingCount, n + 1);
            lastRecoveryNanos = l;
        }
        n4 = ChunkyPressureGuardian.clamp(n4, limits.minimumWorkingCount, limits.maximumWorkingCount);
        if (n4 == n && n < limits.maximumWorkingCount && (bl || bl2)
                && l - lastHoldLogNanos >= 10000000000L) {
            lastHoldLogNanos = l;
            System.err.printf(Locale.ROOT, "[PlainCraft Chunky AutoGen] Pressure guardian holding cap=%d/max=%d state=%s tick=%.1fms(target=%.0f) heap=%.0f%%(target=%.0f%%) voxyIngest=%.1fms(mod=%.0f) voxySave=%.1fms(mod=%.0f) voxyPressure=%.2f cpu=%.0f%% external=%s.%n",
                    n, limits.maximumWorkingCount, string,
                    d, limits.targetTickMillis,
                    d2 * 100.0, limits.targetHeapRatio * 100.0,
                    d6, limits.moderateVoxyLatencyMillis,
                    d7, limits.moderateVoxyLatencyMillis,
                    d5, d9 * 100.0, externalState.level.name().toLowerCase(Locale.ROOT));
        }
        if (n4 != n) {
            publishedCap = n4;
            System.err.printf(Locale.ROOT, "[PlainCraft Chunky AutoGen] Pressure guardian cap %d->%d, state=%s, tick=%.1fms, heap=%.0f%%, ingest=%.2f/%.1fms, save=%.2f/%.1fms, cpu=%.0f%%, external=%s.%n", n, n4, string, d, d2 * 100.0, d3, d6, d4, d7, d9 * 100.0, externalState.level.name().toLowerCase(Locale.ROOT));
        }
    }

    private static ExternalState readExternalState() {
        try {
            if (!Files.isRegularFile(EXTERNAL_STATE, new LinkOption[0])) {
                externalState = ExternalState.healthy();
                externalStateTimestamp = FileTime.fromMillis(-1L);
                return externalState;
            }
            FileTime fileTime = Files.getLastModifiedTime(EXTERNAL_STATE, new LinkOption[0]);
            if (!fileTime.equals(externalStateTimestamp)) {
                Properties properties = new Properties();
                try (BufferedReader bufferedReader = Files.newBufferedReader(EXTERNAL_STATE, StandardCharsets.UTF_8);){
                    properties.load(bufferedReader);
                }
                externalState = ExternalState.from(properties);
                externalStateTimestamp = fileTime;
            }
            return externalState.isFresh() ? externalState : ExternalState.healthy();
        }
        catch (IOException | RuntimeException exception) {
            return ExternalState.healthy();
        }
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
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read pressure guardian settings: " + iOException.getMessage());
        }
        return properties;
    }

    private static boolean readBoolean(Properties properties, String string, boolean bl) {
        String string2 = properties.getProperty(string);
        return string2 == null ? bl : Boolean.parseBoolean(string2.trim());
    }

    private static long readMillis(Properties properties, String string, long l, long l2, long l3) {
        String string2 = properties.getProperty(string);
        if (string2 == null) {
            return l;
        }
        try {
            return ChunkyPressureGuardian.clamp(Long.parseLong(string2.trim()), l2, l3);
        }
        catch (NumberFormatException numberFormatException) {
            return l;
        }
    }

    private static double readDouble(Properties properties, String string, double d, double d2, double d3) {
        String string2 = properties.getProperty(string);
        if (string2 == null) {
            return d;
        }
        try {
            return Math.max(d2, Math.min(d3, Double.parseDouble(string2.trim())));
        }
        catch (NumberFormatException numberFormatException) {
            return d;
        }
    }

    private static double heapRatio() {
        Runtime runtime = Runtime.getRuntime();
        long l = runtime.maxMemory();
        long l2 = runtime.totalMemory() - runtime.freeMemory();
        return l > 0L ? (double)l2 / (double)l : 0.0;
    }

    private static int clamp(int n, int n2, int n3) {
        return Math.max(n2, Math.min(n3, n));
    }

    private static long clamp(long l, long l2, long l3) {
        return Math.max(l2, Math.min(l3, l));
    }

    static {
        externalState = ExternalState.healthy();
        externalStateTimestamp = FileTime.fromMillis(-1L);
    }

    private record Limits(boolean enabled, int minimumWorkingCount, int maximumWorkingCount, double targetTickMillis, double criticalTickMillis, double targetHeapRatio, double criticalHeapRatio, long intervalMillis, long recoveryMillis, double moderateVoxyLatencyMillis, double criticalVoxyLatencyMillis) {
        private static Limits defaults() {
            return new Limits(true, 4, 28, 40.0, 50.0, 0.8, 0.9, 1000L, 2000L, 100.0, 250.0);
        }
    }

    private record ExternalState(Level level, long observedAtMillis) {
        private static ExternalState healthy() {
            return new ExternalState(Level.HEALTHY, System.currentTimeMillis());
        }

        private static ExternalState from(Properties properties) {
            Level level;
            String string = properties.getProperty("state", "healthy").trim().toUpperCase(Locale.ROOT);
            try {
                level = Level.valueOf(string);
            }
            catch (IllegalArgumentException illegalArgumentException) {
                level = Level.HEALTHY;
            }
            long l = System.currentTimeMillis();
            try {
                l = Long.parseLong(properties.getProperty("observedAtUnixMillis", "").trim());
            }
            catch (NumberFormatException numberFormatException) {
                // empty catch block
            }
            return new ExternalState(level, l);
        }

        private boolean isFresh() {
            return System.currentTimeMillis() - this.observedAtMillis <= 5000L;
        }
    }

    private static enum Level {
        HEALTHY,
        PRESSURED,
        CRITICAL;

    }
}

