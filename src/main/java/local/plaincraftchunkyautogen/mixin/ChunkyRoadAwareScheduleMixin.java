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

import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"}, remap=false)
public abstract class ChunkyRoadAwareScheduleMixin {
    @Inject(method={"scheduleChunkyTask(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/class_3218;Ljava/lang/String;DDLjava/lang/String;II)V"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private void plaincraft$coordinateRoadReadiness(@Coerce Object object, @Coerce Object object2, String string, double d, double d2, String string2, int n, int n2, CallbackInfo callbackInfo) {
        if (ChunkyRoadAwareCoordinator.intercept(this, object, object2, string, d, d2, string2, n, n2)) {
            callbackInfo.cancel();
        }
    }
}

