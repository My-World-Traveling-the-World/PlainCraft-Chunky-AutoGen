/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.popcraft.chunky.util.ChunkCoordinate
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyNewChunkIngestTracker;
import org.popcraft.chunky.util.ChunkCoordinate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"org.popcraft.chunky.GenerationTask"}, remap=false)
public abstract class VoxyNewChunkMarkerMixin {
    @Inject(method={"lambda$run$0(Lorg/popcraft/chunky/util/ChunkCoordinate;Ljava/lang/Boolean;)Ljava/util/concurrent/CompletionStage;"}, at={@At(value="HEAD")}, remap=false, require=1)
    private void plaincraft$markNewChunk(ChunkCoordinate chunkCoordinate, Boolean bl, CallbackInfoReturnable<Object> callbackInfoReturnable) {
        if (Boolean.FALSE.equals(bl)) {
            VoxyNewChunkIngestTracker.markNewChunk(chunkCoordinate.x(), chunkCoordinate.z());
        }
    }
}

