package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;

public final class NormalPlayQoS {
   private static final long MINIMUM_FRAME_SAMPLE_NANOS = 1000000L;
   private static final long MAXIMUM_FRAME_SAMPLE_NANOS = 100000000L;
   private static final long FRAME_PRESSURE_HOLD_NANOS = 750000000L;
   private static final AtomicLong NEXT_VOXY_SUBMIT_NANOS = new AtomicLong();
   private static volatile long lastFrameNanos;
   private static volatile double frameTimeEwmaNanos;
   private static volatile double frameBaselineNanos;
   private static volatile long framePressureUntilNanos;

   private NormalPlayQoS() {
   }

   public static void onClientFrame() {
      long var0 = System.nanoTime();
      long var2 = lastFrameNanos;
      lastFrameNanos = var0;
      if (var2 != 0L) {
         long var4 = var0 - var2;
         if (var4 >= 1000000L && var4 <= 100000000L) {
            double var6 = frameTimeEwmaNanos;
            frameTimeEwmaNanos = var6 == 0.0 ? (double)var4 : var6 + 0.15 * ((double)var4 - var6);
            double var8 = frameBaselineNanos;
            if (var8 == 0.0) {
               var8 = (double)var4;
            } else if ((double)var4 < var8) {
               var8 += 0.1 * ((double)var4 - var8);
            } else {
               var8 += 0.002 * ((double)var4 - var8);
            }

            frameBaselineNanos = var8;
            double var10 = Math.max(var8 * 1.35, var8 + 2000000.0);
            if ((double)var4 >= var10 || frameTimeEwmaNanos >= var8 * 1.18) {
               framePressureUntilNanos = var0 + 750000000L;
            }
         }
      }
   }

   public static boolean shouldYieldHugeTreeScan() {
      return !AdaptiveChunkController.generationPriorityActive();
   }

   public static long hugeTreeYieldNanos() {
      return hugeTreeYieldNanosForTest(SystemPressureMonitor.cpuLoad(), framePressureActive(), HyperSpeedCruiseBridge.isProtectionActive());
   }

   public static void beforeVoxySubmit() {
      if (!AdaptiveChunkController.generationPriorityActive()) {
         long var0 = voxySubmitIntervalNanosForTest(SystemPressureMonitor.cpuLoad(), framePressureActive(), HyperSpeedCruiseBridge.isProtectionActive());
         if (var0 > 0L) {
            reserveVoxySubmitSlot(var0);
         }
      }
   }

   static long hugeTreeYieldNanosForTest(double var0, boolean var2, boolean var3) {
      if (var2 || var0 >= 0.9) {
         return 8000000L;
      } else if (var0 >= 0.82) {
         return 6000000L;
      } else {
         return !(var0 >= 0.72) && !var3 ? 2000000L : 4000000L;
      }
   }

   static long voxySubmitIntervalNanosForTest(double var0, boolean var2, boolean var3) {
      if (var3) {
         if (var2 || var0 >= 0.88) {
            return 750000L;
         } else if (var0 >= 0.8) {
            return 500000L;
         } else {
            return var0 >= 0.72 ? 300000L : 200000L;
         }
      } else if (var2 && var0 >= 0.65) {
         return 250000L;
      } else if (var0 >= 0.9) {
         return 250000L;
      } else if (var0 >= 0.82) {
         return 150000L;
      } else {
         return var0 >= 0.76 ? 75000L : 0L;
      }
   }

   private static boolean framePressureActive() {
      return System.nanoTime() < framePressureUntilNanos;
   }

   private static void reserveVoxySubmitSlot(long var0) {
      long var2 = System.nanoTime();

      while (true) {
         long var4 = NEXT_VOXY_SUBMIT_NANOS.get();
         long var6 = Math.max(var2, var4);
         if (NEXT_VOXY_SUBMIT_NANOS.compareAndSet(var4, var6 + var0)) {
            long var8 = var6 - var2;
            if (var8 > 0L) {
               LockSupport.parkNanos(var8);
            }

            return;
         }

         var2 = System.nanoTime();
      }
   }
}
