/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.TreePlacerTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer"}, remap=false)
public abstract class TreePlacerTelemetryMixin {
    @Inject(method={"start"}, at={@At(value="HEAD")}, remap=false, require=0)
    private static void plaincraft$beginStart(CallbackInfo callbackInfo) {
        TreePlacerTelemetry.beginStart();
    }

    @Inject(method={"start"}, at={@At(value="RETURN")}, remap=false, require=0)
    private static void plaincraft$endStart(CallbackInfo callbackInfo) {
        TreePlacerTelemetry.endStart();
    }

    @Inject(method={"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"}, at={@At(value="HEAD")}, remap=false, require=0)
    private static void plaincraft$beginPlace(CallbackInfo callbackInfo) {
        TreePlacerTelemetry.beginPlace();
    }

    @Inject(method={"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"}, at={@At(value="RETURN")}, remap=false, require=0)
    private static void plaincraft$endPlace(CallbackInfo callbackInfo) {
        TreePlacerTelemetry.endPlace();
    }
}

