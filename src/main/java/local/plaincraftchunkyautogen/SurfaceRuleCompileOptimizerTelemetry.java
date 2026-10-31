package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.LongAdder;

public final class SurfaceRuleCompileOptimizerTelemetry {
   private static final LongAdder COMPILED_PLANS = new LongAdder();
   private static final LongAdder OPTIMIZED_PLANS = new LongAdder();
   private static final LongAdder SOURCE_RULES = new LongAdder();
   private static final LongAdder BIOME_GUARDED_RULES = new LongAdder();
   private static final LongAdder CANDIDATE_BUILDS = new LongAdder();
   private static final LongAdder CANDIDATE_RULES = new LongAdder();
   private static final LongAdder PRUNED_RULES = new LongAdder();
   private static final LongAdder FACTORY_FAILURES = new LongAdder();
   private static final LongAdder RUNTIME_SAMPLES = new LongAdder();
   private static final LongAdder BIOME_SUPPLIER_NANOS = new LongAdder();
   private static final LongAdder CANDIDATE_LOOKUP_NANOS = new LongAdder();
   private static final LongAdder RULE_LOOP_NANOS = new LongAdder();
   private static final LongAdder RUNTIME_CANDIDATE_REBUILDS = new LongAdder();
   private static final LongAdder RUNTIME_CANDIDATE_HITS = new LongAdder();
   private static final LongAdder SAMPLED_CANDIDATES = new LongAdder();
   private static final LongAdder SAMPLED_RULES_TESTED = new LongAdder();
   private static final LongAdder SAMPLED_MATCHES = new LongAdder();
   private static final LongAdder SINGLE_CANDIDATE_FAST_PATHS = new LongAdder();

   private SurfaceRuleCompileOptimizerTelemetry() {
   }

   public static void reset() {
      COMPILED_PLANS.reset();
      OPTIMIZED_PLANS.reset();
      SOURCE_RULES.reset();
      BIOME_GUARDED_RULES.reset();
      CANDIDATE_BUILDS.reset();
      CANDIDATE_RULES.reset();
      PRUNED_RULES.reset();
      FACTORY_FAILURES.reset();
      RUNTIME_SAMPLES.reset();
      BIOME_SUPPLIER_NANOS.reset();
      CANDIDATE_LOOKUP_NANOS.reset();
      RULE_LOOP_NANOS.reset();
      RUNTIME_CANDIDATE_REBUILDS.reset();
      RUNTIME_CANDIDATE_HITS.reset();
      SAMPLED_CANDIDATES.reset();
      SAMPLED_RULES_TESTED.reset();
      SAMPLED_MATCHES.reset();
      SINGLE_CANDIDATE_FAST_PATHS.reset();
   }

   public static void onPlanCompiled(int var0, int var1) {
      COMPILED_PLANS.increment();
      SOURCE_RULES.add((long)var0);
      BIOME_GUARDED_RULES.add((long)var1);
      if (var1 > 0) {
         OPTIMIZED_PLANS.increment();
      }
   }

   public static void onCandidateBuilt(int var0, int var1) {
      CANDIDATE_BUILDS.increment();
      CANDIDATE_RULES.add((long)var1);
      PRUNED_RULES.add((long)(var0 - var1));
   }

   public static void onFactoryFailure() {
      FACTORY_FAILURES.increment();
   }

   public static void onRuntimeSample(long var0, long var2, long var4, boolean var6, int var7, int var8, boolean var9, boolean var10) {
      RUNTIME_SAMPLES.increment();
      BIOME_SUPPLIER_NANOS.add(Math.max(0L, var0));
      CANDIDATE_LOOKUP_NANOS.add(Math.max(0L, var2));
      RULE_LOOP_NANOS.add(Math.max(0L, var4));
      if (var6) {
         RUNTIME_CANDIDATE_REBUILDS.increment();
      } else {
         RUNTIME_CANDIDATE_HITS.increment();
      }

      SAMPLED_CANDIDATES.add((long)var7);
      SAMPLED_RULES_TESTED.add((long)var8);
      if (var9) {
         SAMPLED_MATCHES.increment();
      }

      if (var10) {
         SINGLE_CANDIDATE_FAST_PATHS.increment();
      }
   }

   public static void logTelemetry() {
      long var0 = CANDIDATE_BUILDS.sum();
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] SurfaceRule compile optimizer: plans=%d/%d optimized, sourceRules=%d, biomeGuards=%d, candidates=%d builds/%.2f average rules, pruned=%d, factoryFailures=%d.%n",
         OPTIMIZED_PLANS.sum(),
         COMPILED_PLANS.sum(),
         SOURCE_RULES.sum(),
         BIOME_GUARDED_RULES.sum(),
         var0,
         var0 == 0L ? 0.0 : (double)CANDIDATE_RULES.sum() / (double)var0,
         PRUNED_RULES.sum(),
         FACTORY_FAILURES.sum()
      );
      long var2 = RUNTIME_SAMPLES.sum();
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] SurfaceRule runtime samples: rate=1/65536, samples=%d, biomeSupplier=%.1fms/%.2fus average, candidateLookup=%.1fms/%.2fus average, rebuilds=%d, cacheHits=%d, ruleLoop=%.1fms/%.2fus average, candidates=%.2f average, tested=%.2f average, matches=%d, singleFastPath=%d/%.2f%%.%n",
         var2,
         millis(BIOME_SUPPLIER_NANOS.sum()),
         averageMicros(BIOME_SUPPLIER_NANOS.sum(), var2),
         millis(CANDIDATE_LOOKUP_NANOS.sum()),
         averageMicros(CANDIDATE_LOOKUP_NANOS.sum(), var2),
         RUNTIME_CANDIDATE_REBUILDS.sum(),
         RUNTIME_CANDIDATE_HITS.sum(),
         millis(RULE_LOOP_NANOS.sum()),
         averageMicros(RULE_LOOP_NANOS.sum(), var2),
         average(SAMPLED_CANDIDATES.sum(), var2),
         average(SAMPLED_RULES_TESTED.sum(), var2),
         SAMPLED_MATCHES.sum(),
         SINGLE_CANDIDATE_FAST_PATHS.sum(),
         var2 == 0L ? 0.0 : (double)SINGLE_CANDIDATE_FAST_PATHS.sum() * 100.0 / (double)var2
      );
   }

   private static double millis(long var0) {
      return (double)var0 / 1000000.0;
   }

   private static double averageMicros(long var0, long var2) {
      return var2 == 0L ? 0.0 : (double)var0 / 1000.0 / (double)var2;
   }

   private static double average(long var0, long var2) {
      return var2 == 0L ? 0.0 : (double)var0 / (double)var2;
   }
}
