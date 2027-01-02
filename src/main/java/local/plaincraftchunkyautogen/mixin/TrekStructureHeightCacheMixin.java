package local.plaincraftchunkyautogen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import local.plaincraftchunkyautogen.TrekStructureHeightCache;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.StructureSet.StructureSelectionEntry;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ChunkGenerator.class})
public abstract class TrekStructureHeightCacheMixin {
   @WrapMethod(method = "method_41044", remap = false)
   private boolean plaincraft$trekStructureHeightScope(
      StructureSelectionEntry entry, StructureManager structures, RegistryAccess registry, RandomState noise,
      StructureTemplateManager templates, long seed, ChunkAccess chunk, ChunkPos pos, SectionPos section,
      Operation<Boolean> original
   ) {
      TrekStructureHeightCache.begin(entry.structure());
      try {
         return original.call(entry, structures, registry, noise, templates, seed, chunk, pos, section);
      } finally {
         TrekStructureHeightCache.end();
      }
   }

   @Inject(
      method = {"method_20402"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void plaincraft$reuseTrekStructureHeight(
      int var1, int var2, Types var3, LevelHeightAccessor var4, RandomState var5, CallbackInfoReturnable<Integer> var6
   ) {
      ChunkGenerator var7 = (ChunkGenerator)(Object)this;
      if (TrekStructureHeightCache.lookup(var7, var1, var2, var3, var4, var5)) {
         var6.setReturnValue(TrekStructureHeightCache.cachedValue());
      }
   }

   @Inject(
      method = {"method_20402"},
      at = {@At("RETURN")}
   )
   private void plaincraft$storeTrekStructureHeight(
      int var1, int var2, Types var3, LevelHeightAccessor var4, RandomState var5, CallbackInfoReturnable<Integer> var6
   ) {
      TrekStructureHeightCache.store((ChunkGenerator)(Object)this, var1, var2, var3, var4, var5, (Integer)var6.getReturnValue());
   }
}
