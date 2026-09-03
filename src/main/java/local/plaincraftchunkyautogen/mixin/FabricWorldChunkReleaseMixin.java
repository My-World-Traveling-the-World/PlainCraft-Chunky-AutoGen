/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyChunkReleaseGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"org.popcraft.chunky.platform.FabricWorld"}, remap=false)
public abstract class FabricWorldChunkReleaseMixin {
    @Inject(method={"lambda$getChunkAtAsync$9"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private static void plaincraft$releaseAfterVoxyAcknowledgement(@Coerce Object object, @Coerce Object object2, Void void_, Throwable throwable, CallbackInfo callbackInfo) {
        if (throwable == null) {
            VoxyChunkReleaseGate.releaseAfterAck(object, object2);
            callbackInfo.cancel();
        }
    }
}

