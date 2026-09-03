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
    @Unique
    private long plaincraft$tickStartedNanos;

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
    }
}

