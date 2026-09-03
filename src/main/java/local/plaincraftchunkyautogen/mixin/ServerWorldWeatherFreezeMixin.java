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

@Mixin(targets={"net.minecraft.class_3218"}, remap=false)
public abstract class ServerWorldWeatherFreezeMixin {
    @Inject(method={"method_39501()V"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private void plaincraft$freezeWeather(CallbackInfo callbackInfo) {
        if (PregenerationFreeze.active()) {
            callbackInfo.cancel();
        }
    }

    @Inject(method={"method_29202(ZZ)V"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private void plaincraft$freezeSpawners(boolean bl, boolean bl2, CallbackInfo callbackInfo) {
        if (PregenerationFreeze.active()) {
            callbackInfo.cancel();
        }
    }
}

