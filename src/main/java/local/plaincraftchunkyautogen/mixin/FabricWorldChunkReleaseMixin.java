package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyChunkReleaseGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"org.popcraft.chunky.platform.FabricWorld"},
   remap = false
)
public abstract class FabricWorldChunkReleaseMixin {
   @Inject(
      method = {"lambda$getChunkAtAsync$9"},
      at = {@At("HEAD")},
      cancellable = false,
      remap = false,
      require = 1
   )
   private static void plaincraft$releaseAfterVoxyAcknowledgement(@Coerce Object var0, @Coerce Object var1, Void var2, Throwable var3, CallbackInfo var4) {
      if (var3 == null) {
         VoxyChunkReleaseGate.releaseAfterAck(var0, var1);
      } else {
         VoxyChunkReleaseGate.releaseNow(var0, var1);
      }
   }
}
