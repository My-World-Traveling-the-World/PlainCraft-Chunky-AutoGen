/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.C2meRuntimeLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"com.ishland.flowsched.executor.WorkerThread"}, remap=false, priority=2000)
public abstract class C2meWorkerRuntimeLimiterMixin {
    @Inject(method={"pollTasks()Z"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$beforeTaskPoll(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
        C2meRuntimeLimiter.beforeTaskPoll();
    }

    @Inject(method={"pollTasks()Z"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$afterTaskPoll(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
        C2meRuntimeLimiter.afterTaskPoll();
    }
}

