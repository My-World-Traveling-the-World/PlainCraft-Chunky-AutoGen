package local.plaincraftchunkyautogen.mixin;

import java.util.Map;
import local.plaincraftchunkyautogen.SynchronizedCacheMapView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"tannyjung.tanshugetrees_core.outside.CacheManager$DataShort"},
   remap = false
)
public abstract class HugeTreeDataShortCacheMixin {
   @Shadow(
      remap = false
   )
   @Final
   private static Object lock_array;

   @Inject(
      method = {"getArray"},
      at = {@At("RETURN")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private static void plaincraft$synchronizeArrayReads(String var0, CallbackInfoReturnable<Map<String, short[]>> var1) {
      var1.setReturnValue(SynchronizedCacheMapView.wrap((Map)var1.getReturnValue(), lock_array));
   }
}
