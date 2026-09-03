/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Mutable
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Constant
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.ModifyConstant
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import java.lang.reflect.Array;
import local.plaincraftchunkyautogen.ManualPresetLimits;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyManualScreen$Preset"}, remap=false)
public abstract class ManualPresetMixin {
    @Shadow
    @Final
    @Mutable
    private String displayName;
    @Shadow
    @Final
    @Mutable
    private int workingCount;

    @Inject(method={"values"}, at={@At(value="RETURN")}, cancellable=true)
    private static void plaincraft$onlyAutomatic(CallbackInfoReturnable<Object> callbackInfoReturnable) {
        Object[] objectArray;
        Object object = callbackInfoReturnable.getReturnValue();
        if (object instanceof Object[] && (objectArray = (Object[])object).length > 1) {
            Object object2 = Array.newInstance(object.getClass().getComponentType(), 1);
            Array.set(object2, 0, objectArray[0]);
            callbackInfoReturnable.setReturnValue(object2);
        }
    }

    @Inject(method={"<init>"}, at={@At(value="TAIL")})
    private void plaincraft$automaticLabel(CallbackInfo callbackInfo) {
        this.displayName = "\u81ea\u52a8";
        this.workingCount = ManualPresetLimits.aggressive();
    }

    @ModifyConstant(method={"<clinit>"}, constant={@Constant(intValue=64)}, require=1)
    private static int plaincraft$playableWorkingCount(int n) {
        return ManualPresetLimits.playable();
    }

    @ModifyConstant(method={"<clinit>"}, constant={@Constant(intValue=128)}, require=1)
    private static int plaincraft$fastWorkingCount(int n) {
        return ManualPresetLimits.fast();
    }

    @ModifyConstant(method={"<clinit>"}, constant={@Constant(intValue=192)}, require=1)
    private static int plaincraft$aggressiveWorkingCount(int n) {
        return ManualPresetLimits.aggressive();
    }
}

