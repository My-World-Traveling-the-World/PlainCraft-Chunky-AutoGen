package local.plaincraftchunkyautogen.mixin;

import java.util.function.BooleanSupplier;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import local.plaincraftchunkyautogen.DetailedDetectionStateIndex;
import local.plaincraftchunkyautogen.PlayerChunkPriorityGuard;
import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.minecraft.server.MinecraftServer"},
   remap = false
)
public abstract class MinecraftServerTickMixin {
   @Unique
   private static final long PLAINCRAFT_INDEX_SAVE_INTERVAL_NANOS = 300000000000L;
   @Unique
   private long plaincraft$tickStartedNanos;
   @Unique
   private long plaincraft$lastIndexSaveNanos;

   @Inject(
      method = {"method_3748(Ljava/util/function/BooleanSupplier;)V"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private void plaincraft$startTick(BooleanSupplier var1, CallbackInfo var2) {
      PregenerationFreeze.observeServer(this);
      DetailedDetectionStateIndex.observeServer(this);
      PlayerChunkPriorityGuard.observeServer(this);
      this.plaincraft$tickStartedNanos = System.nanoTime();
   }

   @Inject(
      method = {"method_3748(Ljava/util/function/BooleanSupplier;)V"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private void plaincraft$finishTick(BooleanSupplier var1, CallbackInfo var2) {
      long var3 = this.plaincraft$tickStartedNanos;
      if (var3 != 0L) {
         AdaptiveChunkController.onServerTick(System.nanoTime() - var3);
      }

      long var5 = System.nanoTime();
      if (var5 - this.plaincraft$lastIndexSaveNanos >= 300000000000L) {
         this.plaincraft$lastIndexSaveNanos = var5;
         ChunkyGeneratedIndex.saveToDisk();
      }
   }
}
