package local.plaincraftchunkyautogen.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.BenchmarkMetadata;
import local.plaincraftchunkyautogen.BiomeOptimizerTelemetryBridge;
import local.plaincraftchunkyautogen.ChunkyConcurrencyBudget;
import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import local.plaincraftchunkyautogen.ChunkyTaskDrain;
import local.plaincraftchunkyautogen.ChunkListTask;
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
import org.spongepowered.asm.mixin.Unique;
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
   @Unique private volatile boolean plaincraft$stopping;
   @Unique private boolean plaincraft$cancelledWait;
   @Unique private boolean plaincraft$submitted;

   // Chunky 1.4.23 的 stop 只写普通字段。发布停止信号，唤醒后不再等待下一个摄取额度。
   @Inject(method = "stop(Z)V", at = @At("RETURN"), require = 1)
   private void plaincraft$signalStop(boolean cancelled, CallbackInfo info) {
      plaincraft$stopping = true;
      AdaptiveChunkController.signalTaskStop();
   }

   // 长城和巨构直线只补缺块，沿用原生状态检查和进度回调。
   @com.llamalad7.mixinextras.injector.ModifyExpressionValue(
      method = "run()V",
      at = @At(value = "INVOKE", target = "Lorg/popcraft/chunky/platform/Config;isForceLoadExistingChunks()Z"),
      require = 1
   )
   private boolean plaincraft$skipGeneratedListChunks(boolean force) {
      return force && !ChunkListTask.isManagedList(this);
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
      cancellable = true,
      remap = false,
      require = 1
   )
   private void plaincraft$taskStarted(CallbackInfo var1) {
      if (ChunkListTask.isManagedList(this) && !ChunkyRoadAwareCoordinator.allowListStart(this)) {
         ChunkListTask.detach(this);
         var1.cancel();
         return;
      }
      ChunkyRoadAwareCoordinator.onTaskStarted(this);
      BenchmarkMetadata.logTask(this);
      MixinSelfAudit.log();
      BiomeOptimizerTelemetryBridge.reset();
      VoxyInitialDrain.awaitBeforeChunky(() -> plaincraft$stopping);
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
   private void plaincraft$adaptiveAcquire(Semaphore semaphore) throws InterruptedException {
      long start = System.nanoTime();
      boolean admitted = AdaptiveChunkController.awaitPermitUnlessStopped(() -> plaincraft$stopping);
      PipelineTelemetry.recordChunkyAdmission(System.nanoTime() - start);
      if (admitted) {
         long waiting = System.nanoTime();
         boolean acquired = false;
         try {
            while (!plaincraft$stopping) {
               if (!semaphore.tryAcquire(10, TimeUnit.MILLISECONDS)) continue;
               if (plaincraft$stopping) {
                  semaphore.release();
                  break;
               }
               acquired = true;
               plaincraft$submitted = true;
               PipelineTelemetry.recordChunkySemaphore(System.nanoTime() - waiting);
               ChunkyTaskDrain.onPermitAcquired(this);
               return;
            }
         } finally {
            if (!acquired) AdaptiveChunkController.releasePermit();
         }
      }
      // 利用原生 acquire 失败分支退出循环，保留后续排空、保存、移除和结束通知。
      plaincraft$cancelledWait = true;
      throw new InterruptedException("Chunky task stopped");
   }

   @Redirect(method = "run()V", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;interrupt()V"), require = 1)
   private void plaincraft$restoreRealInterrupt(Thread thread) {
      // 单纯取消不能给线程设置中断位，否则 awaitTaskDrain 会提前退出。
      if (!plaincraft$cancelledWait) thread.interrupt();
      plaincraft$cancelledWait = false;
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
      Consumer<Object> complete = AdaptiveChunkController.chunkCompletion();
      return (result, failure) -> {
         try {
            finish.accept(result, failure);
         } finally {
            try {
               VoxyNewChunkIngestTracker.finishChunk(chunk.x(), chunk.z());
               complete.accept(chunk);
            } finally {
               ChunkyTaskDrain.onChunkCallbackFinished(this);
            }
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
      // 首个许可之前取消时，本任务没有需要回交的区块。
      if (plaincraft$stopping && !plaincraft$submitted) return;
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
      int callbacks = ChunkyTaskDrain.inFlight(this);
      try {
         TreePlacerTelemetry.onTaskEnd();
         BiomeOptimizerTelemetryBridge.log();
         StartupCompletionCoordinator.onTaskFinished(this, callbacks);
      } finally {
         ChunkyTaskDrain.onTaskEnd(this);
         AdaptiveChunkController.onTaskEnd(this);
         ChunkyRoadAwareCoordinator.onTaskFinished(this, callbacks);
      }
   }
}
