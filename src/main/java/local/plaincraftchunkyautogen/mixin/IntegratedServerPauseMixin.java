/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Redirect
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.IntegratedServerPauseBridge;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets={"net.minecraft.class_1132"}, remap=false)
public abstract class IntegratedServerPauseMixin {
    @Redirect(method={"method_3748(Ljava/util/function/BooleanSupplier;)V"}, at=@At(value="INVOKE", target="Lnet/minecraft/class_310;method_1493()Z"), remap=false, require=1)
    private boolean plaincraft$keepServerRunningDuringChunky(Minecraft minecraft) {
        return IntegratedServerPauseBridge.resolveServerPaused(minecraft.method_1493());
    }
}

