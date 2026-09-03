/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.server.MinecraftServer
 *  net.minecraft.server.level.ServerLevel
 *  org.popcraft.chunky.Chunky
 *  org.popcraft.chunky.ChunkyProvider
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.Unique
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.StartupReadinessGate;
import local.plaincraftchunkyautogen.StartupTaskScheduleState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.popcraft.chunky.Chunky;
import org.popcraft.chunky.ChunkyProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"}, remap=false)
public abstract class StartupReadinessGateMixin {
    @Shadow
    private long ticksSinceStart;
    @Shadow
    private long nextRunTick;
    @Shadow
    private boolean startupTaskPending;
    @Unique
    private boolean plaincraft$existingTaskWarningLogged;
    @Unique
    private boolean plaincraft$taskInspectionWarningLogged;
    @Unique
    private boolean plaincraft$steadySuppressionLogged;
    @Unique
    private boolean plaincraft$playerInspectionWarningLogged;

    @Inject(method={"onEndServerTick"}, at={@At(value="HEAD")}, cancellable=true, require=0)
    private void plaincraft$waitForStartupReadiness(MinecraftServer minecraftServer, CallbackInfo callbackInfo) {
        if (!this.startupTaskPending) {
            StartupReadinessGate.shouldDelay(false, false);
            return;
        }
        this.plaincraft$steadySuppressionLogged = false;
        boolean bl = this.plaincraft$hasPlayer(minecraftServer);
        if (StartupReadinessGate.shouldDelay(true, bl)) {
            callbackInfo.cancel();
            return;
        }
        if (bl) {
            this.nextRunTick = this.ticksSinceStart + 1L;
        }
    }

    @Unique
    private boolean plaincraft$hasPlayer(MinecraftServer minecraftServer) {
        try {
            boolean bl = minecraftServer != null && minecraftServer.method_3760() != null && !minecraftServer.method_3760().method_14571().isEmpty();
            this.plaincraft$playerInspectionWarningLogged = false;
            return bl;
        }
        catch (Throwable throwable) {
            if (!this.plaincraft$playerInspectionWarningLogged) {
                this.plaincraft$playerInspectionWarningLogged = true;
                System.err.println("[PlainCraft Chunky AutoGen] Could not inspect online players; startup wall-clock timer remains paused: " + String.valueOf(throwable));
            }
            return false;
        }
    }

    @Inject(method={"scheduleChunkyTask(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/class_3218;Ljava/lang/String;DDLjava/lang/String;II)V"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=1)
    private void plaincraft$preserveExistingChunkyTask(MinecraftServer minecraftServer, ServerLevel serverLevel, String string, double d, double d2, String string2, int n, int n2, CallbackInfo callbackInfo) {
        boolean bl;
        boolean bl2;
        if ("steady".equals(string2) && !this.startupTaskPending) {
            if (!this.plaincraft$steadySuppressionLogged) {
                this.plaincraft$steadySuppressionLogged = true;
                System.out.println("[PlainCraft Chunky AutoGen] Startup Chunky is already complete; automatic steady Chunky scheduling is disabled. Manual /chunky commands and normal player chunk loading remain available.");
            }
            callbackInfo.cancel();
            return;
        }
        try {
            Chunky chunky = ChunkyProvider.get();
            bl2 = !chunky.getGenerationTasks().isEmpty();
            bl = !bl2 && chunky.getTaskLoader().loadTasks().stream().anyMatch(generationTask -> !generationTask.isCancelled());
            this.plaincraft$taskInspectionWarningLogged = false;
        }
        catch (Throwable throwable) {
            if (!this.plaincraft$taskInspectionWarningLogged) {
                this.plaincraft$taskInspectionWarningLogged = true;
                System.err.println("[PlainCraft Chunky AutoGen] Could not verify Chunky task ownership; the requested task was skipped to avoid cancelling player work: " + String.valueOf(throwable));
            }
            callbackInfo.cancel();
            return;
        }
        if (!bl2) {
            this.plaincraft$existingTaskWarningLogged = false;
            if (bl) {
                System.out.println("[PlainCraft Chunky AutoGen] Ignoring an inactive resumable Chunky task; the requested " + string2 + " task will replace it.");
            }
            return;
        }
        if ("startup".equals(string2)) {
            StartupTaskScheduleState.deferStartup(this);
        }
        if (!this.plaincraft$existingTaskWarningLogged) {
            this.plaincraft$existingTaskWarningLogged = true;
            System.out.println("[PlainCraft Chunky AutoGen] Existing Chunky task detected; requested phase=" + string2 + ", world=" + string + ", radiusBlocks=" + Math.max(1, n) * 16 + " skipped without cancellation. active=" + bl2 + ", resumable=" + bl + ".");
        }
        callbackInfo.cancel();
    }
}

