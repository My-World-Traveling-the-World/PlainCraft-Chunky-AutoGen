/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;
import local.plaincraftchunkyautogen.DiagnosticLog;

public final class BenchmarkMetadata {
    private BenchmarkMetadata() {
    }

    public static void logTask(Object object) {
        try {
            Field field = object.getClass().getDeclaredField("selection");
            field.setAccessible(true);
            Object object2 = field.get(object);
            Object object3 = BenchmarkMetadata.invoke(object2, "world");
            Optional<Path> optional = BenchmarkMetadata.castOptional(BenchmarkMetadata.invoke(object3, "getRegionDirectory"));
            DirectoryStats directoryStats = BenchmarkMetadata.directoryStats(optional);
            long l = BenchmarkMetadata.readSeed(object3);
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Benchmark metadata: world=%s, dimension=%s, seed=%d, center=%.1f,%.1f, radius=%.1f,%.1f, shape=%s, regionFiles=%d, regionBytes=%d, startupMarker=%s, cold=%s.", BenchmarkMetadata.invoke(object3, "getName"), BenchmarkMetadata.invoke(object3, "getKey"), l, BenchmarkMetadata.number(BenchmarkMetadata.invoke(object2, "centerX")), BenchmarkMetadata.number(BenchmarkMetadata.invoke(object2, "centerZ")), BenchmarkMetadata.number(BenchmarkMetadata.invoke(object2, "radiusX")), BenchmarkMetadata.number(BenchmarkMetadata.invoke(object2, "radiusZ")), BenchmarkMetadata.invoke(object2, "shape"), directoryStats.files(), directoryStats.bytes(), directoryStats.startupMarker(), directoryStats.files() == 0L);
        }
        catch (Throwable throwable) {
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Benchmark metadata unavailable: %s: %s.", throwable.getClass().getSimpleName(), String.valueOf(throwable.getMessage()));
        }
    }

    public static String dimensionOf(Object object) {
        if (object == null) {
            return null;
        }
        try {
            Field field = object.getClass().getDeclaredField("selection");
            field.setAccessible(true);
            Object object2 = field.get(object);
            Object object3 = BenchmarkMetadata.invoke(object2, "world");
            Object object4 = BenchmarkMetadata.invoke(object3, "getKey");
            return BenchmarkMetadata.resourceKeyId(object4);
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private static String resourceKeyId(Object object) {
        if (object == null) {
            return null;
        }
        try {
            Method method = object.getClass().getMethod("method_29177", new Class[0]);
            Object object2 = method.invoke(object, new Object[0]);
            return String.valueOf(object2);
        }
        catch (Throwable throwable) {
            return String.valueOf(object);
        }
    }

    private static long readSeed(Object object) {
        try {
            Object object2 = BenchmarkMetadata.invoke(object, "getWorld");
            Method method = object2.getClass().getMethod("method_8412", new Class[0]);
            return ((Number)method.invoke(object2, new Object[0])).longValue();
        }
        catch (Throwable throwable) {
            return Long.MIN_VALUE;
        }
    }

    private static Object invoke(Object object, String string) throws ReflectiveOperationException {
        return object.getClass().getMethod(string, new Class[0]).invoke(object, new Object[0]);
    }

    private static double number(Object object) {
        return ((Number)object).doubleValue();
    }

    private static Optional<Path> castOptional(Object object) {
        return (Optional)object;
    }

    private static DirectoryStats directoryStats(Optional<Path> optional) {
        if (optional.isEmpty() || !Files.isDirectory(optional.get(), new LinkOption[0])) {
            return new DirectoryStats(0L, 0L, false);
        }
        boolean bl = Files.exists(optional.get().getParent().resolve("plaincraft-chunky-autogen-startup.properties"), new LinkOption[0]);
        long l = 0L;
        long l2 = 0L;
        try (Stream<Path> stream = Files.list(optional.get());){
            for (Path path : stream.toList()) {
                if (!Files.isRegularFile(path, new LinkOption[0])) continue;
                ++l;
                l2 += Files.size(path);
            }
        }
        catch (Throwable throwable) {
            return new DirectoryStats(-1L, -1L, bl);
        }
        return new DirectoryStats(l, l2, bl);
    }

    private record DirectoryStats(long files, long bytes, boolean startupMarker) {
    }
}

