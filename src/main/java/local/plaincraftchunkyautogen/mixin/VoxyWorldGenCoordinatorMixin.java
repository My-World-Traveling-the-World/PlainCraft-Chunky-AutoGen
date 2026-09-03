/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"com.ethan.voxyworldgenv2.core.ChunkGenerationManager"}, remap=false)
public abstract class VoxyWorldGenCoordinatorMixin {
    @Inject(method={"initialize"}, at={@At(value="TAIL")}, remap=false, require=0)
    private void plaincraft$coordinateWithChunky(CallbackInfo callbackInfo) {
        try {
            Method method = this.getClass().getMethod("setPauseCheck", BooleanSupplier.class);
            method.invoke((Object)this, AdaptiveChunkController::shouldPauseAuxiliaryWorldgen);
            System.out.println("[PlainCraft Chunky AutoGen] Voxy WorldGen V2 coordinated with adaptive QoS.");
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            System.err.println("[PlainCraft Chunky AutoGen] Unable to coordinate Voxy WorldGen V2: " + reflectiveOperationException.getMessage());
        }
    }
}

