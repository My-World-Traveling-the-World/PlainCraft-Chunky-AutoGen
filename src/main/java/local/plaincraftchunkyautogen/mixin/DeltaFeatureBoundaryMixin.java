package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.DeltaFeatureBoundaryGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"net.minecraft.class_5154"},
   remap = false
)
public abstract class DeltaFeatureBoundaryMixin {
   @Inject(
      method = {"method_13151"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$beginBoundary(FeaturePlaceContext<?> var1, CallbackInfoReturnable<Boolean> var2) {
      DeltaFeatureBoundaryGuard.begin(var1);
   }

   @ModifyArg(
      method = {"method_13151"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_5154;method_13153(Lnet/minecraft/class_1945;Lnet/minecraft/class_2338;Lnet/minecraft/class_2680;)V"
      ),
      index = 1,
      remap = false,
      require = 0
   )
   private BlockPos plaincraft$clampDeltaPosition(BlockPos var1) {
      return (BlockPos)DeltaFeatureBoundaryGuard.clamp(var1);
   }

   @Inject(
      method = {"method_13151"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$endBoundary(FeaturePlaceContext<?> var1, CallbackInfoReturnable<Boolean> var2) {
      DeltaFeatureBoundaryGuard.end();
   }
}
