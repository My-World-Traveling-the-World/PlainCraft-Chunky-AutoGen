package local.plaincraftchunkyautogen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"me.cortex.voxy.common.world.service.SectionSavingService"},
   remap = false
)
public abstract class VoxySaveBackpressureMixin {
   @Unique
   private final VoxySaveBatchScheduler.Session plaincraft$session = new VoxySaveBatchScheduler.Session();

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
      if (plaincraft$session.needsRegistration()) {
         plaincraft$session.register(this::getTaskCount);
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
      VoxySaveBatchScheduler.submit(plaincraft$session, var1, this::plaincraft$invokeProcessJob);
   }

   @Inject(
      method = {"getTaskCount"},
      at = {@At("RETURN")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$includePendingDispatches(CallbackInfoReturnable<Integer> var1) {
      var1.setReturnValue(var1.getReturnValueI() + VoxySaveBatchScheduler.pending(plaincraft$session));
   }

   @WrapMethod(method = "shutdown()V", remap = false, require = 0)
   private void plaincraft$closeSave(Operation<Void> original) {
      plaincraft$session.runShutdown(() -> original.call());
   }

   @WrapMethod(method = "processJob()V", remap = false, require = 0)
   private void plaincraft$timeSaveJob(Operation<Void> original) {
      VoxySaveBatchScheduler.runJob(plaincraft$session, () -> original.call(), this::plaincraft$invokeProcessJob);
   }
}
