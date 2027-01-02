package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyNewChunkIngestTracker;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(
   targets = {"me.cortex.voxy.common.world.service.VoxelIngestService"},
   remap = false
)
public abstract class VoxyEmptySectionMixin {
   private static final String SHOULD_INGEST = "Lme/cortex/voxy/common/world/service/VoxelIngestService;shouldIngestSection(Lnet/minecraft/class_2826;III)Z";

   @Invoker(
      value = "shouldIngestSection",
      remap = false
   )
   private static boolean plaincraft$invokeShouldIngestSection(LevelChunkSection var0, int var1, int var2, int var3) {
      throw new AssertionError();
   }

   @Redirect(
      method = {"enqueueIngest"},
      at = @At(
         value = "INVOKE",
         target = "Lme/cortex/voxy/common/world/service/VoxelIngestService;shouldIngestSection(Lnet/minecraft/class_2826;III)Z",
         ordinal = 1
      ),
      remap = false,
      require = 1
   )
   private boolean plaincraft$filterNoLightingSubmission(LevelChunkSection var1, int var2, int var3, int var4) {
      return plaincraft$shouldSubmit(var1, var2, var3, var4);
   }

   @Redirect(
      method = {"enqueueIngest"},
      at = @At(
         value = "INVOKE",
         target = "Lme/cortex/voxy/common/world/service/VoxelIngestService;shouldIngestSection(Lnet/minecraft/class_2826;III)Z",
         ordinal = 2
      ),
      remap = false,
      require = 1
   )
   private boolean plaincraft$filterLitSubmission(LevelChunkSection var1, int var2, int var3, int var4) {
      return plaincraft$shouldSubmit(var1, var2, var3, var4);
   }

   private static boolean plaincraft$shouldSubmit(LevelChunkSection var0, int var1, int var2, int var3) {
      return plaincraft$invokeShouldIngestSection(var0, var1, var2, var3) && VoxyNewChunkIngestTracker.shouldSubmitSection(var0.hasOnlyAir());
   }
}
