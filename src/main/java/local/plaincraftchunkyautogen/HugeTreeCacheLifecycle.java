package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class HugeTreeCacheLifecycle {
   private static final long CHECK_INTERVAL_NANOS = 5000000000L;
   private static String currentWorldRoot = "";
   private static long currentFingerprint;
   private static long nextCheckNanos;
   private static volatile Field configPath;

   private HugeTreeCacheLifecycle() {
   }

   public static synchronized boolean observe(String var0, Map<String, Map<String, String>> var1) {
      long var2 = System.nanoTime();
      boolean var4 = !currentWorldRoot.isEmpty() && !currentWorldRoot.equals(var0);
      if (!var4 && currentWorldRoot.equals(var0) && var2 < nextCheckNanos) {
         return false;
      } else {
         long var5 = fingerprint(var1);
         boolean var7 = currentFingerprint != 0L && currentFingerprint != var5;
         boolean var8 = var4 || var7;
         currentWorldRoot = var0;
         currentFingerprint = var5;
         nextCheckNanos = var2 + 5000000000L;
         if (var8) {
            clearCaches();
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] Huge Trees cache epoch advanced: worldChanged=%s, configChanged=%s, fingerprint=%016x.%n", var4, var7, var5
            );
         }

         return var8;
      }
   }

   static synchronized void resetForTest() {
      currentWorldRoot = "";
      currentFingerprint = 0L;
      nextCheckNanos = 0L;
   }

   private static void clearCaches() {
      DetailedDetectionStateIndex.clear();
      DetailedDetectionRegionCache.clearCaches();
      TreePlacerRegionIndex.clear();
      TreeShapeBlueprintCache.clear();
      HugeTreeStorageCache.clear();
      HugeTreeCachePrewarmer.clear();
      HugeTreeRegionPrewarmer.clear();
   }

   private static long fingerprint(Map<String, Map<String, String>> var0) {
      long var1 = -3750763034362895579L;
      ArrayList var3 = new ArrayList(var0.keySet());
      Collections.sort(var3);

      for (String var5 : (Iterable<String>)(Object)var3) {
         var1 = mix(var1, var5);
         Map var6 = (Map)var0.get(var5);
         if (var6 != null) {
            ArrayList var7 = new ArrayList(var6.keySet());
            Collections.sort(var7);

            for (String var9 : (Iterable<String>)(Object)var7) {
               var1 = mix(var1, var9);
               var1 = mix(var1, (String)var6.get(var9));
            }

            if ("true".equals(var6.get("enable"))) {
               var1 = fingerprintStorage(var1, (String)var6.get("path_storage"));
            }
         }
      }

      return var1;
   }

   private static long fingerprintStorage(long var0, String var2) {
      if (var2 != null && !var2.isBlank()) {
         try {
            Path var3 = Path.of(resolveConfigPath()).resolve("dev").resolve("temporary").resolve(var2);
            if (!Files.isDirectory(var3)) {
               return mix(var0, "missing:" + var2);
            } else {
               List var4;
               try (Stream var5 = Files.list(var3)) {
                  var4 = ((java.util.stream.Stream<Path>)(Object)var5).filter(var0x -> Files.isRegularFile(var0x)).sorted().toList();
               }

               for (Path var6 : (Iterable<Path>)(Object)var4) {
                  var0 = mix(var0, var6.getFileName().toString());
                  var0 ^= Files.size(var6);
                  var0 *= 1099511628211L;
                  var0 ^= Files.getLastModifiedTime(var6).toMillis();
                  var0 *= 1099511628211L;
               }

               return var0;
            }
         } catch (Throwable var10) {
            return mix(var0, "unavailable:" + var2);
         }
      } else {
         return var0;
      }
   }

   private static String resolveConfigPath() throws ReflectiveOperationException {
      Field var0 = configPath;
      if (var0 == null) {
         synchronized (HugeTreeCacheLifecycle.class) {
            var0 = configPath;
            if (var0 == null) {
               Class var2 = Class.forName("tannyjung.tanshugetrees_core.Core");
               var0 = var2.getDeclaredField("path_config");
               var0.setAccessible(true);
               configPath = var0;
            }
         }
      }

      return String.valueOf(var0.get(null));
   }

   private static long mix(long var0, String var2) {
      String var3 = var2 == null ? "<null>" : var2;

      for (int var4 = 0; var4 < var3.length(); var4++) {
         var0 ^= (long)var3.charAt(var4);
         var0 *= 1099511628211L;
      }

      return var0;
   }
}
