/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.server.MinecraftServer
 *  net.minecraft.server.level.ServerLevel
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"}, remap=false)
public abstract class ChunkyTaskShutdownGuardMixin {
    @Inject(method={"scheduleChunkyTask(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/class_3218;Ljava/lang/String;DDLjava/lang/String;II)V"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=1)
    private void plaincraft$rejectTaskDuringShutdown(MinecraftServer minecraftServer, ServerLevel serverLevel, String string, double d, double d2, String string2, int n, int n2, CallbackInfo callbackInfo) {
        if (!minecraftServer.method_3806() || minecraftServer.method_16043()) {
            System.err.println("[PlainCraft Chunky AutoGen] Rejected Chunky task during server shutdown: phase=" + string2 + ", world=" + string + ".");
            callbackInfo.cancel();
        }
    }
}

