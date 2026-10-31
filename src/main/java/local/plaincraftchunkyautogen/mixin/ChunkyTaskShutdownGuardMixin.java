package local.plaincraftchunkyautogen.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"},
   remap = false
)
public abstract class ChunkyTaskShutdownGuardMixin {
   @Inject(
      method = {"scheduleChunkyTask(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/class_3218;Ljava/lang/String;DDLjava/lang/String;II)V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 1
   )
   private void plaincraft$rejectTaskDuringShutdown(
      MinecraftServer var1, ServerLevel var2, String var3, double var4, double var6, String var8, int var9, int var10, CallbackInfo var11
   ) {
      if (!var1.isRunning() || var1.isShutdown()) {
         System.err.println("[PlainCraft Chunky AutoGen] Rejected Chunky task during server shutdown: phase=" + var8 + ", world=" + var3 + ".");
         var11.cancel();
      }
   }
}
