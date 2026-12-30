package local.plaincraftchunkyautogen;

import java.util.function.BooleanSupplier;

public final class VoxyInitialDrain {
   private VoxyInitialDrain() {
   }

   public static void awaitBeforeChunky() {
      awaitBeforeChunky(() -> false);
   }

   public static void awaitBeforeChunky(BooleanSupplier stopping) {
      if (stopping.getAsBoolean()) return;
      VoxyIngestBatchScheduler.setInitialDrainActive(true);
      VoxySaveBatchScheduler.setInitialDrainActive(true);

      try {
         VoxyChunkyBackpressure.awaitInitialDrain(stopping);
         if (!stopping.getAsBoolean()) VoxySaveBackpressure.awaitInitialDrain(stopping);
      } finally {
         VoxyIngestBatchScheduler.setInitialDrainActive(false);
         VoxySaveBatchScheduler.setInitialDrainActive(false);
      }
   }
}
