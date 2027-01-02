package local.plaincraftchunkyautogen;

import java.lang.management.ManagementFactory;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import javax.management.ObjectName;
import net.fabricmc.loader.api.FabricLoader;

/** Minute-level estimates of participating caches, independent of the submission budget. */
final class HeapDiagnostics {
    private static final double MIB = 1L << 20;
    private static final String[] MODULES = {
            "voxy", "vss", "plaincraft_great_wall", "streamsreflowing", "roadweaver", "plaincraft-chunky-autogen"
    };
    private static final AtomicBoolean HISTOGRAM_REQUESTED = new AtomicBoolean();

    private HeapDiagnostics() {}

    static Map<String, Long> readCaches() {
        try {
            return readCaches(FabricLoader.getInstance().getObjectShare()::get);
        } catch (LinkageError | IllegalStateException unavailable) {
            // Standalone admission checks run without the Fabric loader.
            return Map.of();
        }
    }

    static Map<String, Long> readCaches(Function<String, Object> lookup) {
        Map<String, Long> bytes = new LinkedHashMap<>();
        for (String id : MODULES) {
            try {
                Object value = lookup.apply(id + ":heap_bytes_v1");
                if (value instanceof LongSupplier supplier) {
                    long estimate = supplier.getAsLong();
                    if (estimate >= 0) bytes.put(id, estimate);
                }
            } catch (RuntimeException | LinkageError unavailable) {
                // The optional provider can disappear while its world is closing.
            }
        }
        return bytes;
    }

    static void logCaches(String phase, Map<String, Long> current, Map<String, Long> baseline) {
        if (current.isEmpty()) return;
        var estimates = new StringJoiner(", ");
        current.forEach((id, bytes) -> {
            Long start = baseline.get(id);
            String delta = start == null ? "n/a" : String.format(Locale.ROOT, "%+.2f", (bytes - start) / MIB);
            estimates.add(String.format(Locale.ROOT, "%s=%.2f(%s)", id, bytes / MIB, delta));
        });
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Java cache estimates %s MiB(delta from start): %s", phase, estimates);
    }

    // Explicit opt-in only. HotSpot's -all includes unreachable objects, avoiding a
    // requested full GC. The heap walk itself still requires a safepoint.
    static void requestHistogram() {
        if (!HISTOGRAM_REQUESTED.compareAndSet(false, true)) return;
        Thread.ofPlatform().daemon().name("PlainCraft Chunky heap histogram").start(() -> {
            try {
                var server = ManagementFactory.getPlatformMBeanServer();
                Object histogram = server.invoke(
                        new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram",
                        new Object[]{new String[]{"-all"}}, new String[]{String[].class.getName()});
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] %s", summarizeHistogram((String) histogram));
            } catch (Exception | LinkageError unavailable) {
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Heap histogram unavailable (%s)",
                        unavailable.getClass().getSimpleName());
            }
        });
    }

    static String summarizeHistogram(String histogram) {
        // Arrays are separate entries; class names alone cannot identify their owner.
        var rows = Pattern.compile("(?m)^\\h*\\d+:\\h+(\\d+)\\h+(\\d+)\\h+([\\w.$;\\[]+)").matcher(histogram);
        String[] packages = {"me.cortex.voxy.", "dev.xantha.vss.", "local.plaincraft.greatwall.",
                "dev.streamsreflowing.", "net.shiroha233.roadweaver.", "local.plaincraftchunkyautogen.",
                "local.plaincraftbiomeoptimizer.", "org.popcraft.chunky.", "com.ishland.c2me.",
                "local.tanshugetreesfabric.", "tannyjung.tanshugetrees_handcode.", "dev.diorama.", "net.minecraft."};
        long[] totals = new long[packages.length];
        var classes = new StringJoiner(", ");
        var terrain = new StringJoiner(", ");
        int count = 0;
        while (rows.find()) {
            long bytes = Long.parseLong(histogram, rows.start(2), rows.end(2), 10);
            if (count++ < 8) {
                classes.add(String.format(Locale.ROOT, "%.100s=%s/%.2f", rows.group(3), rows.group(1), bytes / MIB));
            }
            // These small objects can retain whole graphs of density functions. Include
            // their counts even when arrays dominate the top eight (Fabric 1.21.1 names).
            if (histogram.startsWith("net.minecraft.", rows.start(3))) {
                String name = switch (rows.group(3)) {
                    case "net.minecraft.class_6568", "net.minecraft.world.level.levelgen.NoiseChunk" -> "NoiseChunk";
                    case "net.minecraft.class_6544$class_6552", "net.minecraft.world.level.biome.Climate$Sampler" -> "Climate.Sampler";
                    case "net.minecraft.class_2818", "net.minecraft.world.level.chunk.LevelChunk" -> "LevelChunk";
                    case "net.minecraft.class_2839", "net.minecraft.world.level.chunk.ProtoChunk" -> "ProtoChunk";
                    default -> null;
                };
                if (name != null) terrain.add(name + "=" + rows.group(1));
            }
            for (int i = 0; i < packages.length; i++) {
                if (histogram.startsWith(packages[i], rows.start(3))) {
                    totals[i] += bytes;
                    break;
                }
            }
        }
        if (count == 0) return "Heap histogram unavailable (no class rows)";
        var packageBytes = new StringJoiner(", ");
        for (int i = 0; i < packages.length; i++) {
            if (totals[i] > 0) packageBytes.add(String.format(Locale.ROOT, "%s*=%.2f", packages[i], totals[i] / MIB));
        }
        return "Heap histogram -all (shallow, includes unreachable), top classes (count/MiB): "
                + classes + "; package MiB (arrays excluded): " + packageBytes + "; terrain counts: " + terrain;
    }
}
