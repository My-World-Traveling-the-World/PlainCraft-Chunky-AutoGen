package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"},
   remap = false
)
public abstract class ChunkyRoadAwareTickMixin {
   @Inject(
      method = {"onEndServerTick"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$roadReadyTick(@Coerce Object var1, CallbackInfo var2) {
      ChunkyRoadAwareCoordinator.onServerTick(var1);
   }
}
