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
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import java.nio.ByteBuffer;
import local.plaincraftchunkyautogen.TreePlacerRegionIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer$Data"}, remap=false)
public abstract class TreePlacerRegionIndexMixin {
    @Inject(method={"get"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private static void plaincraft$regionIndex(String string, @Coerce Object object, CallbackInfoReturnable<ByteBuffer> callbackInfoReturnable) {
        callbackInfoReturnable.setReturnValue((Object)TreePlacerRegionIndex.get(string, object));
    }

    @Inject(method={"clear"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private static void plaincraft$keepVersionedRegionIndexes(CallbackInfo callbackInfo) {
        callbackInfo.cancel();
    }
}

