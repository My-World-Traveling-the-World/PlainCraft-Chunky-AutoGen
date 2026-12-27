package local.plaincraftchunkyautogen.mixin;

import java.util.Map;
import java.util.concurrent.Semaphore;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.BenchmarkMetadata;
import local.plaincraftchunkyautogen.BiomeOptimizerTelemetryBridge;
import local.plaincraftchunkyautogen.ChunkyConcurrencyBudget;
import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import local.plaincraftchunkyautogen.ChunkyTaskDrain;
import local.plaincraftchunkyautogen.HugeTreeRegionCoordinator;
import local.plaincraftchunkyautogen.HugeTreeRegionPrewarmer;
import local.plaincraftchunkyautogen.MixinSelfAudit;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import local.plaincraftchunkyautogen.PregenerationFreeze;
import local.plaincraftchunkyautogen.StartupCompletionCoordinator;
import local.plaincraftchunkyautogen.TreePlacerTelemetry;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyInitialDrain;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"org.popcraft.chunky.GenerationTask"},
   remap = false
)
public abstract class GenerationTaskMixin {
   @Inject(
      method = {"lambda$run$0(Lorg/popcraft/chunky/util/ChunkCoordinate;Ljava/lang/Boolean;)Ljava/util/concurrent/CompletionStage;"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$observeSubmittedChunk(@Coerce Object var1, Boolean var2, CallbackInfoReturnable<Object> var3) {
      HugeTreeRegionPrewarmer.observeChunkySubmission(var1);
      PipelineTelemetry.beginChunkFuture(var1, Boolean.TRUE.equals(var2));
   }

   @Inject(
      method = {"run()V"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$taskStarted(CallbackInfo var1) {
      ChunkyRoadAwareCoordinator.onTaskStarted(this);
      BenchmarkMetadata.logTask(this);
      MixinSelfAudit.log();
      BiomeOptimizerTelemetryBridge.reset();
      VoxyInitialDrain.awaitBeforeChunky();
      AdaptiveChunkController.onTaskStart(this);
      TreePlacerTelemetry.onTaskStart();
      ChunkyTaskDrain.onTaskStart(this);
   }

   @ModifyArg(
      method = {"run"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/util/concurrent/Semaphore;<init>(I)V"
      ),
      index = 0,
      require = 0
   )
   private int plaincraft$chooseMaximumWorkingCount(int var1) {
      return ChunkyConcurrencyBudget.chooseWorkingCount(var1);
   }

   @Redirect(
      method = {"run"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"
      ),
      remap = false,
      require = 0
   )
   private Object plaincraft$removeOnlyCurrentTask(Map<?, ?> var1, Object var2) {
      return var1.remove(var2, this) ? this : null;
   }

   @Redirect(
      method = {"run"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/util/concurrent/Semaphore;acquire()V"
      ),
      remap = false,
      require = 0
   )
   private void plaincraft$adaptiveAcquire(Semaphore var1) throws InterruptedException {
      long var2 = System.nanoTime();
      boolean var4 = AdaptiveChunkController.awaitPermit(var1);
      PipelineTelemetry.recordChunkyAdmission(System.nanoTime() - var2);

      try {
         long var5 = System.nanoTime();
         var1.acquire();
         PipelineTelemetry.recordChunkySemaphore(System.nanoTime() - var5);
         ChunkyTaskDrain.onPermitAcquired(this);
      } catch (InterruptedException var7) {
         if (var4) {
            AdaptiveChunkController.releasePermit();
         }

         throw var7;
      }
   }

   @Inject(
      method = {"lambda$run$1(Ljava/util/concurrent/Semaphore;Lorg/popcraft/chunky/util/ChunkCoordinate;Ljava/lang/Void;Ljava/lang/Throwable;)V"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$chunkCallbackFinished(Semaphore var1, @Coerce Object var2, Void var3, Throwable var4, CallbackInfo var5) {
      PipelineTelemetry.finishChunkFuture(var2);
      ChunkyTaskDrain.onChunkCallbackFinished(this);
      AdaptiveChunkController.releasePermit();
   }

   @Inject(
      method = {"run()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lorg/popcraft/chunky/util/TaskLoader;saveTask(Lorg/popcraft/chunky/GenerationTask;)V",
         shift = Shift.BEFORE
      )},
      remap = false,
      require = 0
   )
   private void plaincraft$awaitFinalChunkCallbacks(CallbackInfo var1) {
      long var2 = System.nanoTime();
      ChunkyTaskDrain.awaitTaskDrain(this);
      HugeTreeRegionCoordinator.flushScanIndexes();
      VoxyChunkyBackpressure.awaitFinalDrain();
      VoxySaveBackpressure.awaitFinalDrain();
      PregenerationFreeze.forceSaveAfterDrain();
      PipelineTelemetry.recordFinalDrain(System.nanoTime() - var2);
   }

   @Inject(
      method = {"run()V"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$taskFinished(CallbackInfo var1) {
      ChunkyRoadAwareCoordinator.onTaskFinished(this, ChunkyTaskDrain.inFlight(this));
      TreePlacerTelemetry.onTaskEnd();
      BiomeOptimizerTelemetryBridge.log();
      StartupCompletionCoordinator.onTaskFinished(this, ChunkyTaskDrain.inFlight(this));
      ChunkyTaskDrain.onTaskEnd(this);
      AdaptiveChunkController.onTaskEnd(this);
   }
}
