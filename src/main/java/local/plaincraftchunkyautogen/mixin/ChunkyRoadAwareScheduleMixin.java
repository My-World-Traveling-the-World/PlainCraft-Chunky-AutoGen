package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"},
   remap = false
)
public abstract class ChunkyRoadAwareScheduleMixin {
   @Inject(
      method = {"scheduleChunkyTask(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/class_3218;Ljava/lang/String;DDLjava/lang/String;II)V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private void plaincraft$coordinateRoadReadiness(
      @Coerce Object var1, @Coerce Object var2, String var3, double var4, double var6, String var8, int var9, int var10, CallbackInfo var11
   ) {
      if (ChunkyRoadAwareCoordinator.intercept(this, var1, var2, var3, var4, var6, var8, var9, var10)) {
         var11.cancel();
      }
   }
}
