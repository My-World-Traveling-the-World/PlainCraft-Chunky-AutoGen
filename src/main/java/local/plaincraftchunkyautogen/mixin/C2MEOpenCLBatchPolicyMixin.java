/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Mutable
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.C2MEOpenCLBatchPolicy;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"com.ishland.c2me.opts.accel.opencl.common.gen.CLServerBatchedBiomeNoiseContext"}, remap=false)
public abstract class C2MEOpenCLBatchPolicyMixin {
    @Shadow
    @Final
    @Mutable
    public static int BATCH_SIZE;
    @Shadow
    @Final
    @Mutable
    public static int BATCH_MASK;
    @Shadow
    @Final
    @Mutable
    public static int BATCH_SHIFT;

    @Inject(method={"<clinit>"}, at={@At(value="TAIL")}, remap=false, require=0)
    private static void plaincraft$selectHardwareBatch(CallbackInfo callbackInfo) {
        int n;
        BATCH_SIZE = n = C2MEOpenCLBatchPolicy.selectBatchSize(BATCH_SIZE);
        BATCH_MASK = n - 1;
        BATCH_SHIFT = Integer.bitCount(BATCH_MASK);
    }
}

