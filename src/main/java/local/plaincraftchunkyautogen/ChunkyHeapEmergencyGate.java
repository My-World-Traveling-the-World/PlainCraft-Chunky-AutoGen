package local.plaincraftchunkyautogen;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

public final class ChunkyHeapEmergencyGate {
   private static final double ENTER_HEAP_RATIO = 0.91;
   private static final double RECOVERY_HEAP_RATIO = 0.84;
   private static final long POLL_NANOS = 50000000L;
   private static final long LOADED_SAMPLE_NANOS = 500000000L;
   private static final long LOG_INTERVAL_NANOS = 5000000000L;
   private static final MemoryMXBean MEMORY = ManagementFactory.getMemoryMXBean();
   private static final AtomicBoolean ACTIVE = new AtomicBoolean();
   private static volatile long activeSinceNanos;
   private static volatile long lastLogNanos;
   private static volatile long lastLoadedSampleNanos;
   private static volatile int entryLoadedChunks = -1;
   private static volatile int currentLoadedChunks = -1;

   private ChunkyHeapEmergencyGate() {
   }

   public static void awaitRecovery() {
      double var0 = heapRatio();
      if (!ACTIVE.get()) {
         if (!shouldEnterForTest(AdaptiveChunkController.hasActiveTasks(), var0)) {
            return;
         }

         enter(var0);
      }

      while (AdaptiveChunkController.hasActiveTasks() && ACTIVE.get()) {
         long var2 = System.nanoTime();
         var0 = heapRatio();
         int var4 = sampleLoadedChunks(var2);
         if (canRecoverForTest(var0, entryLoadedChunks, var4)) {
            release(var0, var4, var2, "heap and loaded chunks recovered");
            return;
         }

         if (var2 - lastLogNanos >= 5000000000L) {
            lastLogNanos = var2;
            logState("waiting", var0, var4, var2);
         }

         if (Thread.currentThread().isInterrupted()) {
            return;
         }

         LockSupport.parkNanos(50000000L);
      }

      if (!AdaptiveChunkController.hasActiveTasks()) {
         release(heapRatio(), currentLoadedChunks, System.nanoTime(), "Chunky task ended");
      }
   }

   static boolean shouldEnterForTest(boolean var0, double var1) {
      return var0 && var1 >= 0.91;
   }

   static boolean canRecoverForTest(double var0, int var2, int var3) {
      return var0 > 0.84 ? false : var2 < 0 || var3 < 0 || var3 <= var2;
   }

   private static void enter(double var0) {
      if (ACTIVE.compareAndSet(false, true)) {
         long var2 = System.nanoTime();
         activeSinceNanos = var2;
         lastLogNanos = var2;
         lastLoadedSampleNanos = 0L;
         entryLoadedChunks = loadedChunks();
         currentLoadedChunks = entryLoadedChunks;
         logState("entered; new Chunky admissions=0", var0, entryLoadedChunks, var2);
      }
   }

   private static void release(double var0, int var2, long var3, String var5) {
      if (ACTIVE.compareAndSet(true, false)) {
         double var6 = (double)Math.max(0L, var3 - activeSinceNanos) / 1.0E9;
         System.out
            .printf(
               Locale.ROOT,
               "[PlainCraft Chunky AutoGen] Heap emergency gate released: reason=%s, heap=%.1f%%, loadedChunks=%d, held=%.1fs.%n",
               var5,
               var0 * 100.0,
               var2,
               var6
            );
         entryLoadedChunks = -1;
         currentLoadedChunks = -1;
         activeSinceNanos = 0L;
         lastLoadedSampleNanos = 0L;
      }
   }

   private static void logState(String var0, double var1, int var3, long var4) {
      double var6 = activeSinceNanos == 0L ? 0.0 : (double)Math.max(0L, var4 - activeSinceNanos) / 1.0E9;
      System.out
         .printf(
            Locale.ROOT,
            "[PlainCraft Chunky AutoGen] Heap emergency gate %s: heap=%.1f%%, loadedChunks=%d, entryLoaded=%d, ESC-keepalive=%s, held=%.1fs; recovery<=%.0f%%.%n",
            var0,
            var1 * 100.0,
            var3,
            entryLoadedChunks,
            IntegratedServerPauseBridge.active(),
            var6,
            84.0
         );
   }

   private static int sampleLoadedChunks(long var0) {
      if (lastLoadedSampleNanos == 0L || var0 - lastLoadedSampleNanos >= 500000000L) {
         lastLoadedSampleNanos = var0;
         currentLoadedChunks = loadedChunks();
      }

      return currentLoadedChunks;
   }

   private static double heapRatio() {
      MemoryUsage var0 = MEMORY.getHeapMemoryUsage();
      long var1 = var0.getMax() > 0L ? var0.getMax() : var0.getCommitted();
      return var1 > 0L ? (double)Math.max(0L, var0.getUsed()) / (double)var1 : 0.0;
   }

   private static int loadedChunks() {
      try {
         Class var0 = Class.forName("net.minecraft.class_310");
         Object var1 = var0.getMethod("method_1551").invoke(null);
         if (var1 == null) {
            return -1;
         } else {
            Object var2 = var0.getMethod("method_1576").invoke(var1);
            if (var2 == null) {
               return -1;
            } else if (var2.getClass().getMethod("method_3738").invoke(var2) instanceof Iterable var4) {
               int var5 = 0;

               for (Object var7 : var4) {
                  if (var7 != null) {
                     Method var8 = var7.getClass().getMethod("method_14178");
                     Object var9 = var8.invoke(var7);
                     if (var9 != null && var9.getClass().getMethod("method_14151").invoke(var9) instanceof Number var11) {
                        var5 += Math.max(0, var11.intValue());
                     }
                  }
               }

               return var5;
            } else {
               return -1;
            }
         }
      } catch (ReflectiveOperationException | RuntimeException | LinkageError var12) {
         return -1;
      }
   }
}
