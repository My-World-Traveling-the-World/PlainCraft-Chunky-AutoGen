package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.minecraft.class_3218"},
   remap = false
)
public abstract class ServerWorldWeatherFreezeMixin {
   @Inject(
      method = {"method_39501()V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$freezeWeather(CallbackInfo var1) {
      if (PregenerationFreeze.active()) {
         var1.cancel();
      }
   }

   @Inject(
      method = {"method_29202(ZZ)V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$freezeSpawners(boolean var1, boolean var2, CallbackInfo var3) {
      if (PregenerationFreeze.active()) {
         var3.cancel();
      }
   }
}
