package local.plaincraftchunkyautogen.surface;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import local.plaincraftchunkyautogen.SurfaceBiomeRulePlan;
import local.plaincraftchunkyautogen.SurfaceRuleCompileOptimizerTelemetry;
import net.minecraft.PlainCraftBiomeFilteredSequenceRule;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.SurfaceRules.RuleSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"net.minecraft.class_6686$class_6710"},
   remap = false
)
abstract class PlainCraftSurfaceSequenceCompileMixin {
   @Shadow
   @Final
   private List<RuleSource> comp_209;
   @Unique
   private volatile SurfaceBiomeRulePlan plaincraft$biomePlan;

   @Inject(
      method = {"method_39086"},
      at = {@At("RETURN")},
      cancellable = true,
      remap = false
   )
   private void plaincraft$optimizeCompiledSequence(@Coerce Object var1, CallbackInfoReturnable<Object> var2) {
      if (var2.getReturnValue() instanceof PlainCraftCompiledSequenceAccessor var3) {
         SurfaceBiomeRulePlan var6 = this.plaincraft$biomePlan();
         if (var6.optimized()) {
            Object var5 = PlainCraftBiomeFilteredSequenceRule.create(var3.plaincraft$compiledRules(), var6, var1);
            if (var5 != null) {
               var2.setReturnValue(var5);
            }
         }
      }
   }

   @Unique
   private SurfaceBiomeRulePlan plaincraft$biomePlan() {
      SurfaceBiomeRulePlan var1 = this.plaincraft$biomePlan;
      if (var1 != null) {
         return var1;
      } else {
         synchronized (this) {
            var1 = this.plaincraft$biomePlan;
            if (var1 != null) {
               return var1;
            } else {
               ArrayList var3 = new ArrayList(this.comp_209.size());
               int var4 = 0;

               for (RuleSource var6 : this.comp_209) {
                  Predicate var7 = biomePredicate(var6);
                  var3.add(var7);
                  if (var7 != null) {
                     var4++;
                  }
               }

               SurfaceRuleCompileOptimizerTelemetry.onPlanCompiled(this.comp_209.size(), var4);
               var1 = new SurfaceBiomeRulePlan(var3, var4);
               this.plaincraft$biomePlan = var1;
               return var1;
            }
         }
      }
   }

   private static Predicate<ResourceKey<Biome>> biomePredicate(RuleSource var0) {
      if (var0 instanceof PlainCraftConditionalSourceAccessor var1 && var1.plaincraft$conditionSource() instanceof PlainCraftBiomeConditionAccessor var2) {
         return var2.plaincraft$biomePredicate();
      }

      return null;
   }
}
