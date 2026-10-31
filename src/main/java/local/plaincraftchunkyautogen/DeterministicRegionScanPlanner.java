package local.plaincraftchunkyautogen;

import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

public final class DeterministicRegionScanPlanner {
   private static final int REGION_SIZE = 32;
   private static final int CHUNK_COUNT = 1024;
   private static final int WORKERS = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 4));
   private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(WORKERS, var0 -> {
      Thread var1 = new Thread(var0, "PlainCraft Huge Trees deterministic filter");
      var1.setDaemon(true);
      var1.setPriority(4);
      return var1;
   });
   private static final AtomicLong PLANS = new AtomicLong();
   private static final AtomicLong CANDIDATES = new AtomicLong();
   private static final AtomicLong SELECTED = new AtomicLong();
   private static final AtomicLong PLAN_NANOS = new AtomicLong();

   private DeterministicRegionScanPlanner() {
   }

   public static boolean[] prepare(long var0, int var2, int var3, int var4, DeterministicRegionScanPlanner.SeedSampler var5) {
      int var6 = Math.max(0, Math.min(100, var4));
      boolean[] var7 = new boolean[1024];
      long var8 = System.nanoTime();
      if (WORKERS == 1) {
         fill(var7, var0, var2, var3, var6, var5, 0, 1024);
      } else {
         int var10 = (1024 + WORKERS - 1) / WORKERS;
         ArrayList<CompletableFuture<?>> var11 = new ArrayList<>(WORKERS);

         for (int var12 = 0; var12 < WORKERS; var12++) {
            int var13 = var12 * var10;
            int var14 = Math.min(1024, var13 + var10);
            if (var13 >= var14) {
               break;
            }

            var11.add(CompletableFuture.runAsync(() -> fill(var7, var0, var2, var3, var6, var5, var13, var14), EXECUTOR));
         }

         CompletableFuture.allOf(var11.toArray(new CompletableFuture[0])).join();
      }

      long var16 = 0L;

      for (boolean var15 : var7) {
         if (var15) {
            var16++;
         }
      }

      PLANS.incrementAndGet();
      CANDIDATES.addAndGet(1024L);
      SELECTED.addAndGet(var16);
      PLAN_NANOS.addAndGet(System.nanoTime() - var8);
      return var7;
   }

   static boolean[] prepareSequential(long var0, int var2, int var3, int var4, DeterministicRegionScanPlanner.SeedSampler var5) {
      boolean[] var6 = new boolean[1024];
      fill(var6, var0, var2, var3, Math.max(0, Math.min(100, var4)), var5, 0, 1024);
      return var6;
   }

   public static int chunkX(int var0, int var1) {
      return var0 * 32 + var1 / 32;
   }

   public static int chunkZ(int var0, int var1) {
      return var0 * 32 + var1 % 32;
   }

   public static long plans() {
      return PLANS.get();
   }

   public static long candidates() {
      return CANDIDATES.get();
   }

   public static long selected() {
      return SELECTED.get();
   }

   public static long planNanos() {
      return PLAN_NANOS.get();
   }

   public static void resetTelemetry() {
      PLANS.set(0L);
      CANDIDATES.set(0L);
      SELECTED.set(0L);
      PLAN_NANOS.set(0L);
   }

   private static void fill(boolean[] var0, long var1, int var3, int var4, int var5, DeterministicRegionScanPlanner.SeedSampler var6, int var7, int var8) {
      double var9 = (double)var5 * 0.01;

      for (int var11 = var7; var11 < var8; var11++) {
         int var12 = chunkX(var3, var11);
         int var13 = chunkZ(var4, var11);
         long var14 = var1 ^ (long)var12 * 341873128712L + (long)var13 * 132897987541L;
         var0[var11] = var6.sample(var14) < var9;
      }
   }

   @FunctionalInterface
   public interface SeedSampler {
      double sample(long var1);
   }
}
