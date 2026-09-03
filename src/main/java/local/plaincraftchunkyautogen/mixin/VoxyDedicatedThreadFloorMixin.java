/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.ModifyArg
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyMemoryTuning;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets={"me.cortex.voxy.client.VoxyClientInstance"}, remap=false)
public abstract class VoxyDedicatedThreadFloorMixin {
    @ModifyArg(method={"updateDedicatedThreads"}, at=@At(value="INVOKE", target="Lme/cortex/voxy/client/VoxyClientInstance;setNumThreads(I)V"), index=0, remap=false, require=0)
    private int plaincraft$keepDedicatedWorkers(int n) {
        return VoxyMemoryTuning.clampDedicatedThreads(n);
    }
}

