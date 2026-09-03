/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.ModifyArg
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyServiceTuning;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets={"me.cortex.voxy.common.world.service.VoxelIngestService"}, remap=false)
public abstract class VoxyIngestServiceWeightMixin {
    @ModifyArg(method={"<init>"}, at=@At(value="INVOKE", target="Lme/cortex/voxy/common/thread/ServiceManager;createServiceNoCleanup(Ljava/util/function/Supplier;JLjava/lang/String;)Lme/cortex/voxy/common/thread/Service;"), index=1, require=0)
    private long plaincraft$balanceIngestWeight(long l) {
        return VoxyServiceTuning.ingestWeight(l);
    }
}

