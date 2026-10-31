package local.plaincraftchunkyautogen.mixin;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"com.ethan.voxyworldgenv2.core.ChunkGenerationManager"},
   remap = false
)
public abstract class VoxyWorldGenCoordinatorMixin {
   @Inject(
      method = {"initialize"},
      at = {@At("TAIL")},
      remap = false,
      require = 0
   )
   private void plaincraft$coordinateWithChunky(CallbackInfo var1) {
      try {
         Method var2 = this.getClass().getMethod("setPauseCheck", BooleanSupplier.class);
         java.util.function.BooleanSupplier var4 = AdaptiveChunkController::shouldPauseAuxiliaryWorldgen;
         var2.invoke(this, var4);
         System.out.println("[PlainCraft Chunky AutoGen] Voxy WorldGen V2 coordinated with adaptive QoS.");
      } catch (ReflectiveOperationException var3) {
         System.err.println("[PlainCraft Chunky AutoGen] Unable to coordinate Voxy WorldGen V2: " + var3.getMessage());
      }
   }
}
