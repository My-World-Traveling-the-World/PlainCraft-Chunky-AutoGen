package local.plaincraftchunkyautogen.mixin;

import java.util.function.BooleanSupplier;
import local.plaincraftchunkyautogen.ChunkyRuntimeSafety;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.minecraft.server.MinecraftServer"},
   remap = false
)
public abstract class MinecraftServerSafetyMixin {
   @Inject(
      method = {"method_3748(Ljava/util/function/BooleanSupplier;)V"},
      at = {@At("HEAD")},
      remap = false,
      require = 1
   )
   private void plaincraft$observeServer(BooleanSupplier var1, CallbackInfo var2) {
      ChunkyRuntimeSafety.observeServer(this);
   }
}
