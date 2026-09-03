/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.Redirect
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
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
@Mixin(targets={"tannyjung.tanshugetrees_handcode.systems.world_gen.TreeLocation"}, remap=false)
public abstract class HugeTreeRegionFastPathMixin {
    @Inject(method={"start"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private static void plaincraft$parallelRegionScan(@Coerce Object object, String string, @Coerce Object object2, CallbackInfo callbackInfo) {
        if (HugeTreeRegionCoordinator.scan(object, string, object2)) {
            callbackInfo.cancel();
        }
    }

    @Redirect(method={"run"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_core/outside/FileManager;writeBIN(Ljava/lang/String;Ljava/util/List;Z)V"), remap=false, require=0)
    private static void plaincraft$batchWrites(String string, List<String> list, boolean bl) {
        HugeTreeWriteBatch.write(string, list, bl);
    }

    @Redirect(method={"run"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreePlacer$Data;clear()V"), remap=false, require=0)
    private static void plaincraft$deferPlacementCacheClear() {
        HugeTreeRegionCoordinator.deferTreePlacerCacheClear();
    }

    @Redirect(method={"writeData"}, at=@At(value="INVOKE", target="Ljava/io/File;listFiles()[Ljava/io/File;"), remap=false, require=0)
    private static File[] plaincraft$cachedStorageFiles(File file) {
        return HugeTreeStorageCache.listFiles(file);
    }

    @Redirect(method={"getData"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_core/outside/CacheManager$DataText;getSet(Ljava/lang/String;)Ljava/util/Map;"), remap=false, require=0)
    private static Map<String, Set<String>> plaincraft$biomeTreeIndex(String string) {
        return HugeTreeBiomeIndex.index(string);
    }

    @Redirect(method={"getData"}, at=@At(value="INVOKE", target="Ljava/lang/Double;parseDouble(Ljava/lang/String;)D"), remap=false, require=0)
    private static double plaincraft$cachedDouble(String string) {
        return HugeTreeConfigValueCache.parseDouble(string);
    }

    @Redirect(method={"getData"}, at=@At(value="INVOKE", target="Ljava/lang/Integer;parseInt(Ljava/lang/String;)I"), remap=false, require=0)
    private static int plaincraft$cachedInteger(String string) {
        return HugeTreeConfigValueCache.parseInt(string);
    }

    @Redirect(method={"getData"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_core/outside/CacheManager$DataText;setSet(Ljava/lang/String;Ljava/lang/String;Ljava/util/Set;)V"), remap=false, require=0)
    private static void plaincraft$storeBiomeTreeIndex(String string, String string2, Set<String> set) {
        HugeTreeBiomeIndex.store(string, string2, set);
    }

    @Inject(method={"testDistance"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private static void plaincraft$spatialDistanceIndex(String string, String string2, int n, int n2, int n3, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
        Boolean bl = HugeTreeSpatialIndex.testAndReserve(string, string2, n, n2, n3);
        if (bl != null) {
            callbackInfoReturnable.setReturnValue((Object)bl);
        }
    }

    @Inject(method={"writeData"}, at={@At(value="HEAD")}, remap=false, require=0)
    private static void plaincraft$consumeSpatialReservation(@Coerce Object object, int n, int n2, String string, Map<String, String> map, CallbackInfo callbackInfo) {
        HugeTreeSpatialIndex.consumePending();
    }

    @Inject(method={"getData"}, at={@At(value="RETURN")}, remap=false, require=0)
    private static void plaincraft$releaseUnusedSpatialReservation(@Coerce Object object, String string, @Coerce Object object2, Map<String, Map<String, String>> map, CallbackInfo callbackInfo) {
        HugeTreeSpatialIndex.clearPending();
    }

    @Redirect(method={"run", "testDistance", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;cache_write_tree_location:Ljava/util/Map;", opcode=178), remap=false, require=0)
    private static Map<Object, Map<Object, String>> plaincraft$treeLocations() {
        return HugeTreeThreadContext.treeLocations();
    }

    @Redirect(method={"run", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;cache_write_place:Ljava/util/Map;", opcode=178), remap=false, require=0)
    private static Map<String, List<String>> plaincraft$places() {
        return HugeTreeThreadContext.places();
    }

    @Redirect(method={"run", "testDistance"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;cache_other_region:Ljava/util/Map;", opcode=178), remap=false, require=0)
    private static Map<String, Map<Object, Map<Object, String>>> plaincraft$otherRegions() {
        return HugeTreeThreadContext.otherRegions();
    }

    @Redirect(method={"run", "getBiome"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;cache_biome:Ljava/util/Map;", opcode=178), remap=false, require=0)
    private static Map<Object, Object> plaincraft$biomes() {
        return HugeTreeThreadContext.biomes();
    }

    @Redirect(method={"run", "resetScanDiagnostics", "isRegionCapReached", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_scheduled:I", opcode=178), remap=false, require=0)
    private static int plaincraft$getScheduled() {
        return HugeTreeThreadContext.getInt(0);
    }

    @Redirect(method={"run", "resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_scheduled:I", opcode=179), remap=false, require=0)
    private static void plaincraft$setScheduled(int n) {
        HugeTreeThreadContext.setInt(0, n);
    }

    @Redirect(method={"run", "resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_storage:I", opcode=178), remap=false, require=0)
    private static int plaincraft$getMissingStorage() {
        return HugeTreeThreadContext.getInt(1);
    }

    @Redirect(method={"resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_storage:I", opcode=179), remap=false, require=0)
    private static void plaincraft$setMissingStorage(int n) {
        HugeTreeThreadContext.setInt(1, n);
    }

    @Redirect(method={"run", "resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_empty_storage:I", opcode=178), remap=false, require=0)
    private static int plaincraft$getEmptyStorage() {
        return HugeTreeThreadContext.getInt(2);
    }

    @Redirect(method={"resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_empty_storage:I", opcode=179), remap=false, require=0)
    private static void plaincraft$setEmptyStorage(int n) {
        HugeTreeThreadContext.setInt(2, n);
    }

    @Redirect(method={"run", "resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_shape:I", opcode=178), remap=false, require=0)
    private static int plaincraft$getMissingShape() {
        return HugeTreeThreadContext.getInt(3);
    }

    @Redirect(method={"resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_shape:I", opcode=179), remap=false, require=0)
    private static void plaincraft$setMissingShape(int n) {
        HugeTreeThreadContext.setInt(3, n);
    }

    @Redirect(method={"run", "resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_invalid_rotation:I", opcode=178), remap=false, require=0)
    private static int plaincraft$getInvalidRotation() {
        return HugeTreeThreadContext.getInt(4);
    }

    @Redirect(method={"resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_invalid_rotation:I", opcode=179), remap=false, require=0)
    private static void plaincraft$setInvalidRotation(int n) {
        HugeTreeThreadContext.setInt(4, n);
    }

    @Redirect(method={"run", "resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_existing_chunk:I", opcode=178), remap=false, require=0)
    private static int plaincraft$getExistingChunk() {
        return HugeTreeThreadContext.getInt(5);
    }

    @Redirect(method={"resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_existing_chunk:I", opcode=179), remap=false, require=0)
    private static void plaincraft$setExistingChunk(int n) {
        HugeTreeThreadContext.setInt(5, n);
    }

    @Redirect(method={"run", "resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_chosen:I", opcode=178), remap=false, require=0)
    private static int plaincraft$getMissingChosen() {
        return HugeTreeThreadContext.getInt(6);
    }

    @Redirect(method={"resetScanDiagnostics", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_skipped_missing_chosen:I", opcode=179), remap=false, require=0)
    private static void plaincraft$setMissingChosen(int n) {
        HugeTreeThreadContext.setInt(6, n);
    }

    @Redirect(method={"run", "resetScanDiagnostics", "getData", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_limited_by_region_cap:Z", opcode=178), remap=false, require=0)
    private static boolean plaincraft$getLimitedByCap() {
        return HugeTreeThreadContext.limitedByRegionCap();
    }

    @Redirect(method={"run", "resetScanDiagnostics", "getData", "writeData"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;scan_limited_by_region_cap:Z", opcode=179), remap=false, require=0)
    private static void plaincraft$setLimitedByCap(boolean bl) {
        HugeTreeThreadContext.limitedByRegionCap(bl);
    }
}

