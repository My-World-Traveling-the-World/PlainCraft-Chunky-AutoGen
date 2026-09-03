/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.level.levelgen.SurfaceRules$ConditionSource
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.gen.Accessor
 */
package local.plaincraftchunkyautogen.surface;

import net.minecraft.world.level.levelgen.SurfaceRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets={"net.minecraft.class_6686$class_6718"}, remap=false)
public interface PlainCraftConditionalSourceAccessor {
    @Accessor(value="comp_215")
    public SurfaceRules.ConditionSource plaincraft$conditionSource();
}

