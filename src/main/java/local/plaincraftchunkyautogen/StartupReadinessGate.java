/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;

public final class StartupReadinessGate {
    private static final Settings SETTINGS = Settings.load();
    private static boolean countdownActive;
    private static boolean readinessActive;
    private static boolean releaseGranted;
    private static long countdownStartedNanos;
    private static long lastCheckNanos;
    private static long lastLogNanos;
    private static int healthyChecks;

    private StartupReadinessGate() {
    }

    public static synchronized boolean shouldDelay(boolean bl, boolean bl2) {
        return StartupReadinessGate.shouldDelayAt(bl, bl2, System.nanoTime(), null);
    }

    static synchronized boolean shouldDelayAt(boolean bl, boolean bl2, long l, ReadinessSnapshot readinessSnapshot) {
        long l2;
        if (!bl) {
            StartupReadinessGate.reset();
            return false;
        }
        if (!bl2) {
            if (countdownActive || readinessActive || releaseGranted) {
                System.out.println("[PlainCraft Chunky AutoGen] Startup wall-clock timer reset: no players online.");
            }
            StartupReadinessGate.reset();
            return true;
        }
        if (releaseGranted) {
            return false;
        }
        if (!countdownActive) {
            countdownActive = true;
            countdownStartedNanos = l;
            lastLogNanos = l;
            System.out.println("[PlainCraft Chunky AutoGen] First player joined; waiting " + StartupReadinessGate.SETTINGS.minimumDelayNanos / 1000000000L + "s of real time before startup readiness checks. Server TPS does not affect this timer.");
        }
        if ((l2 = Math.max(0L, l - countdownStartedNanos)) < StartupReadinessGate.SETTINGS.minimumDelayNanos) {
            if (l - lastLogNanos >= StartupReadinessGate.SETTINGS.countdownLogIntervalNanos) {
                lastLogNanos = l;
                double d = (double)(StartupReadinessGate.SETTINGS.minimumDelayNanos - l2) / 1.0E9;
                System.out.println(String.format(Locale.ROOT, "[PlainCraft Chunky AutoGen] Startup wall-clock waiting: %.1fs remaining.", d));
            }
            return true;
        }
        long l3 = l2 - StartupReadinessGate.SETTINGS.minimumDelayNanos;
        if (!readinessActive) {
            readinessActive = true;
            lastCheckNanos = 0L;
            lastLogNanos = 0L;
            healthyChecks = 0;
            if (!StartupReadinessGate.SETTINGS.enabled) {
                System.out.println("[PlainCraft Chunky AutoGen] Startup wall-clock delay elapsed; readiness checks are disabled, starting Chunky now.");
                releaseGranted = true;
                return false;
            }
            System.out.println("[PlainCraft Chunky AutoGen] Startup wall-clock delay elapsed; waiting for " + StartupReadinessGate.SETTINGS.requiredHealthyChecks + " stable checks (no timeout release: Chunky waits for real readiness).");
        }
        // Task 10: no wall-clock timeout release. The gate now waits for the
        // real health checks to pass; Chunky cannot begin while the server is
        // still unhealthy, no matter how long that takes. The RoadWeaver
        // region queue in ChunkyRoadAwareCoordinator remains the second,
        // planning-level gate before any chunk is generated.
        if (lastCheckNanos != 0L && l - lastCheckNanos < StartupReadinessGate.SETTINGS.checkIntervalNanos) {
            return true;
        }
        lastCheckNanos = l;
        ReadinessSnapshot readinessSnapshot2 = readinessSnapshot == null ? StartupReadinessGate.captureSnapshot() : readinessSnapshot;
        boolean bl3 = (readinessSnapshot2.tickMillis == 0.0 || readinessSnapshot2.tickMillis <= StartupReadinessGate.SETTINGS.maximumTickMillis) && readinessSnapshot2.heapRatio <= StartupReadinessGate.SETTINGS.maximumHeapRatio && readinessSnapshot2.ingestPressure <= StartupReadinessGate.SETTINGS.maximumVoxyPressure && readinessSnapshot2.savePressure <= StartupReadinessGate.SETTINGS.maximumVoxyPressure;
        int n = healthyChecks = bl3 ? healthyChecks + 1 : 0;
        if (healthyChecks >= StartupReadinessGate.SETTINGS.requiredHealthyChecks) {
            System.out.println(String.format(Locale.ROOT, "[PlainCraft Chunky AutoGen] Startup readiness gate passed after %.1fs extra: tick=%.1fms, heap=%.0f%%, ingest=%.2f, save=%.2f.", (double)l3 / 1.0E9, readinessSnapshot2.tickMillis, readinessSnapshot2.heapRatio * 100.0, readinessSnapshot2.ingestPressure, readinessSnapshot2.savePressure));
            releaseGranted = true;
            return false;
        }
        if (lastLogNanos == 0L || l - lastLogNanos >= StartupReadinessGate.SETTINGS.logIntervalNanos) {
            lastLogNanos = l;
            System.out.println(String.format(Locale.ROOT, "[PlainCraft Chunky AutoGen] Startup readiness waiting: stable=%d/%d, tick=%.1fms, heap=%.0f%%, ingest=%.2f, save=%.2f.", healthyChecks, StartupReadinessGate.SETTINGS.requiredHealthyChecks, readinessSnapshot2.tickMillis, readinessSnapshot2.heapRatio * 100.0, readinessSnapshot2.ingestPressure, readinessSnapshot2.savePressure));
        }
        return true;
    }

    static synchronized void resetForTests() {
        StartupReadinessGate.reset();
    }

    private static ReadinessSnapshot captureSnapshot() {
        VoxyChunkyBackpressure.currentBacklog();
        VoxySaveBackpressure.refreshPressure();
        return new ReadinessSnapshot(AdaptiveChunkController.startupTickMillis(), AdaptiveChunkController.startupHeapRatio(), VoxyChunkyBackpressure.pressureRatio(), VoxySaveBackpressure.pressureRatio());
    }

    private static void reset() {
        countdownActive = false;
        readinessActive = false;
        releaseGranted = false;
        countdownStartedNanos = 0L;
        lastCheckNanos = 0L;
        lastLogNanos = 0L;
        healthyChecks = 0;
    }

    private static String formatSeconds(long l) {
        return String.format(Locale.ROOT, "%.1f", (double)l / 1.0E9);
    }

    record ReadinessSnapshot(double tickMillis, double heapRatio, double ingestPressure, double savePressure) {
    }

    private record Settings(boolean enabled, long minimumDelayNanos, long countdownLogIntervalNanos, long checkIntervalNanos, long logIntervalNanos, long maxExtraNanos, int requiredHealthyChecks, double maximumTickMillis, double maximumHeapRatio, double maximumVoxyPressure) {
        private static Settings load() {
            Properties properties = new Properties();
            Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
            if (Files.isRegularFile(path, new LinkOption[0])) {
                try (BufferedReader bufferedReader = Files.newBufferedReader(path);){
                    properties.load(bufferedReader);
                }
                catch (IOException iOException) {
                    System.err.println("[PlainCraft Chunky AutoGen] Failed to read startup readiness settings: " + iOException.getMessage());
                }
            }
            return new Settings(Settings.readBoolean(properties, "startupReadinessEnabled", true), (long)Settings.readInt(properties, "startupDelaySeconds", 60, 1, 3600) * 1000000000L, (long)Settings.readInt(properties, "startupWallClockLogSeconds", 15, 5, 60) * 1000000000L, (long)Settings.readInt(properties, "startupReadinessCheckMillis", 1000, 250, 5000) * 1000000L, (long)Settings.readInt(properties, "startupReadinessLogSeconds", 5, 1, 30) * 1000000000L, (long)Settings.readInt(properties, "startupReadinessMaxExtraSeconds", 30, 5, 120) * 1000000000L, Settings.readInt(properties, "startupReadinessStableChecks", 3, 1, 10), Settings.readDouble(properties, "startupReadinessMaxTickMillis", 30.0, 10.0, 50.0), Settings.readDouble(properties, "startupReadinessMaxHeapPercent", 75.0, 40.0, 95.0) / 100.0, Settings.readDouble(properties, "startupReadinessMaxVoxyPressurePercent", 5.0, 0.0, 50.0) / 100.0);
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
    }
}

