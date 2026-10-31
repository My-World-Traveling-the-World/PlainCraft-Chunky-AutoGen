package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;

public final class BenchmarkMetadata {
   private BenchmarkMetadata() {
   }

   public static void logTask(Object var0) {
      try {
         Field var1 = var0.getClass().getDeclaredField("selection");
         var1.setAccessible(true);
         Object var2 = var1.get(var0);
         Object var3 = invoke(var2, "world");
         Optional var4 = castOptional(invoke(var3, "getRegionDirectory"));
         BenchmarkMetadata.DirectoryStats var5 = directoryStats(var4);
         long var6 = readSeed(var3);
         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Benchmark metadata: world=%s, dimension=%s, seed=%d, center=%.1f,%.1f, radius=%.1f,%.1f, shape=%s, regionFiles=%d, regionBytes=%d, startupMarker=%s, cold=%s.",
            invoke(var3, "getName"),
            invoke(var3, "getKey"),
            var6,
            number(invoke(var2, "centerX")),
            number(invoke(var2, "centerZ")),
            number(invoke(var2, "radiusX")),
            number(invoke(var2, "radiusZ")),
            invoke(var2, "shape"),
            var5.files(),
            var5.bytes(),
            var5.startupMarker(),
            var5.files() == 0L
         );
      } catch (Throwable var8) {
         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Benchmark metadata unavailable: %s: %s.", var8.getClass().getSimpleName(), String.valueOf(var8.getMessage())
         );
      }
   }

   public static String dimensionOf(Object var0) {
      if (var0 == null) {
         return null;
      } else {
         try {
            Field var1 = var0.getClass().getDeclaredField("selection");
            var1.setAccessible(true);
            Object var2 = var1.get(var0);
            Object var3 = invoke(var2, "world");
            Object var4 = invoke(var3, "getKey");
            return resourceKeyId(var4);
         } catch (Throwable var5) {
            return null;
         }
      }
   }

   private static String resourceKeyId(Object var0) {
      if (var0 == null) {
         return null;
      } else {
         try {
            Method var1 = var0.getClass().getMethod("method_29177");
            Object var2 = var1.invoke(var0);
            return String.valueOf(var2);
         } catch (Throwable var3) {
            return String.valueOf(var0);
         }
      }
   }

   private static long readSeed(Object var0) {
      try {
         Object var1 = invoke(var0, "getWorld");
         Method var2 = var1.getClass().getMethod("method_8412");
         return ((Number)var2.invoke(var1)).longValue();
      } catch (Throwable var3) {
         return Long.MIN_VALUE;
      }
   }

   private static Object invoke(Object var0, String var1) throws ReflectiveOperationException {
      return var0.getClass().getMethod(var1).invoke(var0);
   }

   private static double number(Object var0) {
      return ((Number)var0).doubleValue();
   }

   private static Optional<Path> castOptional(Object var0) {
      return (Optional<Path>)var0;
   }

   private static BenchmarkMetadata.DirectoryStats directoryStats(Optional<Path> var0) {
      if (!var0.isEmpty() && Files.isDirectory((Path)var0.get())) {
         boolean var1 = Files.exists(((Path)var0.get()).getParent().resolve("plaincraft-chunky-autogen-startup.properties"));
         long var2 = 0L;
         long var4 = 0L;

         try (Stream var6 = Files.list((Path)var0.get())) {
            for (Path var8 : (java.util.List<Path>)(Object)var6.toList()) {
               if (Files.isRegularFile(var8)) {
                  var2++;
                  var4 += Files.size(var8);
               }
            }
         } catch (Throwable var11) {
            return new BenchmarkMetadata.DirectoryStats(-1L, -1L, var1);
         }

         return new BenchmarkMetadata.DirectoryStats(var2, var4, var1);
      } else {
         return new BenchmarkMetadata.DirectoryStats(0L, 0L, false);
      }
   }

   private static record DirectoryStats(long files, long bytes, boolean startupMarker) {
   }
}
