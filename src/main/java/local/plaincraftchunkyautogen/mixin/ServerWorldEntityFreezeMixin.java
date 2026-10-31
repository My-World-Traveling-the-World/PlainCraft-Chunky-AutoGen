package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.minecraft.class_3218"},
   remap = false
)
public abstract class ServerWorldEntityFreezeMixin {
   @Inject(
      method = {"method_18762(Lnet/minecraft/class_1297;)V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$freezeNonPlayerEntities(@Coerce Object var1, CallbackInfo var2) {
      if (!PregenerationFreeze.shouldTickEntity(var1)) {
         var2.cancel();
      }
   }
}
