package local.plaincraftchunkyautogen;

public final class ChunkyConcurrencyBudget {
   private static int pendingWorkingCount;
   private static long expiresAtMillis;
   private static String pendingPhase = "";

   private ChunkyConcurrencyBudget() {
   }

   public static synchronized void prepareNextTask(String var0, int var1, long var2) {
      if (var1 <= 0) {
         clear();
      } else {
         pendingWorkingCount = var1;
         pendingPhase = var0 == null ? "unknown" : var0;
         expiresAtMillis = System.currentTimeMillis() + Math.max(1000L, var2);
         System.out.println("[PlainCraft Chunky AutoGen] Prepared Chunky " + pendingPhase + " concurrency override: workingCount=" + pendingWorkingCount);
      }
   }

   public static synchronized int chooseWorkingCount(int var0) {
      int var1 = var0;
      String var2 = "default";
      if (pendingWorkingCount > 0) {
         long var3 = System.currentTimeMillis();
         if (expiresAtMillis <= 0L || var3 <= expiresAtMillis) {
            var1 = pendingWorkingCount;
            var2 = pendingPhase;
         }

         clear();
      }

      int var5 = VoxyChunkyBackpressure.clampWorkingCount(var1);
      if (AdaptiveChunkController.enabled()) {
         AdaptiveChunkController.configureTask(var5, var2);
         int var4 = AdaptiveChunkController.maximumWorkingCount();
         if (var5 != var1) {
            System.out.println("[PlainCraft Chunky AutoGen] Capped Chunky " + var2 + " baseline: requested=" + var1 + ", chosen=" + var5);
         }

         return var4;
      } else {
         if (var5 != var1) {
            System.out.println("[PlainCraft Chunky AutoGen] Capped Chunky " + var2 + " concurrency: requested=" + var1 + ", chosen=" + var5);
         } else if (!"default".equals(var2)) {
            System.out.println("[PlainCraft Chunky AutoGen] Applying Chunky " + var2 + " concurrency override: original=" + var0 + ", chosen=" + var5);
         }

         return var5;
      }
   }

   private static void clear() {
      pendingWorkingCount = 0;
      pendingPhase = "";
      expiresAtMillis = 0L;
   }
}
