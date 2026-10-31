package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.BlockAttachedEntityRepair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.minecraft.class_9691"},
   remap = false
)
public abstract class BlockAttachedEntityRepairMixin {
   @Inject(
      method = {"method_5749"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$repairInvalidAnchor(@Coerce Object var1, CallbackInfo var2) {
      BlockAttachedEntityRepair.repair(this, var1);
   }
}
