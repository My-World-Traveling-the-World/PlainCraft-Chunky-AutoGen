package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class C2MEOpenCLBatchPolicy {
   private static final Path SETTINGS_PATH = Path.of("config", "plaincraft-chunky-autogen.properties");

   private C2MEOpenCLBatchPolicy() {
   }

   public static int selectBatchSize(int var0) {
      Properties var1 = loadSettings();
      if (!readBoolean(var1, "adaptiveOpenclBatchEnabled", true)) {
         return var0 != 2 && var0 != 4 ? 2 : var0;
      } else {
         int var2 = readInt(var1, "adaptiveOpenclBatchSize", 0, 0, 4);
         if (var2 != 2 && var2 != 4) {
            int var3 = Runtime.getRuntime().availableProcessors();
            long var4 = Runtime.getRuntime().maxMemory();
            long var6 = var4 / 1073741824L;
            int var8 = var3 >= 12 && var6 >= 6L ? 4 : 2;
            log(var8, "hardware logical=" + var3 + ", maxHeapGiB=" + var6);
            return var8;
         } else {
            log(var2, "explicit");
            return var2;
         }
      }
   }

   private static Properties loadSettings() {
      Properties var0 = new Properties();
      if (!Files.isRegularFile(SETTINGS_PATH)) {
         return var0;
      } else {
         try (BufferedReader var1 = Files.newBufferedReader(SETTINGS_PATH, StandardCharsets.UTF_8)) {
            var0.load(var1);
         } catch (RuntimeException | IOException var6) {
            System.err.println("[PlainCraft Chunky AutoGen] OpenCL batch settings unavailable: " + var6.getMessage());
         }

         return var0;
      }
   }

   private static boolean readBoolean(Properties var0, String var1, boolean var2) {
      String var3 = var0.getProperty(var1);
      return var3 == null ? var2 : Boolean.parseBoolean(var3.trim());
   }

   private static int readInt(Properties var0, String var1, int var2, int var3, int var4) {
      String var5 = var0.getProperty(var1);
      if (var5 == null) {
         return var2;
      } else {
         try {
            return Math.max(var3, Math.min(var4, Integer.parseInt(var5.trim())));
         } catch (NumberFormatException var7) {
            return var2;
         }
      }
   }

   private static void log(int var0, String var1) {
      System.out.println("[PlainCraft Chunky AutoGen] C2ME OpenCL batch size selected: " + var0 + "x" + var0 + " (" + var1 + ").");
   }
}
