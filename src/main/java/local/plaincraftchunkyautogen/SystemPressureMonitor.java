package local.plaincraftchunkyautogen;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;

public final class SystemPressureMonitor {
   private static final OperatingSystemMXBean OS = operatingSystemBean();
   private static volatile long lastCpuSampleNanos;
   private static volatile double cpuLoad;
   private static volatile double hugeTreeDiskLatencyNanos;
   private static volatile double voxySaveLatencyNanos;
   private static volatile double voxyIngestLatencyNanos;

   private SystemPressureMonitor() {
   }

   public static double cpuLoad() {
      long var0 = System.nanoTime();
      if (var0 - lastCpuSampleNanos >= 500000000L) {
         synchronized (SystemPressureMonitor.class) {
            if (var0 - lastCpuSampleNanos >= 500000000L) {
               double var3 = OS == null ? -1.0 : OS.getCpuLoad();
               if (var3 >= 0.0) {
                  cpuLoad = cpuLoad == 0.0 ? var3 : cpuLoad + 0.25 * (var3 - cpuLoad);
               }

               lastCpuSampleNanos = var0;
            }
         }
      }

      return cpuLoad;
   }

   public static void recordHugeTreeDiskLatency(long var0) {
      hugeTreeDiskLatencyNanos = ewma(hugeTreeDiskLatencyNanos, var0, 0.2);
   }

   public static double hugeTreeDiskLatencyMillis() {
      return hugeTreeDiskLatencyNanos / 1000000.0;
   }

   public static void recordVoxySaveLatency(long var0) {
      voxySaveLatencyNanos = ewma(voxySaveLatencyNanos, var0, 0.12);
   }

   public static double voxySaveLatencyMillis() {
      return voxySaveLatencyNanos / 1000000.0;
   }

   public static void recordVoxyIngestLatency(long var0) {
      voxyIngestLatencyNanos = ewma(voxyIngestLatencyNanos, var0, 0.12);
   }

   public static double voxyIngestLatencyMillis() {
      return voxyIngestLatencyNanos / 1000000.0;
   }

   private static double ewma(double var0, long var2, double var4) {
      if (var2 <= 0L) {
         return var0;
      } else {
         return var0 == 0.0 ? (double)var2 : var0 + var4 * ((double)var2 - var0);
      }
   }

   private static OperatingSystemMXBean operatingSystemBean() {
      return ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean var1 ? var1 : null;
   }
}
