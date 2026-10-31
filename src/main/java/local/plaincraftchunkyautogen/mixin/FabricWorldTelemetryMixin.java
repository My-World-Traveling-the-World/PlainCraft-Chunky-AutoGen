package local.plaincraftchunkyautogen.mixin;

import java.util.concurrent.CompletableFuture;
import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"org.popcraft.chunky.platform.FabricWorld"},
   remap = false
)
public abstract class FabricWorldTelemetryMixin {
   @Inject(
      method = {"isChunkGenerated"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$generatedFastPath(int var1, int var2, CallbackInfoReturnable<CompletableFuture<Boolean>> var3) {
      ChunkyGeneratedIndex.rememberChunkyWorld(this);
      ChunkyGeneratedIndex.noteFastPathInvocation();
      ChunkyGeneratedIndex.bindWorldFromChunkyWorld(this);
      Boolean var4 = ChunkyGeneratedIndex.cached(var1, var2);
      if (var4 != null) {
         var3.setReturnValue(CompletableFuture.completedFuture(var4));
      }
   }

   @Inject(
      method = {"isChunkGenerated"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$beginStatusQuery(int var1, int var2, CallbackInfoReturnable<CompletableFuture<Boolean>> var3) {
      PipelineTelemetry.beginChunkStatusQuery();
   }

   @Inject(
      method = {"isChunkGenerated"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$finishStatusQuery(int var1, int var2, CallbackInfoReturnable<CompletableFuture<Boolean>> var3) {
      PipelineTelemetry.finishChunkStatusQuery((CompletableFuture<Boolean>)var3.getReturnValue());
      CompletableFuture var4 = (CompletableFuture)var3.getReturnValue();
      if (var4 != null) {
         var4.whenComplete((var2x, var3x) -> {
            if (var3x == null && Boolean.TRUE.equals(var2x)) {
               ChunkyGeneratedIndex.confirm(var1, var2);
            }
         });
      }
   }
}
