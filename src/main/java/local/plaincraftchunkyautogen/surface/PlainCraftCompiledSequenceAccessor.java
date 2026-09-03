/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.gen.Accessor
 */
package local.plaincraftchunkyautogen.surface;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets={"net.minecraft.class_6686$class_6709"}, remap=false)
public interface PlainCraftCompiledSequenceAccessor {
    @Accessor(value="comp_208")
    public List<?> plaincraft$compiledRules();
}

