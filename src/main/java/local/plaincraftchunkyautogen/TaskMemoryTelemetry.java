package local.plaincraftchunkyautogen;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.BufferPoolMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class TaskMemoryTelemetry {
   private static final long MEBIBYTE = 1048576L;
   private static final long PERIODIC_INTERVAL_NANOS = TimeUnit.MINUTES.toNanos(1);
   private static final int[] FOLLOW_UP_DELAYS = {10, 20, 30, 60, 180};
   private static volatile TaskMemoryTelemetry current;
   private static final AtomicBoolean HEAP_DUMP_REQUESTED = new AtomicBoolean();
   private static final double HEAP_DUMP_RATIO = 0.97;
   private static final long HEAP_DUMP_MAX_HEAP_BYTES = 8589934592L;
   private static final String HEAP_DUMP_MAX_HEAP_BYTES_TEXT = "8 GiB";
   private static final double HEAP_DUMP_FREE_SPACE_FACTOR = 1.2;

   // The controller groups overlapping dimensions into one continuous run.
   // Never retain a world or a cache supplier across runs.
   private final Snapshot start = Snapshot.capture();
   private final Map<String, Long> initialCaches = HeapDiagnostics.readCaches();
   private final AtomicLong lastPeriodic = new AtomicLong(System.nanoTime());
   private volatile boolean finished;
   private volatile long previousHighGc = -1;

   private TaskMemoryTelemetry() {}

   public static void onTaskStart() {
      var run = new TaskMemoryTelemetry();
      current = run;
      log("start", run.start, run.start);
      HeapDiagnostics.logCaches("start", run.initialCaches, run.initialCaches);
   }

   public static void maybeSamplePeriodic() {
      var run = current;
      if (run == null || run.finished) return;
      long last = run.lastPeriodic.get();
      long now = System.nanoTime();
      if (now - last < PERIODIC_INTERVAL_NANOS || !run.lastPeriodic.compareAndSet(last, now)) return;

      var snapshot = Snapshot.capture();
      var caches = HeapDiagnostics.readCaches();
      if (run != current || run.finished) return;
      log("during-chunky", snapshot, run.start);
      HeapDiagnostics.logCaches("during-chunky", caches, run.initialCaches);
      AdaptiveChunkController.logAdmissionWaits();
      if (Boolean.getBoolean("plaincraft.chunky.heapDumpOnPressure")) {
         maybeRequestHeapDumpOnCriticalHeap();
      } else if (Boolean.getBoolean("plaincraft.chunky.heapHistogramOnPressure")) {
         int retained = Integer.getInteger("plaincraft.autotune.afterGcPercent", -1);
         boolean high = retained >= 86 || (retained < 0 && snapshot.heapMax > 0 && snapshot.heapUsed >= snapshot.heapMax * .93);
         long previous = run.previousHighGc;
         run.previousHighGc = high ? snapshot.gcCollections : -1;
         if (high && previous >= 0 && snapshot.gcCollections > previous) {
            HeapDiagnostics.requestHistogram();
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

         if ((double)var0.heapUsed / (double)var1 < HEAP_DUMP_RATIO) {
            return;
         }

         if (var0.heapUsed > HEAP_DUMP_MAX_HEAP_BYTES) {
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] Heap dump skipped: heap=%dMB exceeds the %s safety cap (dumping this size froze the JVM for tens of seconds and ZGC hprof is always truncated anyway).%n",
               var0.heapUsed / MEBIBYTE,
               HEAP_DUMP_MAX_HEAP_BYTES_TEXT
            );
            return;
         }

         Path var3 = Path.of("plaincraft-dumps");
         Files.createDirectories(var3);

         try {
            long var4 = Files.getFileStore(var3).getUsableSpace();
            long var6 = (long)(var0.heapUsed * HEAP_DUMP_FREE_SPACE_FACTOR);
            if (var4 < var6) {
               DiagnosticLog.infof(
                  "[PlainCraft Chunky AutoGen] Heap dump skipped: %dMB free space is below the %dMB required for a %dMB heap.%n",
                  var4 / MEBIBYTE,
                  var6 / MEBIBYTE,
                  var0.heapUsed / MEBIBYTE
               );
               return;
            }
         } catch (Throwable var8) {
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Heap dump free-space probe failed (continuing): %s.%n", var8.getClass().getSimpleName());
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
            "[PlainCraft Chunky AutoGen] Heap dump written at %.0f%% heap: %s.%n", (double)var0.heapUsed / (double)var1 * 100.0, var10
         );
      } catch (Throwable var9) {
         DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Heap dump request failed (ignored): %s.%n", var9.getClass().getSimpleName());
      }
   }

   public static void onTaskEnd() {
      var run = current;
      if (run == null || run.finished) return;
      run.finished = true;
      log("end", Snapshot.capture(), run.start);
      HeapDiagnostics.logCaches("end", HeapDiagnostics.readCaches(), run.initialCaches);
      run.sampleAfterTask(0, 0);
   }

   private void sampleAfterTask(int index, int elapsed) {
      if (index >= FOLLOW_UP_DELAYS.length) return;
      int delay = FOLLOW_UP_DELAYS[index];
      CompletableFuture.delayedExecutor(delay, TimeUnit.SECONDS).execute(() -> {
         if (current != this || AdaptiveChunkController.hasActiveTasks()) return;
         log("end+" + (elapsed + delay) + "s", Snapshot.capture(), start);
         sampleAfterTask(index + 1, elapsed + delay);
      });
   }

   private static void log(String phase, Snapshot snapshot, Snapshot baseline) {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Memory telemetry %s: heap=%dMB used/%dMB committed/%dMB max, heapDelta=%+dMB, nonHeap=%dMB, direct=%dMB/%d buffers, mapped=%dMB/%d buffers, gc=%d collections/%dms since task start, chunkyCap=%s.%n",
         phase,
         snapshot.heapUsed / MEBIBYTE,
         snapshot.heapCommitted / MEBIBYTE,
         snapshot.heapMax / MEBIBYTE,
         (snapshot.heapUsed - baseline.heapUsed) / MEBIBYTE,
         snapshot.nonHeapUsed / MEBIBYTE,
         snapshot.directBytes / MEBIBYTE,
         snapshot.directBuffers,
         snapshot.mappedBytes / MEBIBYTE,
         snapshot.mappedBuffers,
         Math.max(0L, snapshot.gcCollections - baseline.gcCollections),
         Math.max(0L, snapshot.gcMillis - baseline.gcMillis),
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
