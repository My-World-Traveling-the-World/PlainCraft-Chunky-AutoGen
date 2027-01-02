package local.plaincraftchunkyautogen;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.BufferPoolMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class TaskMemoryTelemetry {
   private static final long MEBIBYTE = 1048576L;
   private static final AtomicLong EPOCH = new AtomicLong();
   private static volatile TaskMemoryTelemetry.Snapshot taskStart = TaskMemoryTelemetry.Snapshot.capture();
   private static final AtomicLong LAST_PERIODIC_NANOS = new AtomicLong();
   private static final long PERIODIC_INTERVAL_NANOS = 60000000000L;
   private static final AtomicBoolean HEAP_DUMP_REQUESTED = new AtomicBoolean();
   private static final double HEAP_DUMP_RATIO = 0.97;
   private static final long HEAP_DUMP_MAX_HEAP_BYTES = 8589934592L;
   private static final String HEAP_DUMP_MAX_HEAP_BYTES_TEXT = "8 GiB";
   private static final double HEAP_DUMP_FREE_SPACE_FACTOR = 1.2;

   private TaskMemoryTelemetry() {
   }

   public static void onTaskStart() {
      EPOCH.incrementAndGet();
      taskStart = TaskMemoryTelemetry.Snapshot.capture();
      log("start", taskStart, taskStart);
   }

   public static void maybeSamplePeriodic() {
      if (AdaptiveChunkController.hasActiveTasks()) {
         long var0 = System.nanoTime();
         long var2 = LAST_PERIODIC_NANOS.get();
         if (var2 == 0L || var0 - var2 >= 60000000000L) {
            if (LAST_PERIODIC_NANOS.compareAndSet(var2, var0)) {
               log("during-chunky", TaskMemoryTelemetry.Snapshot.capture(), taskStart);
               AdaptiveChunkController.logAdmissionWaits();
               if (Boolean.getBoolean("plaincraft.chunky.heapDumpOnPressure")) maybeRequestHeapDumpOnCriticalHeap();
            }
         }
      }
   }

   public static void maybeRequestHeapDumpOnCriticalHeap() {
      try {
         TaskMemoryTelemetry.Snapshot var0 = TaskMemoryTelemetry.Snapshot.capture();
         long var1 = var0.heapMax > 0L ? var0.heapMax : var0.heapCommitted;
         if (var1 <= 0L) {
            return;
         }

         if ((double)var0.heapUsed / (double)var1 < 0.97) {
            return;
         }

         if (var0.heapUsed > 8589934592L) {
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] Heap dump skipped: heap=%dMB exceeds the %s safety cap (dumping this size froze the JVM for tens of seconds and ZGC hprof is always truncated anyway).%n",
               var0.heapUsed / 1048576L,
               "8 GiB"
            );
            return;
         }

         Path var3 = Path.of("plaincraft-dumps");
         Files.createDirectories(var3);

         try {
            long var4 = Files.getFileStore(var3).getUsableSpace();
            long var6 = (long)((double)var0.heapUsed * 1.2);
            if (var4 < var6) {
               DiagnosticLog.infof(
                  "[PlainCraft Chunky AutoGen] Heap dump skipped: %dMB free space is below the %dMB required for a %dMB heap.%n",
                  var4 / 1048576L,
                  var6 / 1048576L,
                  var0.heapUsed / 1048576L
               );
               return;
            }
         } catch (Throwable var8) {
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Heap dump free-space probe failed (continuing): %s.%n", var8.toString());
         }

         if (!HEAP_DUMP_REQUESTED.compareAndSet(false, true)) {
            return;
         }

         Path var10 = var3.resolve("chunky-heap-" + System.currentTimeMillis() + ".hprof");
         HotSpotDiagnosticMXBean var5 = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
         if (var5 == null) {
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] Heap dump requested at %.0f%% but HotSpotDiagnosticMXBean is unavailable (non-HotSpot JVM).%n",
               (double)var0.heapUsed / (double)var1 * 100.0
            );
            return;
         }

         var5.dumpHeap(var10.toAbsolutePath().toString(), false);
         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Heap dump written at %.0f%% heap: %s.%n", (double)var0.heapUsed / (double)var1 * 100.0, var10.toAbsolutePath()
         );
      } catch (Throwable var9) {
         DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Heap dump request failed (ignored): %s.%n", var9.toString());
      }
   }

   public static void onTaskEnd() {
      long var0 = EPOCH.get();
      TaskMemoryTelemetry.Snapshot var2 = taskStart;
      log("end", TaskMemoryTelemetry.Snapshot.capture(), var2);
      Thread var3 = new Thread(() -> sampleAfterTask(var0, var2), "PlainCraft post-Chunky memory sampler");
      var3.setDaemon(true);
      var3.setPriority(4);
      var3.start();
   }

   private static void sampleAfterTask(long var0, TaskMemoryTelemetry.Snapshot var2) {
      int[] var3 = new int[]{10, 20, 30, 60, 180};
      int var4 = 0;

      for (int var8 : var3) {
         try {
            Thread.sleep((long)var8 * 1000L);
         } catch (InterruptedException var10) {
            Thread.currentThread().interrupt();
            return;
         }

         var4 += var8;
         if (EPOCH.get() != var0 || AdaptiveChunkController.hasActiveTasks()) {
            return;
         }

         log("end+" + var4 + "s", TaskMemoryTelemetry.Snapshot.capture(), var2);
      }
   }

   private static void log(String var0, TaskMemoryTelemetry.Snapshot var1, TaskMemoryTelemetry.Snapshot var2) {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Memory telemetry %s: heap=%dMB used/%dMB committed/%dMB max, heapDelta=%+dMB, nonHeap=%dMB, direct=%dMB/%d buffers, mapped=%dMB/%d buffers, gc=%d collections/%dms since task start, chunkyCap=%s.%n",
         var0,
         var1.heapUsed / 1048576L,
         var1.heapCommitted / 1048576L,
         var1.heapMax / 1048576L,
         (var1.heapUsed - var2.heapUsed) / 1048576L,
         var1.nonHeapUsed / 1048576L,
         var1.directBytes / 1048576L,
         var1.directBuffers,
         var1.mappedBytes / 1048576L,
         var1.mappedBuffers,
         Math.max(0L, var1.gcCollections - var2.gcCollections),
         Math.max(0L, var1.gcMillis - var2.gcMillis),
         System.getProperty("chunky.maxWorkingCount", "unset")
      );
   }

   private static record Snapshot(
      long heapUsed,
      long heapCommitted,
      long heapMax,
      long nonHeapUsed,
      long directBytes,
      long directBuffers,
      long mappedBytes,
      long mappedBuffers,
      long gcCollections,
      long gcMillis
   ) {
      private static TaskMemoryTelemetry.Snapshot capture() {
         MemoryUsage var0 = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
         MemoryUsage var1 = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();
         long var2 = 0L;
         long var4 = 0L;
         long var6 = 0L;
         long var8 = 0L;

         for (BufferPoolMXBean var12 : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) {
            if ("direct".equals(var12.getName())) {
               var2 = Math.max(0L, var12.getMemoryUsed());
               var4 = Math.max(0L, var12.getCount());
            } else if (var12.getName().startsWith("mapped")) {
               var6 += Math.max(0L, var12.getMemoryUsed());
               var8 += Math.max(0L, var12.getCount());
            }
         }

         long var17 = 0L;
         long var13 = 0L;

         for (GarbageCollectorMXBean var16 : ManagementFactory.getGarbageCollectorMXBeans()) {
            var17 += Math.max(0L, var16.getCollectionCount());
            var13 += Math.max(0L, var16.getCollectionTime());
         }

         return new TaskMemoryTelemetry.Snapshot(
            Math.max(0L, var0.getUsed()),
            Math.max(0L, var0.getCommitted()),
            Math.max(0L, var0.getMax()),
            Math.max(0L, var1.getUsed()),
            var2,
            var4,
            var6,
            var8,
            var17,
            var13
         );
      }
   }
}
