/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyNodeRequestDeduplicator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"me.cortex.voxy.client.core.rendering.hierachical.NodeManager"}, remap=false)
public abstract class VoxyNodeRequestDedupMixin {
    @Inject(method={"processRequest"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private void plaincraft$deduplicateNodeRequest(long l, CallbackInfo callbackInfo) {
        if (!VoxyNodeRequestDeduplicator.shouldProcess(this, l)) {
            callbackInfo.cancel();
        }
    }
}

