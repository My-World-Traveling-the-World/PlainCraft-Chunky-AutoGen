package local.plaincraftchunkyautogen;

public final class ChunkyPressureTokenBucket {
   private static double tokens;
   private static long lastRefillNanos;
   private static int currentCapacity;

   private ChunkyPressureTokenBucket() {
   }

   public static synchronized void reset(int var0) {
      tokens = (double)Math.max(1, var0);
      currentCapacity = Math.max(1, var0);
      lastRefillNanos = System.nanoTime();
   }

   public static synchronized boolean tryAcquire(int var0, int var1, int var2, PipelinePhaseController.Phase var3) {
      if (var0 < var1) {
         return true;
      } else {
         int var4 = Math.max(1, var2 - var1 + 1);
         currentCapacity = var4;
         refill(var4, var3);
         if (tokens < 1.0) {
            return false;
         } else {
            tokens--;
            return true;
         }
      }
   }

   public static synchronized double availableTokens() {
      return tokens;
   }

   public static synchronized void onCompletion() {
      tokens = Math.min((double)Math.max(1, currentCapacity), tokens + 1.0);
      lastRefillNanos = System.nanoTime();
   }

   private static void refill(int var0, PipelinePhaseController.Phase var1) {
      long var2 = System.nanoTime();
      if (lastRefillNanos == 0L) {
         tokens = (double)var0;
         lastRefillNanos = var2;
      } else {
         double var4 = (double)Math.max(0L, var2 - lastRefillNanos) / 1.0E9;
         double var6 = Math.max(VoxySaveBackpressure.pressureRatio(), VoxyChunkyBackpressure.pressureRatio());
         double var8;
         if (var6 >= 1.25) {
            var8 = 4.0;
         } else if (var6 >= 1.0) {
            var8 = 6.0;
         } else if (var6 >= 0.75) {
            var8 = 8.0;
         } else if (var6 >= 0.5) {
            var8 = 12.0;
         } else {
            var8 = var1 == PipelinePhaseController.Phase.HUGE_TREE ? 16.0 : 24.0;
         }

         tokens = Math.min((double)var0, tokens + var4 * var8);
         lastRefillNanos = var2;
      }
   }
}
