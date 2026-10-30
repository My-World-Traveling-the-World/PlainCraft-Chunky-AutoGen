/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Unique
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import java.util.function.BooleanSupplier;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.ChunkyGeneratedIndex;
import local.plaincraftchunkyautogen.DetailedDetectionStateIndex;
import local.plaincraftchunkyautogen.PlayerChunkPriorityGuard;
import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"net.minecraft.server.MinecraftServer"}, remap=false)
public abstract class MinecraftServerTickMixin {
    /** 0.7.23：已生成区块索引的定期落盘间隔（5 分钟）。 */
    @Unique
    private static final long PLAINCRAFT_INDEX_SAVE_INTERVAL_NANOS = 300_000_000_000L;

    @Unique
    private long plaincraft$tickStartedNanos;

    @Unique
    private long plaincraft$lastIndexSaveNanos;

    @Inject(method={"method_3748(Ljava/util/function/BooleanSupplier;)V"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$startTick(BooleanSupplier booleanSupplier, CallbackInfo callbackInfo) {
        PregenerationFreeze.observeServer(this);
        DetailedDetectionStateIndex.observeServer(this);
        PlayerChunkPriorityGuard.observeServer(this);
        this.plaincraft$tickStartedNanos = System.nanoTime();
    }

    @Inject(method={"method_3748(Ljava/util/function/BooleanSupplier;)V"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$finishTick(BooleanSupplier booleanSupplier, CallbackInfo callbackInfo) {
        long l = this.plaincraft$tickStartedNanos;
        if (l != 0L) {
            AdaptiveChunkController.onServerTick(System.nanoTime() - l);
        }
        // 0.7.23：定期把「已生成区块索引」写回存档，使中断/换玩家后仍能秒过。
        long now = System.nanoTime();
        if (now - this.plaincraft$lastIndexSaveNanos >= PLAINCRAFT_INDEX_SAVE_INTERVAL_NANOS) {
            this.plaincraft$lastIndexSaveNanos = now;
            ChunkyGeneratedIndex.saveToDisk();
        }
    }
}

