/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.LongAdder;
import local.plaincraftchunkyautogen.DiagnosticLog;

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
    /** 0.7.37：biome 线程级缓存的命中/未命中（未命中 = 真正调用了 biomeSupplier）。 */
    private static final LongAdder BIOME_CACHE_HITS = new LongAdder();
    private static final LongAdder BIOME_CACHE_MISSES = new LongAdder();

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
        BIOME_CACHE_HITS.reset();
        BIOME_CACHE_MISSES.reset();
    }

    /** 0.7.37：biome 缓存命中（省下一次 biomeSupplier 调用）。 */
    public static void onBiomeCacheHit() {
        BIOME_CACHE_HITS.increment();
    }

    /** 0.7.37：biome 缓存未命中（真的查了一次 biome）。 */
    public static void onBiomeCacheMiss() {
        BIOME_CACHE_MISSES.increment();
    }

    public static void onPlanCompiled(int n, int n2) {
        COMPILED_PLANS.increment();
        SOURCE_RULES.add(n);
        BIOME_GUARDED_RULES.add(n2);
        if (n2 > 0) {
            OPTIMIZED_PLANS.increment();
        }
    }

    public static void onCandidateBuilt(int n, int n2) {
        CANDIDATE_BUILDS.increment();
        CANDIDATE_RULES.add(n2);
        PRUNED_RULES.add(n - n2);
    }

    public static void onFactoryFailure() {
        FACTORY_FAILURES.increment();
    }

    public static void onRuntimeSample(long l, long l2, long l3, boolean bl, int n, int n2, boolean bl2, boolean bl3) {
        RUNTIME_SAMPLES.increment();
        BIOME_SUPPLIER_NANOS.add(Math.max(0L, l));
        CANDIDATE_LOOKUP_NANOS.add(Math.max(0L, l2));
        RULE_LOOP_NANOS.add(Math.max(0L, l3));
        if (bl) {
            RUNTIME_CANDIDATE_REBUILDS.increment();
        } else {
            RUNTIME_CANDIDATE_HITS.increment();
        }
        SAMPLED_CANDIDATES.add(n);
        SAMPLED_RULES_TESTED.add(n2);
        if (bl2) {
            SAMPLED_MATCHES.increment();
        }
        if (bl3) {
            SINGLE_CANDIDATE_FAST_PATHS.increment();
        }
    }

    public static void logTelemetry() {
        long l = CANDIDATE_BUILDS.sum();
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] SurfaceRule compile optimizer: plans=%d/%d optimized, sourceRules=%d, biomeGuards=%d, candidates=%d builds/%.2f average rules, pruned=%d, factoryFailures=%d.%n", OPTIMIZED_PLANS.sum(), COMPILED_PLANS.sum(), SOURCE_RULES.sum(), BIOME_GUARDED_RULES.sum(), l, l == 0L ? 0.0 : (double)CANDIDATE_RULES.sum() / (double)l, PRUNED_RULES.sum(), FACTORY_FAILURES.sum());
        long l2 = RUNTIME_SAMPLES.sum();
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] SurfaceRule runtime samples: rate=1/65536, samples=%d, biomeSupplier=%.1fms/%.2fus average, candidateLookup=%.1fms/%.2fus average, rebuilds=%d, cacheHits=%d, ruleLoop=%.1fms/%.2fus average, candidates=%.2f average, tested=%.2f average, matches=%d, singleFastPath=%d/%.2f%%.%n", l2, SurfaceRuleCompileOptimizerTelemetry.millis(BIOME_SUPPLIER_NANOS.sum()), SurfaceRuleCompileOptimizerTelemetry.averageMicros(BIOME_SUPPLIER_NANOS.sum(), l2), SurfaceRuleCompileOptimizerTelemetry.millis(CANDIDATE_LOOKUP_NANOS.sum()), SurfaceRuleCompileOptimizerTelemetry.averageMicros(CANDIDATE_LOOKUP_NANOS.sum(), l2), RUNTIME_CANDIDATE_REBUILDS.sum(), RUNTIME_CANDIDATE_HITS.sum(), SurfaceRuleCompileOptimizerTelemetry.millis(RULE_LOOP_NANOS.sum()), SurfaceRuleCompileOptimizerTelemetry.averageMicros(RULE_LOOP_NANOS.sum(), l2), SurfaceRuleCompileOptimizerTelemetry.average(SAMPLED_CANDIDATES.sum(), l2), SurfaceRuleCompileOptimizerTelemetry.average(SAMPLED_RULES_TESTED.sum(), l2), SAMPLED_MATCHES.sum(), SINGLE_CANDIDATE_FAST_PATHS.sum(), l2 == 0L ? 0.0 : (double)SINGLE_CANDIDATE_FAST_PATHS.sum() * 100.0 / (double)l2);
        // 0.7.37：biome 线程级缓存的命中率 —— 直接量化「少问了多少次 biome」。
        // 命中率越高，说明规则树层数（真机实测平均 147 层）带来的重复查询被吃掉得越多。
        long hits = BIOME_CACHE_HITS.sum();
        long misses = BIOME_CACHE_MISSES.sum();
        long lookups = hits + misses;
        // 注意 %d 与 %f 都是 4 个占位符，参数顺序必须与格式串一一对应：
        //   hits=%d, misses=%d, hitRate=%.2f%%, savedLookups=%d
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] SurfaceRule biome cache: hits=%d, misses=%d, hitRate=%.2f%%, savedLookups=%d.%n", hits, misses, lookups == 0L ? 0.0 : (double)hits * 100.0 / (double)lookups, hits);
    }

    private static double millis(long l) {
        return (double)l / 1000000.0;
    }

    private static double averageMicros(long l, long l2) {
        return l2 == 0L ? 0.0 : (double)l / 1000.0 / (double)l2;
    }

    private static double average(long l, long l2) {
        return l2 == 0L ? 0.0 : (double)l / (double)l2;
    }
}

