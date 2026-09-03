/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.ModifyVariable
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import local.plaincraftchunkyautogen.ManualChunkyAuthority;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"}, remap=false)
public abstract class ManualChunkyServerAuthorityMixin {
    @Inject(method={"cancelManualTask"}, at={@At(value="HEAD")}, require=0)
    private void plaincraft$cancelRoadReadyQueue(@Coerce Object object, CallbackInfoReturnable<Integer> callbackInfoReturnable) {
        ChunkyRoadAwareCoordinator.cancelPending();
    }

    @ModifyVariable(method={"scheduleManualTask"}, at=@At(value="HEAD"), argsOnly=true, index=3, require=1)
    private int plaincraft$resolveManualProfileOnServer(int n) {
        return ManualChunkyAuthority.resolveProfileFromDisk(n);
    }
}

