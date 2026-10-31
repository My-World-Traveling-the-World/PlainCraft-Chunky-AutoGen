package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.minecraft.class_3767"},
   remap = false
)
public abstract class RaidManagerFreezeMixin {
   @Inject(
      method = {"method_16539()V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$freezeRaidsAndVillageActivity(CallbackInfo var1) {
      if (PregenerationFreeze.active()) {
         var1.cancel();
      }
   }
}
