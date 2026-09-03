/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.At$Shift
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"com.ishland.c2me.opts.accel.opencl.common.gen.CLServerBatchedBiomeNoiseContext"}, remap=false)
public abstract class C2MEOpenCLBlockBufferMixin {
    @Inject(method={"lambda$execute$1"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$beginCpuPrepare(CallbackInfoReturnable<ByteBuffer> callbackInfoReturnable) {
        PipelineTelemetry.beginOpenCLPrepare();
    }

    @Inject(method={"lambda$execute$1"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$finishCpuPrepare(CallbackInfoReturnable<ByteBuffer> callbackInfoReturnable) {
        PipelineTelemetry.finishOpenCLPrepare();
    }

    @Inject(method={"execute0"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$beginExecute(CallbackInfoReturnable<CompletableFuture<Void>> callbackInfoReturnable) {
        PipelineTelemetry.beginOpenCLExecute();
    }

    @Inject(method={"execute0"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$finishExecute(CallbackInfoReturnable<CompletableFuture<Void>> callbackInfoReturnable) {
        PipelineTelemetry.finishOpenCLExecute((CompletableFuture)callbackInfoReturnable.getReturnValue());
    }

    @Inject(method={"execute0"}, at={@At(value="INVOKE", target="Lorg/lwjgl/opencl/CL12;clEnqueueWriteBuffer(JJZJLjava/nio/ByteBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I")}, remap=false, require=0)
    private void plaincraft$beginUploadSubmit(CallbackInfoReturnable<CompletableFuture<Void>> callbackInfoReturnable) {
        PipelineTelemetry.beginOpenCLUploadSubmit();
    }

    @Inject(method={"execute0"}, at={@At(value="INVOKE", target="Lorg/lwjgl/opencl/CL12;clEnqueueWriteBuffer(JJZJLjava/nio/ByteBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I", shift=At.Shift.AFTER)}, remap=false, require=0)
    private void plaincraft$finishUploadSubmit(CallbackInfoReturnable<CompletableFuture<Void>> callbackInfoReturnable) {
        PipelineTelemetry.finishOpenCLUploadSubmit();
    }

    @Inject(method={"execute0"}, at={@At(value="INVOKE", target="Lorg/lwjgl/opencl/CL12;clEnqueueNDRangeKernel(JJILorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I")}, remap=false, require=0)
    private void plaincraft$beginKernelSubmit(CallbackInfoReturnable<CompletableFuture<Void>> callbackInfoReturnable) {
        PipelineTelemetry.beginOpenCLKernelSubmit();
    }

    @Inject(method={"execute0"}, at={@At(value="INVOKE", target="Lorg/lwjgl/opencl/CL12;clEnqueueNDRangeKernel(JJILorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I", shift=At.Shift.AFTER)}, remap=false, require=0)
    private void plaincraft$finishKernelSubmit(CallbackInfoReturnable<CompletableFuture<Void>> callbackInfoReturnable) {
        PipelineTelemetry.finishOpenCLKernelSubmit();
    }

    @Inject(method={"execute0"}, at={@At(value="INVOKE", target="Lorg/lwjgl/opencl/CL12;clEnqueueReadBuffer(JJZJLjava/nio/IntBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I"), @At(value="INVOKE", target="Lorg/lwjgl/opencl/CL12;clEnqueueReadBuffer(JJZJLjava/nio/ByteBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I")}, remap=false, require=0)
    private void plaincraft$beginReadbackSubmit(CallbackInfoReturnable<CompletableFuture<Void>> callbackInfoReturnable) {
        PipelineTelemetry.beginOpenCLReadbackSubmit();
    }

    @Inject(method={"execute0"}, at={@At(value="INVOKE", target="Lorg/lwjgl/opencl/CL12;clEnqueueReadBuffer(JJZJLjava/nio/IntBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I", shift=At.Shift.AFTER), @At(value="INVOKE", target="Lorg/lwjgl/opencl/CL12;clEnqueueReadBuffer(JJZJLjava/nio/ByteBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/PointerBuffer;)I", shift=At.Shift.AFTER)}, remap=false, require=0)
    private void plaincraft$finishReadbackSubmit(CallbackInfoReturnable<CompletableFuture<Void>> callbackInfoReturnable) {
        PipelineTelemetry.finishOpenCLReadbackSubmit();
    }

    @Inject(method={"writeBiomes", "genBiomesFallback"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$beginBiomeCopy(CallbackInfo callbackInfo) {
        PipelineTelemetry.beginOpenCLBiomeCopy();
    }

    @Inject(method={"writeBiomes", "genBiomesFallback"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$finishBiomeCopy(CallbackInfo callbackInfo) {
        PipelineTelemetry.finishOpenCLBiomeCopy();
    }

    @Inject(method={"writeBlocks"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$beginBlockCopy(CallbackInfo callbackInfo) {
        PipelineTelemetry.beginOpenCLBlockCopy();
    }

    @Inject(method={"writeBlocks"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$finishBlockCopy(CallbackInfo callbackInfo) {
        PipelineTelemetry.finishOpenCLBlockCopy();
    }
}

