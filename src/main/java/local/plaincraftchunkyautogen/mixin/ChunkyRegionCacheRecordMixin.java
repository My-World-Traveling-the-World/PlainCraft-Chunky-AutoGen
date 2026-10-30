/*
 * 文件职责：把「Chunky 确认某区块已完成」这一信号记入我们的落盘索引。
 *
 * 为什么不能挂在 isChunkGenerated 上（0.7.29 的真机教训）：
 *   Chunky 对每个区块有两条判定路径 ——
 *     ① RegionCache$WorldState.isGenerated 命中 -> update(x,z,false) 直接跳过；
 *     ② 未命中才调 World.isChunkGenerated(x,z)（读 .mca 判 Status）。
 *   真机日志证明：跑到 17% 全程【从未】打印 isChunkGenerated 的诊断，
 *   说明路径 ① 吃掉了绝大多数区块，而原先唯一的记录点就在路径 ② 上 ——
 *   于是 CONFIRMED 永远为空，saveToDisk 因前置条件不满足而直接返回，
 *   索引文件从未生成，跨会话跳过沦为死代码。
 *
 * 为什么 setGenerated 是正确的记录点（反汇编确证）：
 *   GenerationTask.run() 里，无论区块走哪条路径、无论是否需要真正生成，
 *   最终标记「这个区块算完成了」都只有一处 ——
 *     worldState.setGenerated(x, z)   // 字节码 76-81
 *   它是唯一且必经的确认信号，挂在它的 TAIL 上就能覆盖全部情况。
 *
 * 语义安全性：
 *   setGenerated 的调用语义就是「Chunky 认定该区块已生成」，与索引记录
 *   「已生成」的含义完全一致；本 mixin 只读参数、只做记录，不修改任何状态，
 *   因此不可能改变 Chunky 的行为。索引自身仍有 region 文件 mtime 指纹失效、
 *   种子校验、forceLoadExistingChunks 禁用等保护。
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"org.popcraft.chunky.util.RegionCache$WorldState"}, remap=false)
public abstract class ChunkyRegionCacheRecordMixin {
    @Inject(method={"setGenerated"}, at={@At(value="TAIL")}, remap=false, require=0)
    private void plaincraft$recordGenerated(int n, int n2, CallbackInfo callbackInfo) {
        ChunkyGeneratedIndex.confirm(n, n2);
    }
}
