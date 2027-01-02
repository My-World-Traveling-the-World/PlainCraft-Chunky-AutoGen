package local.plaincraftchunkyautogen;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/** Replays two overlapping dimensions, a restart and late cache registration offline. */
final class TaskMemoryTelemetryCheck {
    private TaskMemoryTelemetryCheck() {}

    static void run() {
        var output = new ByteArrayOutputStream();
        var previous = System.out;
        try (var capture = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capture);
            AdaptiveChunkController.onTaskStart();
            AdaptiveChunkController.onTaskStart();
            AdaptiveChunkController.onTaskEnd();
            TaskMemoryTelemetry.maybeSamplePeriodic();
            AdaptiveChunkController.onTaskEnd();
            AdaptiveChunkController.onTaskStart();
            TaskMemoryTelemetry.maybeSamplePeriodic();
            AdaptiveChunkController.onTaskEnd();
            checkCaches();
        } finally {
            System.setOut(previous);
        }
        String log = output.toString(StandardCharsets.UTF_8);
        var samples = log.lines().filter(line -> line.contains("Memory telemetry ")).toList();
        if (samples.size() != 4) throw new AssertionError("overlapping runs changed sampling: " + samples);
        for (int i = 0; i < samples.size(); i += 2) {
            String start = samples.get(i);
            if (!start.contains("telemetry start:") || !start.contains("gc=0 collections/0ms")
                    || !start.contains("heapDelta=+0MB") || !samples.get(i + 1).contains("telemetry end:")) {
                throw new AssertionError("wrong GC baseline: " + samples);
            }
        }
        if (!log.contains("voxy=2.00(-3.00)") || !log.contains("roadweaver=1.00(n/a)") || log.contains("private text")) {
            throw new AssertionError("bad cache attribution");
        }
        checkHistogram();
    }

    private static void checkCaches() {
        Map<String, Object> providers = new HashMap<>();
        providers.put("voxy:heap_bytes_v1", (LongSupplier) () -> 5L << 20);
        providers.put("vss:heap_bytes_v1", (LongSupplier) () -> -1);
        providers.put("plaincraft_great_wall:heap_bytes_v1", (LongSupplier) () -> {
            throw new IllegalStateException("private text");
        });
        var baseline = HeapDiagnostics.readCaches(providers::get);
        if (!baseline.equals(Map.of("voxy", 5L << 20))) throw new AssertionError(baseline);
        providers.put("voxy:heap_bytes_v1", (LongSupplier) () -> 2L << 20);
        providers.put("roadweaver:heap_bytes_v1", (LongSupplier) () -> 1L << 20);
        HeapDiagnostics.logCaches("during-chunky", HeapDiagnostics.readCaches(providers::get), baseline);
    }

    private static void checkHistogram() {
        String summary = HeapDiagnostics.summarizeHistogram("""
                 num     #instances         #bytes  class name (module)
                   1:           128        8388608  [J (java.base@25)
                   2:            10        4194304  [Lme.cortex.voxy.common.world.WorldSection;
                   3:          1024        2097152  me.cortex.voxy.common.world.WorldSection
                   4:          1024        1048576  me.cortex.voxy.common.world.WorldEngine
                   5:           512         524288  dev.xantha.vss.Store
                   6:           512         262144  local.plaincraftbiomeoptimizer.BiomeResultCache
                   7:            23          16384  net.minecraft.class_2818
                   8:             9           8192  net.minecraft.class_2839
                   9:            12           3072  net.minecraft.class_6568
                  10:            13            832  net.minecraft.world.level.biome.Climate$Sampler
                """);
        if (!summary.contains("[J=128/8.00") || !summary.contains("me.cortex.voxy.*=3.00")
                || !summary.contains("local.plaincraftbiomeoptimizer.*=0.25")
                || !summary.contains("NoiseChunk=12") || !summary.contains("Climate.Sampler=13")
                || !summary.contains("dev.xantha.vss.*=0.50") || !summary.contains("includes unreachable")) {
            throw new AssertionError(summary);
        }
    }
}
