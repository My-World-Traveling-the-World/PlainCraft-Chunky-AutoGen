package local.plaincraftchunkyautogen.mixin;

import java.util.concurrent.atomic.AtomicInteger;
import local.plaincraftchunkyautogen.C2MEOpenCLQoS;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"com.ishland.c2me.opts.accel.opencl.common.gen.OpenCLDevice"},
   remap = false
)
public abstract class C2MEOpenCLQueueMixin {
   @Unique private final C2MEOpenCLQoS plaincraft$queue = new C2MEOpenCLQoS();

   @Inject(
      method = {"borrowCommandQueue"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$beginBorrow(CallbackInfoReturnable<Object> var1) {
      PipelineTelemetry.beginOpenCLBorrow();
   }

   @Inject(
      method = {"borrowCommandQueue"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$finishBorrow(CallbackInfoReturnable<Object> var1) {
      PipelineTelemetry.finishOpenCLBorrow();
   }

   @Redirect(
      method = {"borrowCommandQueue"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/util/concurrent/atomic/AtomicInteger;get()I",
         ordinal = 0
      ),
      remap = false,
      require = 0
   )
   private int plaincraft$applyAdaptiveQueueLimit(AtomicInteger permits) {
      return plaincraft$queue.filterAvailablePermits(permits.get());
   }
}
