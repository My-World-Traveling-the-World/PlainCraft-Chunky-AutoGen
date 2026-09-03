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
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;
import local.plaincraftchunkyautogen.ThreeStageResourceCoordinator;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;

public final class VoxyFinalDrainCoordinator {
    private static volatile Settings settings = Settings.load();

    private VoxyFinalDrainCoordinator() {
    }

    static void reloadSettings() {
        settings = Settings.load();
    }

    public static void awaitFinalDrain() {
        Settings settings = VoxyFinalDrainCoordinator.settings;
        if (!settings.enabled) {
            return;
        }
        ThreeStageResourceCoordinator.enterFinalDrain();
        VoxyIngestBatchScheduler.setFinalDrainActive(true);
        long[] lArray = new long[]{0L};
        try {
            System.out.println("[PlainCraft Chunky AutoGen] Chunky work stopped; entering full Voxy drain with Sodium=16 and Voxy=8.");
            DrainResult drainResult = VoxyFinalDrainCoordinator.drainUntilStable(VoxyIngestBatchScheduler::outstanding, VoxyChunkyBackpressure::currentBacklog, VoxySaveBackpressure::currentBacklog, VoxyIngestBatchScheduler::requestEmergencyDrain, settings.policy(), System::nanoTime, LockSupport::parkNanos, drainSnapshot -> {
                long l = System.nanoTime();
                if (lArray[0] == 0L || l - lArray[0] >= 5000000000L) {
                    lArray[0] = l;
                    System.out.println("[PlainCraft Chunky AutoGen] Voxy final drain: outstanding=" + drainSnapshot.outstanding + ", ingest=" + drainSnapshot.ingestBacklog + ", save=" + drainSnapshot.saveBacklog + ", stableZero=" + drainSnapshot.stableZeroChecks + "/" + settings.stableChecks + ".");
                }
            });
            System.out.println("[PlainCraft Chunky AutoGen] Voxy final drain " + drainResult.reason + ": outstanding=" + drainResult.outstanding + ", ingest=" + drainResult.ingestBacklog + ", save=" + drainResult.saveBacklog + ", elapsed=" + drainResult.elapsedNanos / 1000000L + "ms.");
        }
        finally {
            VoxyIngestBatchScheduler.setFinalDrainActive(false);
        }
    }

    static DrainResult drainUntilStable(IntSupplier intSupplier, IntSupplier intSupplier2, IntSupplier intSupplier3, Runnable runnable, DrainPolicy drainPolicy, LongSupplier longSupplier, LongConsumer longConsumer, Consumer<DrainSnapshot> consumer) {
        long l;
        long l2 = l = longSupplier.getAsLong();
        int n = Integer.MAX_VALUE;
        int n2 = Integer.MAX_VALUE;
        int n3 = Integer.MAX_VALUE;
        int n4 = 0;
        while (true) {
            long l3 = longSupplier.getAsLong();
            int n5 = VoxyFinalDrainCoordinator.nonNegative(intSupplier.getAsInt());
            int n6 = VoxyFinalDrainCoordinator.nonNegative(intSupplier2.getAsInt());
            int n7 = VoxyFinalDrainCoordinator.nonNegative(intSupplier3.getAsInt());
            n4 = n5 == 0 && n6 == 0 && n7 == 0 ? ++n4 : 0;
            if (n5 < n || n6 < n2 || n7 < n3) {
                l2 = l3;
            }
            n = n5;
            n2 = n6;
            n3 = n7;
            DrainSnapshot drainSnapshot = new DrainSnapshot(n5, n6, n7, n4, l3 - l);
            consumer.accept(drainSnapshot);
            if (n4 >= drainPolicy.stableChecks) {
                return new DrainResult(true, "completed", n5, n6, n7, l3 - l);
            }
            if (Thread.currentThread().isInterrupted()) {
                return new DrainResult(false, "interrupted", n5, n6, n7, l3 - l);
            }
            if (l3 - l >= drainPolicy.maxWaitNanos) {
                return new DrainResult(false, "timed out", n5, n6, n7, l3 - l);
            }
            if (l3 - l2 >= drainPolicy.stallNanos) {
                return new DrainResult(false, "stalled", n5, n6, n7, l3 - l);
            }
            if (n5 > 0 || n6 > 0 || n7 > 0) {
                runnable.run();
            }
            longConsumer.accept(drainPolicy.pollNanos);
        }
    }

    private static int nonNegative(int n) {
        return Math.max(0, n);
    }

    private record Settings(boolean enabled, int stableChecks, long pollNanos, long stallNanos, long maxWaitNanos) {
        private DrainPolicy policy() {
            return new DrainPolicy(this.stableChecks, this.pollNanos, this.stallNanos, this.maxWaitNanos);
        }

        private static Settings load() {
            Properties properties = new Properties();
            Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
            if (Files.isRegularFile(path, new LinkOption[0])) {
                try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
                    properties.load(bufferedReader);
                }
                catch (IOException iOException) {
                    System.err.println("[PlainCraft Chunky AutoGen] Failed to read final drain settings: " + iOException.getMessage());
                }
            }
            return new Settings(Settings.readBoolean(properties, "voxyFinalDrainEnabled", true), Settings.readInt(properties, "voxyFinalDrainStableChecks", 4, 3, 5), (long)Settings.readInt(properties, "voxyFinalDrainPollMillis", 250, 100, 1000) * 1000000L, (long)Settings.readInt(properties, "voxyFinalDrainStallSeconds", 30, 10, 300) * 1000000000L, (long)Settings.readInt(properties, "voxyFinalDrainMaxWaitSeconds", 180, 30, 900) * 1000000000L);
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

    record DrainPolicy(int stableChecks, long pollNanos, long stallNanos, long maxWaitNanos) {
    }

    record DrainResult(boolean drained, String reason, int outstanding, int ingestBacklog, int saveBacklog, long elapsedNanos) {
    }

    record DrainSnapshot(int outstanding, int ingestBacklog, int saveBacklog, int stableZeroChecks, long elapsedNanos) {
    }
}

