/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.gen.Invoker
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.Redirect
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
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
@Mixin(targets={"me.cortex.voxy.common.world.service.VoxelIngestService"}, remap=false)
public abstract class VoxyIngestBackpressureMixin {
    @Shadow(remap=false)
    public abstract int getTaskCount();

    @Invoker(value="processJob", remap=false)
    protected abstract void plaincraft$invokeProcessJob();

    @Inject(method={"enqueueIngest"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$applyChunkyBackpressure(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
        VoxyChunkyBackpressure.beforeChunkyIngest(this::getTaskCount);
    }

    @Inject(method={"enqueueIngest"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$releaseChunkyAdmission(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
        VoxyChunkyBackpressure.afterChunkyIngest();
    }

    @Redirect(method={"enqueueIngest", "rawIngest0"}, at=@At(value="INVOKE", target="Lme/cortex/voxy/common/thread/Service;execute()V"), remap=false, require=0)
    private void plaincraft$batchIngestDispatch(@Coerce Object object) {
        VoxyIngestBatchScheduler.submit(this, object);
    }

    @Inject(method={"getTaskCount"}, at={@At(value="RETURN")}, cancellable=true, remap=false, require=0)
    private void plaincraft$includePendingIngestDispatches(CallbackInfoReturnable<Integer> callbackInfoReturnable) {
        callbackInfoReturnable.setReturnValue((Object)(callbackInfoReturnable.getReturnValueI() + VoxyIngestBatchScheduler.pending(this)));
    }

    @Inject(method={"processJob"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$timeIngestJob(CallbackInfo callbackInfo) {
        VoxyIngestBatchScheduler.processStarted();
    }

    @Inject(method={"processJob"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$finishIngestJob(CallbackInfo callbackInfo) {
        VoxyIngestBatchScheduler.processFinished(this, this::plaincraft$invokeProcessJob);
    }

    @Inject(method={"shutdown"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$flushPendingIngestDispatches(CallbackInfo callbackInfo) {
        VoxyIngestBatchScheduler.flushOwner(this);
    }
}

