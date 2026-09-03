/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.At$Shift
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.ModifyArg
 *  org.spongepowered.asm.mixin.injection.Redirect
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.mixin;

import java.util.Map;
import java.util.concurrent.Semaphore;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.BenchmarkMetadata;
import local.plaincraftchunkyautogen.BiomeOptimizerTelemetryBridge;
import local.plaincraftchunkyautogen.ChunkyConcurrencyBudget;
import local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator;
import local.plaincraftchunkyautogen.ChunkyTaskDrain;
import local.plaincraftchunkyautogen.HugeTreeRegionCoordinator;
import local.plaincraftchunkyautogen.HugeTreeRegionPrewarmer;
import local.plaincraftchunkyautogen.MixinSelfAudit;
import local.plaincraftchunkyautogen.PipelineTelemetry;
import local.plaincraftchunkyautogen.PregenerationFreeze;
import local.plaincraftchunkyautogen.StartupCompletionCoordinator;
import local.plaincraftchunkyautogen.TreePlacerTelemetry;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyInitialDrain;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"org.popcraft.chunky.GenerationTask"}, remap=false)
public abstract class GenerationTaskMixin {
    @Inject(method={"lambda$run$0(Lorg/popcraft/chunky/util/ChunkCoordinate;Ljava/lang/Boolean;)Ljava/util/concurrent/CompletionStage;"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$observeSubmittedChunk(@Coerce Object object, Boolean bl, CallbackInfoReturnable<Object> callbackInfoReturnable) {
        HugeTreeRegionPrewarmer.observeChunkySubmission(object);
        PipelineTelemetry.beginChunkFuture(object, Boolean.TRUE.equals(bl));
    }

    @Inject(method={"run()V"}, at={@At(value="HEAD")}, remap=false, require=0)
    private void plaincraft$taskStarted(CallbackInfo callbackInfo) {
        BenchmarkMetadata.logTask(this);
        MixinSelfAudit.log();
        BiomeOptimizerTelemetryBridge.reset();
        VoxyInitialDrain.awaitBeforeChunky();
        AdaptiveChunkController.onTaskStart(this);
        TreePlacerTelemetry.onTaskStart();
        ChunkyTaskDrain.onTaskStart(this);
    }

    @ModifyArg(method={"run"}, at=@At(value="INVOKE", target="Ljava/util/concurrent/Semaphore;<init>(I)V"), index=0, require=0)
    private int plaincraft$chooseMaximumWorkingCount(int n) {
        return ChunkyConcurrencyBudget.chooseWorkingCount(n);
    }

    @Redirect(method={"run"}, at=@At(value="INVOKE", target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"), remap=false, require=0)
    private Object plaincraft$removeOnlyCurrentTask(Map<?, ?> map, Object object) {
        return map.remove(object, this) ? this : null;
    }

    @Redirect(method={"run"}, at=@At(value="INVOKE", target="Ljava/util/concurrent/Semaphore;acquire()V"), remap=false, require=0)
    private void plaincraft$adaptiveAcquire(Semaphore semaphore) throws InterruptedException {
        long l = System.nanoTime();
        boolean bl = AdaptiveChunkController.awaitPermit(semaphore);
        PipelineTelemetry.recordChunkyAdmission(System.nanoTime() - l);
        try {
            long l2 = System.nanoTime();
            semaphore.acquire();
            PipelineTelemetry.recordChunkySemaphore(System.nanoTime() - l2);
            ChunkyTaskDrain.onPermitAcquired(this);
        }
        catch (InterruptedException interruptedException) {
            if (bl) {
                AdaptiveChunkController.releasePermit();
            }
            throw interruptedException;
        }
    }

    @Inject(method={"lambda$run$1(Ljava/util/concurrent/Semaphore;Lorg/popcraft/chunky/util/ChunkCoordinate;Ljava/lang/Void;Ljava/lang/Throwable;)V"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$chunkCallbackFinished(Semaphore semaphore, @Coerce Object object, Void void_, Throwable throwable, CallbackInfo callbackInfo) {
        PipelineTelemetry.finishChunkFuture(object);
        ChunkyTaskDrain.onChunkCallbackFinished(this);
        AdaptiveChunkController.releasePermit();
    }

    @Inject(method={"run()V"}, at={@At(value="INVOKE", target="Lorg/popcraft/chunky/util/TaskLoader;saveTask(Lorg/popcraft/chunky/GenerationTask;)V", shift=At.Shift.BEFORE)}, remap=false, require=0)
    private void plaincraft$awaitFinalChunkCallbacks(CallbackInfo callbackInfo) {
        long l = System.nanoTime();
        ChunkyTaskDrain.awaitTaskDrain(this);
        HugeTreeRegionCoordinator.flushScanIndexes();
        VoxyChunkyBackpressure.awaitFinalDrain();
        VoxySaveBackpressure.awaitFinalDrain();
        PregenerationFreeze.forceSaveAfterDrain();
        PipelineTelemetry.recordFinalDrain(System.nanoTime() - l);
    }

    @Inject(method={"run()V"}, at={@At(value="RETURN")}, remap=false, require=0)
    private void plaincraft$taskFinished(CallbackInfo callbackInfo) {
        ChunkyRoadAwareCoordinator.onTaskFinished(this, ChunkyTaskDrain.inFlight(this));
        TreePlacerTelemetry.onTaskEnd();
        BiomeOptimizerTelemetryBridge.log();
        StartupCompletionCoordinator.onTaskFinished(this, ChunkyTaskDrain.inFlight(this));
        ChunkyTaskDrain.onTaskEnd(this);
        AdaptiveChunkController.onTaskEnd(this);
    }
}

