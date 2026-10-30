/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import java.util.concurrent.CompletableFuture;
import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Chunky {@code FabricWorld} 的判定埋点 + 已生成区块快速通道。
 *
 * <p>0.7.22：在原有遥测之外，给 {@code isChunkGenerated} 加一层内存索引。
 * 判定为「已生成」时记入 {@link ChunkyGeneratedIndex}，下次直接回答 true，
 * 不再打开 .mca、不再把区块载入内存 —— 真机上这是 14 个 c2me worker 里
 * 13 个卡在 zlib 写盘、真正世界生成排不上队的根因（详见该类注释）。</p>
 *
 * <p>刻意用 {@code require=0}：Chunky 版本演进可能改变方法签名，注入失败时
 * 只是失去这层优化，遥测原有语义不受影响。快速通道本身只返回 true，
 * 与 Chunky 原判定在「已生成」这一分支上完全一致，不改变行为语义。</p>
 */
@Pseudo
@Mixin(targets={"org.popcraft.chunky.platform.FabricWorld"}, remap=false)
public abstract class FabricWorldTelemetryMixin {
    @Inject(method={"isChunkGenerated"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private void plaincraft$generatedFastPath(int n, int n2, CallbackInfoReturnable<CompletableFuture<Boolean>> callbackInfoReturnable) {
        // 记住本世界对象：0.7.28 起索引的跳过由 Chunky 的 RegionCache 路径触发，
        // 那条路径不会走到这里，因此需要另找时机绑定世界目录（见
        // ChunkyRegionCacheWorldMixin）。
        ChunkyGeneratedIndex.rememberChunkyWorld((Object) this);
        // 首次调用打一行诊断，用来区分「判定没被调用」与「绑定失败」。
        ChunkyGeneratedIndex.noteFastPathInvocation();
        // 顺便解析 region 目录（用于缓存失效校验）；失败会打日志而非静默。
        ChunkyGeneratedIndex.bindWorldFromChunkyWorld((Object) this);
        Boolean cached = ChunkyGeneratedIndex.cached(n, n2);
        if (cached != null) {
            callbackInfoReturnable.setReturnValue(CompletableFuture.completedFuture(cached));
        }
    }

    @Inject(method={"isChunkGenerated"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$beginStatusQuery(int n, int n2, CallbackInfoReturnable<CompletableFuture<Boolean>> callbackInfoReturnable) {
        PipelineTelemetry.beginChunkStatusQuery();
    }

    @Inject(method={"isChunkGenerated"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$finishStatusQuery(int n, int n2, CallbackInfoReturnable<CompletableFuture<Boolean>> callbackInfoReturnable) {
        PipelineTelemetry.finishChunkStatusQuery((CompletableFuture)callbackInfoReturnable.getReturnValue());
        // 判定为「已生成」时记录，供下一轮直接命中（快速通道在上面）。
        CompletableFuture<Boolean> future = callbackInfoReturnable.getReturnValue();
        if (future != null) {
            future.whenComplete((generated, failure) -> {
                if (failure == null && Boolean.TRUE.equals(generated)) {
                    ChunkyGeneratedIndex.confirm(n, n2);
                }
            });
        }
    }
}

