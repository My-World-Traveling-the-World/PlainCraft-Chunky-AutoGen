/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.Holder
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.world.level.biome.Biome
 */
package local.plaincraftchunkyautogen;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Predicate;
import local.plaincraftchunkyautogen.SurfaceRuleCompileOptimizerTelemetry;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

public final class SurfaceBiomeRulePlan {
    private final Predicate<ResourceKey<Biome>>[] biomePredicates;
    private final int biomeGuardedRules;
    private IdentityHashMap<Holder<Biome>, int[]> candidatesByBiome;
    private volatile Holder<Biome> lastBiome;
    private volatile int[] lastCandidates;

    public SurfaceBiomeRulePlan(List<Predicate<ResourceKey<Biome>>> list, int n) {
        this.biomePredicates = (Predicate[])list.toArray(Predicate[]::new);
        this.biomeGuardedRules = n;
    }

    public boolean optimized() {
        return this.biomeGuardedRules > 0;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public int[] candidates(Holder<Biome> holder) {
        Holder<Biome> holder2 = this.lastBiome;
        int[] nArray = this.lastCandidates;
        if (holder == holder2 && nArray != null) {
            return nArray;
        }
        SurfaceBiomeRulePlan surfaceBiomeRulePlan = this;
        synchronized (surfaceBiomeRulePlan) {
            int[] nArray2;
            holder2 = this.lastBiome;
            nArray = this.lastCandidates;
            if (holder == holder2 && nArray != null) {
                return nArray;
            }
            IdentityHashMap<Object, Object> identityHashMap = this.candidatesByBiome;
            int[] nArray3 = nArray2 = identityHashMap == null ? null : identityHashMap.get(holder);
            if (nArray2 == null) {
                nArray2 = this.buildCandidates(holder);
                if (holder2 != null) {
                    if (identityHashMap == null) {
                        identityHashMap = new IdentityHashMap(4);
                        identityHashMap.put(holder2, nArray);
                        this.candidatesByBiome = identityHashMap;
                    }
                    identityHashMap.put(holder, nArray2);
                }
            }
            this.lastCandidates = nArray2;
            this.lastBiome = holder;
            return nArray2;
        }
    }

    private int[] buildCandidates(Holder<Biome> holder) {
        int n = 0;
        for (Predicate<ResourceKey<Biome>> predicate : this.biomePredicates) {
            if (predicate != null && !holder.method_40224(predicate)) continue;
            ++n;
        }
        int[] nArray = new int[n];
        int n2 = 0;
        for (int i = 0; i < this.biomePredicates.length; ++i) {
            Predicate<ResourceKey<Biome>> predicate;
            predicate = this.biomePredicates[i];
            if (predicate != null && !holder.method_40224(predicate)) continue;
            nArray[n2++] = i;
        }
        SurfaceRuleCompileOptimizerTelemetry.onCandidateBuilt(this.biomePredicates.length, nArray.length);
        return nArray;
    }
}

