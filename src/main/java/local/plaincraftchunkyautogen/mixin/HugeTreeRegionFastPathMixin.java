package local.plaincraftchunkyautogen.mixin;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;
import local.plaincraftchunkyautogen.HugeTreeBiomeIndex;
import local.plaincraftchunkyautogen.HugeTreeConfigValueCache;
import local.plaincraftchunkyautogen.HugeTreeRegionCoordinator;
import local.plaincraftchunkyautogen.HugeTreeSpatialIndex;
import local.plaincraftchunkyautogen.HugeTreeStorageCache;
import local.plaincraftchunkyautogen.HugeTreeThreadContext;
import local.plaincraftchunkyautogen.HugeTreeWriteBatch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"tannyjung.tanshugetrees_handcode.systems.world_gen.TreeLocation"},
   remap = false
)
public abstract class HugeTreeRegionFastPathMixin {
   @Inject(
      method = {"start"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private static void plaincraft$parallelRegionScan(@Coerce Object var0, String var1, @Coerce Object var2, CallbackInfo var3) {
      if (HugeTreeRegionCoordinator.scan(var0, var1, var2)) {
         var3.cancel();
      }
   }

   @Redirect(
      method = {"run"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_core/outside/FileManager;writeBIN(Ljava/lang/String;Ljava/util/List;Z)V"
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$batchWrites(String var0, List<String> var1, boolean var2) {
      HugeTreeWriteBatch.write(var0, var1, var2);
   }

   @Redirect(
      method = {"run"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreePlacer$Data;clear()V"
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$deferPlacementCacheClear() {
      HugeTreeRegionCoordinator.deferTreePlacerCacheClear();
   }

   @Redirect(
      method = {"writeData"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/io/File;listFiles()[Ljava/io/File;"
      ),
      remap = false,
      require = 0
   )
   private static File[] plaincraft$cachedStorageFiles(File var0) {
      return HugeTreeStorageCache.listFiles(var0);
   }

   @Redirect(
      method = {"getData"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_core/outside/CacheManager$DataText;getSet(Ljava/lang/String;)Ljava/util/Map;"
      ),
      remap = false,
      require = 0
   )
   private static Map<String, Set<String>> plaincraft$biomeTreeIndex(String var0) {
      return HugeTreeBiomeIndex.index(var0);
   }

   @Redirect(
      method = {"getData"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/lang/Double;parseDouble(Ljava/lang/String;)D"
      ),
      remap = false,
      require = 0
   )
   private static double plaincraft$cachedDouble(String var0) {
      return HugeTreeConfigValueCache.parseDouble(var0);
   }

   @Redirect(
      method = {"getData"},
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
      method = {"getData"},
      at = @At(
         value = "INVOKE",
         target = "Ltannyjung/tanshugetrees_core/outside/CacheManager$DataText;setSet(Ljava/lang/String;Ljava/lang/String;Ljava/util/Set;)V"
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$storeBiomeTreeIndex(String var0, String var1, Set<String> var2) {
      HugeTreeBiomeIndex.store(var0, var1, var2);
   }

   @Inject(
      method = {"testDistance"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false,
      require = 0
   )
   private static void plaincraft$spatialDistanceIndex(String var0, String var1, int var2, int var3, int var4, CallbackInfoReturnable<Boolean> var5) {
      Boolean var6 = HugeTreeSpatialIndex.testAndReserve(var0, var1, var2, var3, var4);
      if (var6 != null) {
         var5.setReturnValue(var6);
      }
   }

   @Inject(
      method = {"writeData"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private static void plaincraft$consumeSpatialReservation(@Coerce Object var0, int var1, int var2, String var3, Map<String, String> var4, CallbackInfo var5) {
      HugeTreeSpatialIndex.consumePending();
   }

   @Inject(
      method = {"getData"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private static void plaincraft$releaseUnusedSpatialReservation(
      @Coerce Object var0, String var1, @Coerce Object var2, Map<String, Map<String, String>> var3, CallbackInfo var4
   ) {
      HugeTreeSpatialIndex.clearPending();
   }

   @Redirect(
      method = {"run", "testDistance", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;cache_write_tree_location:Ljava/util/Map;",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static Map<Object, Map<Object, String>> plaincraft$treeLocations() {
      return HugeTreeThreadContext.treeLocations();
   }

   @Redirect(
      method = {"run", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;cache_write_place:Ljava/util/Map;",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static Map<String, List<String>> plaincraft$places() {
      return HugeTreeThreadContext.places();
   }

   @Redirect(
      method = {"run", "testDistance"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;cache_other_region:Ljava/util/Map;",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static Map<String, Map<Object, Map<Object, String>>> plaincraft$otherRegions() {
      return HugeTreeThreadContext.otherRegions();
   }

   @Redirect(
      method = {"run", "getBiome"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;cache_biome:Ljava/util/Map;",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static Map<Object, Object> plaincraft$biomes() {
      return HugeTreeThreadContext.biomes();
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "isRegionCapReached", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_scheduled:I",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$getScheduled() {
      return HugeTreeThreadContext.getInt(0);
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_scheduled:I",
         opcode = 179
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$setScheduled(int var0) {
      HugeTreeThreadContext.setInt(0, var0);
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_storage:I",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$getMissingStorage() {
      return HugeTreeThreadContext.getInt(1);
   }

   @Redirect(
      method = {"resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_storage:I",
         opcode = 179
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$setMissingStorage(int var0) {
      HugeTreeThreadContext.setInt(1, var0);
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_empty_storage:I",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$getEmptyStorage() {
      return HugeTreeThreadContext.getInt(2);
   }

   @Redirect(
      method = {"resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_empty_storage:I",
         opcode = 179
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$setEmptyStorage(int var0) {
      HugeTreeThreadContext.setInt(2, var0);
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_shape:I",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$getMissingShape() {
      return HugeTreeThreadContext.getInt(3);
   }

   @Redirect(
      method = {"resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_shape:I",
         opcode = 179
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$setMissingShape(int var0) {
      HugeTreeThreadContext.setInt(3, var0);
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_invalid_rotation:I",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$getInvalidRotation() {
      return HugeTreeThreadContext.getInt(4);
   }

   @Redirect(
      method = {"resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_invalid_rotation:I",
         opcode = 179
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$setInvalidRotation(int var0) {
      HugeTreeThreadContext.setInt(4, var0);
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_existing_chunk:I",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$getExistingChunk() {
      return HugeTreeThreadContext.getInt(5);
   }

   @Redirect(
      method = {"resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_existing_chunk:I",
         opcode = 179
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$setExistingChunk(int var0) {
      HugeTreeThreadContext.setInt(5, var0);
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_chosen:I",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static int plaincraft$getMissingChosen() {
      return HugeTreeThreadContext.getInt(6);
   }

   @Redirect(
      method = {"resetScanDiagnostics", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_chosen:I",
         opcode = 179
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$setMissingChosen(int var0) {
      HugeTreeThreadContext.setInt(6, var0);
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "getData", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_limited_by_region_cap:Z",
         opcode = 178
      ),
      remap = false,
      require = 0
   )
   private static boolean plaincraft$getLimitedByCap() {
      return HugeTreeThreadContext.limitedByRegionCap();
   }

   @Redirect(
      method = {"run", "resetScanDiagnostics", "getData", "writeData"},
      at = @At(
         value = "FIELD",
         target = "Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_limited_by_region_cap:Z",
         opcode = 179
      ),
      remap = false,
      require = 0
   )
   private static void plaincraft$setLimitedByCap(boolean var0) {
      HugeTreeThreadContext.limitedByRegionCap(var0);
   }
}
