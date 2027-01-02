package local.plaincraftchunkyautogen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import local.plaincraftchunkyautogen.TreePlacementIdempotency;
import local.plaincraftchunkyautogen.TreeShapeBlueprintCache;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(
   targets = {"tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer"},
   remap = false
)
public abstract class TreePlacerBlueprintMixin {
   @WrapMethod(
      method = "place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V",
      remap = false,
      require = 0
   )
   private static void plaincraft$placeBlueprint(
      LevelAccessor level, ServerLevel server, ChunkPos chunk, String id, String location, String settings,
      BlockPos center, int[] orientation, int deadTreeLevel, int fallenDirection, boolean worldGeneration,
      Operation<Void> original
   ) {
      int rotation = orientation.length > 0 ? orientation[0] : 1;
      int mirrored = orientation.length > 1 ? orientation[1] : 0;
      if (!TreePlacementIdempotency.begin(server, id, location, settings, center.getX(), center.getY(), center.getZ(),
            rotation, mirrored, deadTreeLevel, fallenDirection, worldGeneration, chunk.x, chunk.z)) return;

      boolean placed = false;
      try {
         TreeShapeBlueprintCache.begin(chunk.x, chunk.z, center.getX(), center.getZ(), rotation, mirrored, fallenDirection, deadTreeLevel);
         original.call(level, server, chunk, id, location, settings, center, orientation, deadTreeLevel, fallenDirection, worldGeneration);
         placed = true;
      } finally {
         TreeShapeBlueprintCache.end();
         TreePlacementIdempotency.finish(placed);
      }
   }

   @Redirect(
      method = {"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_handcode/systems/Caches$TreeShape;getTreeShapeData(Ljava/lang/String;)[S"
      ),
      remap = false,
      require = 0
   )
   private static short[] plaincraft$chunkShard(String shape) {
      return TreeShapeBlueprintCache.shapeData(shape);
   }
}
