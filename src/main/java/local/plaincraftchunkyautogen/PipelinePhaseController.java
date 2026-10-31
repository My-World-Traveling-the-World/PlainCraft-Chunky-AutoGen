package local.plaincraftchunkyautogen;

public final class PipelinePhaseController {
   private static volatile PipelinePhaseController.Phase lastPhase = PipelinePhaseController.Phase.BALANCED;
   private static volatile long lastLogNanos;

   private PipelinePhaseController() {
   }

   public static PipelinePhaseController.Phase currentPhase() {
      double var0 = VoxySaveBackpressure.pressureRatio();
      double var2 = ingestPressure();
      PipelinePhaseController.Phase var4;
      if (!(var0 >= 1.0) && (!(var0 > var2 * 1.25) || !(var0 >= 0.65))) {
         if (var2 >= 1.0 || var2 >= 0.65) {
            var4 = PipelinePhaseController.Phase.VOXY_INGEST;
         } else if (HugeTreeRegionTuner.activeCount() > 0 || TreeBodyBudget.shouldYield()) {
            var4 = PipelinePhaseController.Phase.HUGE_TREE;
         } else if (AdaptiveChunkController.openClActive()) {
            var4 = PipelinePhaseController.Phase.OPENCL;
         } else {
            var4 = PipelinePhaseController.Phase.BALANCED;
         }
      } else {
         var4 = PipelinePhaseController.Phase.VOXY_SAVE;
      }

      logPhase(var4, var2, var0);
      return var4;
   }

   public static int limitWorkingCount(int var0, int var1) {
      return limitWorkingCount(var0, var1, currentPhase());
   }

   public static int limitWorkingCount(int var0, int var1, PipelinePhaseController.Phase var2) {
      if ((var2 == PipelinePhaseController.Phase.VOXY_SAVE || var2 == PipelinePhaseController.Phase.VOXY_INGEST)
         && DynamicPipelineWindow.smoothedVoxyPressure() < 0.45) {
         var2 = PipelinePhaseController.Phase.BALANCED;
      }
      int var3 = switch (var2) {
         case BALANCED, OPENCL -> var0;
         case HUGE_TREE -> Math.max(var1, var0 * 4 / 5);
         case VOXY_INGEST -> Math.max(var1, var0 * 3 / 5);
         case VOXY_SAVE -> Math.max(var1, var0 / 2);
      };
      return var2 != PipelinePhaseController.Phase.BALANCED && var2 != PipelinePhaseController.Phase.OPENCL
         ? var3
         : proportionalLimit(var3, var1, combinedVoxyPressure());
   }

   public static int limitOpenClTasks(int var0, int var1) {
      PipelinePhaseController.Phase var2 = currentPhase();
      if ((var2 == PipelinePhaseController.Phase.VOXY_SAVE || var2 == PipelinePhaseController.Phase.VOXY_INGEST)
         && DynamicPipelineWindow.smoothedVoxyPressure() < 0.5) {
         var2 = PipelinePhaseController.Phase.BALANCED;
      }
      int var3 = switch (var2) {
         case BALANCED, OPENCL -> var0;
         case HUGE_TREE -> Math.max(var1, var0 * 3 / 4);
         case VOXY_INGEST -> Math.max(var1, var0 * 2 / 3);
         case VOXY_SAVE -> Math.max(var1, var0 / 2);
      };
      return var2 != PipelinePhaseController.Phase.BALANCED && var2 != PipelinePhaseController.Phase.OPENCL
         ? var3
         : proportionalLimit(var3, var1, combinedVoxyPressure() * 1.1);
   }

   private static double ingestPressure() {
      return Math.max(VoxyChunkyBackpressure.pressureRatio(), VoxyIngestBatchScheduler.pressureRatio());
   }

   private static double combinedVoxyPressure() {
      double var0 = ingestPressure();
      double var2 = VoxySaveBackpressure.pressureRatio();
      return Math.max(var0, var2) + Math.min(var0, var2) * 0.25;
   }

   private static int proportionalLimit(int var0, int var1, double var2) {
      if (var2 <= 0.45) {
         return var0;
      } else if (var2 >= 1.0) {
         return var1;
      } else {
         double var4 = (1.0 - var2) / 0.55;
         int var6 = var1 + (int)Math.floor((double)(var0 - var1) * var4);
         return Math.max(var1, Math.min(var0, var6));
      }
   }

   private static void logPhase(PipelinePhaseController.Phase var0, double var1, double var3) {
      long var5 = System.nanoTime();
      if (var0 != lastPhase && (lastLogNanos == 0L || var5 - lastLogNanos >= 2000000000L)) {
         synchronized (PipelinePhaseController.class) {
            if (var0 != lastPhase && (lastLogNanos == 0L || var5 - lastLogNanos >= 2000000000L)) {
               lastPhase = var0;
               lastLogNanos = var5;
               DiagnosticLog.infof(
                  "[PlainCraft Chunky AutoGen] Pipeline phase=%s, ingest-pressure=%.2f, save-pressure=%.2f, huge-scans=%d, tree-body=%d/%d.%n",
                  var0,
                  var1,
                  var3,
                  HugeTreeRegionTuner.activeCount(),
                  TreeBodyBudget.activeWeight(),
                  TreeBodyBudget.currentCapacity()
               );
            }
         }
      }
   }

   public static enum Phase {
      BALANCED,
      OPENCL,
      HUGE_TREE,
      VOXY_INGEST,
      VOXY_SAVE;
   }
}
