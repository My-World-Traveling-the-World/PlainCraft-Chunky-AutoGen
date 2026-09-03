/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Mutable
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import java.lang.reflect.Array;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGenModMenu$Preset"}, remap=false)
public abstract class AutomaticChunkyPresetMixin {
    @Shadow
    @Final
    @Mutable
    private String key;
    @Shadow
    @Final
    @Mutable
    private String label;
    @Shadow
    @Final
    @Mutable
    private String summary;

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
        this.key = "auto";
        this.label = "\u81ea\u52a8";
        this.summary = "\u6839\u636e\u5f53\u524d\u786c\u4ef6\u548c\u8fd0\u884c\u538b\u529b\u81ea\u52a8\u51b3\u5b9a\u5e76\u53d1\u3002";
    }

    @Inject(method={"toString"}, at={@At(value="HEAD")}, cancellable=true)
    private void plaincraft$automaticToString(CallbackInfoReturnable<String> callbackInfoReturnable) {
        callbackInfoReturnable.setReturnValue((Object)"\u81ea\u52a8");
    }
}

