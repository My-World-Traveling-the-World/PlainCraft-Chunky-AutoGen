package local.plaincraftchunkyautogen;

public final class ManualPresetLimits {
   private ManualPresetLimits() {
   }

   public static int playable() {
      return Math.max(4, hardMaximum() / 2);
   }

   public static int fast() {
      return Math.max(playable(), hardMaximum() * 3 / 4);
   }

   public static int aggressive() {
      return hardMaximum();
   }

   private static int hardMaximum() {
      String var0 = System.getProperty("chunky.maxWorkingCount", "24");

      try {
         return Math.max(4, Math.min(64, Integer.parseInt(var0)));
      } catch (NumberFormatException var2) {
         return 24;
      }
   }
}
