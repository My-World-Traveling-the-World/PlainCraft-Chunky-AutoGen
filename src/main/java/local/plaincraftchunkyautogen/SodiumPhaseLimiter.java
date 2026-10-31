package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

public final class SodiumPhaseLimiter {
   private static final AtomicInteger ACTIVE = new AtomicInteger();
   private static final AtomicInteger WAITING = new AtomicInteger();
   private static final AtomicInteger LAST_REPORTED_LIMIT = new AtomicInteger(-1);
   private static final long PARK_NANOS = 200000L;

   private SodiumPhaseLimiter() {
   }

   public static void acquire() {
      boolean var0 = false;

      while (true) {
         int var1 = ACTIVE.get();
         int var2 = currentLimit();
         if (var1 < var2 && ACTIVE.compareAndSet(var1, var1 + 1)) {
            if (var0) {
               WAITING.updateAndGet(var0x -> Math.max(0, var0x - 1));
            }

            return;
         }

         if (!var0) {
            WAITING.incrementAndGet();
            var0 = true;
         }

         LockSupport.parkNanos(200000L);
      }
   }

   public static void release() {
      ACTIVE.updateAndGet(var0 -> Math.max(0, var0 - 1));
   }

   public static int activeCount() {
      return ACTIVE.get();
   }

   public static int waitingCount() {
      return WAITING.get();
   }

   public static int currentLimit() {
      int var0 = ThreeStageResourceCoordinator.sodiumActiveLimit();
      int var1 = LAST_REPORTED_LIMIT.getAndSet(var0);
      if (var1 != var0) {
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Sodium concurrency: active="
                  + ACTIVE.get()
                  + ", waiting="
                  + WAITING.get()
                  + ", limit="
                  + var0
                  + ", HyperSpeedStage="
                  + HyperSpeedCruiseBridge.resourceStageName()
                  + "."
            );
      }

      return var0;
   }

   static int activeForTest() {
      return activeCount();
   }
}
