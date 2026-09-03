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

public final class VoxyMemoryTuning {
    private static volatile int secondaryCacheSections;
    private static volatile int arrayReuseCacheSections;
    private static volatile int minimumDedicatedThreads;

    static void reloadSettings() {
        Properties properties = VoxyMemoryTuning.loadProperties();
        secondaryCacheSections = VoxyMemoryTuning.readInt(properties, "voxySecondaryCacheSections", 768, 128, 2048);
        arrayReuseCacheSections = VoxyMemoryTuning.readInt(properties, "voxyArrayReuseCacheSections", 128, 0, 400);
        minimumDedicatedThreads = VoxyMemoryTuning.readInt(properties, "voxyMinimumDedicatedThreads", 3, 1, 8);
    }

    private VoxyMemoryTuning() {
    }

    public static int secondaryCacheSections() {
        return secondaryCacheSections;
    }

    public static int arrayReuseCacheSections() {
        return arrayReuseCacheSections;
    }

    public static int clampDedicatedThreads(int n) {
        int n2 = Math.max(1, Runtime.getRuntime().availableProcessors() / 4);
        return Math.max(n, Math.min(minimumDedicatedThreads, n2));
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
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read Voxy memory settings: " + iOException.getMessage());
        }
        return properties;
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

    static {
        VoxyMemoryTuning.reloadSettings();
    }
}

