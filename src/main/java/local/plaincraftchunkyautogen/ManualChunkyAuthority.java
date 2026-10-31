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

   public static int resolveProfileFromDisk(int var0) {
      Properties var1 = new Properties();

      try (BufferedReader var2 = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
         var1.load(var2);
      } catch (IOException var7) {
         System.err.println("[PlainCraft Chunky AutoGen] Failed to read server authority settings; using Chunky default concurrency.");
         return 0;
      }

      int var8 = resolveProfile(var1, var0);
      System.out
         .println(
            "[PlainCraft Chunky AutoGen] Manual profile resolved by server: profile="
               + profileName(var0)
               + ", workingCount="
               + (var8 > 0 ? var8 : "chunky-default")
         );
      return var8;
   }

   static int resolveProfile(Properties var0, int var1) {
      int var2 = getInt(var0, "steadyWorkingCount", 0);
      int var3 = getInt(var0, "startupWorkingCount", var2);
      int var4 = getInt(var0, "chunkyHardMaxWorkingCount", Math.max(var2, var3));
      if (var4 > 0) {
         var2 = clampToMaximum(var2, var4);
         var3 = clampToMaximum(var3, var4);
      }
      return switch (normalizeProfile(var1)) {
         case 0 -> var4 > 0 ? var4 : Math.max(var2, var3);
         case 1 -> var2;
         case 2 -> var3 > 0 ? var3 : var2;
         default -> var4 > 0 ? var4 : Math.max(var2, var3);
      };
   }

   public static int encodeLegacyWorkingCount(int var0) {
      return 0;
   }

   static String profileName(int var0) {
      return switch (normalizeProfile(var0)) {
         case 0 -> "auto";
         case 1 -> "playable";
         case 2 -> "fast";
         default -> "aggressive";
      };
   }

   private static int normalizeProfile(int var0) {
      if (var0 <= 0) {
         return 0;
      } else {
         return var0 == 1 ? 1 : Math.min(3, var0);
      }
   }

   private static int clampToMaximum(int var0, int var1) {
      return var0 <= 0 ? 0 : Math.min(var0, var1);
   }

   private static int getInt(Properties var0, String var1, int var2) {
      String var3 = var0.getProperty(var1);
      if (var3 == null) {
         return var2;
      } else {
         try {
            return Math.max(0, Math.min(2048, Integer.parseInt(var3.trim())));
         } catch (NumberFormatException var5) {
            return var2;
         }
      }
   }
}
