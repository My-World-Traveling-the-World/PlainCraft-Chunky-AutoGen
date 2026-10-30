/*
 * 文件职责：在预生成开始前，把落盘索引绑定到当前存档（否则跨会话跳过无法生效）。
 *
 * 为什么需要单独一个 mixin：
 *   0.7.28 起，跨会话跳过的触发点改成了 Chunky 自己的
 *   {@code RegionCache$WorldState.isGenerated}（见 ChunkyRegionCacheIndexMixin）——
 *   因为真机反汇编确证：只要内存位图命中，Chunky 就不会调用
 *   {@code FabricWorld.isChunkGenerated}，原先绑在后者上的「顺便绑定世界」逻辑
 *   在第二遍时根本不会执行，索引因此一直是未绑定状态（这也是长期观察到的
 *   "Generated-chunk index 零日志"的直接原因之一）。
 *
 * 为什么挂在 GenerationTask 的构造器上（反汇编确证）：
 *   {@code GenerationTask} 的字段就是 {@code Selection selection}，而
 *   {@code Selection} 持有 {@code org.popcraft.chunky.platform.World world} 并有
 *   {@code world()} 取值方法 —— 这正是我们要交给索引的 {@code FabricWorld}。
 *   构造器在每轮预生成开始时必然执行一次，时机比分派阶段更早，能保证第一个
 *   区块判定到来前索引就已绑定好。相比从 {@code Chunky} 反查（它只有
 *   {@code getServer()}，没有 {@code getWorld()}），这条路直接、稳定、无需猜测。
 *
 * 做法：构造器返回处取出 selection，调 {@code world()} 得到平台世界，交给
 * {@link ChunkyGeneratedIndex} 解析 region 目录与存档根。只在首次成功时绑定一次；
 * 任何失败都只打日志、绝不影响 Chunky 正常流程。
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"org.popcraft.chunky.GenerationTask"}, remap=false)
public abstract class ChunkyRegionCacheWorldMixin {
    /**
     * 每轮预生成开始时绑定一次。
     *
     * <p>两个构造器都注入：{@code (Chunky, Selection)} 与
     * {@code (Chunky, Selection, long, long, boolean)}。保留 {@code require=0}，
     * 版本演进导致签名变化时只是失去绑定、不会让 Chunky 起动失败。</p>
     */
    @Inject(method={"<init>"}, at={@At(value="TAIL")}, remap=false, require=0)
    private void plaincraft$bindWorldForIndex(CallbackInfo callbackInfo) {
        if (ChunkyGeneratedIndex.isBound()) {
            return;
        }
        Object world = readSelectionWorld((Object) this);
        if (world != null) {
            ChunkyGeneratedIndex.bindWorldFromChunkyWorld(world);
        }
    }

    /** 反射读 {@code this.selection} 并调 {@code world()}。 */
    private static Object readSelectionWorld(Object generationTask) {
        for (Class<?> type = generationTask.getClass(); type != null; type = type.getSuperclass()) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                if (!field.getType().getName().equals("org.popcraft.chunky.Selection")) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    Object selection = field.get(generationTask);
                    if (selection == null) {
                        continue;
                    }
                    Object world = selection.getClass().getMethod("world").invoke(selection);
                    if (world instanceof org.popcraft.chunky.platform.World) {
                        return world;
                    }
                } catch (Throwable ignored) {
                    // 换下一个候选。
                }
            }
        }
        return null;
    }
}
