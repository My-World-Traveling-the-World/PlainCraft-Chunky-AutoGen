package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.minecraft.server.MinecraftServer"},
   remap = false
)
public abstract class MinecraftServerStopSaveMixin {
   @Inject(
      method = {"method_3782"},
      at = {@At("TAIL")},
      remap = false,
      require = 0
   )
   private void plaincraft$flushGeneratedIndex(CallbackInfo var1) {
      ChunkyGeneratedIndex.saveToDisk();
   }
}
