package local.plaincraftchunkyautogen;

import java.util.concurrent.locks.LockSupport;

public final class HugeTreeRegionBoundaryYield {
   private HugeTreeRegionBoundaryYield() {
   }

   public static boolean intraRegionYieldEnabled() {
      return false;
   }

   public static void yieldAfterRegion() {
      if (!AdaptiveChunkController.hasActiveTasks()) {
         long var0 = Math.max(0L, NormalPlayQoS.hugeTreeYieldNanos());
         if (var0 > 0L) {
            LockSupport.parkNanos(var0);
         }
      }
   }

   static long regionYieldNanosForTest(boolean var0, long var1) {
      return var0 ? 0L : Math.max(0L, var1);
   }
}
