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

public final class C2MEOpenCLBatchPolicy {
    private static final Path SETTINGS_PATH = Path.of("config", "plaincraft-chunky-autogen.properties");

    private C2MEOpenCLBatchPolicy() {
    }

    public static int selectBatchSize(int n) {
        Properties properties = C2MEOpenCLBatchPolicy.loadSettings();
        if (!C2MEOpenCLBatchPolicy.readBoolean(properties, "adaptiveOpenclBatchEnabled", true)) {
            return n == 2 || n == 4 ? n : 2;
        }
        int n2 = C2MEOpenCLBatchPolicy.readInt(properties, "adaptiveOpenclBatchSize", 0, 0, 4);
        if (n2 == 2 || n2 == 4) {
            C2MEOpenCLBatchPolicy.log(n2, "explicit");
            return n2;
        }
        int n3 = Runtime.getRuntime().availableProcessors();
        long l = Runtime.getRuntime().maxMemory();
        long l2 = l / 0x40000000L;
        int n4 = n3 >= 12 && l2 >= 6L ? 4 : 2;
        C2MEOpenCLBatchPolicy.log(n4, "hardware logical=" + n3 + ", maxHeapGiB=" + l2);
        return n4;
    }

    private static Properties loadSettings() {
        Properties properties = new Properties();
        if (!Files.isRegularFile(SETTINGS_PATH, new LinkOption[0])) {
            return properties;
        }
        try (BufferedReader bufferedReader = Files.newBufferedReader(SETTINGS_PATH, StandardCharsets.UTF_8);){
            properties.load(bufferedReader);
        }
        catch (IOException | RuntimeException exception) {
            System.err.println("[PlainCraft Chunky AutoGen] OpenCL batch settings unavailable: " + exception.getMessage());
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

    private static void log(int n, String string) {
        System.out.println("[PlainCraft Chunky AutoGen] C2ME OpenCL batch size selected: " + n + "x" + n + " (" + string + ").");
    }
}

