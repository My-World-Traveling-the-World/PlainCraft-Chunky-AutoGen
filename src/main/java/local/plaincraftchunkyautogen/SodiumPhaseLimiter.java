package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicInteger;

public final class SodiumPhaseLimiter {
   private static final Object SLOTS = new Object();
   private static volatile int active;
   private static volatile int waiting;
   private static final AtomicInteger LAST_REPORTED_LIMIT = new AtomicInteger(-1);

   private SodiumPhaseLimiter() {
   }

   public static void acquire() {
      boolean interrupted = false;
      synchronized (SLOTS) {
         while (active >= currentLimit()) {
            waiting++;
            try {
               // A completion wakes one worker. Recheck periodically for a budget increase.
               SLOTS.wait(25L);
            } catch (InterruptedException e) {
               interrupted = true;
            } finally {
               waiting--;
            }
         }
         active++;
      }
      if (interrupted) Thread.currentThread().interrupt();
   }

   public static void release() {
      synchronized (SLOTS) {
         if (active > 0) active--;
         if (waiting > 0) SLOTS.notify();
      }
   }

   public static int activeCount() {
      return active;
   }

   public static int waitingCount() {
      return waiting;
   }

   public static int currentLimit() {
      int var0 = ThreeStageResourceCoordinator.sodiumActiveLimit();
      int var1 = LAST_REPORTED_LIMIT.get();
      if (var1 != var0 && LAST_REPORTED_LIMIT.compareAndSet(var1, var0)) {
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Sodium concurrency: active="
                  + active
                  + ", waiting="
                  + waiting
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
