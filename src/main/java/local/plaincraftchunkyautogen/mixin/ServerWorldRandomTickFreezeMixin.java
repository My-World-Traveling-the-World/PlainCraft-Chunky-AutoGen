package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(
   targets = {"net.minecraft.class_3218"},
   remap = false
)
public abstract class ServerWorldRandomTickFreezeMixin {
   @ModifyVariable(
      method = {"method_18203(Lnet/minecraft/class_2818;I)V"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0,
      remap = false,
      require = 0
   )
   private int plaincraft$pauseRandomTicks(int var1) {
      return PregenerationFreeze.active() ? 0 : var1;
   }
}
