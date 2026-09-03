/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.Redirect
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import java.util.concurrent.atomic.AtomicInteger;
import local.plaincraftchunkyautogen.C2MEOpenCLQoS;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"com.ishland.c2me.opts.accel.opencl.common.gen.OpenCLDevice"}, remap=false)
public abstract class C2MEOpenCLQueueMixin {
    @Inject(method={"borrowCommandQueue"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$beginBorrow(CallbackInfoReturnable<Object> callbackInfoReturnable) {
        PipelineTelemetry.beginOpenCLBorrow();
    }

    @Inject(method={"borrowCommandQueue"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$finishBorrow(CallbackInfoReturnable<Object> callbackInfoReturnable) {
        PipelineTelemetry.finishOpenCLBorrow();
    }

    @Redirect(method={"borrowCommandQueue"}, at=@At(value="INVOKE", target="Ljava/util/concurrent/atomic/AtomicInteger;get()I", ordinal=0), remap=false, require=0)
    private int plaincraft$applyAdaptiveQueueLimit(AtomicInteger atomicInteger) {
        return C2MEOpenCLQoS.filterAvailablePermits(atomicInteger.get());
    }
}

