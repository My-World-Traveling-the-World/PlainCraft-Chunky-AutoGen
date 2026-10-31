package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public final class PlainCraftChunkyBossBarConfig {
   private static final String FILE_NAME = "plaincraft-chunky-autogen.properties";
   private static final long RELOAD_INTERVAL_MILLIS = 1000L;
   private static volatile PlainCraftChunkyBossBarConfig.DisplayMode cachedMode = PlainCraftChunkyBossBarConfig.DisplayMode.ALWAYS;
   private static volatile long lastLoadMillis;

   private PlainCraftChunkyBossBarConfig() {
   }

   public static boolean shouldRenderChunkyBossBars() {
      PlainCraftChunkyBossBarConfig.DisplayMode var0 = currentMode();
      if (var0 == PlainCraftChunkyBossBarConfig.DisplayMode.ALWAYS) {
         return true;
      } else if (var0 == PlainCraftChunkyBossBarConfig.DisplayMode.HIDDEN) {
         return false;
      } else {
         Minecraft var1 = Minecraft.getInstance();
         return var1 != null && (var1.screen instanceof AbstractContainerScreen || var1.screen instanceof PlainCraftChunkyManualScreen);
      }
   }

   public static boolean isChunkyBossBar(LerpingBossEvent var0) {
      return PlainCraftChunkyProgress.isChunkyBossBar(var0);
   }

   private static PlainCraftChunkyBossBarConfig.DisplayMode currentMode() {
      long var0 = System.currentTimeMillis();
      if (var0 - lastLoadMillis > 1000L) {
         synchronized (PlainCraftChunkyBossBarConfig.class) {
            if (var0 - lastLoadMillis > 1000L) {
               cachedMode = loadMode();
               lastLoadMillis = var0;
            }
         }
      }

      return cachedMode;
   }

   private static PlainCraftChunkyBossBarConfig.DisplayMode loadMode() {
      Path var0 = FabricLoader.getInstance().getConfigDir().resolve("plaincraft-chunky-autogen.properties");
      if (!Files.exists(var0)) {
         return PlainCraftChunkyBossBarConfig.DisplayMode.ALWAYS;
      } else {
         Properties var1 = new Properties();

         try (BufferedReader var2 = Files.newBufferedReader(var0, StandardCharsets.UTF_8)) {
            var1.load(var2);
         } catch (IOException var7) {
            return PlainCraftChunkyBossBarConfig.DisplayMode.ALWAYS;
         }

         return PlainCraftChunkyBossBarConfig.DisplayMode.fromKey(var1.getProperty("bossBarDisplayMode", "always"));
      }
   }

   private static enum DisplayMode {
      ALWAYS,
      INVENTORY,
      HIDDEN;

      static PlainCraftChunkyBossBarConfig.DisplayMode fromKey(String var0) {
         String var1 = var0 == null ? "" : var0.trim().toLowerCase(Locale.ROOT);

         return switch (var1) {
            case "always" -> ALWAYS;
            case "hidden", "never" -> HIDDEN;
            default -> INVENTORY;
         };
      }
   }
}
