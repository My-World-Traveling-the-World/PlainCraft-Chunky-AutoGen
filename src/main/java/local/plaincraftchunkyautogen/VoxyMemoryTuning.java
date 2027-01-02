package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class VoxyMemoryTuning {
   private static volatile int secondaryCacheSections;
   private static volatile int arrayReuseCacheSections;
   private static volatile int minimumDedicatedThreads;
   private static volatile boolean sharedWorkers;

   static void reloadSettings() {
      Properties var0 = loadProperties();
      secondaryCacheSections = readInt(var0, "voxySecondaryCacheSections", 768, 128, 2048);
      arrayReuseCacheSections = readInt(var0, "voxyArrayReuseCacheSections", 128, 0, 400);
      minimumDedicatedThreads = readInt(var0, "voxyMinimumDedicatedThreads", 3, 1, 8);
   }

   private VoxyMemoryTuning() {
   }

   public static int secondaryCacheSections() {
      return secondaryCacheSections;
   }

   public static int arrayReuseCacheSections() {
      return arrayReuseCacheSections;
   }

   public static int clampDedicatedThreads(int var0) {
      int var1 = Math.max(1, Runtime.getRuntime().availableProcessors() / 4);
      return Math.max(var0, Math.min(minimumDedicatedThreads, var1));
   }

   public static int dedicatedThreads(int requested, boolean shared) {
      sharedWorkers = shared;
      return shared ? requested : clampDedicatedThreads(requested);
   }

   static boolean sharedWorkers() {
      return sharedWorkers;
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
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read Voxy memory settings: " + var7.getMessage());
         }

         return var0;
      }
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

   static {
      reloadSettings();
   }
}
