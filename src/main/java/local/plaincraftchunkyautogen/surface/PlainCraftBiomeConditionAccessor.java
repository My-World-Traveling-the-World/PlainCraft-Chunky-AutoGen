package local.plaincraftchunkyautogen.surface;

import java.util.function.Predicate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(
   targets = {"net.minecraft.class_6686$class_6689"},
   remap = false
)
public interface PlainCraftBiomeConditionAccessor {
   @Accessor("field_36415")
   Predicate<ResourceKey<Biome>> plaincraft$biomePredicate();
}
