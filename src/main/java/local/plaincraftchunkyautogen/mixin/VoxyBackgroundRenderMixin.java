package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyBackgroundMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"me.cortex.voxy.client.core.VoxyRenderSystem"},
   remap = false
)
public abstract class VoxyBackgroundRenderMixin {
   @Inject(
      method = {"renderOpaque"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$skipBackgroundRendering(@Coerce Object var1, CallbackInfo var2) {
      if (VoxyBackgroundMode.shouldSkipRendering()) {
         var2.cancel();
      }
   }
}
