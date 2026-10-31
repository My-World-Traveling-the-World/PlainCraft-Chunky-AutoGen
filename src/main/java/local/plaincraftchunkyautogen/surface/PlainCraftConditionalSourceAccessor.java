package local.plaincraftchunkyautogen.surface;

import net.minecraft.world.level.levelgen.SurfaceRules.ConditionSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(
   targets = {"net.minecraft.class_6686$class_6718"},
   remap = false
)
public interface PlainCraftConditionalSourceAccessor {
   @Accessor("comp_215")
   ConditionSource plaincraft$conditionSource();
}
