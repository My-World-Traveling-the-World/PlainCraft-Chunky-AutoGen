/*
 * 文件职责：把 Chunky 自己的「已生成」内存位图与我们落盘的跨会话索引打通。
 *
 * 背景（2026-09-15 真机反汇编确证）：
 *   Chunky 的 GenerationTask.run() 每个区块的判定顺序是
 *     ① Shape.isBounding 范围检查
 *     ② forceLoadExistingChunks 为 true 时直接跳过缓存检查
 *     ③ RegionCache$WorldState.isGenerated(x,z)  ——【命中则 update(x,z,false) 并
 *        回到循环头，零 I/O 跳过】
 *     ④ 未命中才 semaphore.acquire() → World.isChunkGenerated(x,z)（读 .mca）
 *   也就是说：【同一次游戏会话内】第二遍 Chunky 由 RegionCache 跳过，根本不会
 *   走到读盘；但 RegionCache 只活在内存里，关游戏即清空 —— 而玩家「跑 1024 区块
 *   没做完就退出、重开再跑」正是最常见场景，此时全部区块都要重新读盘判定。
 *
 * 本 mixin 让 isGenerated 在内存位图未命中时，转而询问我们落盘在存档目录里的
 * ChunkyGeneratedIndex（<存档>/data/plaincraft-chunky-autogen/generated-chunks.bin）：
 *   - 命中 → 返回 true，Chunky 立刻零 I/O 跳过（与它自己的命中语义完全一致）；
 *   - 未命中 → 交给原逻辑返回 false，区块照常进入正常流程。
 *
 * 正确性：本 mixin 只把「原逻辑 false」在确证已生成时改成 true，永不把 true 改成
 * false，因此不可能让本该跳过的区块被重新生成，也不会跳过本该生成的区块
 * （索引只记录判定结果为 true 的区块，且 region 文件一旦被改写作废整批记录）。
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"org.popcraft.chunky.util.RegionCache$WorldState"}, remap=false)
public abstract class ChunkyRegionCacheIndexMixin {
    /*
     * 0.7.33 关键修复：必须带 cancellable = true。
     *
     * 原写法只有 at=RETURN + require=0，缺 cancellable —— 后果是【静默失效】：
     * 回调照样执行、日志正常、无任何报错，但 CallbackInfoReturnable.setReturnValue()
     * 会被 Mixin 忽略，返回值仍是原逻辑的 false。于是「命中落盘索引也跳不过去」，
     * 而且极难察觉（对比：@Inject 用 HEAD + cancellable 的快速通道一直是好的）。
     */
    @Inject(method={"isGenerated"}, at={@At(value="RETURN")}, cancellable=true, remap=false, require=0)
    private void plaincraft$consultPersistentIndex(int n, int n2, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
        // 原逻辑已命中：不干预。
        if (Boolean.TRUE.equals(callbackInfoReturnable.getReturnValue())) {
            return;
        }
        // 内存位图未命中 -> 问落盘索引（跨会话）。命中则等价于「已生成」。
        // 注意：索引需要知道存档路径才能生效，而 FabricWorld.isChunkGenerated 在
        // 这条路径上不会被调用（正是本 mixin 绕开了它），故索引改为在
        // ChunkyRegionCacheWorldMixin 里通过 WorldState 的构造时机绑定世界。
        Boolean cached = ChunkyGeneratedIndex.cachedForSkip(n, n2);
        if (cached != null) {
            ChunkyGeneratedIndex.noteServedFromDiskIndex();
            callbackInfoReturnable.setReturnValue(Boolean.TRUE);
        }
    }
}
