package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public final class TreeShapeDecodeCache {
   private static final Object[] LOCKS = new Object[64];
   private static final AtomicLong HITS = new AtomicLong();
   private static final AtomicLong MISSES = new AtomicLong();
   private static final AtomicLong DECODE_NANOS = new AtomicLong();
   private static volatile TreeShapeDecodeCache.Reflection reflection;

   private TreeShapeDecodeCache() {
   }

   public static void ensureDecoded(String var0) {
      try {
         TreeShapeDecodeCache.Reflection var1 = reflection();
         if (var1.complete(var0)) {
            HITS.incrementAndGet();
            return;
         }

         Object var2 = LOCKS[(var0.hashCode() & 2147483647) % LOCKS.length];
         synchronized (var2) {
            if (var1.complete(var0)) {
               HITS.incrementAndGet();
               return;
            }

            MISSES.incrementAndGet();
            long var4 = System.nanoTime();
            var1.decode.invoke(null, var0);
            DECODE_NANOS.addAndGet(System.nanoTime() - var4);
         }
      } catch (Throwable var8) {
         System.err.println("[PlainCraft Chunky AutoGen] Tree shape decode cache failed: " + var8);
      }
   }

   public static long hits() {
      return HITS.get();
   }

   public static long misses() {
      return MISSES.get();
   }

   public static long decodeNanos() {
      return DECODE_NANOS.get();
   }

   public static void resetTelemetry() {
      HITS.set(0L);
      MISSES.set(0L);
      DECODE_NANOS.set(0L);
   }

   private static TreeShapeDecodeCache.Reflection reflection() throws ReflectiveOperationException {
      TreeShapeDecodeCache.Reflection var0 = reflection;
      if (var0 != null) {
         return var0;
      } else {
         synchronized (TreeShapeDecodeCache.class) {
            var0 = reflection;
            if (var0 == null) {
               var0 = new TreeShapeDecodeCache.Reflection();
               reflection = var0;
            }

            return var0;
         }
      }
   }

   static {
      for (int var0 = 0; var0 < LOCKS.length; var0++) {
         LOCKS[var0] = new Object();
      }
   }

   private static final class Reflection {
      private final Method decode;
      private final Method shortArrays;
      private final Method intArrays;

      private Reflection() throws ReflectiveOperationException {
         Class var1 = Class.forName("tannyjung.tanshugetrees_handcode.systems.Caches$TreeShape");
         this.decode = var1.getDeclaredMethod("getTreeShape", String.class);
         this.decode.setAccessible(true);
         Class var2 = Class.forName("tannyjung.tanshugetrees_core.outside.CacheManager$DataShort");
         Class var3 = Class.forName("tannyjung.tanshugetrees_core.outside.CacheManager$DataInt");
         this.shortArrays = var2.getDeclaredMethod("getArray", String.class);
         this.intArrays = var3.getDeclaredMethod("getArray", String.class);
         this.shortArrays.setAccessible(true);
         this.intArrays.setAccessible(true);
      }

      private boolean complete(String var1) throws ReflectiveOperationException {
         Map var2 = (Map)this.shortArrays.invoke(null, "tree_shape_size");
         Map var3 = (Map)this.shortArrays.invoke(null, "tree_shape_data");
         Map var4 = (Map)this.intArrays.invoke(null, "tree_shape_block_count");
         return var2.containsKey(var1) && var3.containsKey(var1) && var4.containsKey(var1);
      }
   }
}
