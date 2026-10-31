package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"org.popcraft.chunky.util.RegionCache$WorldState"},
   remap = false
)
public abstract class ChunkyRegionCacheRecordMixin {
   @Inject(
      method = {"setGenerated"},
      at = {@At("TAIL")},
      remap = false,
      require = 0
   )
   private void plaincraft$recordGenerated(int var1, int var2, CallbackInfo var3) {
      ChunkyGeneratedIndex.confirm(var1, var2);
   }
}
