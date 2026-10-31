package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicLong;

public final class TreeBodyBudget {
   private static final Object MONITOR = new Object();
   private static final int HARDWARE_CAPACITY = Math.min(32, Math.max(8, Runtime.getRuntime().availableProcessors() / 2));
   private static final int POST_TASK_CAPACITY = 2;
   private static final ThreadLocal<Integer> HELD_WEIGHT = new ThreadLocal<>();
   private static final AtomicLong ACQUISITIONS = new AtomicLong();
   private static final AtomicLong WAITS = new AtomicLong();
   private static final AtomicLong RECORDS = new AtomicLong();
   private static final AtomicLong WAIT_NANOS = new AtomicLong();
   private static int activeWeight;
   private static int activeTasks;
   private static int maximumWeight;

   private TreeBodyBudget() {
   }

   public static void acquireRecords(long var0) {
      acquireRecords(var0, true);
   }

   static void acquireRecordsForTest(long var0) {
      acquireRecords(var0, false);
   }

   private static void acquireRecords(long var0, boolean var2) {
      if (var0 > 0L
         && HELD_WEIGHT.get() == null
         && (!var2 || AdaptiveChunkController.hasActiveTasks() || AdaptiveChunkController.postTaskStabilizationActive())) {
         int var3 = Math.max(1, Math.min(8, (int)((var0 + 4095L) / 4096L)));
         long var5 = 0L;
         synchronized (MONITOR) {
            while (true) {
               int var8 = currentCapacity();
               int var4 = Math.min(var3, var8);
               if (activeWeight + var4 <= var8) {
                  activeWeight += var4;
                  activeTasks++;
                  maximumWeight = Math.max(maximumWeight, activeWeight);
                  HELD_WEIGHT.set(var4);
                  break;
               }

               if (var5 == 0L) {
                  var5 = System.nanoTime();
                  WAITS.incrementAndGet();
               }

               try {
                  MONITOR.wait(1L);
               } catch (InterruptedException var11) {
                  Thread.currentThread().interrupt();
                  return;
               }
            }
         }

         if (var5 != 0L) {
            WAIT_NANOS.addAndGet(System.nanoTime() - var5);
         }

         ACQUISITIONS.incrementAndGet();
         RECORDS.addAndGet(var0);
      }
   }

   public static void release() {
      Integer var0 = HELD_WEIGHT.get();
      HELD_WEIGHT.remove();
      if (var0 != null) {
         synchronized (MONITOR) {
            activeWeight = Math.max(0, activeWeight - var0);
            activeTasks = Math.max(0, activeTasks - 1);
            MONITOR.notifyAll();
         }
      }
   }

   public static int activeWeight() {
      synchronized (MONITOR) {
         return activeWeight;
      }
   }

   public static int activeTasks() {
      synchronized (MONITOR) {
         return activeTasks;
      }
   }

   public static int currentCapacity() {
      if (AdaptiveChunkController.postTaskStabilizationActive()) {
         return 2;
      } else {
         double var0 = SystemPressureMonitor.hugeTreeDiskLatencyMillis();
         double var2 = Math.max(VoxyChunkyBackpressure.pressureRatio(), VoxySaveBackpressure.pressureRatio());
         if (var2 >= 1.25 || var0 >= 120.0) {
            return Math.max(8, HARDWARE_CAPACITY / 2);
         } else if (var2 >= 1.0 || var0 >= 60.0) {
            return Math.max(8, HARDWARE_CAPACITY * 2 / 3);
         } else {
            return !(var2 >= 0.65) && !(var0 >= 30.0) ? HARDWARE_CAPACITY : Math.max(8, HARDWARE_CAPACITY * 3 / 4);
         }
      }
   }

   public static int limitWorkingCount(int var0, int var1) {
      double var2 = pressureRatio();
      if (var2 >= 0.9) {
         return Math.max(var1, var0 * 3 / 4);
      } else {
         return var2 >= 0.75 ? Math.max(var1, var0 * 4 / 5) : var0;
      }
   }

   public static int limitOpenClTasks(int var0, int var1) {
      double var2 = pressureRatio();
      if (var2 >= 0.9) {
         return Math.max(var1, var0 * 4 / 5);
      } else {
         return var2 >= 0.75 ? Math.max(var1, var0 * 6 / 7) : var0;
      }
   }

   public static double pressureRatio() {
      synchronized (MONITOR) {
         return currentCapacity() == 0 ? 0.0 : (double)activeWeight / (double)currentCapacity();
      }
   }

   public static boolean shouldYield() {
      return pressureRatio() >= 0.75;
   }

   public static void resetTelemetry() {
      ACQUISITIONS.set(0L);
      WAITS.set(0L);
      RECORDS.set(0L);
      WAIT_NANOS.set(0L);
      synchronized (MONITOR) {
         maximumWeight = activeWeight;
      }
   }

   public static long acquisitions() {
      return ACQUISITIONS.get();
   }

   public static long waits() {
      return WAITS.get();
   }

   public static long records() {
      return RECORDS.get();
   }

   public static long waitNanos() {
      return WAIT_NANOS.get();
   }

   public static int maximumWeight() {
      synchronized (MONITOR) {
         return maximumWeight;
      }
   }
}
