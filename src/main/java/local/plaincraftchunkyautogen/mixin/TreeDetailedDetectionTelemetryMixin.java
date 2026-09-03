/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.server.level.ServerLevel
 *  net.minecraft.world.level.ChunkPos
 *  net.minecraft.world.level.LevelAccessor
 *  net.minecraft.world.level.chunk.ChunkAccess
 *  net.minecraft.world.level.chunk.ChunkGenerator
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.Redirect
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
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
@Mixin(targets={"tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer$DetailedDetection"}, remap=false)
public abstract class TreeDetailedDetectionTelemetryMixin {
    @Inject(method={"test"}, at={@At(value="HEAD")}, remap=false, require=0)
    private static void plaincraft$beginDetection(LevelAccessor levelAccessor, ServerLevel serverLevel, ChunkGenerator chunkGenerator, String string, ChunkPos chunkPos, int n, int n2, int n3, int n4, String string2, String string3, int n5, int n6, CallbackInfo callbackInfo) {
        HugeTreeDetectionPreparationCache.enterTree(serverLevel, string2, string3, n5, n6);
        HugeTreeDetectionSingleFlight.enter(serverLevel, string, string2, string3, n5, n6);
        TreePlacerTelemetry.beginDetection();
        DetailedDetectionRegionCache.enter(serverLevel, string, chunkPos.field_9181 >> 5, chunkPos.field_9180 >> 5, n, n2, n3, n4);
        DetailedDetectionStateIndex.enter(n5, n6);
    }

    @Inject(method={"test"}, at={@At(value="RETURN")}, remap=false, require=0)
    private static void plaincraft$endDetection(CallbackInfo callbackInfo) {
        DetailedDetectionRegionCache.exit();
        DetailedDetectionStateIndex.exit();
        TreePlacerTelemetry.endDetection();
        HugeTreeDetectionSingleFlight.exit();
        HugeTreeDetectionPreparationCache.exitWorld();
    }

    @Redirect(method={"test"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;getDeadTreeLevel(Lnet/minecraft/class_1936;Ljava/lang/String;Ljava/lang/String;IIZ)I"), remap=false, require=0)
    private static int plaincraft$cachedDeadTreeLevel(LevelAccessor levelAccessor, String string, String string2, int n, int n2, boolean bl) {
        return HugeTreeDetectionPreparationCache.deadTreeLevel(levelAccessor, string, string2, n, n2, bl);
    }

    @Redirect(method={"test"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;getRotationMirrored(Lnet/minecraft/class_1936;IILjava/lang/String;)[I"), remap=false, require=0)
    private static int[] plaincraft$cachedRotationMirrored(LevelAccessor levelAccessor, int n, int n2, String string) {
        return HugeTreeDetectionPreparationCache.rotationMirrored(levelAccessor, n, n2, string);
    }

    @Redirect(method={"test"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreeLocation;getFallenDirection(Lnet/minecraft/class_1936;II)I"), remap=false, require=0)
    private static int plaincraft$cachedFallenDirection(LevelAccessor levelAccessor, int n, int n2) {
        return HugeTreeDetectionPreparationCache.fallenDirection(levelAccessor, n, n2);
    }

    @Redirect(method={"test"}, at=@At(value="INVOKE", target="Ljava/lang/String;split(Ljava/lang/String;)[Ljava/lang/String;"), remap=false, require=0)
    private static String[] plaincraft$cachedSplit(String string, String string2) {
        return HugeTreeDetectionPreparationCache.split(string, string2);
    }

    @Redirect(method={"test"}, at=@At(value="INVOKE", target="Ljava/lang/Integer;parseInt(Ljava/lang/String;)I"), remap=false, require=0)
    private static int plaincraft$cachedInteger(String string) {
        return HugeTreeConfigValueCache.parseInt(string);
    }

    @Redirect(method={"test"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_core/outside/FileManager;readBIN(Ljava/lang/String;)Ljava/nio/ByteBuffer;"), remap=false, require=0)
    private static ByteBuffer plaincraft$indexedDetectionState(String string) {
        return DetailedDetectionStateIndex.read(string);
    }

    @Redirect(method={"test"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_core/outside/FileManager;writeBIN(Ljava/lang/String;Ljava/util/List;Z)V"), remap=false, require=0)
    private static void plaincraft$updateIndexedDetectionState(String string, List<String> list, boolean bl) {
        DetailedDetectionStateIndex.write(string, list, bl);
    }

    @Redirect(method={"test"}, at=@At(value="FIELD", target="Ltannyjung/tanshugetrees_handcode/systems/world_gen/TreePlacer$DetailedDetection;lock:Ljava/lang/Object;"), remap=false, require=0)
    private static Object plaincraft$regionLock() {
        return DetailedDetectionRegionCache.lock();
    }

    @Redirect(method={"testSurfaceSmoothness", "testFallenArea"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_core/game/GameUtils$Space;getHeightWorldGen(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_2794;IILjava/lang/String;Ljava/lang/String;)I"), remap=false, require=0)
    private static int plaincraft$cachedHeight(LevelAccessor levelAccessor, ServerLevel serverLevel, ChunkGenerator chunkGenerator, int n, int n2, String string, String string2) {
        return DetailedDetectionRegionCache.height(levelAccessor, serverLevel, chunkGenerator, n, n2, string, string2);
    }

    @Redirect(method={"test"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_core/game/GameUtils$Space;testChunkStatus(Lnet/minecraft/class_1936;Lnet/minecraft/class_1923;Ljava/lang/String;)Z"), remap=false, require=0)
    private static boolean plaincraft$cachedChunkStatus(LevelAccessor levelAccessor, ChunkPos chunkPos, String string) {
        return DetailedDetectionRegionCache.chunkStatus(levelAccessor, chunkPos, chunkPos.field_9181, chunkPos.field_9180, string);
    }

    @Redirect(method={"test"}, at=@At(value="INVOKE", target="Lnet/minecraft/class_2791;method_12179()Ljava/util/Map;"), remap=false, require=0)
    private static Map plaincraft$blockingStructureReferences(ChunkAccess chunkAccess) {
        return DetailedDetectionRegionCache.blockingStructureReferences(chunkAccess);
    }
}

