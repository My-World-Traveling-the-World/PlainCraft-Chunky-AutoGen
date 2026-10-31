package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.minecraft.class_702"},
   remap = false
)
public abstract class ParticleFreezeMixin {
   @Inject(
      method = {"method_3057()V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$pauseParticles(CallbackInfo var1) {
      if (PregenerationFreeze.active()) {
         var1.cancel();
      }
   }
}
