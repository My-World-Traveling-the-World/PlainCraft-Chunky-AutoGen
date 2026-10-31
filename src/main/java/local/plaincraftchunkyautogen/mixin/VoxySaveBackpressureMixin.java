package local.plaincraftchunkyautogen.mixin;

import java.util.function.IntSupplier;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;
import local.plaincraftchunkyautogen.VoxySaveBatchScheduler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"me.cortex.voxy.common.world.service.SectionSavingService"},
   remap = false
)
public abstract class VoxySaveBackpressureMixin {
   @Unique
   private IntSupplier plaincraft$backlogSupplier;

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
      method = {"enqueueSave"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$registerSaveBacklog(CallbackInfoReturnable<Boolean> var1) {
      if (this.plaincraft$backlogSupplier == null) {
         this.plaincraft$backlogSupplier = this::getTaskCount;
         VoxySaveBackpressure.register(this.plaincraft$backlogSupplier);
      }
   }

   @Redirect(
      method = {"enqueueSave"},
      at = @At(
         value = "INVOKE",
         target = "Lme/cortex/voxy/common/thread/Service;execute()V"
      ),
      remap = false,
      require = 0
   )
   private void plaincraft$batchSaveDispatch(@Coerce Object var1) {
      VoxySaveBatchScheduler.submit(this, var1, this::plaincraft$invokeProcessJob);
   }

   @Inject(
      method = {"getTaskCount"},
      at = {@At("RETURN")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$includePendingDispatches(CallbackInfoReturnable<Integer> var1) {
      var1.setReturnValue(var1.getReturnValueI() + VoxySaveBatchScheduler.pending(this));
   }

   @Inject(
      method = {"shutdown"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$flushPendingDispatches(CallbackInfo var1) {
      VoxySaveBatchScheduler.flushOwner(this);
   }

   @Inject(
      method = {"processJob"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$drainSaveBatch(CallbackInfo var1) {
      VoxySaveBatchScheduler.saveFinished();
      VoxySaveBatchScheduler.drainBatch(this, this::plaincraft$invokeProcessJob);
   }

   @Inject(
      method = {"processJob"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$timeSaveJob(CallbackInfo var1) {
      VoxySaveBatchScheduler.saveStarted();
   }
}
