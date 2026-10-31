package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import local.plaincraftchunkyautogen.StartupCompletionCoordinator;
import local.plaincraftchunkyautogen.StartupTaskScheduleState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"},
   remap = false
)
public abstract class StartupCompletionMixin {
   @Inject(
      method = {"onEndServerTick"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 1
   )
   private void plaincraft$disableConsumedAutomaticScheduler(@Coerce Object var1, CallbackInfo var2) {
      ChunkyRoadAwareCoordinator.onServerTick(var1);
      if (StartupCompletionCoordinator.disableAutomaticSchedulerIfConsumed(this, var1)) {
         var2.cancel();
      }
   }

   @Redirect(
      method = {"onEndServerTick"},
      at = @At(
         value = "INVOKE",
         target = "Llocal/plaincraftchunkyautogen/PlainCraftChunkyAutoGen;markStartupCompletedForSave(Lnet/minecraft/server/MinecraftServer;Ljava/lang/String;)V"
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$deferStartupCompletion(@Coerce Object var0, @Coerce Object var1, String var2) {
      if (!StartupTaskScheduleState.isStartupDeferred(var0)) {
         StartupCompletionCoordinator.defer(var0, var1, var2);
      }
   }

   @Inject(
      method = {"onEndServerTick"},
      at = {@At("TAIL")},
      remap = false,
      require = 1
   )
   private void plaincraft$rearmDeferredStartup(@Coerce Object var1, CallbackInfo var2) {
      if (StartupTaskScheduleState.consumeStartupDeferred(this)) {
         StartupCompletionCoordinator.rearmStartupAfterBlockedTask(this, 60);
      }
   }
}
