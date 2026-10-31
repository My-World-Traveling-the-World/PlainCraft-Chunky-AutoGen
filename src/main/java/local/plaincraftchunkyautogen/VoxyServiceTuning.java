package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class VoxyServiceTuning {
   private static volatile Properties SETTINGS = loadProperties();

   private VoxyServiceTuning() {
   }

   static void reloadSettings() {
      SETTINGS = loadProperties();
   }

   public static long ingestWeight(long var0) {
      return readLong("voxyIngestServiceWeight", 2000L, 100L, 10000L);
   }

   public static long saveWeight(long var0) {
      return readLong("voxySaveServiceWeight", 250L, 50L, 5000L);
   }

   private static Properties loadProperties() {
      Properties var0 = new Properties();
      Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
      if (!Files.isRegularFile(var1)) {
         return var0;
      } else {
         try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
            var0.load(var2);
         } catch (IOException var7) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read Voxy service tuning: " + var7.getMessage());
         }

         return var0;
      }
   }

   private static long readLong(String var0, long var1, long var3, long var5) {
      String var7 = SETTINGS.getProperty(var0);
      if (var7 == null) {
         return var1;
      } else {
         try {
            return Math.max(var3, Math.min(var5, Long.parseLong(var7.trim())));
         } catch (NumberFormatException var9) {
            return var1;
         }
      }
   }
}
