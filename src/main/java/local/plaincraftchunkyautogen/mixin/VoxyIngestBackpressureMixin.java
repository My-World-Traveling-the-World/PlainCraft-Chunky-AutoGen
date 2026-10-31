package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"me.cortex.voxy.common.world.service.VoxelIngestService"},
   remap = false
)
public abstract class VoxyIngestBackpressureMixin {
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
      require = 0
   )
   private void plaincraft$applyChunkyBackpressure(CallbackInfoReturnable<Boolean> var1) {
      VoxyChunkyBackpressure.beforeChunkyIngest(this::getTaskCount);
   }

   @Inject(
      method = {"enqueueIngest"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$releaseChunkyAdmission(CallbackInfoReturnable<Boolean> var1) {
      VoxyChunkyBackpressure.afterChunkyIngest();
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
      VoxyIngestBatchScheduler.submit(this, var1);
   }

   @Inject(
      method = {"getTaskCount"},
      at = {@At("RETURN")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$includePendingIngestDispatches(CallbackInfoReturnable<Integer> var1) {
      var1.setReturnValue(var1.getReturnValueI() + VoxyIngestBatchScheduler.pending(this));
   }

   @Inject(
      method = {"processJob"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$timeIngestJob(CallbackInfo var1) {
      VoxyIngestBatchScheduler.processStarted();
   }

   @Inject(
      method = {"processJob"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$finishIngestJob(CallbackInfo var1) {
      VoxyIngestBatchScheduler.processFinished(this, this::plaincraft$invokeProcessJob);
   }

   @Inject(
      method = {"shutdown"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$flushPendingIngestDispatches(CallbackInfo var1) {
      VoxyIngestBatchScheduler.flushOwner(this);
   }
}
