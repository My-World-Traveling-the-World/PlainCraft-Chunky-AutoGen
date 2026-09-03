/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"net.minecraft.class_1937"}, remap=false)
public abstract class ServerBlockEntityFreezeMixin {
    @Inject(method={"method_18471()V"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private void plaincraft$freezeServerBlockEntities(CallbackInfo callbackInfo) {
        if (PregenerationFreeze.shouldFreezeServerWorld(this)) {
            callbackInfo.cancel();
        }
    }
}

