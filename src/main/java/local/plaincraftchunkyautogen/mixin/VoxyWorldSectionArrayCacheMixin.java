/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.Constant
 *  org.spongepowered.asm.mixin.injection.ModifyConstant
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyMemoryTuning;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets={"me.cortex.voxy.common.world.WorldSection"}, remap=false)
public abstract class VoxyWorldSectionArrayCacheMixin {
    @ModifyConstant(method={"_releaseArray"}, constant={@Constant(intValue=400)}, remap=false, require=0)
    private int plaincraft$replaceArrayReuseCache(int n) {
        return VoxyMemoryTuning.arrayReuseCacheSections();
    }
}

