package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyMemoryTuning;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(
   targets = {"me.cortex.voxy.client.VoxyClientInstance"},
   remap = false
)
public abstract class VoxyDedicatedThreadFloorMixin {
   // Voxy 0.2.15 的第一处调用已扣除 Sodium 可借用的构建线程，第二处为独立运行。
   @ModifyArg(
      method = {"updateDedicatedThreads"},
      at = @At(
         value = "INVOKE",
         target = "Lme/cortex/voxy/client/VoxyClientInstance;setNumThreads(I)V",
         ordinal = 0
      ),
      index = 0,
      remap = false,
      require = 0
   )
   private int plaincraft$shareSodiumWorkers(int dedicated) {
      return VoxyMemoryTuning.dedicatedThreads(dedicated, true);
   }

   @ModifyArg(
      method = {"updateDedicatedThreads"},
      at = @At(
         value = "INVOKE",
         target = "Lme/cortex/voxy/client/VoxyClientInstance;setNumThreads(I)V",
         ordinal = 1
      ),
      index = 0,
      remap = false,
      require = 0
   )
   private int plaincraft$keepDedicatedWorkers(int var1) {
      return VoxyMemoryTuning.dedicatedThreads(var1, false);
   }
}
