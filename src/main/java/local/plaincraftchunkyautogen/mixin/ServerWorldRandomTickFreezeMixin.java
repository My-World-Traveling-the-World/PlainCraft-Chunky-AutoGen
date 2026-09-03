/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.ModifyVariable
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PregenerationFreeze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets={"net.minecraft.class_3218"}, remap=false)
public abstract class ServerWorldRandomTickFreezeMixin {
    @ModifyVariable(method={"method_18203(Lnet/minecraft/class_2818;I)V"}, at=@At(value="HEAD"), argsOnly=true, ordinal=0, remap=false, require=0)
    private int plaincraft$pauseRandomTicks(int n) {
        return PregenerationFreeze.active() ? 0 : n;
    }
}

