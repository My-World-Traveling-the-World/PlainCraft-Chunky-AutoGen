package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyMemoryTuning;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(
   targets = {"me.cortex.voxy.common.world.WorldEngine"},
   remap = false
)
public abstract class VoxyWorldEngineCacheMixin {
   @ModifyConstant(
      method = {"<init>"},
      constant = {@Constant(
         intValue = 1024
      )},
      remap = false,
      require = 0
   )
   private int plaincraft$replaceSmallSecondaryCache(int var1) {
      return VoxyMemoryTuning.secondaryCacheSections();
   }

   @ModifyConstant(
      method = {"<init>"},
      constant = {@Constant(
         intValue = 2048
      )},
      remap = false,
      require = 0
   )
   private int plaincraft$replaceLargeSecondaryCache(int var1) {
      return VoxyMemoryTuning.secondaryCacheSections();
   }
}
