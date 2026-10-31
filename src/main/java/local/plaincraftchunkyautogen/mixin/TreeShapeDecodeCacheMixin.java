package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.TreeShapeDecodeCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(
   targets = {"tannyjung.tanshugetrees_handcode.systems.Caches$TreeShape"},
   remap = false
)
public abstract class TreeShapeDecodeCacheMixin {
   @Redirect(
      method = {"getTreeShapeSize", "getTreeShapeBlockCount", "getTreeShapeData"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_handcode/systems/Caches$TreeShape;getTreeShape(Ljava/lang/String;)V"
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$decodeOnce(String var0) {
      TreeShapeDecodeCache.ensureDecoded(var0);
   }
}
