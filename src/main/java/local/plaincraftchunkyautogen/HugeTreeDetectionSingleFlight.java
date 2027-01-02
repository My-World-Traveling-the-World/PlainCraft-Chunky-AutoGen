package local.plaincraftchunkyautogen;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class HugeTreeDetectionSingleFlight {
   private static final ConcurrentHashMap<HugeTreeDetectionSingleFlight.TreeKey, CompletableFuture<Void>> FLIGHTS = new ConcurrentHashMap<>();
   private static final ThreadLocal<HugeTreeDetectionSingleFlight.Owner> CURRENT_OWNER = new ThreadLocal<>();
   private static final AtomicLong OWNERS = new AtomicLong();
   private static final AtomicLong WAITS = new AtomicLong();
   private static final AtomicLong WAIT_NANOS = new AtomicLong();
   private static final AtomicLong FAST_PATHS = new AtomicLong();

   private HugeTreeDetectionSingleFlight() {
   }

   public static void enter(Object var0, String var1, String var2, String var3, int var4, int var5) {
      CURRENT_OWNER.remove();
      HugeTreeDetectionSingleFlight.TreeKey var6 = new HugeTreeDetectionSingleFlight.TreeKey(var0, var1, var2, var3, var4, var5);
      CompletableFuture var7 = new CompletableFuture();
      CompletableFuture var8 = FLIGHTS.putIfAbsent(var6, var7);
      if (var8 == null) {
         OWNERS.incrementAndGet();
         CURRENT_OWNER.set(new HugeTreeDetectionSingleFlight.Owner(var6, var7));
      } else if (var8.isDone()) {
         FAST_PATHS.incrementAndGet();
         await(var8);
      } else {
         WAITS.incrementAndGet();
         long var9 = System.nanoTime();

         try {
            await(var8);
         } finally {
            WAIT_NANOS.addAndGet(System.nanoTime() - var9);
         }
      }
   }

   public static void exit() {
      HugeTreeDetectionSingleFlight.Owner var0 = CURRENT_OWNER.get();
      CURRENT_OWNER.remove();
      if (var0 != null) {
         var0.future.complete(null);
         FLIGHTS.remove(var0.key, var0.future);
      }
   }

   static int inFlight() {
      return FLIGHTS.size();
   }

   public static void reset() {
      for (CompletableFuture var1 : FLIGHTS.values()) {
         var1.completeExceptionally(new IllegalStateException("Huge Trees task reset"));
      }

      FLIGHTS.clear();
      CURRENT_OWNER.remove();
      OWNERS.set(0L);
      WAITS.set(0L);
      WAIT_NANOS.set(0L);
      FAST_PATHS.set(0L);
   }

   public static void logTelemetry() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Huge Trees detection SingleFlight: owners=%d, waits=%d/%.1fms, fastPaths=%d, cached=%d.%n",
         OWNERS.get(),
         WAITS.get(),
         (double)WAIT_NANOS.get() / 1000000.0,
         FAST_PATHS.get(),
         FLIGHTS.size()
      );
   }

   static long owners() {
      return OWNERS.get();
   }

   static long waits() {
      return WAITS.get();
   }

   static long fastPaths() {
      return FAST_PATHS.get();
   }

   private static void await(CompletableFuture<Void> var0) {
      try {
         var0.join();
      } catch (CompletionException var4) {
         if (var4.getCause() instanceof RuntimeException var3) {
            throw var3;
         } else {
            throw var4;
         }
      }
   }

   private static record Owner(HugeTreeDetectionSingleFlight.TreeKey key, CompletableFuture<Void> future) {
   }

   private static final class TreeKey {
      private final Object world;
      private final String dimension;
      private final String id;
      private final String chosen;
      private final int centerX;
      private final int centerZ;
      private final int hash;

      private TreeKey(Object var1, String var2, String var3, String var4, int var5, int var6) {
         this.world = var1;
         this.dimension = var2;
         this.id = var3;
         this.chosen = var4;
         this.centerX = var5;
         this.centerZ = var6;
         int var7 = System.identityHashCode(var1);
         var7 = 31 * var7 + var2.hashCode();
         var7 = 31 * var7 + var3.hashCode();
         var7 = 31 * var7 + var4.hashCode();
         var7 = 31 * var7 + var5;
         var7 = 31 * var7 + var6;
         this.hash = var7;
      }

      @Override
      public boolean equals(Object var1) {
         if (this == var1) {
            return true;
         } else {
            return !(var1 instanceof HugeTreeDetectionSingleFlight.TreeKey var2)
               ? false
               : this.world == var2.world
                  && this.centerX == var2.centerX
                  && this.centerZ == var2.centerZ
                  && this.dimension.equals(var2.dimension)
                  && this.id.equals(var2.id)
                  && this.chosen.equals(var2.chosen);
         }
      }

      @Override
      public int hashCode() {
         return this.hash;
      }
   }
}
