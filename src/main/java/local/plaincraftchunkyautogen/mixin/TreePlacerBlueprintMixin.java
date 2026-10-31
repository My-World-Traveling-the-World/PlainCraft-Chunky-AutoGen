package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.TreePlacementIdempotency;
import local.plaincraftchunkyautogen.TreeShapeBlueprintCache;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer"},
   remap = false
)
public abstract class TreePlacerBlueprintMixin {
   @Inject(
      method = {"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private static void plaincraft$beginBlueprintPlacement(
      LevelAccessor var0,
      ServerLevel var1,
      ChunkPos var2,
      String var3,
      String var4,
      String var5,
      BlockPos var6,
      int[] var7,
      int var8,
      int var9,
      boolean var10,
      CallbackInfo var11
   ) {
      int var12 = var7.length > 0 ? var7[0] : 1;
      int var13 = var7.length > 1 ? var7[1] : 0;
      if (!TreePlacementIdempotency.begin(var1, var3, var4, var5, var6.getX(), var6.getY(), var6.getZ(), var12, var13, var8, var9, var10, var2.x, var2.z)) {
         var11.cancel();
      } else {
         TreeShapeBlueprintCache.begin(var2.x, var2.z, var6.getX(), var6.getZ(), var12, var13, var9, var8);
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
   private static short[] plaincraft$chunkShard(String var0) {
      return TreeShapeBlueprintCache.shapeData(var0);
   }

   @Inject(
      method = {"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private static void plaincraft$completeBlueprintPlacement(CallbackInfo var0) {
      TreeShapeBlueprintCache.end();
      TreePlacementIdempotency.complete();
   }
}
