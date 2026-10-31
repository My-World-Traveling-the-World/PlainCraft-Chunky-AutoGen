package local.plaincraftchunkyautogen;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.components.LerpingBossEvent;

public final class PlainCraftChunkyProgress {
   private static final Pattern CHUNKY_BOSS_BAR_TITLE = Pattern.compile(
      "^([A-Za-z0-9_.-]+:[A-Za-z0-9_./-]+) \\| (\\d+(?:\\.\\d+)?)% \\| (\\d+):(\\d{2}):(\\d{2})$"
   );
   private static final long ACTIVE_TIMEOUT_MILLIS = 5000L;
   private static volatile PlainCraftChunkyProgress.Snapshot snapshot = PlainCraftChunkyProgress.Snapshot.idle("没有正在运行的 Chunky 任务");

   private PlainCraftChunkyProgress() {
   }

   public static void updateFromBossBars(Collection<LerpingBossEvent> var0) {
      if (var0 != null && !var0.isEmpty()) {
         PlainCraftChunkyProgress.Snapshot var1 = null;

         for (LerpingBossEvent var3 : var0) {
            PlainCraftChunkyProgress.Snapshot var4 = parseBossBar(var3);
            if (var4 != null && (var1 == null || var4.percent > var1.percent)) {
               var1 = var4;
            }
         }

         if (var1 != null) {
            snapshot = var1;
         } else {
            markStaleIfNeeded();
         }
      } else {
         markStaleIfNeeded();
      }
   }

   public static boolean isChunkyBossBar(LerpingBossEvent var0) {
      return parseBossBar(var0) != null;
   }

   public static void markTaskSubmitted(int var0, int var1) {
      snapshot = new PlainCraftChunkyProgress.Snapshot(true, "正在等待 Chunky 建立任务", "", 0.0, 0L, 0L, var0, var1, System.currentTimeMillis());
   }

   public static void markTaskCancelled() {
      snapshot = PlainCraftChunkyProgress.Snapshot.idle("已请求关闭 Chunky 任务");
   }

   public static PlainCraftChunkyProgress.Snapshot current() {
      markStaleIfNeeded();
      return snapshot;
   }

   private static PlainCraftChunkyProgress.Snapshot parseBossBar(LerpingBossEvent var0) {
      if (var0 != null && var0.getName() != null) {
         String var1 = var0.getName().getString();
         Matcher var2 = CHUNKY_BOSS_BAR_TITLE.matcher(var1);
         if (!var2.matches()) {
            return null;
         } else {
            try {
               String var3 = var2.group(1);
               double var4 = Double.parseDouble(var2.group(2));
               long var6 = parseSeconds(var2.group(3), var2.group(4), var2.group(5));
               long var8 = estimateTotalSeconds(var4, var6);
               return new PlainCraftChunkyProgress.Snapshot(true, var1, var3, clampPercent(var4), var6, var8, 0, 0, System.currentTimeMillis());
            } catch (RuntimeException var10) {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private static void markStaleIfNeeded() {
      PlainCraftChunkyProgress.Snapshot var0 = snapshot;
      if (var0.active && System.currentTimeMillis() - var0.updatedAtMillis > 5000L) {
         snapshot = PlainCraftChunkyProgress.Snapshot.idle("没有正在运行的 Chunky 任务");
      }
   }

   private static long parseSeconds(String var0, String var1, String var2) {
      return Long.parseLong(var0) * 3600L + Long.parseLong(var1) * 60L + Long.parseLong(var2);
   }

   private static long estimateTotalSeconds(double var0, long var2) {
      double var4 = 1.0 - clampPercent(var0) / 100.0;
      return var2 > 0L && !(var4 <= 0.001) ? Math.max(var2, Math.round((double)var2 / var4)) : var2;
   }

   private static double clampPercent(double var0) {
      return Math.max(0.0, Math.min(100.0, var0));
   }

   public static record Snapshot(
      boolean active,
      String message,
      String world,
      double percent,
      long remainingSeconds,
      long totalSeconds,
      int radiusChunks,
      int workingCount,
      long updatedAtMillis
   ) {
      static PlainCraftChunkyProgress.Snapshot idle(String var0) {
         return new PlainCraftChunkyProgress.Snapshot(false, var0, "", 0.0, 0L, 0L, 0, 0, System.currentTimeMillis());
      }

      public String percentText() {
         return String.format(Locale.ROOT, "%.2f%%", this.percent);
      }

      public String remainingText() {
         return this.remainingSeconds > 0L ? formatTime(this.remainingSeconds) : "--:--:--";
      }

      public String totalText() {
         return this.totalSeconds > 0L ? formatTime(this.totalSeconds) : "--:--:--";
      }

      private static String formatTime(long var0) {
         long var2 = Math.max(0L, var0);
         long var4 = var2 / 3600L;
         long var6 = var2 % 3600L / 60L;
         long var8 = var2 % 60L;
         return String.format(Locale.ROOT, "%d:%02d:%02d", var4, var6, var8);
      }
   }
}
