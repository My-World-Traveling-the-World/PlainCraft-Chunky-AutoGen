package local.plaincraftchunkyautogen;

import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ThreadPoolExecutor.AbortPolicy;
import java.util.concurrent.atomic.AtomicLong;

public final class HugeTreeRegionPrewarmer {
   private static final int MAXIMUM_QUEUE = 64;
   private static final Set<String> OBSERVED = ConcurrentHashMap.newKeySet();
   private static final Set<String> COMPLETED_REGIONS = ConcurrentHashMap.newKeySet();
   private static final AtomicLong SCHEDULED = new AtomicLong();
   private static final AtomicLong COMPLETED = new AtomicLong();
   private static final AtomicLong PREWARM_NANOS = new AtomicLong();
   private static final ThreadPoolExecutor EXECUTOR = new ThreadPoolExecutor(1, 1, 30L, TimeUnit.SECONDS, new ArrayBlockingQueue<>(64), var0 -> {
      Thread var1 = new Thread(var0, "PlainCraft Huge Trees region prewarmer");
      var1.setDaemon(true);
      var1.setPriority(4);
      return var1;
   }, new AbortPolicy());

   private HugeTreeRegionPrewarmer() {
   }

   public static void observe(String var0, String var1, int var2, int var3) {
      int var4 = var2 >> 5;
      int var5 = var3 >> 5;

      for (int var6 = -1; var6 <= 1; var6++) {
         for (int var7 = -1; var7 <= 1; var7++) {
            schedule(var0, var1, var4 + var6, var5 + var7);
         }
      }
   }

   public static void observeChunkySubmission(Object var0) {
   }

   static void observeChunkySubmission(int var0, int var1) {
   }

   public static void clear() {
      OBSERVED.clear();
      COMPLETED_REGIONS.clear();
      EXECUTOR.getQueue().clear();
   }

   public static void resetTelemetry() {
      SCHEDULED.set(0L);
      COMPLETED.set(0L);
      PREWARM_NANOS.set(0L);
      COMPLETED_REGIONS.clear();
   }

   public static long scheduled() {
      return SCHEDULED.get();
   }

   public static long completed() {
      return COMPLETED.get();
   }

   public static long prewarmNanos() {
      return PREWARM_NANOS.get();
   }

   public static int uniqueCompletedRegions() {
      return COMPLETED_REGIONS.size();
   }

   public static void recordUse(String var0, String var1, int var2, int var3) {
   }

   static void awaitIdleForTest() throws InterruptedException {
      long var0 = System.nanoTime() + 5000000000L;

      while ((!EXECUTOR.getQueue().isEmpty() || EXECUTOR.getActiveCount() != 0) && System.nanoTime() < var0) {
         Thread.sleep(5L);
      }
   }

   private static boolean schedule(String var0, String var1, int var2, int var3) {
      String var4 = key(var0, var1, var2, var3);
      if (!OBSERVED.add(var4)) {
         return false;
      } else {
         try {
            EXECUTOR.execute(() -> prewarm(var4, var0, var1, var2, var3));
            SCHEDULED.incrementAndGet();
            return true;
         } catch (RuntimeException var6) {
            OBSERVED.remove(var4);
            return false;
         }
      }
   }

   private static String key(String var0, String var1, int var2, int var3) {
      return var0 + "|" + var1 + "|" + var2 + "," + var3;
   }

   private static void prewarm(String var0, String var1, String var2, int var3, int var4) {
      long var5 = System.nanoTime();

      try {
         Path var7 = Path.of(var1);
         HugeTreeRegionCoordinator.preloadRegion(var7, var2, var3, var4);
         TreePlacerRegionIndex.prewarmRegion(var7, var2, var3, var4);
         DetailedDetectionStateIndex.prewarmRegion(var7, var2, var3, var4);
         if (COMPLETED_REGIONS.add(var0)) {
            COMPLETED.incrementAndGet();
         }
      } catch (Throwable var11) {
         OBSERVED.remove(var0);
         System.err.println("[PlainCraft Chunky AutoGen] Huge Trees region prewarm deferred for " + var2 + " " + var3 + "," + var4 + ": " + var11);
      } finally {
         PREWARM_NANOS.addAndGet(System.nanoTime() - var5);
      }
   }
}
