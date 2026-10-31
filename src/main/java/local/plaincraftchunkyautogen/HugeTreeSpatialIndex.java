package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class HugeTreeSpatialIndex {
   private static final int BUCKET_SIZE = 64;
   private static final ConcurrentHashMap<String, HugeTreeSpatialIndex.DimensionIndex> DIMENSIONS = new ConcurrentHashMap<>();
   private static final ThreadLocal<List<HugeTreeSpatialIndex.Reservation>> TRANSACTION = new ThreadLocal<>();
   private static final ThreadLocal<HugeTreeSpatialIndex.Reservation> PENDING = new ThreadLocal<>();
   private static volatile Field worldPathField;
   private static volatile Method dictionaryMethod;

   private HugeTreeSpatialIndex() {
   }

   public static void begin() {
      TRANSACTION.set(new ArrayList<>());
      PENDING.remove();
   }

   public static void commit() {
      clearPending();
      TRANSACTION.remove();
   }

   public static void abort() {
      List var0 = TRANSACTION.get();
      TRANSACTION.remove();
      clearPending();
      if (var0 != null) {
         for (HugeTreeSpatialIndex.Reservation var2 : (Iterable<HugeTreeSpatialIndex.Reservation>)(Object)var0) {
            var2.index.remove(var2.bucket, var2.point);
         }
      }
   }

   public static Boolean testAndReserve(String var0, String var1, int var2, int var3, int var4) {
      try {
         clearPending();
         String var5 = dictionary(var1);
         String var6 = worldPath();
         String var7 = var6 + "|" + var0;
         HugeTreeSpatialIndex.DimensionIndex var8 = DIMENSIONS.computeIfAbsent(var7, var2x -> new HugeTreeSpatialIndex.DimensionIndex(Path.of(var6), var0));
         HugeTreeSpatialIndex.Reservation var9 = var8.testAndReserve(var5, var2, var3, var4);
         if (var9 == null) {
            return false;
         } else {
            PENDING.set(var9);
            return true;
         }
      } catch (Throwable var10) {
         System.err.println("[PlainCraft Chunky AutoGen] Huge Trees spatial index fell back to original distance scan: " + var10);
         return null;
      }
   }

   public static void consumePending() {
      HugeTreeSpatialIndex.Reservation var0 = PENDING.get();
      PENDING.remove();
      if (var0 != null) {
         List var1 = TRANSACTION.get();
         if (var1 != null) {
            var1.add(var0);
         }
      }
   }

   public static void clearPending() {
      HugeTreeSpatialIndex.Reservation var0 = PENDING.get();
      PENDING.remove();
      if (var0 != null) {
         var0.index.remove(var0.bucket, var0.point);
      }
   }

   public static int dimensionCount() {
      return DIMENSIONS.size();
   }

   private static String dictionary(String var0) throws ReflectiveOperationException {
      Method var1 = dictionaryMethod;
      if (var1 == null) {
         Class var2 = Class.forName("tannyjung.tanshugetrees_core.outside.CacheManager");
         var1 = var2.getDeclaredMethod("getDictionary", String.class, boolean.class);
         var1.setAccessible(true);
         dictionaryMethod = var1;
      }

      return String.valueOf(var1.invoke(null, var0, false));
   }

   private static String worldPath() throws ReflectiveOperationException {
      Field var0 = worldPathField;
      if (var0 == null) {
         Class var1 = Class.forName("tannyjung.tanshugetrees_core.Core");
         var0 = var1.getDeclaredField("path_world_mod");
         var0.setAccessible(true);
         worldPathField = var0;
      }

      return String.valueOf(var0.get(null));
   }

   private static long bucketKey(int var0, int var1) {
      return (long)Math.floorDiv(var0, 64) << 32 ^ (long)Math.floorDiv(var1, 64) & 4294967295L;
   }

   private static final class DimensionIndex {
      private final Path root;
      private final String dimension;
      private final Map<Long, List<HugeTreeSpatialIndex.Point>> buckets = new HashMap<>();
      private final Set<Long> loadedRegions = new HashSet<>();

      private DimensionIndex(Path var1, String var2) {
         this.root = var1;
         this.dimension = var2;
      }

      private synchronized HugeTreeSpatialIndex.Reservation testAndReserve(String var1, int var2, int var3, int var4) throws Exception {
         this.loadRegions(var2, var3, var4);
         int var5 = Math.floorDiv(var2 - var4, 64);
         int var6 = Math.floorDiv(var2 + var4, 64);
         int var7 = Math.floorDiv(var3 - var4, 64);
         int var8 = Math.floorDiv(var3 + var4, 64);

         for (int var9 = var5; var9 <= var6; var9++) {
            for (int var10 = var7; var10 <= var8; var10++) {
               List var11 = this.buckets.get((long)var9 << 32 ^ (long)var10 & 4294967295L);
               if (var11 != null) {
                  for (HugeTreeSpatialIndex.Point var13 : (Iterable<HugeTreeSpatialIndex.Point>)(Object)var11) {
                     if (var13.id.equals(var1) && Math.abs(var2 - var13.x) <= var4 && Math.abs(var3 - var13.z) <= var4) {
                        return null;
                     }
                  }
               }
            }
         }

         long var14 = HugeTreeSpatialIndex.bucketKey(var2, var3);
         HugeTreeSpatialIndex.Point var15 = new HugeTreeSpatialIndex.Point(var1, var2, var3);
         this.buckets.computeIfAbsent(var14, var0 -> new ArrayList<>()).add(var15);
         return new HugeTreeSpatialIndex.Reservation(this, var14, var15);
      }

      private void loadRegions(int var1, int var2, int var3) throws Exception {
         int var4 = Math.floorDiv(var1 - var3, 512);
         int var5 = Math.floorDiv(var1 + var3, 512);
         int var6 = Math.floorDiv(var2 - var3, 512);
         int var7 = Math.floorDiv(var2 + var3, 512);

         for (int var8 = var4; var8 <= var5; var8++) {
            for (int var9 = var6; var9 <= var7; var9++) {
               long var10 = (long)var8 << 32 ^ (long)var9 & 4294967295L;
               if (this.loadedRegions.add(var10)) {
                  Path var12 = this.root.resolve("world_gen/tree_locations").resolve(this.dimension).resolve(var8 + "," + var9 + ".bin");
                  if (Files.isRegularFile(var12)) {
                     ByteBuffer var13 = ByteBuffer.wrap(Files.readAllBytes(var12)).order(ByteOrder.BIG_ENDIAN);

                     while (var13.remaining() >= 10) {
                        String var14 = String.valueOf(var13.getShort());
                        int var15 = var13.getInt();
                        int var16 = var13.getInt();
                        this.buckets
                           .computeIfAbsent(HugeTreeSpatialIndex.bucketKey(var15, var16), var0 -> new ArrayList<>())
                           .add(new HugeTreeSpatialIndex.Point(var14, var15, var16));
                     }
                  }
               }
            }
         }
      }

      private synchronized void remove(long var1, HugeTreeSpatialIndex.Point var3) {
         List var4 = this.buckets.get(var1);
         if (var4 != null) {
            var4.remove(var3);
            if (var4.isEmpty()) {
               this.buckets.remove(var1);
            }
         }
      }
   }

   private static record Point(String id, int x, int z) {
   }

   private static record Reservation(HugeTreeSpatialIndex.DimensionIndex index, long bucket, HugeTreeSpatialIndex.Point point) {
   }
}
