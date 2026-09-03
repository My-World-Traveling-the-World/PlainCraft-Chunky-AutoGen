/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.Redirect
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import local.plaincraftchunkyautogen.StartupCompletionCoordinator;
import local.plaincraftchunkyautogen.StartupTaskScheduleState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"}, remap=false)
public abstract class StartupCompletionMixin {
    @Inject(method={"onEndServerTick"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=1)
    private void plaincraft$disableConsumedAutomaticScheduler(@Coerce Object object, CallbackInfo callbackInfo) {
        ChunkyRoadAwareCoordinator.onServerTick(object);
        if (StartupCompletionCoordinator.disableAutomaticSchedulerIfConsumed(this, object)) {
            callbackInfo.cancel();
        }
    }

    @Redirect(method={"onEndServerTick"}, at=@At(value="INVOKE", target="Llocal/plaincraftchunkyautogen/PlainCraftChunkyAutoGen;markStartupCompletedForSave(Lnet/minecraft/server/MinecraftServer;Ljava/lang/String;)V"), remap=false, require=0)
    private static void plaincraft$deferStartupCompletion(@Coerce Object object, @Coerce Object object2, String string) {
        if (StartupTaskScheduleState.isStartupDeferred(object)) {
            return;
        }
        StartupCompletionCoordinator.defer(object, object2, string);
    }

    @Inject(method={"onEndServerTick"}, at={@At(value="TAIL")}, remap=false, require=1)
    private void plaincraft$rearmDeferredStartup(@Coerce Object object, CallbackInfo callbackInfo) {
        if (StartupTaskScheduleState.consumeStartupDeferred(this)) {
            StartupCompletionCoordinator.rearmStartupAfterBlockedTask(this, 60);
        }
    }
}

