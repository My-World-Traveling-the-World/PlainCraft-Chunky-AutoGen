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

import local.plaincraftchunkyautogen.AdaptiveChunkController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"tannyjung.tanshugetrees_handcode.systems.living_mechanics.LivingMechanics$Loop"}, remap=false)
public abstract class HugeTreeLivingMechanicsMixin {
    @Inject(method={"runTick()V"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private static void plaincraft$pauseDuringChunky(CallbackInfo callbackInfo) {
        if (AdaptiveChunkController.shouldPauseHugeTreeLivingMechanics()) {
            callbackInfo.cancel();
        }
    }

    @Inject(method={"runSecond"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private static void plaincraft$pauseSecondScanDuringChunky(@Coerce Object object, CallbackInfo callbackInfo) {
        if (AdaptiveChunkController.shouldPauseHugeTreeLivingMechanics()) {
            callbackInfo.cancel();
        }
    }
}

