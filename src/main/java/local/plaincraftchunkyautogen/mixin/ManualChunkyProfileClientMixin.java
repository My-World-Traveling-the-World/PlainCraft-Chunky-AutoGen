package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ManualChunkyAuthority;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyManualScreen"},
   remap = false
)
public abstract class ManualChunkyProfileClientMixin {
   private static final String START_PREFIX = "plaincraftchunky start ";

   @ModifyArg(
      method = {"applySelectedAction"},
      at = @At(
         value = "INVOKE",
         target = "Llocal/plaincraftchunkyautogen/PlainCraftChunkyAutoGenClient;sendCommand(Ljava/lang/String;)V"
      ),
      index = 0,
      require = 1
   )
   private String plaincraft$submitServerProfile(String var1) {
      if (!var1.startsWith("plaincraftchunky start ")) {
         return var1;
      } else {
         int var2 = var1.lastIndexOf(32);
         if (var2 < "plaincraftchunky start ".length()) {
            return var1;
         } else {
            try {
               int var3 = Integer.parseInt(var1.substring(var2 + 1));
               int var4 = ManualChunkyAuthority.encodeLegacyWorkingCount(var3);
               return var1.substring(0, var2 + 1) + var4;
            } catch (NumberFormatException var5) {
               return var1;
            }
         }
      }
   }

   @ModifyArg(
      method = {"applySelectedAction"},
      at = @At(
         value = "INVOKE",
         target = "Llocal/plaincraftchunkyautogen/PlainCraftChunkyProgress;markTaskSubmitted(II)V"
      ),
      index = 1,
      require = 1
   )
   private int plaincraft$markServerResolvedConcurrency(int var1) {
      return 0;
   }
}
