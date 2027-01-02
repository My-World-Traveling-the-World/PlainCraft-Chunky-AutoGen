package local.plaincraftchunkyautogen;

public final class HugeTreeRegionTuner {
   private static final Object MONITOR = new Object();
   private static final int HARDWARE_MAXIMUM = Math.min(8, Math.max(2, Runtime.getRuntime().availableProcessors() / 2));
   private static int active;
   private static int lastLoggedLimit = -1;
   private static long lastLogNanos;

   private HugeTreeRegionTuner() {
   }

   public static void acquire() throws InterruptedException {
      Object var0 = MONITOR;
      synchronized (var0) {
         while (active >= currentLimit()) {
            MONITOR.wait(25L);
         }

         active++;
      }
   }

   public static void release() {
      Object var0 = MONITOR;
      synchronized (var0) {
         if (active > 0) {
            active--;
         }

         MONITOR.notify();
      }
   }

   public static int activeCount() {
      Object var0 = MONITOR;
      synchronized (var0) {
         return active;
      }
   }

   public static int currentLimit() {
      double var0 = SystemPressureMonitor.cpuLoad();
      double var2 = SystemPressureMonitor.hugeTreeDiskLatencyMillis();
      if (AdaptiveChunkController.postTaskStabilizationActive()) {
         logLimit(1, var0, var2);
         return 1;
      } else if (AdaptiveChunkController.generationPriorityActive()) {
         int limit = AdaptiveChunkController.generationLimit(HARDWARE_MAXIMUM);
         if (var2 >= 180.0) limit = 1;
         else if (var2 >= 90.0) limit = Math.min(limit, HARDWARE_MAXIMUM / 2);
         logLimit(limit, var0, var2);
         return limit;
      } else {
         int var4 = HARDWARE_MAXIMUM;
         if (var2 >= 180.0 || var0 >= 0.95) {
            var4 = 1;
         } else if (var2 >= 90.0 || var0 >= 0.88) {
            var4 = Math.max(1, var4 / 3);
         } else if (var2 >= 45.0 || var0 >= 0.8) {
            var4 = Math.max(2, var4 / 2);
         } else if (var2 >= 25.0 || var0 >= 0.72) {
            var4 = Math.max(2, var4 - 2);
         }

         var4 = Math.min(var4, AdaptiveChunkController.generationLimit(HARDWARE_MAXIMUM));
         logLimit(var4, var0, var2);
         return var4;
      }
   }

   private static void logLimit(int var0, double var1, double var3) {
      long var5 = System.nanoTime();
      if (var0 != lastLoggedLimit && (lastLogNanos == 0L || var5 - lastLogNanos >= 5000000000L)) {
         Object var7 = MONITOR;
         synchronized (var7) {
            if (var0 != lastLoggedLimit && (lastLogNanos == 0L || var5 - lastLogNanos >= 5000000000L)) {
               lastLoggedLimit = var0;
               lastLogNanos = var5;
               DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees region concurrency=%d, cpu=%.0f%%, disk-ewma=%.1fms.%n", var0, var1 * 100.0, var3);
            }
         }
      }
   }
}
