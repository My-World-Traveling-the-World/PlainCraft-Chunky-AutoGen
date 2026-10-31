package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.C2MEOpenCLBatchPolicy;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"com.ishland.c2me.opts.accel.opencl.common.gen.CLServerBatchedBiomeNoiseContext"},
   remap = false
)
public abstract class C2MEOpenCLBatchPolicyMixin {
   @Shadow
   @Final
   @Mutable
   public static int BATCH_SIZE;
   @Shadow
   @Final
   @Mutable
   public static int BATCH_MASK;
   @Shadow
   @Final
   @Mutable
   public static int BATCH_SHIFT;

   @Inject(
      method = {"<clinit>"},
      at = {@At("TAIL")},
      remap = false,
      require = 0
   )
   private static void plaincraft$selectHardwareBatch(CallbackInfo var0) {
      int var1 = C2MEOpenCLBatchPolicy.selectBatchSize(BATCH_SIZE);
      BATCH_SIZE = var1;
      BATCH_MASK = var1 - 1;
      BATCH_SHIFT = Integer.bitCount(BATCH_MASK);
   }
}
