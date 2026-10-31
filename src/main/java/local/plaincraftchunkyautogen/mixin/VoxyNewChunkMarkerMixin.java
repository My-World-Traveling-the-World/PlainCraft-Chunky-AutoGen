package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyNewChunkIngestTracker;
import org.popcraft.chunky.util.ChunkCoordinate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"org.popcraft.chunky.GenerationTask"},
   remap = false
)
public abstract class VoxyNewChunkMarkerMixin {
   @Inject(
      method = {"lambda$run$0(Lorg/popcraft/chunky/util/ChunkCoordinate;Ljava/lang/Boolean;)Ljava/util/concurrent/CompletionStage;"},
      at = {@At("HEAD")},
      remap = false,
      require = 1
   )
   private void plaincraft$markNewChunk(ChunkCoordinate var1, Boolean var2, CallbackInfoReturnable<Object> var3) {
      if (Boolean.FALSE.equals(var2)) {
         VoxyNewChunkIngestTracker.markNewChunk(var1.x(), var1.z());
      }
   }
}
