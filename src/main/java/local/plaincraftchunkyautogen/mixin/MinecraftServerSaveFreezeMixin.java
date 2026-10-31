package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"net.minecraft.server.MinecraftServer"},
   remap = false
)
public abstract class MinecraftServerSaveFreezeMixin {
   @Inject(
      method = {"method_3723(ZZZ)Z"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$delayRoutineAutosave(boolean var1, boolean var2, boolean var3, CallbackInfoReturnable<Boolean> var4) {
      PregenerationFreeze.observeServer(this);
      if (PregenerationFreeze.delayRoutineSave(var2, var3)) {
         var4.setReturnValue(true);
      }
   }
}
