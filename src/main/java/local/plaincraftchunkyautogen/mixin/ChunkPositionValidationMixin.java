package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyRuntimeSafety;
import net.minecraft.ReportedException;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"net.minecraft.class_9820"},
   remap = false
)
public interface ChunkPositionValidationMixin {
   @Inject(
      method = {"method_60997(Lnet/minecraft/class_1923;Lnet/minecraft/class_1923;)Lnet/minecraft/class_148;"},
      at = {@At("HEAD")},
      remap = false,
      require = 1
   )
   private static void plaincraft$tripChunkyCorruptionFuse(ChunkPos var0, ChunkPos var1, CallbackInfoReturnable<ReportedException> var2) {
      ChunkyRuntimeSafety.onInvalidChunkPosition(var0, var1);
   }
}
