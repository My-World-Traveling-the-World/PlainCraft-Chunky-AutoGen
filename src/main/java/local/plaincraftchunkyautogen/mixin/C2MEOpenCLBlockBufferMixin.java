package local.plaincraftchunkyautogen.mixin;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"com.ishland.c2me.opts.accel.opencl.common.gen.CLServerBatchedBiomeNoiseContext"},
   remap = false
)
public abstract class C2MEOpenCLBlockBufferMixin {
   @Inject(
      method = {"lambda$execute$1"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$beginCpuPrepare(CallbackInfoReturnable<ByteBuffer> var1) {
      PipelineTelemetry.beginOpenCLPrepare();
   }

   @Inject(
      method = {"lambda$execute$1"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$finishCpuPrepare(CallbackInfoReturnable<ByteBuffer> var1) {
      PipelineTelemetry.finishOpenCLPrepare();
   }

   @Inject(
      method = {"execute0"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$beginExecute(CallbackInfoReturnable<CompletableFuture<Void>> var1) {
      PipelineTelemetry.beginOpenCLExecute();
   }

   @Inject(
      method = {"execute0"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$finishExecute(CallbackInfoReturnable<CompletableFuture<Void>> var1) {
      PipelineTelemetry.finishOpenCLExecute((CompletableFuture<?>)var1.getReturnValue());
   }

   @Inject(
      method = {"execute0"},
      at = {@At(
         value = "INVOKE",
         target = "Lorg/lwjgl/opencl/CL12;clEnqueueWriteBuffer(JJZJLjava/nio/ByteBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I"
      )},
      remap = false,
      require = 0
   )
   private void plaincraft$beginUploadSubmit(CallbackInfoReturnable<CompletableFuture<Void>> var1) {
      PipelineTelemetry.beginOpenCLUploadSubmit();
   }

   @Inject(
      method = {"execute0"},
      at = {@At(
         value = "INVOKE",
         target = "Lorg/lwjgl/opencl/CL12;clEnqueueWriteBuffer(JJZJLjava/nio/ByteBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I",
         shift = Shift.AFTER
      )},
      remap = false,
      require = 0
   )
   private void plaincraft$finishUploadSubmit(CallbackInfoReturnable<CompletableFuture<Void>> var1) {
      PipelineTelemetry.finishOpenCLUploadSubmit();
   }

   @Inject(
      method = {"execute0"},
      at = {@At(
         value = "INVOKE",
         target = "Lorg/lwjgl/opencl/CL12;clEnqueueNDRangeKernel(JJILorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I"
      )},
      remap = false,
      require = 0
   )
   private void plaincraft$beginKernelSubmit(CallbackInfoReturnable<CompletableFuture<Void>> var1) {
      PipelineTelemetry.beginOpenCLKernelSubmit();
   }

   @Inject(
      method = {"execute0"},
      at = {@At(
         value = "INVOKE",
         target = "Lorg/lwjgl/opencl/CL12;clEnqueueNDRangeKernel(JJILorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I",
         shift = Shift.AFTER
      )},
      remap = false,
      require = 0
   )
   private void plaincraft$finishKernelSubmit(CallbackInfoReturnable<CompletableFuture<Void>> var1) {
      PipelineTelemetry.finishOpenCLKernelSubmit();
   }

   @Inject(
      method = {"execute0"},
      at = {@At(
         value = "INVOKE",
         target = "Lorg/lwjgl/opencl/CL12;clEnqueueReadBuffer(JJZJLjava/nio/IntBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I"
      ), @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/opencl/CL12;clEnqueueReadBuffer(JJZJLjava/nio/ByteBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I"
      )},
      remap = false,
      require = 0
   )
   private void plaincraft$beginReadbackSubmit(CallbackInfoReturnable<CompletableFuture<Void>> var1) {
      PipelineTelemetry.beginOpenCLReadbackSubmit();
   }

   @Inject(
      method = {"execute0"},
      at = {@At(
         value = "INVOKE",
         target = "Lorg/lwjgl/opencl/CL12;clEnqueueReadBuffer(JJZJLjava/nio/IntBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I",
         shift = Shift.AFTER
      ), @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/opencl/CL12;clEnqueueReadBuffer(JJZJLjava/nio/ByteBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I",
         shift = Shift.AFTER
      )},
      remap = false,
      require = 0
   )
   private void plaincraft$finishReadbackSubmit(CallbackInfoReturnable<CompletableFuture<Void>> var1) {
      PipelineTelemetry.finishOpenCLReadbackSubmit();
   }

   @Inject(
      method = {"writeBiomes", "genBiomesFallback"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$beginBiomeCopy(CallbackInfo var1) {
      PipelineTelemetry.beginOpenCLBiomeCopy();
   }

   @Inject(
      method = {"writeBiomes", "genBiomesFallback"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$finishBiomeCopy(CallbackInfo var1) {
      PipelineTelemetry.finishOpenCLBiomeCopy();
   }

   @Inject(
      method = {"writeBlocks"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$beginBlockCopy(CallbackInfo var1) {
      PipelineTelemetry.beginOpenCLBlockCopy();
   }

   @Inject(
      method = {"writeBlocks"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$finishBlockCopy(CallbackInfo var1) {
      PipelineTelemetry.finishOpenCLBlockCopy();
   }
}
