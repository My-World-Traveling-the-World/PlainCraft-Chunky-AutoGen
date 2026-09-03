/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ManualChunkyAuthority {
    private static final Path CONFIG_PATH = Path.of("config", "plaincraft-chunky-autogen.properties");

    private ManualChunkyAuthority() {
    }

    public static int resolveProfileFromDisk(int n) {
        Properties properties = new Properties();
        try (BufferedReader bufferedReader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8);){
            properties.load(bufferedReader);
        }
        catch (IOException iOException) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read server authority settings; using Chunky default concurrency.");
            return 0;
        }
        int n2 = ManualChunkyAuthority.resolveProfile(properties, n);
        System.out.println("[PlainCraft Chunky AutoGen] Manual profile resolved by server: profile=" + ManualChunkyAuthority.profileName(n) + ", workingCount=" + String.valueOf(n2 > 0 ? Integer.valueOf(n2) : "chunky-default"));
        return n2;
    }

    static int resolveProfile(Properties properties, int n) {
        int n2;
        int n3 = ManualChunkyAuthority.getInt(properties, "steadyWorkingCount", 0);
        int n4 = ManualChunkyAuthority.getInt(properties, "chunkyHardMaxWorkingCount", Math.max(n3, n2 = ManualChunkyAuthority.getInt(properties, "startupWorkingCount", n3)));
        if (n4 > 0) {
            n3 = ManualChunkyAuthority.clampToMaximum(n3, n4);
            n2 = ManualChunkyAuthority.clampToMaximum(n2, n4);
        }
        return switch (ManualChunkyAuthority.normalizeProfile(n)) {
            case 0 -> {
                if (n4 > 0) {
                    yield n4;
                }
                yield Math.max(n3, n2);
            }
            case 1 -> n3;
            case 2 -> {
                if (n2 > 0) {
                    yield n2;
                }
                yield n3;
            }
            default -> n4 > 0 ? n4 : Math.max(n3, n2);
        };
    }

    public static int encodeLegacyWorkingCount(int n) {
        return 0;
    }

    static String profileName(int n) {
        return switch (ManualChunkyAuthority.normalizeProfile(n)) {
            case 0 -> "auto";
            case 1 -> "playable";
            case 2 -> "fast";
            default -> "aggressive";
        };
    }

    private static int normalizeProfile(int n) {
        if (n <= 0) {
            return 0;
        }
        if (n == 1) {
            return 1;
        }
        return Math.min(3, n);
    }

    private static int clampToMaximum(int n, int n2) {
        if (n <= 0) {
            return 0;
        }
        return Math.min(n, n2);
    }

    private static int getInt(Properties properties, String string, int n) {
        String string2 = properties.getProperty(string);
        if (string2 == null) {
            return n;
        }
        try {
            return Math.max(0, Math.min(2048, Integer.parseInt(string2.trim())));
        }
        catch (NumberFormatException numberFormatException) {
            return n;
        }
    }
}

