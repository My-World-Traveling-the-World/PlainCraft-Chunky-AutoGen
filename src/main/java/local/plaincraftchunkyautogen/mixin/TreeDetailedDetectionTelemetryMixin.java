package local.plaincraftchunkyautogen.mixin;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import local.plaincraftchunkyautogen.DetailedDetectionRegionCache;
import local.plaincraftchunkyautogen.DetailedDetectionStateIndex;
import local.plaincraftchunkyautogen.HugeTreeConfigValueCache;
import local.plaincraftchunkyautogen.HugeTreeDetectionPreparationCache;
import local.plaincraftchunkyautogen.HugeTreeDetectionSingleFlight;
import local.plaincraftchunkyautogen.TreePlacerTelemetry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer$DetailedDetection"},
   remap = false
)
public abstract class TreeDetailedDetectionTelemetryMixin {
   @Inject(
      method = {"test"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private static void plaincraft$beginDetection(
      LevelAccessor var0,
      ServerLevel var1,
      ChunkGenerator var2,
      String var3,
      ChunkPos var4,
      int var5,
      int var6,
      int var7,
      int var8,
      String var9,
      String var10,
      int var11,
      int var12,
      CallbackInfo var13
   ) {
      HugeTreeDetectionPreparationCache.enterTree(var1, var9, var10, var11, var12);
      HugeTreeDetectionSingleFlight.enter(var1, var3, var9, var10, var11, var12);
      TreePlacerTelemetry.beginDetection();
      DetailedDetectionRegionCache.enter(var1, var3, var4.x >> 5, var4.z >> 5, var5, var6, var7, var8);
      DetailedDetectionStateIndex.enter(var11, var12);
   }

   @Inject(
      method = {"test"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private static void plaincraft$endDetection(CallbackInfo var0) {
      DetailedDetectionRegionCache.exit();
      DetailedDetectionStateIndex.exit();
      TreePlacerTelemetry.endDetection();
      HugeTreeDetectionSingleFlight.exit();
      HugeTreeDetectionPreparationCache.exitWorld();
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;getDeadTreeLevel(Lnet/minecraft/class_1936;Ljava/lang/String;Ljava/lang/String;IIZ)I"
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$cachedDeadTreeLevel(LevelAccessor var0, String var1, String var2, int var3, int var4, boolean var5) {
      return HugeTreeDetectionPreparationCache.deadTreeLevel(var0, var1, var2, var3, var4, var5);
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;getRotationMirrored(Lnet/minecraft/class_1936;IILjava/lang/String;)[I"
      ),
      remap = false,
      require = 0
   )
   private static int[] plaincraft$cachedRotationMirrored(LevelAccessor var0, int var1, int var2, String var3) {
      return HugeTreeDetectionPreparationCache.rotationMirrored(var0, var1, var2, var3);
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;getFallenDirection(Lnet/minecraft/class_1936;II)I"
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$cachedFallenDirection(LevelAccessor var0, int var1, int var2) {
      return HugeTreeDetectionPreparationCache.fallenDirection(var0, var1, var2);
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/lang/String;split(Ljava/lang/String;)[Ljava/lang/String;"
      ),
      remap = false,
      require = 0
   )
   private static String[] plaincraft$cachedSplit(String var0, String var1) {
      return HugeTreeDetectionPreparationCache.split(var0, var1);
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/lang/Integer;parseInt(Ljava/lang/String;)I"
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$cachedInteger(String var0) {
      return HugeTreeConfigValueCache.parseInt(var0);
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_core/outside/FileManager;readBIN(Ljava/lang/String;)Ljava/nio/ByteBuffer;"
      ),
      remap = false,
      require = 0
   )
   private static ByteBuffer plaincraft$indexedDetectionState(String var0) {
      return DetailedDetectionStateIndex.read(var0);
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_core/outside/FileManager;writeBIN(Ljava/lang/String;Ljava/util/List;Z)V"
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$updateIndexedDetectionState(String var0, List<String> var1, boolean var2) {
      DetailedDetectionStateIndex.write(var0, var1, var2);
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreePlacer$DetailedDetection;lock:Ljava/lang/Object;"
      ),
      remap = false,
      require = 0
   )
   private static Object plaincraft$regionLock() {
      return DetailedDetectionRegionCache.lock();
   }

   @Redirect(
      method = {"testSurfaceSmoothness", "testFallenArea"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_core/game/GameUtils$Space;getHeightWorldGen(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_2794;IILjava/lang/String;Ljava/lang/String;)I"
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$cachedHeight(LevelAccessor var0, ServerLevel var1, ChunkGenerator var2, int var3, int var4, String var5, String var6) {
      return DetailedDetectionRegionCache.height(var0, var1, var2, var3, var4, var5, var6);
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_core/game/GameUtils$Space;testChunkStatus(Lnet/minecraft/class_1936;Lnet/minecraft/class_1923;Ljava/lang/String;)Z"
      ),
      remap = false,
      require = 0
   )
   private static boolean plaincraft$cachedChunkStatus(LevelAccessor var0, ChunkPos var1, String var2) {
      return DetailedDetectionRegionCache.chunkStatus(var0, var1, var1.x, var1.z, var2);
   }

   @Redirect(
      method = {"test"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_2791;method_12179()Ljava/util/Map;"
      ),
      remap = false,
      require = 0
   )
   private static Map plaincraft$blockingStructureReferences(ChunkAccess var0) {
      return DetailedDetectionRegionCache.blockingStructureReferences(var0);
   }
}
