package local.plaincraftchunkyautogen;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class TreePlacementIdempotency {
   private static final ConcurrentHashMap<TreePlacementIdempotency.TreeKey, TreePlacementIdempotency.ChunkBitmap> COMPLETED = new ConcurrentHashMap<>();
   private static final ThreadLocal<TreePlacementIdempotency.Pending> CURRENT = new ThreadLocal<>();
   private static final AtomicLong SKIPS = new AtomicLong();
   private static final AtomicLong COMMITS = new AtomicLong();

   private TreePlacementIdempotency() {
   }

   public static boolean begin(
      Object var0,
      String var1,
      String var2,
      String var3,
      int var4,
      int var5,
      int var6,
      int var7,
      int var8,
      int var9,
      int var10,
      boolean var11,
      int var12,
      int var13
   ) {
      CURRENT.remove();
      TreePlacementIdempotency.TreeKey var14 = new TreePlacementIdempotency.TreeKey(var0, var1, var2, var3, var4, var5, var6, var7, var8, var9, var10, var11);
      TreePlacementIdempotency.ChunkBitmap var15 = COMPLETED.get(var14);
      if (var15 != null && var15.get(var12, var13)) {
         SKIPS.incrementAndGet();
         return false;
      } else {
         CURRENT.set(new TreePlacementIdempotency.Pending(var14, var12, var13));
         return true;
      }
   }

   public static void complete() {
      TreePlacementIdempotency.Pending var0 = CURRENT.get();
      CURRENT.remove();
      if (var0 != null) {
         COMPLETED.computeIfAbsent(var0.tree, var0x -> new TreePlacementIdempotency.ChunkBitmap()).set(var0.chunkX, var0.chunkZ);
         COMMITS.incrementAndGet();
      }
   }

   public static void reset() {
      CURRENT.remove();
      COMPLETED.clear();
      SKIPS.set(0L);
      COMMITS.set(0L);
   }

   public static long skips() {
      return SKIPS.get();
   }

   public static long commits() {
      return COMMITS.get();
   }

   public static int trees() {
      return COMPLETED.size();
   }

   private static final class ChunkBitmap {
      private final ConcurrentHashMap<Long, AtomicLong> rows = new ConcurrentHashMap<>();

      private boolean get(int var1, int var2) {
         AtomicLong var3 = this.rows.get(rowKey(var1, var2));
         if (var3 == null) {
            return false;
         } else {
            long var4 = 1L << Math.floorMod(var1, 64);
            return (var3.get() & var4) != 0L;
         }
      }

      private void set(int var1, int var2) {
         AtomicLong var3 = this.rows.computeIfAbsent(rowKey(var1, var2), var0 -> new AtomicLong());
         long var4 = 1L << Math.floorMod(var1, 64);

         long var6;
         do {
            var6 = var3.get();
            if ((var6 & var4) != 0L) {
               return;
            }
         } while (!var3.compareAndSet(var6, var6 | var4));
      }

      private static long rowKey(int var0, int var1) {
         int var2 = Math.floorDiv(var0, 64);
         return (long)var2 << 32 ^ (long)var1 & 4294967295L;
      }
   }

   private static record Pending(TreePlacementIdempotency.TreeKey tree, int chunkX, int chunkZ) {
   }

   private static final class TreeKey {
      private final Object world;
      private final String id;
      private final String location;
      private final String settings;
      private final int centerX;
      private final int centerY;
      private final int centerZ;
      private final int rotation;
      private final int mirrored;
      private final int deadTreeLevel;
      private final int fallenDirection;
      private final boolean worldGeneration;
      private final int hash;

      private TreeKey(Object var1, String var2, String var3, String var4, int var5, int var6, int var7, int var8, int var9, int var10, int var11, boolean var12) {
         this.world = var1;
         this.id = var2;
         this.location = var3;
         this.settings = var4;
         this.centerX = var5;
         this.centerY = var6;
         this.centerZ = var7;
         this.rotation = var8;
         this.mirrored = var9;
         this.deadTreeLevel = var10;
         this.fallenDirection = var11;
         this.worldGeneration = var12;
         int var13 = System.identityHashCode(var1);
         var13 = 31 * var13 + var2.hashCode();
         var13 = 31 * var13 + var3.hashCode();
         var13 = 31 * var13 + var4.hashCode();
         var13 = 31 * var13 + var5;
         var13 = 31 * var13 + var6;
         var13 = 31 * var13 + var7;
         var13 = 31 * var13 + var8;
         var13 = 31 * var13 + var9;
         var13 = 31 * var13 + var10;
         var13 = 31 * var13 + var11;
         var13 = 31 * var13 + Boolean.hashCode(var12);
         this.hash = var13;
      }

      @Override
      public boolean equals(Object var1) {
         if (this == var1) {
            return true;
         } else {
            return !(var1 instanceof TreePlacementIdempotency.TreeKey var2)
               ? false
               : this.world == var2.world
                  && this.centerX == var2.centerX
                  && this.centerY == var2.centerY
                  && this.centerZ == var2.centerZ
                  && this.rotation == var2.rotation
                  && this.mirrored == var2.mirrored
                  && this.deadTreeLevel == var2.deadTreeLevel
                  && this.fallenDirection == var2.fallenDirection
                  && this.worldGeneration == var2.worldGeneration
                  && this.id.equals(var2.id)
                  && this.location.equals(var2.location)
                  && this.settings.equals(var2.settings);
         }
      }

      @Override
      public int hashCode() {
         return this.hash;
      }
   }
}
