package local.plaincraftchunkyautogen;

public final class VoxyInitialDrain {
   private VoxyInitialDrain() {
   }

   public static void awaitBeforeChunky() {
      VoxyIngestBatchScheduler.setInitialDrainActive(true);
      VoxySaveBatchScheduler.setInitialDrainActive(true);

      try {
         VoxyChunkyBackpressure.awaitInitialDrain();
         VoxySaveBackpressure.awaitInitialDrain();
      } finally {
         VoxyIngestBatchScheduler.setInitialDrainActive(false);
         VoxySaveBatchScheduler.setInitialDrainActive(false);
      }
   }
}
