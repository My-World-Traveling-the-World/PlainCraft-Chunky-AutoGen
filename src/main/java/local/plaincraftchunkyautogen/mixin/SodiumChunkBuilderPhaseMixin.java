/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildContext
 *  net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkJob
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Redirect
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.SodiumPhaseLimiter;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildContext;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkJob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets={"net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkBuilder$WorkerRunnable"}, remap=false)
public abstract class SodiumChunkBuilderPhaseMixin {
    @Redirect(method={"run()V"}, at=@At(value="INVOKE", target="Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/executor/ChunkJob;execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;)V"), require=0)
    private void plaincraft$limitActiveSodiumBuilders(ChunkJob chunkJob, ChunkBuildContext chunkBuildContext) {
        SodiumPhaseLimiter.acquire();
        try {
            chunkJob.execute(chunkBuildContext);
        }
        finally {
            SodiumPhaseLimiter.release();
        }
    }
}

