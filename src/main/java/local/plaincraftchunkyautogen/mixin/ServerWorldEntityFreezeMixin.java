/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"net.minecraft.class_3218"}, remap=false)
public abstract class ServerWorldEntityFreezeMixin {
    @Inject(method={"method_18762(Lnet/minecraft/class_1297;)V"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private void plaincraft$freezeNonPlayerEntities(@Coerce Object object, CallbackInfo callbackInfo) {
        if (!PregenerationFreeze.shouldTickEntity(object)) {
            callbackInfo.cancel();
        }
    }
}

