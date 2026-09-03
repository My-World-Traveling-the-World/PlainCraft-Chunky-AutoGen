/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.world.level.biome.Biome
 *  net.minecraft.world.level.levelgen.SurfaceRules$ConditionSource
 *  net.minecraft.world.level.levelgen.SurfaceRules$RuleSource
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.Unique
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Coerce
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package local.plaincraftchunkyautogen.surface;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import local.plaincraftchunkyautogen.SurfaceBiomeRulePlan;
import local.plaincraftchunkyautogen.SurfaceRuleCompileOptimizerTelemetry;
import local.plaincraftchunkyautogen.surface.PlainCraftBiomeConditionAccessor;
import local.plaincraftchunkyautogen.surface.PlainCraftCompiledSequenceAccessor;
import local.plaincraftchunkyautogen.surface.PlainCraftConditionalSourceAccessor;
import net.minecraft.PlainCraftBiomeFilteredSequenceRule;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.minecraft.class_6686$class_6710"}, remap=false)
abstract class PlainCraftSurfaceSequenceCompileMixin {
    @Shadow
    @Final
    private List<SurfaceRules.RuleSource> comp_209;
    @Unique
    private volatile SurfaceBiomeRulePlan plaincraft$biomePlan;

    PlainCraftSurfaceSequenceCompileMixin() {
    }

    @Inject(method={"method_39086"}, at={@At(value="RETURN")}, cancellable=true, remap=false)
    private void plaincraft$optimizeCompiledSequence(@Coerce Object object, CallbackInfoReturnable<Object> callbackInfoReturnable) {
        Object object2;
        Object object3 = callbackInfoReturnable.getReturnValue();
        if (!(object3 instanceof PlainCraftCompiledSequenceAccessor)) {
            return;
        }
        PlainCraftCompiledSequenceAccessor plainCraftCompiledSequenceAccessor = (PlainCraftCompiledSequenceAccessor)object3;
        object3 = this.plaincraft$biomePlan();
        if (((SurfaceBiomeRulePlan)object3).optimized() && (object2 = PlainCraftBiomeFilteredSequenceRule.create(plainCraftCompiledSequenceAccessor.plaincraft$compiledRules(), (SurfaceBiomeRulePlan)object3, object)) != null) {
            callbackInfoReturnable.setReturnValue(object2);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Unique
    private SurfaceBiomeRulePlan plaincraft$biomePlan() {
        SurfaceBiomeRulePlan surfaceBiomeRulePlan = this.plaincraft$biomePlan;
        if (surfaceBiomeRulePlan != null) {
            return surfaceBiomeRulePlan;
        }
        PlainCraftSurfaceSequenceCompileMixin plainCraftSurfaceSequenceCompileMixin = this;
        synchronized (plainCraftSurfaceSequenceCompileMixin) {
            surfaceBiomeRulePlan = this.plaincraft$biomePlan;
            if (surfaceBiomeRulePlan != null) {
                return surfaceBiomeRulePlan;
            }
            ArrayList<Predicate<ResourceKey<Biome>>> arrayList = new ArrayList<Predicate<ResourceKey<Biome>>>(this.comp_209.size());
            int n = 0;
            for (SurfaceRules.RuleSource ruleSource : this.comp_209) {
                Predicate<ResourceKey<Biome>> predicate = PlainCraftSurfaceSequenceCompileMixin.biomePredicate(ruleSource);
                arrayList.add(predicate);
                if (predicate == null) continue;
                ++n;
            }
            SurfaceRuleCompileOptimizerTelemetry.onPlanCompiled(this.comp_209.size(), n);
            this.plaincraft$biomePlan = surfaceBiomeRulePlan = new SurfaceBiomeRulePlan(arrayList, n);
            return surfaceBiomeRulePlan;
        }
    }

    private static Predicate<ResourceKey<Biome>> biomePredicate(SurfaceRules.RuleSource ruleSource) {
        PlainCraftConditionalSourceAccessor plainCraftConditionalSourceAccessor;
        SurfaceRules.ConditionSource conditionSource;
        if (ruleSource instanceof PlainCraftConditionalSourceAccessor && (conditionSource = (plainCraftConditionalSourceAccessor = (PlainCraftConditionalSourceAccessor)ruleSource).plaincraft$conditionSource()) instanceof PlainCraftBiomeConditionAccessor) {
            PlainCraftBiomeConditionAccessor plainCraftBiomeConditionAccessor = (PlainCraftBiomeConditionAccessor)conditionSource;
            return plainCraftBiomeConditionAccessor.plaincraft$biomePredicate();
        }
        return null;
    }
}

