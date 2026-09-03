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

import local.plaincraftchunkyautogen.PlayerChunkPriorityGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"net.minecraft.class_3244"}, remap=false)
public abstract class ServerPlayInteractionPriorityMixin {
    @Inject(method={"method_12066(Lnet/minecraft/class_2846;)V", "method_12046(Lnet/minecraft/class_2885;)V", "method_12065(Lnet/minecraft/class_2886;)V", "method_12052(Lnet/minecraft/class_2879;)V", "method_12062(Lnet/minecraft/class_2824;)V"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$prioritizeGameplayInteraction(@Coerce Object object, CallbackInfo callbackInfo) {
        PlayerChunkPriorityGuard.markInteraction();
    }
}

