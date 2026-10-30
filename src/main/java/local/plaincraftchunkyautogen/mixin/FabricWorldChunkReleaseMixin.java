/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.VoxyChunkReleaseGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 0.8.359 —— <b>不再取消 Chunky 原生的票据移除</b>。
 *
 * <h2>原实现为什么会导致区块永不卸载</h2>
 * <p>Chunky 的 {@code FabricWorld.getChunkAtAsync} 会给每个生成区块加一个
 * <b>永久票据</b>（反汇编确证：{@code CHUNKY = TicketType.method_14291("chunky", cmp)}，
 * 无过期时间；带过期的 {@code CHUNKY_TICKING} 是另一个常量），并在
 * {@code lambda$getChunkAtAsync$9} 里调用 {@code method_17300}（removeTicket）移除它。
 * 永久票据一旦残留，MC 的 ChunkMap 会永远认为该区块需要加载，区块对象因此
 * <b>永不卸载</b> —— 堆随生成量单调上涨直至打满，进而触发内存闸停发准入。</p>
 *
 * <p>原实现用 {@code cancellable=true} + {@code callbackInfo.cancel()} 把这段原生
 * 移除逻辑整个替换成"等 Voxy 确认后再移除"，于是正确性完全押在
 * {@link VoxyChunkReleaseGate} 上；而它有三个失效点：</p>
 * <ol>
 *   <li>{@code cancel()} 让 Chunky 原生 removeTicket 完全不执行；</li>
 *   <li>{@code if (throwable == null)} —— 生成出现任何异常时连 gate 都不跑，
 *       该区块的票据永久残留；</li>
 *   <li>{@code require = 0} —— 注入失败时静默无日志，等于没人移除票据。</li>
 * </ol>
 *
 * <h2>现在的做法</h2>
 * <p>{@code require = 1}（失败即报错，不静默），<b>非 cancellable</b>，且在异常路径
 * 也主动释放。Chunky 原生 removeTicket 照常执行，我们的 gate 只作为
 * <b>更早释放</b>的优化补充；removeTicket 幂等，重复移除无害。</p>
 */
@Pseudo
@Mixin(targets={"org.popcraft.chunky.platform.FabricWorld"}, remap=false)
public abstract class FabricWorldChunkReleaseMixin {
    @Inject(method={"lambda$getChunkAtAsync$9"}, at={@At(value="HEAD")}, cancellable=false, remap=false, require=1)
    private static void plaincraft$releaseAfterVoxyAcknowledgement(@Coerce Object object, @Coerce Object object2, Void void_, Throwable throwable, CallbackInfo callbackInfo) {
        if (throwable == null) {
            // 提前释放（等 Voxy 确认，最多 3 秒后强制释放）。
            // 刻意【不 cancel】：Chunky 原生 removeTicket 仍会在本方法返回后执行，
            // 形成双保险，任一条路径失效都不会留下永久票据。
            VoxyChunkReleaseGate.releaseAfterAck(object, object2);
        } else {
            // 生成失败时原生逻辑的语义不再可靠，这里直接强制释放该区块票据。
            VoxyChunkReleaseGate.releaseNow(object, object2);
        }
    }
}

