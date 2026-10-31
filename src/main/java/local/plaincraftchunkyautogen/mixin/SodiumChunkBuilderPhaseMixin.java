package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.SodiumPhaseLimiter;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildContext;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkJob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(
   targets = {"net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkBuilder$WorkerRunnable"},
   remap = false
)
public abstract class SodiumChunkBuilderPhaseMixin {
   @Redirect(
      method = {"run()V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/executor/ChunkJob;execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;)V"
      ),
      require = 0
   )
   private void plaincraft$limitActiveSodiumBuilders(ChunkJob var1, ChunkBuildContext var2) {
      SodiumPhaseLimiter.acquire();

      try {
         var1.execute(var2);
      } finally {
         SodiumPhaseLimiter.release();
      }
   }
}
