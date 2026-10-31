package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.IntegratedServerPauseBridge;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(
   targets = {"net.minecraft.class_1132"},
   remap = false
)
public abstract class IntegratedServerPauseMixin {
   @Redirect(
      method = {"method_3748(Ljava/util/function/BooleanSupplier;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_310;method_1493()Z"
      ),
      remap = false,
      require = 1
   )
   private boolean plaincraft$keepServerRunningDuringChunky(Minecraft var1) {
      return IntegratedServerPauseBridge.resolveServerPaused(var1.isPaused());
   }
}
