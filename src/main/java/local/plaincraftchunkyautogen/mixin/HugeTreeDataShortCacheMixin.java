/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import java.util.Map;
import local.plaincraftchunkyautogen.SynchronizedCacheMapView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"tannyjung.tanshugetrees_core.outside.CacheManager$DataShort"}, remap=false)
public abstract class HugeTreeDataShortCacheMixin {
    @Shadow(remap=false)
    @Final
    private static Object lock_array;

    @Inject(method={"getArray"}, at={@At(value="RETURN")}, cancellable=true, remap=false, require=0)
    private static void plaincraft$synchronizeArrayReads(String string, CallbackInfoReturnable<Map<String, short[]>> callbackInfoReturnable) {
        callbackInfoReturnable.setReturnValue(SynchronizedCacheMapView.wrap((Map)callbackInfoReturnable.getReturnValue(), lock_array));
    }
}

