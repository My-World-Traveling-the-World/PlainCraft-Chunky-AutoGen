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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

public final class ChunkyTaskDrain {
    private static volatile Settings SETTINGS = Settings.load();
    private static final ConcurrentHashMap<Object, AtomicInteger> IN_FLIGHT = new ConcurrentHashMap();

    private ChunkyTaskDrain() {
    }

    static void reloadSettings() {
        SETTINGS = Settings.load();
    }

    public static void onTaskStart(Object object) {
        if (ChunkyTaskDrain.SETTINGS.enabled) {
            IN_FLIGHT.put(object, new AtomicInteger());
        }
    }

    public static void onPermitAcquired(Object object2) {
        if (!ChunkyTaskDrain.SETTINGS.enabled) {
            return;
        }
        IN_FLIGHT.computeIfAbsent(object2, object -> new AtomicInteger()).incrementAndGet();
    }

    public static void onChunkCallbackFinished(Object object) {
        AtomicInteger atomicInteger = IN_FLIGHT.get(object);
        if (atomicInteger == null) {
            return;
        }
        int n = atomicInteger.decrementAndGet();
        if (n < 0) {
            atomicInteger.compareAndSet(n, 0);
        }
    }

    public static void awaitTaskDrain(Object object) {
        long l;
        if (!ChunkyTaskDrain.SETTINGS.enabled) {
            return;
        }
        AtomicInteger atomicInteger = IN_FLIGHT.get(object);
        if (atomicInteger == null || atomicInteger.get() <= 0) {
            return;
        }
        long l2 = l = System.nanoTime();
        while (atomicInteger.get() > 0) {
            if (Thread.interrupted()) {
                Thread.currentThread().interrupt();
                return;
            }
            long l3 = System.nanoTime();
            if (l3 - l >= ChunkyTaskDrain.SETTINGS.maxWaitNanos) {
                System.err.println("[PlainCraft Chunky AutoGen] Timed out waiting for " + atomicInteger.get() + " final Chunky callbacks.");
                return;
            }
            if (l3 - l2 >= ChunkyTaskDrain.SETTINGS.logIntervalNanos) {
                l2 = l3;
                System.out.println("[PlainCraft Chunky AutoGen] Waiting for " + atomicInteger.get() + " final Chunky callbacks before completing the task.");
            }
            LockSupport.parkNanos(ChunkyTaskDrain.SETTINGS.pollNanos);
        }
    }

    public static void onTaskEnd(Object object) {
        AtomicInteger atomicInteger = IN_FLIGHT.remove(object);
        if (atomicInteger != null && atomicInteger.get() > 0) {
            System.err.println("[PlainCraft Chunky AutoGen] Chunky task ended with " + atomicInteger.get() + " callbacks still in flight.");
        }
    }

    public static int inFlight(Object object) {
        AtomicInteger atomicInteger = IN_FLIGHT.get(object);
        return atomicInteger == null ? 0 : Math.max(0, atomicInteger.get());
    }

    private record Settings(boolean enabled, long pollNanos, long maxWaitNanos, long logIntervalNanos) {
        private static Settings load() {
            Properties properties = Settings.loadProperties();
            int n = Settings.readInt(properties, "chunkyDrainPollMicros", 500, 50, 10000);
            int n2 = Settings.readInt(properties, "chunkyDrainMaxWaitSeconds", 300, 5, 1800);
            int n3 = Settings.readInt(properties, "chunkyDrainLogSeconds", 5, 1, 60);
            return new Settings(Settings.readBoolean(properties, "chunkyDrainEnabled", true), (long)n * 1000L, (long)n2 * 1000000000L, (long)n3 * 1000000000L);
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
                System.err.println("[PlainCraft Chunky AutoGen] Failed to read Chunky drain settings: " + iOException.getMessage());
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

