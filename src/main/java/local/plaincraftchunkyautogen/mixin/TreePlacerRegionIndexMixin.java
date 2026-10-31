package local.plaincraftchunkyautogen.mixin;

import java.nio.ByteBuffer;
import local.plaincraftchunkyautogen.TreePlacerRegionIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer$Data"},
   remap = false
)
public abstract class TreePlacerRegionIndexMixin {
   @Inject(
      method = {"get"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private static void plaincraft$regionIndex(String var0, @Coerce Object var1, CallbackInfoReturnable<ByteBuffer> var2) {
      var2.setReturnValue(TreePlacerRegionIndex.get(var0, var1));
   }

   @Inject(
      method = {"clear"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private static void plaincraft$keepVersionedRegionIndexes(CallbackInfo var0) {
      var0.cancel();
   }
}
