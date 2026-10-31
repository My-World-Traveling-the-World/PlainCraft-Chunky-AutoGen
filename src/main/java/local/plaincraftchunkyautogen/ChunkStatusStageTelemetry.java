package local.plaincraftchunkyautogen;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;

public final class ChunkStatusStageTelemetry {
   private static final int MAX_STAGES = 32;
   private static final int SAMPLE_MASK = 63;
   private static final ThreadLocal<ChunkStatusStageTelemetry.LocalState> LOCAL = ThreadLocal.withInitial(ChunkStatusStageTelemetry.LocalState::new);
   private static final AtomicInteger ACTIVE_SURFACE_STAGES = new AtomicInteger();
   private static volatile ChunkStatusStageTelemetry.Epoch CURRENT = new ChunkStatusStageTelemetry.Epoch();

   private ChunkStatusStageTelemetry() {
   }

   public static void reset() {
      CURRENT = new ChunkStatusStageTelemetry.Epoch();
      ACTIVE_SURFACE_STAGES.set(0);
   }

   public static void begin(ChunkStep var0, ChunkAccess var1) {
      ChunkStatusStageTelemetry.Epoch var2 = CURRENT;
      ChunkStatusStageTelemetry.LocalState var3 = LOCAL.get();
      ChunkStatusStageTelemetry.Counters var4 = var3.counters(var2);
      ChunkStatus var5 = var0.targetStatus();
      int var6 = stageIndexForTest(var5.getIndex());
      var4.calls[var6]++;
      String var7 = var2.names.get(var6);
      if (var7 == null) {
         var7 = var5.getName();
         var2.names.compareAndSet(var6, null, var7);
      }

      boolean var8 = "minecraft:surface".equals(var7);
      var3.surfaceStage = var8;
      if (var8) {
         ACTIVE_SURFACE_STAGES.incrementAndGet();
      }

      ChunkPos var9 = var1.getPos();
      if (!sampledForTest(var9.x, var9.z, var6)) {
         var3.activeStage = -1;
         var3.startedNanos = 0L;
      } else {
         var4.samples[var6]++;
         var3.activeStage = var6;
         var3.startedNanos = System.nanoTime();
      }
   }

   public static void finish(CompletableFuture<?> var0) {
      ChunkStatusStageTelemetry.LocalState var1 = LOCAL.get();
      if (var1.surfaceStage) {
         var1.surfaceStage = false;
         ACTIVE_SURFACE_STAGES.decrementAndGet();
      }

      int var2 = var1.activeStage;
      long var3 = var1.startedNanos;
      var1.activeStage = -1;
      var1.startedNanos = 0L;
      if (var2 >= 0 && var3 != 0L) {
         ChunkStatusStageTelemetry.Counters var5 = var1.counters;
         long var6 = Math.max(0L, System.nanoTime() - var3);
         var5.dispatchNanos[var2] = var5.dispatchNanos[var2] + var6;
         var5.dispatchMaxNanos[var2] = Math.max(var5.dispatchMaxNanos[var2], var6);
         if (var0 == null) {
            var5.recordCompletion(var2, var6, true);
         } else {
            var0.whenComplete((var4, var5x) -> var5.recordCompletion(var2, Math.max(0L, System.nanoTime() - var3), var5x != null));
         }
      }
   }

   public static void logTelemetry() {
      ChunkStatusStageTelemetry.Epoch var0 = CURRENT;
      long[] var1 = new long[32];
      long[] var2 = new long[32];
      long[] var3 = new long[32];
      long[] var4 = new long[32];
      long[] var5 = new long[32];
      long[] var6 = new long[32];
      long[] var7 = new long[32];
      int var8 = 0;

      for (ChunkStatusStageTelemetry.Counters var10 : var0.counters) {
         var8++;
         synchronized (var10) {
            for (int var12 = 0; var12 < 32; var12++) {
               var1[var12] += var10.calls[var12];
               var2[var12] += var10.samples[var12];
               var3[var12] += var10.dispatchNanos[var12];
               var4[var12] = Math.max(var4[var12], var10.dispatchMaxNanos[var12]);
               var5[var12] += var10.completeNanos[var12];
               var6[var12] = Math.max(var6[var12], var10.completeMaxNanos[var12]);
               var7[var12] += var10.failures[var12];
            }
         }
      }

      DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Sampled ChunkStatus telemetry: rate=1/64, workerStates=%d.%n", var8);
      boolean var15 = false;

      for (int var16 = 0; var16 < 32; var16++) {
         if (var1[var16] != 0L) {
            var15 = true;
            String var11 = var0.names.get(var16);
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] chunkStatus=%s calls=%d samples=%d dispatch=%.3fms avg/%.3fms max, complete=%.3fms avg/%.3fms max, failures=%d.%n",
               var11 == null ? Integer.toString(var16) : var11,
               var1[var16],
               var2[var16],
               averageMillis(var3[var16], var2[var16]),
               millis(var4[var16]),
               averageMillis(var5[var16], var2[var16]),
               millis(var6[var16]),
               var7[var16]
            );
         }
      }

      if (!var15) {
         DiagnosticLog.infof("[PlainCraft Chunky AutoGen] ChunkStatus telemetry has no calls; inspect Mixin self-audit.%n");
      }
   }

   public static boolean surfaceStageActive() {
      return ACTIVE_SURFACE_STAGES.get() > 0;
   }

   static int stageIndexForTest(int var0) {
      return Math.max(0, Math.min(31, var0));
   }

   static boolean sampledForTest(int var0, int var1, int var2) {
      long var3 = (long)var0 * 341873128712L ^ (long)var1 * 132897987541L ^ (long)var2 * -7046029254386353131L;
      var3 ^= var3 >>> 33;
      var3 *= -49064778989728563L;
      var3 ^= var3 >>> 33;
      var3 *= -4265267296055464877L;
      var3 ^= var3 >>> 33;
      return (var3 & 63L) == 0L;
   }

   private static double averageMillis(long var0, long var2) {
      return var2 == 0L ? 0.0 : (double)var0 / 1000000.0 / (double)var2;
   }

   private static double millis(long var0) {
      return (double)var0 / 1000000.0;
   }

   private static final class Counters {
      final long[] calls = new long[32];
      final long[] samples = new long[32];
      final long[] dispatchNanos = new long[32];
      final long[] dispatchMaxNanos = new long[32];
      final long[] completeNanos = new long[32];
      final long[] completeMaxNanos = new long[32];
      final long[] failures = new long[32];

      synchronized void recordCompletion(int var1, long var2, boolean var4) {
         this.completeNanos[var1] = this.completeNanos[var1] + var2;
         this.completeMaxNanos[var1] = Math.max(this.completeMaxNanos[var1], var2);
         if (var4) {
            this.failures[var1]++;
         }
      }
   }

   private static final class Epoch {
      final ConcurrentLinkedQueue<ChunkStatusStageTelemetry.Counters> counters = new ConcurrentLinkedQueue<>();
      final AtomicReferenceArray<String> names = new AtomicReferenceArray<>(32);
   }

   private static final class LocalState {
      ChunkStatusStageTelemetry.Epoch epoch;
      ChunkStatusStageTelemetry.Counters counters;
      int activeStage = -1;
      long startedNanos;
      boolean surfaceStage;

      ChunkStatusStageTelemetry.Counters counters(ChunkStatusStageTelemetry.Epoch var1) {
         if (this.epoch != var1) {
            this.epoch = var1;
            this.counters = new ChunkStatusStageTelemetry.Counters();
            var1.counters.add(this.counters);
            this.activeStage = -1;
            this.startedNanos = 0L;
            this.surfaceStage = false;
         }

         return this.counters;
      }
   }
}
