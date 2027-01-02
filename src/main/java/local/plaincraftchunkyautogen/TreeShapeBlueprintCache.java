package local.plaincraftchunkyautogen;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/** Keep only the final chunk slices. THT owns the original short array. */
public final class TreeShapeBlueprintCache {
   private static final int MAX_INDEXES = 64;
   private static final long MAX_BYTES = Math.clamp(Runtime.getRuntime().maxMemory() / 128, 32L << 20, 128L << 20);
   private static volatile IndexCache cache = new IndexCache(MAX_BYTES);
   private static final ThreadLocal<PlacementContext> CURRENT = new ThreadLocal<>();
   private static final AtomicLong INDEX_HITS = new AtomicLong();
   private static final AtomicLong INDEX_MISSES = new AtomicLong();
   private static final AtomicLong BUILD_NANOS = new AtomicLong();
   private static final AtomicLong RAW_RECORDS = new AtomicLong();
   private static final AtomicLong SHARD_RECORDS = new AtomicLong();
   private static volatile MethodHandle shapeDataMethod;

   private TreeShapeBlueprintCache() {}

   public static void begin(int chunkX, int chunkZ, int centerX, int centerZ, int rotation, int mirrored, int fallen, int dead) {
      CURRENT.set(new PlacementContext(chunkX, chunkZ, centerX, centerZ, rotation, mirrored, fallen, dead));
   }

   public static void end() {
      CURRENT.remove();
      TreeBodyBudget.release();
   }

   public static short[] shapeData(String shape) {
      PlacementContext placement = CURRENT.get();
      short[] data;
      if (placement == null || placement.deadTreeLevel != 0) {
         data = rawShapeData(shape);
      } else {
         TransformKey key = new TransformKey(shape, placement.rotation, placement.mirrored, placement.fallenDirection,
               Math.floorMod(placement.centerX, 16), Math.floorMod(placement.centerZ, 16));
         TransformIndex index = cache.get(key, TreeShapeBlueprintCache::rawShapeData);
         int dx = placement.chunkX - Math.floorDiv(placement.centerX, 16);
         int dz = placement.chunkZ - Math.floorDiv(placement.centerZ, 16);
         data = index.shards.get(pack(dx, dz));
         if (data == null) return index.missSentinel;
         SHARD_RECORDS.addAndGet(data.length / 4);
      }
      TreeBodyBudget.acquireRecords(data.length / 4);
      return data;
   }

   public static void resetTelemetry() {
      INDEX_HITS.set(0);
      INDEX_MISSES.set(0);
      BUILD_NANOS.set(0);
      RAW_RECORDS.set(0);
      SHARD_RECORDS.set(0);
   }

   public static void clear() {
      // Any in-flight builder finishes in its old generation and cannot repopulate this one.
      cache = new IndexCache(MAX_BYTES);
   }

   static long estimatedBytes() { return cache.estimatedBytes(); }
   public static long indexHits() { return INDEX_HITS.get(); }
   public static long indexMisses() { return INDEX_MISSES.get(); }
   public static long buildNanos() { return BUILD_NANOS.get(); }
   public static long rawRecords() { return RAW_RECORDS.get(); }
   public static long shardRecords() { return SHARD_RECORDS.get(); }

   private static short[] rawShapeData(String shape) {
      try {
         MethodHandle reader = shapeDataMethod;
         if (reader == null) reader = resolveShapeDataMethod();
         return (short[]) reader.invokeExact(shape);
      } catch (Throwable failure) {
         if (failure instanceof RuntimeException exception) throw exception;
         if (failure instanceof Error error) throw error;
         throw new RuntimeException(failure);
      }
   }

   private static synchronized MethodHandle resolveShapeDataMethod() throws ReflectiveOperationException {
      if (shapeDataMethod == null) {
         Class<?> shape = Class.forName("tannyjung.tanshugetrees_handcode.systems.Caches$TreeShape");
         Method reader = shape.getDeclaredMethod("getTreeShapeData", String.class);
         reader.setAccessible(true);
         shapeDataMethod = MethodHandles.lookup().unreflect(reader).asType(MethodType.methodType(short[].class, String.class));
      }
      return shapeDataMethod;
   }

   private static long pack(int x, int z) {
      return (long) x << 32 | Integer.toUnsignedLong(z);
   }

   static final class IndexCache {
      private final LinkedHashMap<TransformKey, TransformIndex> ready = new LinkedHashMap<>(16, .75f, true);
      private final Map<TransformKey, CompletableFuture<TransformIndex>> loading = new HashMap<>();
      private final long maxBytes;
      private volatile long bytes;

      IndexCache(long maxBytes) { this.maxBytes = maxBytes; }

      long estimatedBytes() { return bytes; }

      TransformIndex get(TransformKey key, Function<String, short[]> source) {
         CompletableFuture<TransformIndex> future;
         boolean owner;
         synchronized (this) {
            TransformIndex cached = ready.get(key);
            if (cached != null) {
               INDEX_HITS.incrementAndGet();
               return cached;
            }
            future = loading.get(key);
            owner = future == null;
            if (owner) {
               future = new CompletableFuture<>();
               loading.put(key, future);
            }
         }
         if (!owner) {
            INDEX_HITS.incrementAndGet();
            return future.join();
         }
         long start = System.nanoTime();
         try {
            // Different trees compile in parallel. A forest of identical requests shares one build.
            TransformIndex index = buildIndex(key, source.apply(key.shape));
            synchronized (this) {
               if (index.bytes <= maxBytes) {
                  while (ready.size() >= MAX_INDEXES || bytes + index.bytes > maxBytes) {
                     bytes -= ready.pollFirstEntry().getValue().bytes;
                  }
                  ready.put(key, index);
                  bytes += index.bytes;
               }
            }
            INDEX_MISSES.incrementAndGet();
            BUILD_NANOS.addAndGet(System.nanoTime() - start);
            future.complete(index);
            return index;
         } catch (RuntimeException | Error failure) {
            future.completeExceptionally(failure);
            throw failure;
         } finally {
            synchronized (this) { loading.remove(key); }
         }
      }
   }

   private static TransformIndex buildIndex(TransformKey key, short[] data) {
      if (data == null || data.length == 0 || data.length % 4 != 0) {
         return new TransformIndex(Map.of(), new short[0], 128);
      }
      RAW_RECORDS.addAndGet(data.length / 4);
      // Two passes avoid per-block boxes, an oriented X/Z copy and grow-and-copy buffers.
      var slices = new Long2ObjectOpenHashMap<Slice>();
      for (int i = 0; i < data.length; i += 4) {
         long packed = key.chunk(data[i + 1], data[i + 2], data[i + 3]);
         Slice slice = slices.get(packed);
         if (slice == null) {
            slice = new Slice();
            slices.put(packed, slice);
         }
         slice.length += 4;
      }
      for (Slice slice : slices.values()) slice.records = new short[slice.length];
      for (int i = 0; i < data.length; i += 4) {
         Slice slice = slices.get(key.chunk(data[i + 1], data[i + 2], data[i + 3]));
         System.arraycopy(data, i, slice.records, slice.offset, 4);
         slice.offset += 4;
      }
      Map<Long, short[]> shards = new HashMap<>(slices.size());
      for (var entry : slices.long2ObjectEntrySet()) shards.put(entry.getLongKey(), entry.getValue().records);
      // THT expects at least one out-of-chunk record when this chunk misses the tree.
      short[] sentinel = Arrays.copyOf(shards.values().iterator().next(), 4);
      return new TransformIndex(Map.copyOf(shards), sentinel, 128L + data.length * 2L + shards.size() * 96L);
   }

   private static final class Slice {
      int length;
      int offset;
      short[] records;
   }

   private record PlacementContext(int chunkX, int chunkZ, int centerX, int centerZ, int rotation, int mirrored, int fallenDirection, int deadTreeLevel) {}

   record TransformIndex(Map<Long, short[]> shards, short[] missSentinel, long bytes) {}

   record TransformKey(String shape, int rotation, int mirrored, int fallenDirection, int centerLocalX, int centerLocalZ) {
      long chunk(int x, int y, int z) {
         int dx = x;
         int dz = z;
         switch (rotation) {
            case 2 -> { dx = z; dz = -x; }
            case 3 -> { dx = -x; dz = -z; }
            case 4 -> { dx = -z; dz = x; }
         }
         if (mirrored == 1) dx = -dx;
         else if (mirrored == 2) dz = -dz;
         switch (fallenDirection) {
            case 1 -> dx = y;
            case 2 -> dz = y;
            case 3 -> dx = -y;
            case 4 -> dz = -y;
         }
         return pack((centerLocalX + dx) >> 4, (centerLocalZ + dz) >> 4);
      }
   }
}
