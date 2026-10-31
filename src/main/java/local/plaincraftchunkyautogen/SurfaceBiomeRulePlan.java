package local.plaincraftchunkyautogen;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

public final class SurfaceBiomeRulePlan {
   private final Predicate<ResourceKey<Biome>>[] biomePredicates;
   private final int biomeGuardedRules;
   private IdentityHashMap<Holder<Biome>, int[]> candidatesByBiome;
   private volatile Holder<Biome> lastBiome;
   private volatile int[] lastCandidates;
   private final transient ThreadLocal<Holder<Biome>> tlBiome = new ThreadLocal<>();
   private final transient ThreadLocal<int[]> tlCandidates = new ThreadLocal<>();

   public SurfaceBiomeRulePlan(List<Predicate<ResourceKey<Biome>>> var1, int var2) {
      this.biomePredicates = var1.toArray(Predicate[]::new);
      this.biomeGuardedRules = var2;
   }

   public boolean optimized() {
      return this.biomeGuardedRules > 0;
   }

   public int[] candidates(Holder<Biome> var1) {
      Holder var2 = this.lastBiome;
      int[] var3 = this.lastCandidates;
      if (var1 == var2 && var3 != null) {
         return var3;
      } else if (var1 == this.tlBiome.get() && this.tlCandidates.get() != null) {
         return this.tlCandidates.get();
      } else {
         synchronized (this) {
            var2 = this.lastBiome;
            var3 = this.lastCandidates;
            if (var1 == var2 && var3 != null) {
               this.tlBiome.set(var1);
               this.tlCandidates.set(var3);
               return var3;
            } else {
               IdentityHashMap var7 = this.candidatesByBiome;
               int[] var6 = var7 == null ? null : (int[])var7.get(var1);
               if (var6 == null) {
                  var6 = this.buildCandidates(var1);
                  if (var2 != null) {
                     if (var7 == null) {
                        var7 = new IdentityHashMap(4);
                        var7.put(var2, var3);
                        this.candidatesByBiome = var7;
                     }

                     var7.put(var1, var6);
                  }
               }

               this.lastCandidates = var6;
               this.lastBiome = var1;
               this.tlBiome.set(var1);
               this.tlCandidates.set(var6);
               return var6;
            }
         }
      }
   }

   private int[] buildCandidates(Holder<Biome> var1) {
      int var2 = 0;

      for (Predicate var6 : this.biomePredicates) {
         if (var6 == null || var1.is(var6)) {
            var2++;
         }
      }

      int[] var7 = new int[var2];
      int var8 = 0;

      for (int var9 = 0; var9 < this.biomePredicates.length; var9++) {
         Predicate var10 = this.biomePredicates[var9];
         if (var10 == null || var1.is(var10)) {
            var7[var8++] = var9;
         }
      }

      SurfaceRuleCompileOptimizerTelemetry.onCandidateBuilt(this.biomePredicates.length, var7.length);
      return var7;
   }
}
