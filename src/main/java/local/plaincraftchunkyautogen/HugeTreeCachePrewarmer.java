package local.plaincraftchunkyautogen;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class HugeTreeCachePrewarmer {
   static final int SIZE_HEADER_BYTES = 12;
   private static final Set<String> OBSERVED = ConcurrentHashMap.newKeySet();
   private static final AtomicBoolean CURRENT_CONFIG_PREWARM_REQUESTED = new AtomicBoolean();
   private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "PlainCraft Huge Trees cache prewarmer");
      var1.setDaemon(true);
      var1.setPriority(4);
      return var1;
   });
   private static volatile HugeTreeCachePrewarmer.Reflection reflection;

   private HugeTreeCachePrewarmer() {
   }

   public static void prewarmCurrentConfigAsync() {
      if (CURRENT_CONFIG_PREWARM_REQUESTED.compareAndSet(false, true)) {
         try {
            Map var0 = reflection().worldGenConfig();
            if (var0 == null || var0.isEmpty()) {
               CURRENT_CONFIG_PREWARM_REQUESTED.set(false);
               return;
            }

            observe(var0);
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees header prewarm queued from loaded world-gen config: entries=%d.%n", var0.size());
         } catch (Throwable var1) {
            CURRENT_CONFIG_PREWARM_REQUESTED.set(false);
            System.err.println("[PlainCraft Chunky AutoGen] Huge Trees startup cache prewarm could not be queued: " + var1);
         }
      }
   }

   public static void observe(Map<String, Map<String, String>> var0) {
      for (Entry var2 : var0.entrySet()) {
         Map var3 = (Map)var2.getValue();
         if ("true".equals(var3.get("enable"))) {
            String var4 = (String)var3.get("path_storage");
            if (var4 != null && !var4.isBlank() && OBSERVED.add(var4)) {
               EXECUTOR.execute(() -> prewarm(var4));
            }
         }
      }
   }

   public static void clear() {
      OBSERVED.clear();
   }

   private static void prewarm(String var0) {
      long var1 = System.nanoTime();
      int var3 = 0;

      try {
         HugeTreeCachePrewarmer.Reflection var4 = reflection();
         File var5 = new File(var4.configPath() + "/dev/temporary/" + var0);
         File[] var6 = HugeTreeStorageCache.listFiles(var5);
         if (var6 == null) {
            return;
         }

         for (File var10 : var6) {
            if (var10.isFile()) {
               String var11 = var0 + "|" + var10.getName();
               if (!var4.hasTreeShapeSize(var11)) {
                  var4.setTreeShapeSize.invoke(null, "tree_shape_size", var11, readSizeHeader(var10));
               }

               var3++;
            }
         }

         DiagnosticLog.infof(
            "[PlainCraft Chunky AutoGen] Huge Trees size headers prewarmed: storage=%s, shapes=%d, bytes=%d, time=%.1fms.%n",
            var0,
            var3,
            (long)var3 * 12L,
            (double)(System.nanoTime() - var1) / 1000000.0
         );
      } catch (Throwable var12) {
         System.err.println("[PlainCraft Chunky AutoGen] Huge Trees cache prewarm skipped for " + var0 + ": " + var12);
      }
   }

   static short[] readSizeHeader(File var0) throws IOException {
      ByteBuffer var1 = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN);

      try (FileChannel var2 = FileChannel.open(var0.toPath(), StandardOpenOption.READ)) {
         while (var1.hasRemaining() && var2.read(var1) >= 0) {
         }
      }

      if (var1.hasRemaining()) {
         throw new IOException("Tree shape header is truncated: " + var0);
      } else {
         var1.flip();
         short[] var7 = new short[6];

         for (int var3 = 0; var3 < var7.length; var3++) {
            var7[var3] = var1.getShort();
         }

         return var7;
      }
   }

   private static HugeTreeCachePrewarmer.Reflection reflection() throws ReflectiveOperationException {
      HugeTreeCachePrewarmer.Reflection var0 = reflection;
      if (var0 != null) {
         return var0;
      } else {
         synchronized (HugeTreeCachePrewarmer.class) {
            var0 = reflection;
            if (var0 == null) {
               var0 = new HugeTreeCachePrewarmer.Reflection();
               reflection = var0;
            }

            return var0;
         }
      }
   }

   private static final class Reflection {
      private final Field configPath;
      private final Method getWorldGenConfig;
      private final Method getTreeShapeSizes;
      private final Method setTreeShapeSize;

      private Reflection() throws ReflectiveOperationException {
         Class var1 = Class.forName("tannyjung.tanshugetrees_core.Core");
         this.configPath = var1.getDeclaredField("path_config");
         this.configPath.setAccessible(true);
         Class var2 = Class.forName("tannyjung.tanshugetrees_core.outside.ConfigDynamic");
         this.getWorldGenConfig = var2.getDeclaredMethod("getData", String.class);
         this.getWorldGenConfig.setAccessible(true);
         Class var3 = Class.forName("tannyjung.tanshugetrees_core.outside.CacheManager$DataShort");
         this.getTreeShapeSizes = var3.getDeclaredMethod("getArray", String.class);
         this.setTreeShapeSize = var3.getDeclaredMethod("setArray", String.class, String.class, short[].class);
         this.getTreeShapeSizes.setAccessible(true);
         this.setTreeShapeSize.setAccessible(true);
      }

      private String configPath() throws IllegalAccessException {
         return String.valueOf(this.configPath.get(null));
      }

      private Map<String, Map<String, String>> worldGenConfig() throws ReflectiveOperationException {
         return (Map<String, Map<String, String>>)this.getWorldGenConfig.invoke(null, "world_gen");
      }

      private boolean hasTreeShapeSize(String var1) throws ReflectiveOperationException {
         Map var2 = (Map)this.getTreeShapeSizes.invoke(null, "tree_shape_size");
         return var2.containsKey(var1);
      }
   }
}
