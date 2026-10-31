package local.plaincraftchunkyautogen.mixin;

import java.util.concurrent.CompletableFuture;
import local.plaincraftchunkyautogen.ChunkStatusStageTelemetry;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ChunkStep.class})
public abstract class ChunkStatusStageTelemetryMixin {
   @Inject(
      method = {"method_60560"},
      at = {@At("HEAD")}
   )
   private void plaincraft$beginChunkStatusTelemetry(
      WorldGenContext var1, StaticCache2D<GenerationChunkHolder> var2, ChunkAccess var3, CallbackInfoReturnable<CompletableFuture<ChunkAccess>> var4
   ) {
      ChunkStatusStageTelemetry.begin((ChunkStep)(Object)this, var3);
   }

   @Inject(
      method = {"method_60560"},
      at = {@At("RETURN")}
   )
   private void plaincraft$finishChunkStatusTelemetry(
      WorldGenContext var1, StaticCache2D<GenerationChunkHolder> var2, ChunkAccess var3, CallbackInfoReturnable<CompletableFuture<ChunkAccess>> var4
   ) {
      ChunkStatusStageTelemetry.finish((CompletableFuture<?>)var4.getReturnValue());
   }
}
