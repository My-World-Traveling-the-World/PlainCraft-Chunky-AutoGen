package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class C2MEOpenCLQoS {
   private static final Pattern MAX_TASKS_PATTERN = Pattern.compile("^\\s*maxConcurrentTasksPerDevice\\s*=\\s*(\\d+)\\s*(?:#.*)?$");
   private static final int CONFIGURED_MAXIMUM = readConfiguredMaximum();

   private C2MEOpenCLQoS() {
   }

   public static int filterAvailablePermits(int var0) {
      if (AdaptiveChunkController.hasActiveTasks()) {
         DynamicPipelineWindow.observeOpenClPermits(var0, CONFIGURED_MAXIMUM);
      }

      return AdaptiveChunkController.filterOpenClAvailablePermits(var0, CONFIGURED_MAXIMUM);
   }

   private static int readConfiguredMaximum() {
      Path var0 = Path.of("config", "c2me.toml");
      if (!Files.isRegularFile(var0)) {
         return 8;
      } else {
         String var2;
         try (BufferedReader var1 = Files.newBufferedReader(var0, StandardCharsets.UTF_8)) {
            while ((var2 = var1.readLine()) != null) {
               Matcher var3 = MAX_TASKS_PATTERN.matcher(var2);
               if (var3.matches()) {
                  return Math.max(1, Math.min(256, Integer.parseInt(var3.group(1))));
               }
            }
         } catch (NumberFormatException | IOException var7) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read C2ME OpenCL task limit: " + var7.getMessage());
         }

         return 8;
      }
   }
}
