package local.plaincraftchunkyautogen.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalLongRef;
import java.util.concurrent.ConcurrentLinkedDeque;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;
import local.plaincraftchunkyautogen.VoxyIngestProgress;
import local.plaincraftchunkyautogen.VoxyNewChunkIngestTracker;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"me.cortex.voxy.common.world.service.VoxelIngestService"},
   remap = false
)
public abstract class VoxyIngestBackpressureMixin {
   @Unique
   private final VoxyIngestProgress plaincraft$jobs = new VoxyIngestProgress();

   @Shadow(
      remap = false
   )
   public abstract int getTaskCount();

   @Invoker(
      value = "processJob",
      remap = false
   )
   protected abstract void plaincraft$invokeProcessJob();

   @Inject(
      method = {"enqueueIngest"},
      at = {@At("HEAD")},
      remap = false,
      require = 1
   )
   private void plaincraft$applyChunkyBackpressure(@Coerce Object engine, LevelChunk chunk,
                                                  CallbackInfoReturnable<Boolean> result,
                                                  @Share("submitted") LocalLongRef before) {
      boolean fromChunky = VoxyChunkyBackpressure.isChunkyIngestCall();
      VoxyNewChunkIngestTracker.beginChunk(chunk.getPos().x, chunk.getPos().z, fromChunky);
      before.set(VoxyChunkyBackpressure.beginChunkyIngest(plaincraft$jobs, this::getTaskCount, fromChunky));
   }

   @Inject(method = "enqueueIngest", at = @At("RETURN"), remap = false, require = 1)
   private void plaincraft$measureChunkyIngest(CallbackInfoReturnable<Boolean> result,
                                               @Share("submitted") LocalLongRef before) {
      VoxyNewChunkIngestTracker.endChunk();
      if (before.get() >= 0) VoxyChunkyBackpressure.finishChunkyIngest(plaincraft$jobs, before.get());
   }

   @Redirect(
      method = {"enqueueIngest", "rawIngest0"},
      at = @At(value = "INVOKE", target = "Ljava/util/concurrent/ConcurrentLinkedDeque;add(Ljava/lang/Object;)Z"),
      remap = false, require = 0
   )
   private boolean plaincraft$enqueueIngestJob(ConcurrentLinkedDeque<Object> queue, Object job) {
      return plaincraft$jobs.add(queue, job);
   }

   @Redirect(
      method = {"enqueueIngest", "rawIngest0"},
      at = @At(
         value = "INVOKE",
         target = "Lme/cortex/voxy/common/thread/Service;execute()V"
      ),
      remap = false,
      require = 0
   )
   private void plaincraft$batchIngestDispatch(@Coerce Object var1) {
      VoxyIngestBatchScheduler.submit(plaincraft$jobs, var1);
   }

   @Inject(
      method = {"getTaskCount"},
      at = {@At("RETURN")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$includePendingIngestDispatches(CallbackInfoReturnable<Integer> var1) {
      var1.setReturnValue(var1.getReturnValueI() + VoxyIngestBatchScheduler.pending(plaincraft$jobs));
   }

   @WrapMethod(method = "processJob()V", remap = false, require = 0)
   private void plaincraft$timeIngestJob(Operation<Void> original) {
      VoxyIngestBatchScheduler.runJob(plaincraft$jobs, () -> original.call(), this::plaincraft$invokeProcessJob);
   }

   @Redirect(
      method = "processJob()V",
      at = @At(value = "INVOKE", target = "Ljava/util/concurrent/ConcurrentLinkedDeque;pop()Ljava/lang/Object;"),
      remap = false, require = 0
   )
   private Object plaincraft$takeIngestJob(ConcurrentLinkedDeque<?> queue) {
      return plaincraft$jobs.pop(queue);
   }

   @WrapMethod(method = "shutdown()V", remap = false, require = 0)
   private void plaincraft$closeIngest(Operation<Void> original) {
      VoxyIngestBatchScheduler.runShutdown(plaincraft$jobs, () -> original.call());
   }

   @ModifyExpressionValue(
      method = "shutdown()V",
      at = @At(value = "INVOKE", target = "Lme/cortex/voxy/common/thread/Service;shutdown()I"),
      remap = false, require = 0
   )
   private int plaincraft$cancelQueuedJobs(int permits) {
      VoxyIngestBatchScheduler.shutdown(plaincraft$jobs, permits);
      return permits;
   }
}
