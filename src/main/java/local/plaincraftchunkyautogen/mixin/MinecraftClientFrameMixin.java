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

import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.VoxyBackgroundMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"net.minecraft.class_310"}, remap=false)
public abstract class MinecraftClientFrameMixin {
    @Inject(method={"method_1523(Z)V"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$recordFrame(boolean bl, CallbackInfo callbackInfo) {
        AdaptiveChunkController.onClientFrame(this);
        VoxyBackgroundMode.onClientFrame();
    }
}

