package net.minecraft;

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Supplier;
import local.plaincraftchunkyautogen.SurfaceBiomeRulePlan;
import local.plaincraftchunkyautogen.SurfaceRuleCompileOptimizerTelemetry;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules.SurfaceRule;

public final class PlainCraftBiomeFilteredSequenceRule implements SurfaceRule {
   private static final int TELEMETRY_SAMPLE_MASK = 65535;
   private static final ThreadLocal<PlainCraftBiomeFilteredSequenceRule.ContextBiomeSupplier> CONTEXT_BIOME_SUPPLIER = ThreadLocal.withInitial(
      PlainCraftBiomeFilteredSequenceRule.ContextBiomeSupplier::new
   );
   private static volatile Field biomeSupplierField;
   private final List<SurfaceRule> sourceRules;
   private final SurfaceBiomeRulePlan plan;
   private final Supplier<Holder<Biome>> biomeSupplier;
   private Holder<Biome> lastBiome;
   private int[] lastCandidates;
   private SurfaceRule lastSingleCandidate;
   private int telemetrySampleCounter;

   private PlainCraftBiomeFilteredSequenceRule(List<SurfaceRule> var1, SurfaceBiomeRulePlan var2, Supplier<Holder<Biome>> var3) {
      this.sourceRules = var1;
      this.plan = var2;
      this.biomeSupplier = var3;
   }

   public static Object create(List<?> var0, SurfaceBiomeRulePlan var1, Object var2) {
      try {
         PlainCraftBiomeFilteredSequenceRule.ContextBiomeSupplier var3 = CONTEXT_BIOME_SUPPLIER.get();
         Supplier var4 = var3.supplier;
         if (var3.context != var2 || var4 == null) {
            var4 = (Supplier)biomeSupplierField(var2).get(var2);
            var3.context = var2;
            var3.supplier = var4;
         }

         return new PlainCraftBiomeFilteredSequenceRule((java.util.List<SurfaceRule>)(Object)var0, var1, (Supplier<net.minecraft.core.Holder<Biome>>)(Object)var4);
      } catch (RuntimeException | ReflectiveOperationException var5) {
         SurfaceRuleCompileOptimizerTelemetry.onFactoryFailure();
         return null;
      }
   }

   private static Field biomeSupplierField(Object var0) throws NoSuchFieldException {
      Field var1 = biomeSupplierField;
      if (var1 != null && var1.getDeclaringClass().isInstance(var0)) {
         return var1;
      } else {
         synchronized (PlainCraftBiomeFilteredSequenceRule.class) {
            var1 = biomeSupplierField;
            if (var1 == null || !var1.getDeclaringClass().isInstance(var0)) {
               var1 = field(var0.getClass(), "field_35614");
               biomeSupplierField = var1;
            }

            return var1;
         }
      }
   }

   private static Field field(Class<?> var0, String var1) throws NoSuchFieldException {
      for (Class var2 = var0; var2 != null; var2 = var2.getSuperclass()) {
         try {
            Field var3 = var2.getDeclaredField(var1);
            var3.setAccessible(true);
            return var3;
         } catch (NoSuchFieldException var4) {
         }
      }

      throw new NoSuchFieldException(var1);
   }

   @Override
   public BlockState tryApply(int var1, int var2, int var3) {
      int var4 = this.telemetrySampleCounter + 1 & 65535;
      this.telemetrySampleCounter = var4;
      boolean var5 = var4 == 0;
      long var6 = var5 ? System.nanoTime() : 0L;
      Holder var8 = this.biomeSupplier.get();
      long var9 = var5 ? System.nanoTime() : 0L;
      int[] var11 = this.lastCandidates;
      boolean var12 = var8 != this.lastBiome || var11 == null;
      if (var12) {
         var11 = this.plan.candidates(var8);
         this.lastCandidates = var11;
         this.lastBiome = var8;
         this.lastSingleCandidate = var11.length == 1 ? this.sourceRules.get(var11[0]) : null;
      }

      long var13 = var5 ? System.nanoTime() : 0L;
      int var15 = 0;
      SurfaceRule var16 = this.lastSingleCandidate;
      if (var16 != null) {
         BlockState var22 = var16.tryApply(var1, var2, var3);
         if (var5) {
            SurfaceRuleCompileOptimizerTelemetry.onRuntimeSample(var9 - var6, var13 - var9, System.nanoTime() - var13, var12, 1, 1, var22 != null, true);
         }

         return var22;
      } else {
         for (int var20 : var11) {
            var15++;
            BlockState var21 = this.sourceRules.get(var20).tryApply(var1, var2, var3);
            if (var21 != null) {
               if (var5) {
                  SurfaceRuleCompileOptimizerTelemetry.onRuntimeSample(
                     var9 - var6, var13 - var9, System.nanoTime() - var13, var12, var11.length, var15, true, false
                  );
               }

               return var21;
            }
         }

         if (var5) {
            SurfaceRuleCompileOptimizerTelemetry.onRuntimeSample(var9 - var6, var13 - var9, System.nanoTime() - var13, var12, var11.length, var15, false, false);
         }

         return null;
      }
   }

   private static final class ContextBiomeSupplier {
      private Object context;
      private Supplier<Holder<Biome>> supplier;
   }
}
