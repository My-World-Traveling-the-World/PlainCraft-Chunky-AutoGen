package local.plaincraftchunkyautogen.mixin;

import java.nio.ByteBuffer;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 直接测量区域数据的 CPU 组装时间，排除调度和等待设备队列的耗时。 */
@Pseudo
@Mixin(targets = "com.ishland.c2me.opts.accel.opencl.common.gen.CLDataUtil", remap = false)
public abstract class C2MEOpenCLAreaDataMixin {
   @Inject(method = "worldgen_data_root$createForArea", at = @At("HEAD"), require = 0)
   private static void plaincraft$beginCpuPrepare(CallbackInfoReturnable<ByteBuffer> callback) {
      PipelineTelemetry.beginOpenCLPrepare();
   }

   @Inject(method = "worldgen_data_root$createForArea", at = @At("RETURN"), require = 0)
   private static void plaincraft$finishCpuPrepare(CallbackInfoReturnable<ByteBuffer> callback) {
      PipelineTelemetry.finishOpenCLPrepare();
   }
}
