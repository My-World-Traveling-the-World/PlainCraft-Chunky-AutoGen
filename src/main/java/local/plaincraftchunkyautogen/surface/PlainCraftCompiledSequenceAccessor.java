package local.plaincraftchunkyautogen.surface;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(
   targets = {"net.minecraft.class_6686$class_6709"},
   remap = false
)
public interface PlainCraftCompiledSequenceAccessor {
   @Accessor("comp_208")
   List<?> plaincraft$compiledRules();
}
