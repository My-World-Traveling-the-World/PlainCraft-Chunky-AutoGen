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

public final class VoxyServiceTuning {
    private static volatile Properties SETTINGS = VoxyServiceTuning.loadProperties();

    private VoxyServiceTuning() {
    }

    static void reloadSettings() {
        SETTINGS = VoxyServiceTuning.loadProperties();
    }

    public static long ingestWeight(long l) {
        return VoxyServiceTuning.readLong("voxyIngestServiceWeight", 2000L, 100L, 10000L);
    }

    public static long saveWeight(long l) {
        return VoxyServiceTuning.readLong("voxySaveServiceWeight", 250L, 50L, 5000L);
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
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read Voxy service tuning: " + iOException.getMessage());
        }
        return properties;
    }

    private static long readLong(String string, long l, long l2, long l3) {
        String string2 = SETTINGS.getProperty(string);
        if (string2 == null) {
            return l;
        }
        try {
            return Math.max(l2, Math.min(l3, Long.parseLong(string2.trim())));
        }
        catch (NumberFormatException numberFormatException) {
            return l;
        }
    }
}

