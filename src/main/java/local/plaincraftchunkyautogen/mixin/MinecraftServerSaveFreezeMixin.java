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

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.minecraft.server.MinecraftServer"}, remap=false)
public abstract class MinecraftServerSaveFreezeMixin {
    @Inject(method={"method_3723(ZZZ)Z"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private void plaincraft$delayRoutineAutosave(boolean bl, boolean bl2, boolean bl3, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
        PregenerationFreeze.observeServer(this);
        if (PregenerationFreeze.delayRoutineSave(bl2, bl3)) {
            callbackInfoReturnable.setReturnValue((Object)true);
        }
    }
}

