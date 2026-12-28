package local.plaincraftchunkyautogen.mixin;

import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import local.plaincraftchunkyautogen.VoxyChunkReleaseGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(
   targets = {"org.popcraft.chunky.platform.FabricWorld"},
   remap = false
)
public abstract class FabricWorldChunkReleaseMixin {
   // 原回调持有本次加载的区块票，保留它和原执行器，只调整释放时机。
   @ModifyArg(
      method = "getChunkAtAsync(II)Ljava/util/concurrent/CompletableFuture;",
      at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;whenCompleteAsync(Ljava/util/function/BiConsumer;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"),
      index = 0,
      require = 1
   )
   private BiConsumer<Void, Throwable> plaincraft$releaseAfterVoxyAcknowledgement(
      BiConsumer<Void, Throwable> release, Executor server
   ) {
      return VoxyChunkReleaseGate.afterIngest(release, server);
   }
}
