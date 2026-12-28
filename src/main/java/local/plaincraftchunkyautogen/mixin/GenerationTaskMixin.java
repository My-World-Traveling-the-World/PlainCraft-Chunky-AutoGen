package local.plaincraftchunkyautogen.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Semaphore;
import java.util.function.BiConsumer;
import java.util.function.Function;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.BenchmarkMetadata;
import local.plaincraftchunkyautogen.BiomeOptimizerTelemetryBridge;
import local.plaincraftchunkyautogen.ChunkyConcurrencyBudget;
import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import local.plaincraftchunkyautogen.ChunkyTaskDrain;
import local.plaincraftchunkyautogen.WallChunkyTask;
import local.plaincraftchunkyautogen.HugeTreeRegionCoordinator;
import local.plaincraftchunkyautogen.HugeTreeRegionPrewarmer;
import local.plaincraftchunkyautogen.MixinSelfAudit;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import local.plaincraftchunkyautogen.PregenerationFreeze;
import local.plaincraftchunkyautogen.StartupCompletionCoordinator;
import local.plaincraftchunkyautogen.TreePlacerTelemetry;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyInitialDrain;
import local.plaincraftchunkyautogen.VoxyNewChunkIngestTracker;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;
import org.popcraft.chunky.util.ChunkCoordinate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"org.popcraft.chunky.GenerationTask"},
   remap = false
)
public abstract class GenerationTaskMixin {
   // 长城补区只生成缺块。沿用原生状态检查和进度回调，不改全局强制加载设置。
   @com.llamalad7.mixinextras.injector.ModifyExpressionValue(
      method = "run()V",
      at = @At(value = "INVOKE", target = "Lorg/popcraft/chunky/platform/Config;isForceLoadExistingChunks()Z"),
      require = 1
   )
   private boolean plaincraft$skipGeneratedWallChunks(boolean force) {
      return force && !WallChunkyTask.isWall(this);
   }

   // 在状态查询完成后标记新区块，避免把命中旧地形的区块也交给空节过滤。
   @ModifyArg(
      method = "run()V",
      at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;thenCompose(Ljava/util/function/Function;)Ljava/util/concurrent/CompletableFuture;"),
      index = 0,
      require = 1
   )
   private Function<Boolean, CompletionStage<Void>> plaincraft$observeSubmittedChunk(
      Function<Boolean, CompletionStage<Void>> submit, @Local ChunkCoordinate chunk
   ) {
      return generated -> {
         if (Boolean.FALSE.equals(generated)) {
            VoxyNewChunkIngestTracker.markNewChunk(chunk.x(), chunk.z());
         }
         HugeTreeRegionPrewarmer.observeChunkySubmission(chunk);
         PipelineTelemetry.beginChunkFuture(chunk, Boolean.TRUE.equals(generated));
         return submit.apply(generated);
      };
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

   // 上游进度回调抛错时也要归还本次任务的在途额度。
   @ModifyArg(
      method = "run()V",
      at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;whenComplete(Ljava/util/function/BiConsumer;)Ljava/util/concurrent/CompletableFuture;"),
      index = 0,
      require = 1
   )
   private BiConsumer<Void, Throwable> plaincraft$chunkCallbackFinished(
      BiConsumer<Void, Throwable> finish, @Local ChunkCoordinate chunk
   ) {
      return (result, failure) -> {
         try {
            finish.accept(result, failure);
         } finally {
            ChunkyTaskDrain.onChunkCallbackFinished(this);
            AdaptiveChunkController.releasePermit();
            PipelineTelemetry.finishChunkFuture(chunk);
         }
      };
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
