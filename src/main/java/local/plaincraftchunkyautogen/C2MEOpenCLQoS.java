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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.DynamicPipelineWindow;

public final class C2MEOpenCLQoS {
    private static final Pattern MAX_TASKS_PATTERN = Pattern.compile("^\\s*maxConcurrentTasksPerDevice\\s*=\\s*(\\d+)\\s*(?:#.*)?$");
    private static final int CONFIGURED_MAXIMUM = C2MEOpenCLQoS.readConfiguredMaximum();

    private C2MEOpenCLQoS() {
    }

    public static int filterAvailablePermits(int n) {
        if (AdaptiveChunkController.hasActiveTasks()) {
            DynamicPipelineWindow.observeOpenClPermits(n, CONFIGURED_MAXIMUM);
        }
        return AdaptiveChunkController.filterOpenClAvailablePermits(n, CONFIGURED_MAXIMUM);
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    private static int readConfiguredMaximum() {
        Path path = Path.of("config", "c2me.toml");
        if (!Files.isRegularFile(path, new LinkOption[0])) {
            return 8;
        }
        try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
            String string;
            Matcher matcher;
            do {
                if ((string = bufferedReader.readLine()) == null) return 8;
            } while (!(matcher = MAX_TASKS_PATTERN.matcher(string)).matches());
            int n = Math.max(1, Math.min(256, Integer.parseInt(matcher.group(1))));
            return n;
        }
        catch (IOException | NumberFormatException exception) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read C2ME OpenCL task limit: " + exception.getMessage());
        }
        return 8;
    }
}

