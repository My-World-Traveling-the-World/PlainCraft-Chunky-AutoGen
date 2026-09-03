/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.level.chunk.LevelChunk
 *  net.minecraft.world.level.chunk.LevelChunkSection
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.gen.Invoker
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.Redirect
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyNewChunkIngestTracker;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"me.cortex.voxy.common.world.service.VoxelIngestService"}, remap=false)
public abstract class VoxyEmptySectionMixin {
    private static final String SHOULD_INGEST = "Lme/cortex/voxy/common/world/service/VoxelIngestService;shouldIngestSection(Lnet/minecraft/class_2826;III)Z";

    @Invoker(value="shouldIngestSection", remap=false)
    private static boolean plaincraft$invokeShouldIngestSection(LevelChunkSection levelChunkSection, int n, int n2, int n3) {
        throw new AssertionError();
    }

    @Inject(method={"enqueueIngest"}, at={@At(value="HEAD")}, remap=false, require=1)
    private void plaincraft$beginChunkContext(@Coerce Object object, LevelChunk levelChunk, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
        VoxyNewChunkIngestTracker.beginChunk(levelChunk.method_12004().field_9181, levelChunk.method_12004().field_9180, VoxyChunkyBackpressure.isChunkyIngestCall());
    }

    @Redirect(method={"enqueueIngest"}, at=@At(value="INVOKE", target="Lme/cortex/voxy/common/world/service/VoxelIngestService;shouldIngestSection(Lnet/minecraft/class_2826;III)Z", ordinal=1), remap=false, require=1)
    private boolean plaincraft$filterNoLightingSubmission(LevelChunkSection levelChunkSection, int n, int n2, int n3) {
        return VoxyEmptySectionMixin.plaincraft$shouldSubmit(levelChunkSection, n, n2, n3);
    }

    @Redirect(method={"enqueueIngest"}, at=@At(value="INVOKE", target="Lme/cortex/voxy/common/world/service/VoxelIngestService;shouldIngestSection(Lnet/minecraft/class_2826;III)Z", ordinal=2), remap=false, require=1)
    private boolean plaincraft$filterLitSubmission(LevelChunkSection levelChunkSection, int n, int n2, int n3) {
        return VoxyEmptySectionMixin.plaincraft$shouldSubmit(levelChunkSection, n, n2, n3);
    }

    @Inject(method={"enqueueIngest"}, at={@At(value="RETURN")}, remap=false, require=1)
    private void plaincraft$endChunkContext(@Coerce Object object, LevelChunk levelChunk, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
        VoxyNewChunkIngestTracker.endChunk();
    }

    private static boolean plaincraft$shouldSubmit(LevelChunkSection levelChunkSection, int n, int n2, int n3) {
        return VoxyEmptySectionMixin.plaincraft$invokeShouldIngestSection(levelChunkSection, n, n2, n3) && VoxyNewChunkIngestTracker.shouldSubmitSection(levelChunkSection.method_38292());
    }
}

