package local.plaincraftchunkyautogen.mixin;

import java.lang.reflect.Field;
import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import org.popcraft.chunky.platform.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"org.popcraft.chunky.GenerationTask"},
   remap = false
)
public abstract class ChunkyRegionCacheWorldMixin {
   @Inject(
      method = {"<init>"},
      at = {@At("TAIL")},
      remap = false,
      require = 0
   )
   private void plaincraft$bindWorldForIndex(CallbackInfo var1) {
      if (!ChunkyGeneratedIndex.isBound()) {
         Object var2 = readSelectionWorld(this);
         if (var2 != null) {
            ChunkyGeneratedIndex.bindWorldFromChunkyWorld(var2);
         }
      }
   }

   private static Object readSelectionWorld(Object var0) {
      for (Class var1 = var0.getClass(); var1 != null; var1 = var1.getSuperclass()) {
         for (Field var5 : var1.getDeclaredFields()) {
            if (var5.getType().getName().equals("org.popcraft.chunky.Selection")) {
               try {
                  var5.setAccessible(true);
                  Object var6 = var5.get(var0);
                  if (var6 != null) {
                     Object var7 = var6.getClass().getMethod("world").invoke(var6);
                     if (var7 instanceof World) {
                        return var7;
                     }
                  }
               } catch (Throwable var8) {
               }
            }
         }
      }

      return null;
   }
}
