package local.plaincraftchunkyautogen;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class TreePlacerRegionIndex {
   private static final int RECORD_BYTES = 28;
   private static final int MAXIMUM_REGIONS = 128;
   private static final ConcurrentHashMap<String, TreePlacerRegionIndex.RegionIndex> REGIONS = new ConcurrentHashMap<>();
   private static final AtomicLong HITS = new AtomicLong();
   private static final AtomicLong MISSES = new AtomicLong();
   private static final AtomicLong LOAD_NANOS = new AtomicLong();
   private static final AtomicLong EVICTIONS = new AtomicLong();
   private static final AtomicInteger HIGH_WATER_REGIONS = new AtomicInteger();
   private static volatile TreePlacerRegionIndex.Reflection reflection;

   private TreePlacerRegionIndex() {
   }

   public static ByteBuffer get(String var0, Object var1) {
      try {
         TreePlacerRegionIndex.Reflection var2 = reflection();
         int var3 = var2.chunkX.getInt(var1);
         int var4 = var2.chunkZ.getInt(var1);
         return get(Path.of(var2.worldPath()), var0, var3, var4);
      } catch (Throwable var5) {
         System.err.println("[PlainCraft Chunky AutoGen] TreePlacer region index failed: " + var5);
         return ByteBuffer.allocate(0);
      }
   }

   static ByteBuffer get(Path var0, String var1, int var2, int var3) {
      try {
         int var4 = var2 >> 5;
         int var5 = var3 >> 5;
         Path var6 = var0.resolve("world_gen").resolve("place").resolve(var1).resolve(var4 + "," + var5 + ".bin").toAbsolutePath().normalize();
         TreePlacerRegionIndex.FileSignature var7 = signature(var6);
         String var8 = var6.toString();
         TreePlacerRegionIndex.RegionIndex var9 = REGIONS.get(var8);
         if (var9 != null && var9.signature.equals(var7)) {
            HITS.incrementAndGet();
            var9.lastAccessNanos = System.nanoTime();
            return var9.buffer(var2, var3);
         } else {
            MISSES.incrementAndGet();
            TreePlacerRegionIndex.RegionIndex var10 = REGIONS.compute(var8, (var3x, var4x) -> {
               TreePlacerRegionIndex.FileSignature var5x = signature(var6);
               return (TreePlacerRegionIndex.RegionIndex)(var4x != null && var4x.signature.equals(var5x) ? var4x : load(var6, var5x, var4, var5));
            });
            trim();
            recordHighWater();
            return var10.buffer(var2, var3);
         }
      } catch (Throwable var11) {
         System.err.println("[PlainCraft Chunky AutoGen] TreePlacer region index failed: " + var11);
         return ByteBuffer.allocate(0);
      }
   }

   public static void prewarmRegion(Path var0, String var1, int var2, int var3) {
      try {
         Path var4 = var0.resolve("world_gen").resolve("place").resolve(var1).resolve(var2 + "," + var3 + ".bin").toAbsolutePath().normalize();
         TreePlacerRegionIndex.FileSignature var5 = signature(var4);
         REGIONS.compute(
            var4.toString(),
            (var4x, var5x) -> (TreePlacerRegionIndex.RegionIndex)(var5x != null && var5x.signature.equals(var5) ? var5x : load(var4, var5, var2, var3))
         );
         trim();
         recordHighWater();
      } catch (Throwable var6) {
         System.err.println("[PlainCraft Chunky AutoGen] TreePlacer region prewarm failed: " + var6);
      }
   }

   public static void clear() {
      REGIONS.clear();
   }

   public static long hits() {
      return HITS.get();
   }

   public static long misses() {
      return MISSES.get();
   }

   public static long loadNanos() {
      return LOAD_NANOS.get();
   }

   public static int cachedRegions() {
      return REGIONS.size();
   }

   public static long evictions() {
      return EVICTIONS.get();
   }

   public static int highWaterRegions() {
      return HIGH_WATER_REGIONS.get();
   }

   public static long estimatedBytes() {
      long var0 = 0L;

      for (TreePlacerRegionIndex.RegionIndex var3 : REGIONS.values()) {
         var0 += var3.estimatedBytes();
      }

      return var0;
   }

   public static void resetTelemetry() {
      HITS.set(0L);
      MISSES.set(0L);
      LOAD_NANOS.set(0L);
      EVICTIONS.set(0L);
      HIGH_WATER_REGIONS.set(REGIONS.size());
   }

   private static TreePlacerRegionIndex.RegionIndex load(Path var0, TreePlacerRegionIndex.FileSignature var1, int var2, int var3) {
      long var4 = System.nanoTime();
      HashMap<Long, java.io.ByteArrayOutputStream> var6 = new HashMap<>();

      try {
         byte[] var7 = Files.isRegularFile(var0) ? Files.readAllBytes(var0) : new byte[0];
         ByteBuffer var8 = ByteBuffer.wrap(var7).order(ByteOrder.BIG_ENDIAN);

         while (var8.remaining() >= 28) {
            int var9 = var8.position();
            var8.getShort();
            var8.getShort();
            var8.getInt();
            var8.getInt();
            int var10 = var8.getInt();
            int var11 = var8.getInt();
            int var12 = var8.getInt();
            int var13 = var8.getInt();
            byte[] var14 = new byte[28];
            System.arraycopy(var7, var9, var14, 0, 28);

            for (int var15 = var10; var15 <= var12; var15++) {
               if (var15 >> 5 == var2) {
                  for (int var16 = var11; var16 <= var13; var16++) {
                     if (var16 >> 5 == var3) {
                        var6.computeIfAbsent(chunkKey(var15, var16), var0x -> new ByteArrayOutputStream()).writeBytes(var14);
                     }
                  }
               }
            }
         }
      } catch (Exception var20) {
         System.err.println("[PlainCraft Chunky AutoGen] Failed to load TreePlacer region " + var0 + ": " + var20);
      } finally {
         LOAD_NANOS.addAndGet(System.nanoTime() - var4);
      }

      HashMap var22 = new HashMap(var6.size());

      for (Entry var24 : (Iterable<Entry>)(Object)var6.entrySet()) {
         var22.put((Long)var24.getKey(), ((ByteArrayOutputStream)var24.getValue()).toByteArray());
      }

      return new TreePlacerRegionIndex.RegionIndex(var1, Map.copyOf(var22));
   }

   private static TreePlacerRegionIndex.FileSignature signature(Path var0) {
      try {
         if (!Files.isRegularFile(var0)) {
            return TreePlacerRegionIndex.FileSignature.EMPTY;
         } else {
            FileTime var1 = Files.getLastModifiedTime(var0);
            return new TreePlacerRegionIndex.FileSignature(Files.size(var0), var1.toMillis());
         }
      } catch (Exception var2) {
         return TreePlacerRegionIndex.FileSignature.EMPTY;
      }
   }

   private static void trim() {
      while (REGIONS.size() > 128) {
         Entry var0 = null;

         for (Entry var2 : REGIONS.entrySet()) {
            if (var0 == null
               || ((TreePlacerRegionIndex.RegionIndex)var2.getValue()).lastAccessNanos < ((TreePlacerRegionIndex.RegionIndex)var0.getValue()).lastAccessNanos) {
               var0 = var2;
            }
         }

         if (var0 == null || !REGIONS.remove(var0.getKey(), var0.getValue())) {
            return;
         }

         EVICTIONS.incrementAndGet();
      }
   }

   private static void recordHighWater() {
      HIGH_WATER_REGIONS.accumulateAndGet(REGIONS.size(), Math::max);
   }

   private static long chunkKey(int var0, int var1) {
      return (long)var0 << 32 ^ (long)var1 & 4294967295L;
   }

   private static TreePlacerRegionIndex.Reflection reflection() throws ReflectiveOperationException {
      TreePlacerRegionIndex.Reflection var0 = reflection;
      if (var0 != null) {
         return var0;
      } else {
         synchronized (TreePlacerRegionIndex.class) {
            var0 = reflection;
            if (var0 == null) {
               var0 = new TreePlacerRegionIndex.Reflection();
               reflection = var0;
            }

            return var0;
         }
      }
   }

   private static record FileSignature(long size, long modifiedMillis) {
      private static final TreePlacerRegionIndex.FileSignature EMPTY = new TreePlacerRegionIndex.FileSignature(0L, 0L);
   }

   private static final class Reflection {
      private final Field chunkX;
      private final Field chunkZ;
      private final Field worldPath;

      private Reflection() throws ReflectiveOperationException {
         Class var1 = Class.forName("net.minecraft.class_1923");
         this.chunkX = var1.getDeclaredField("field_9181");
         this.chunkZ = var1.getDeclaredField("field_9180");
         this.chunkX.setAccessible(true);
         this.chunkZ.setAccessible(true);
         Class var2 = Class.forName("tannyjung.tanshugetrees_core.Core");
         this.worldPath = var2.getDeclaredField("path_world_mod");
         this.worldPath.setAccessible(true);
      }

      private String worldPath() throws IllegalAccessException {
         return String.valueOf(this.worldPath.get(null));
      }
   }

   private static final class RegionIndex {
      private final TreePlacerRegionIndex.FileSignature signature;
      private final Map<Long, byte[]> chunks;
      private volatile long lastAccessNanos = System.nanoTime();

      private RegionIndex(TreePlacerRegionIndex.FileSignature var1, Map<Long, byte[]> var2) {
         this.signature = var1;
         this.chunks = var2;
      }

      private ByteBuffer buffer(int var1, int var2) {
         this.lastAccessNanos = System.nanoTime();
         byte[] var3 = this.chunks.get(TreePlacerRegionIndex.chunkKey(var1, var2));
         return var3 == null ? ByteBuffer.allocate(0) : ByteBuffer.wrap(var3).order(ByteOrder.BIG_ENDIAN);
      }

      private long estimatedBytes() {
         long var1 = 0L;

         for (byte[] var4 : this.chunks.values()) {
            var1 += 48L + (long)var4.length;
         }

         return var1;
      }
   }
}
