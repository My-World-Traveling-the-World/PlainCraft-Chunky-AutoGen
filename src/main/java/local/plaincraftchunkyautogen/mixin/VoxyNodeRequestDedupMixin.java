package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyNodeRequestDeduplicator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"me.cortex.voxy.client.core.rendering.hierachical.NodeManager"},
   remap = false
)
public abstract class VoxyNodeRequestDedupMixin {
   @Inject(
      method = {"processRequest"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$deduplicateNodeRequest(long var1, CallbackInfo var3) {
      if (!VoxyNodeRequestDeduplicator.shouldProcess(this, var1)) {
         var3.cancel();
      }
   }
}
