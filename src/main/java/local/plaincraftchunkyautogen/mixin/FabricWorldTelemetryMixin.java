/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import java.util.concurrent.CompletableFuture;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"org.popcraft.chunky.platform.FabricWorld"}, remap=false)
public abstract class FabricWorldTelemetryMixin {
    @Inject(method={"isChunkGenerated"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$beginStatusQuery(int n, int n2, CallbackInfoReturnable<CompletableFuture<Boolean>> callbackInfoReturnable) {
        PipelineTelemetry.beginChunkStatusQuery();
    }

    @Inject(method={"isChunkGenerated"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$finishStatusQuery(int n, int n2, CallbackInfoReturnable<CompletableFuture<Boolean>> callbackInfoReturnable) {
        PipelineTelemetry.finishChunkStatusQuery((CompletableFuture)callbackInfoReturnable.getReturnValue());
    }
}

