package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

public final class VoxyFinalDrainCoordinator {
   private static volatile VoxyFinalDrainCoordinator.Settings settings = VoxyFinalDrainCoordinator.Settings.load();

   private VoxyFinalDrainCoordinator() {
   }

   static void reloadSettings() {
      settings = VoxyFinalDrainCoordinator.Settings.load();
   }

   public static void awaitFinalDrain() {
      VoxyFinalDrainCoordinator.Settings var0 = settings;
      if (var0.enabled) {
         ThreeStageResourceCoordinator.enterFinalDrain();
         VoxyIngestBatchScheduler.setFinalDrainActive(true);
         long[] var1 = new long[]{0L};

         try {
            System.out.println("[PlainCraft Chunky AutoGen] Chunky work stopped; entering full Voxy drain with Sodium=16 and Voxy=8.");
            VoxyFinalDrainCoordinator.DrainResult var2 = drainUntilStable(
               VoxyIngestBatchScheduler::outstanding,
               VoxyChunkyBackpressure::currentBacklog,
               VoxySaveBackpressure::currentBacklog,
               VoxyIngestBatchScheduler::requestEmergencyDrain,
               var0.policy(),
               System::nanoTime,
               LockSupport::parkNanos,
               var2x -> {
                  long var3 = System.nanoTime();
                  if (var1[0] == 0L || var3 - var1[0] >= 5000000000L) {
                     var1[0] = var3;
                     System.out
                        .println(
                           "[PlainCraft Chunky AutoGen] Voxy final drain: outstanding="
                              + var2x.outstanding
                              + ", ingest="
                              + var2x.ingestBacklog
                              + ", save="
                              + var2x.saveBacklog
                              + ", stableZero="
                              + var2x.stableZeroChecks
                              + "/"
                              + var0.stableChecks
                              + "."
                        );
                  }
               }
            );
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Voxy final drain "
                     + var2.reason
                     + ": outstanding="
                     + var2.outstanding
                     + ", ingest="
                     + var2.ingestBacklog
                     + ", save="
                     + var2.saveBacklog
                     + ", elapsed="
                     + var2.elapsedNanos / 1000000L
                     + "ms."
               );
         } finally {
            VoxyIngestBatchScheduler.setFinalDrainActive(false);
         }
      }
   }

   static VoxyFinalDrainCoordinator.DrainResult drainUntilStable(
      IntSupplier var0,
      IntSupplier var1,
      IntSupplier var2,
      Runnable var3,
      VoxyFinalDrainCoordinator.DrainPolicy var4,
      LongSupplier var5,
      LongConsumer var6,
      Consumer<VoxyFinalDrainCoordinator.DrainSnapshot> var7
   ) {
      long var8 = var5.getAsLong();
      long var10 = var8;
      int var12 = Integer.MAX_VALUE;
      int var13 = Integer.MAX_VALUE;
      int var14 = Integer.MAX_VALUE;
      int var15 = 0;

      while (true) {
         long var16 = var5.getAsLong();
         int var18 = nonNegative(var0.getAsInt());
         int var19 = nonNegative(var1.getAsInt());
         int var20 = nonNegative(var2.getAsInt());
         if (var18 == 0 && var19 == 0 && var20 == 0) {
            var15++;
         } else {
            var15 = 0;
         }

         if (var18 < var12 || var19 < var13 || var20 < var14) {
            var10 = var16;
         }

         var12 = var18;
         var13 = var19;
         var14 = var20;
         VoxyFinalDrainCoordinator.DrainSnapshot var21 = new VoxyFinalDrainCoordinator.DrainSnapshot(var18, var19, var20, var15, var16 - var8);
         var7.accept(var21);
         if (var15 >= var4.stableChecks) {
            return new VoxyFinalDrainCoordinator.DrainResult(true, "completed", var18, var19, var20, var16 - var8);
         }

         if (Thread.currentThread().isInterrupted()) {
            return new VoxyFinalDrainCoordinator.DrainResult(false, "interrupted", var18, var19, var20, var16 - var8);
         }

         if (var16 - var8 >= var4.maxWaitNanos) {
            return new VoxyFinalDrainCoordinator.DrainResult(false, "timed out", var18, var19, var20, var16 - var8);
         }

         if (var16 - var10 >= var4.stallNanos) {
            return new VoxyFinalDrainCoordinator.DrainResult(false, "stalled", var18, var19, var20, var16 - var8);
         }

         if (var18 > 0 || var19 > 0 || var20 > 0) {
            var3.run();
         }

         var6.accept(var4.pollNanos);
      }
   }

   private static int nonNegative(int var0) {
      return Math.max(0, var0);
   }

   static record DrainPolicy(int stableChecks, long pollNanos, long stallNanos, long maxWaitNanos) {
   }

   static record DrainResult(boolean drained, String reason, int outstanding, int ingestBacklog, int saveBacklog, long elapsedNanos) {
   }

   static record DrainSnapshot(int outstanding, int ingestBacklog, int saveBacklog, int stableZeroChecks, long elapsedNanos) {
   }

   private static record Settings(boolean enabled, int stableChecks, long pollNanos, long stallNanos, long maxWaitNanos) {
      private VoxyFinalDrainCoordinator.DrainPolicy policy() {
         return new VoxyFinalDrainCoordinator.DrainPolicy(this.stableChecks, this.pollNanos, this.stallNanos, this.maxWaitNanos);
      }

      private static VoxyFinalDrainCoordinator.Settings load() {
         Properties var0 = new Properties();
         Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
         if (Files.isRegularFile(var1)) {
            try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
               var0.load(var2);
            } catch (IOException var7) {
               System.err.println("[PlainCraft Chunky AutoGen] Failed to read final drain settings: " + var7.getMessage());
            }
         }

         return new VoxyFinalDrainCoordinator.Settings(
            readBoolean(var0, "voxyFinalDrainEnabled", true),
            readInt(var0, "voxyFinalDrainStableChecks", 4, 3, 5),
            (long)readInt(var0, "voxyFinalDrainPollMillis", 250, 100, 1000) * 1000000L,
            (long)readInt(var0, "voxyFinalDrainStallSeconds", 30, 10, 300) * 1000000000L,
            (long)readInt(var0, "voxyFinalDrainMaxWaitSeconds", 180, 30, 900) * 1000000000L
         );
      }

      private static boolean readBoolean(Properties var0, String var1, boolean var2) {
         String var3 = var0.getProperty(var1);
         return var3 == null ? var2 : Boolean.parseBoolean(var3.trim());
      }

      private static int readInt(Properties var0, String var1, int var2, int var3, int var4) {
         String var5 = var0.getProperty(var1);
         if (var5 == null) {
            return var2;
         } else {
            try {
               return Math.max(var3, Math.min(var4, Integer.parseInt(var5.trim())));
            } catch (NumberFormatException var7) {
               return var2;
            }
         }
      }
   }
}
