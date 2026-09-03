/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.ReportedException
 *  net.minecraft.world.level.ChunkPos
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyRuntimeSafety;
import net.minecraft.ReportedException;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.minecraft.class_9820"}, remap=false)
public interface ChunkPositionValidationMixin {
    @Inject(method={"method_60997(Lnet/minecraft/class_1923;Lnet/minecraft/class_1923;)Lnet/minecraft/class_148;"}, at={@At(value="HEAD")}, remap=false, require=1)
    private static void plaincraft$tripChunkyCorruptionFuse(ChunkPos chunkPos, ChunkPos chunkPos2, CallbackInfoReturnable<ReportedException> callbackInfoReturnable) {
        ChunkyRuntimeSafety.onInvalidChunkPosition(chunkPos, chunkPos2);
    }
}

