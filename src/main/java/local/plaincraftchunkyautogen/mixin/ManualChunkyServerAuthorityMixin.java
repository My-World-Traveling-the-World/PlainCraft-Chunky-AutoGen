package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ManualChunkyAuthority;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"},
   remap = false
)
public abstract class ManualChunkyServerAuthorityMixin {
   @ModifyVariable(
      method = {"scheduleManualTask"},
      at = @At("HEAD"),
      argsOnly = true,
      index = 3,
      require = 1
   )
   private int plaincraft$resolveManualProfileOnServer(int var1) {
      return ManualChunkyAuthority.resolveProfileFromDisk(var1);
   }
}
