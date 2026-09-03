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

import java.util.function.BooleanSupplier;
import local.plaincraftchunkyautogen.ChunkyRuntimeSafety;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"net.minecraft.server.MinecraftServer"}, remap=false)
public abstract class MinecraftServerSafetyMixin {
    @Inject(method={"method_3748(Ljava/util/function/BooleanSupplier;)V"}, at={@At(value="HEAD")}, remap=false, require=1)
    private void plaincraft$observeServer(BooleanSupplier booleanSupplier, CallbackInfo callbackInfo) {
        ChunkyRuntimeSafety.observeServer(this);
    }
}

