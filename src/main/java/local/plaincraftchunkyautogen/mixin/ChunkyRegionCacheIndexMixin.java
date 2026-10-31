package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"org.popcraft.chunky.util.RegionCache$WorldState"},
   remap = false
)
public abstract class ChunkyRegionCacheIndexMixin {
   @Inject(
      method = {"isGenerated"},
      at = {@At("RETURN")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$consultPersistentIndex(int var1, int var2, CallbackInfoReturnable<Boolean> var3) {
      if (!Boolean.TRUE.equals(var3.getReturnValue())) {
         Boolean var4 = ChunkyGeneratedIndex.cachedForSkip(var1, var2);
         if (var4 != null) {
            ChunkyGeneratedIndex.noteServedFromDiskIndex();
            var3.setReturnValue(Boolean.TRUE);
         }
      }
   }
}
