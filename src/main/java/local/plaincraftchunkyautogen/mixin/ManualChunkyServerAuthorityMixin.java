package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import local.plaincraftchunkyautogen.ManualChunkyAuthority;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"},
   remap = false
)
public abstract class ManualChunkyServerAuthorityMixin {
   @Inject(
      method = {"cancelManualTask"},
      at = {@At("HEAD")},
      require = 0
   )
   private void plaincraft$cancelRoadReadyQueue(@Coerce Object var1, CallbackInfoReturnable<Integer> var2) {
      ChunkyRoadAwareCoordinator.cancelPending();
   }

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
