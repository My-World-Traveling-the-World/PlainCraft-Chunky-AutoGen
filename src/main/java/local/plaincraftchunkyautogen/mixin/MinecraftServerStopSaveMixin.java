/*
 * 文件职责：服务器停止时把已生成区块索引刷盘，避免丢失最后一次定时保存之后的记录。
 *
 * 背景：索引由 MinecraftServerTickMixin 每 5 分钟保存一次。玩家「跑不完直接关游戏」
 * 是常态，若最后几分钟确认的区块还没落盘，下次进来这些区块就要重新读盘判定 ——
 * 而跨会话跳过正是为这种场景设计的，所以退出时补一次保存价值很高。
 *
 * 注入点：MinecraftServer.method_3782()（stopServer，无参 void），TAIL 注入。
 * 只做一次写文件，失败只打日志、不影响停机流程。
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"net.minecraft.server.MinecraftServer"}, remap=false)
public abstract class MinecraftServerStopSaveMixin {
    @Inject(method={"method_3782"}, at={@At(value="TAIL")}, remap=false, require=0)
    private void plaincraft$flushGeneratedIndex(CallbackInfo callbackInfo) {
        ChunkyGeneratedIndex.saveToDisk();
    }
}
