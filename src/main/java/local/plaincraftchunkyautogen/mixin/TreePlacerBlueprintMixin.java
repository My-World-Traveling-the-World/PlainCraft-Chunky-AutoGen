/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.BlockPos
 *  net.minecraft.server.level.ServerLevel
 *  net.minecraft.world.level.ChunkPos
 *  net.minecraft.world.level.LevelAccessor
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.Redirect
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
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
@Mixin(targets={"tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer"}, remap=false)
public abstract class TreePlacerBlueprintMixin {
    @Inject(method={"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private static void plaincraft$beginBlueprintPlacement(LevelAccessor levelAccessor, ServerLevel serverLevel, ChunkPos chunkPos, String string, String string2, String string3, BlockPos blockPos, int[] nArray, int n, int n2, boolean bl, CallbackInfo callbackInfo) {
        int n3;
        int n4 = nArray.length > 0 ? nArray[0] : 1;
        int n5 = n3 = nArray.length > 1 ? nArray[1] : 0;
        if (!TreePlacementIdempotency.begin(serverLevel, string, string2, string3, blockPos.method_10263(), blockPos.method_10264(), blockPos.method_10260(), n4, n3, n, n2, bl, chunkPos.field_9181, chunkPos.field_9180)) {
            callbackInfo.cancel();
            return;
        }
        TreeShapeBlueprintCache.begin(chunkPos.field_9181, chunkPos.field_9180, blockPos.method_10263(), blockPos.method_10260(), n4, n3, n2, n);
    }

    @Redirect(method={"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_handcode/systems/Caches$TreeShape;getTreeShapeData(Ljava/lang/String;)[S"), remap=false, require=0)
    private static short[] plaincraft$chunkShard(String string) {
        return TreeShapeBlueprintCache.shapeData(string);
    }

    @Inject(method={"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"}, at={@At(value="RETURN")}, remap=false, require=0)
    private static void plaincraft$completeBlueprintPlacement(CallbackInfo callbackInfo) {
        TreeShapeBlueprintCache.end();
        TreePlacementIdempotency.complete();
    }
}

