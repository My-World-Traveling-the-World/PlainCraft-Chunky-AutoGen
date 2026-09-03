/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.world.level.biome.Biome
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.gen.Accessor
 */
package local.plaincraftchunkyautogen.surface;

import java.util.function.Predicate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets={"net.minecraft.class_6686$class_6689"}, remap=false)
public interface PlainCraftBiomeConditionAccessor {
    @Accessor(value="field_36415")
    public Predicate<ResourceKey<Biome>> plaincraft$biomePredicate();
}

