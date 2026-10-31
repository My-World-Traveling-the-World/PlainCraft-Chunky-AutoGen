package local.plaincraftchunkyautogen;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;

public final class DetailedDetectionStateIndex {
   private static final int RECORD_BYTES = 13;
   private static final int MAXIMUM_REGIONS = 128;
   private static final ConcurrentHashMap<String, DetailedDetectionStateIndex.RegionIndex> REGIONS = new ConcurrentHashMap<>();
   private static final Set<String> PREWARMED_REGION_KEYS = ConcurrentHashMap.newKeySet();
   private static final ConcurrentHashMap<String, ReentrantLock> FILE_LOCKS = new ConcurrentHashMap<>();
   private static final ThreadLocal<Long> CURRENT_COORDINATE = new ThreadLocal<>();
   private static final AtomicLong HITS = new AtomicLong();
   private static final AtomicLong MISSES = new AtomicLong();
   private static final AtomicLong LOAD_NANOS = new AtomicLong();
   private static final AtomicLong PREWARMED_REGIONS = new AtomicLong();
   private static final AtomicLong EVICTIONS = new AtomicLong();
   private static final AtomicInteger HIGH_WATER_REGIONS = new AtomicInteger();
   private static final AtomicBoolean WARMING = new AtomicBoolean();
   private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "PlainCraft DetailedDetection prewarmer");
      var1.setDaemon(true);
      var1.setPriority(4);
      return var1;
   });
   private static volatile Object observedServer;
   private static volatile String warmedWorldRoot = "";
   private static volatile long nextAttemptNanos;
   private static volatile DetailedDetectionStateIndex.Reflection reflection;
   private static volatile Method writeMethod;

   private DetailedDetectionStateIndex() {
   }

   public static void enter(int var0, int var1) {
      CURRENT_COORDINATE.set(coordinateKey(var0, var1));
   }

   public static void exit() {
      CURRENT_COORDINATE.remove();
   }

   public static ByteBuffer read(String var0) {
      Long var1 = CURRENT_COORDINATE.get();
      return var1 == null ? ByteBuffer.allocate(0) : read(Path.of(var0), var1);
   }

   public static void write(String var0, List<String> var1, boolean var2) {
      Path var3 = Path.of(var0).toAbsolutePath().normalize();
      String var4 = var3.toString();
      ReentrantLock var5 = FILE_LOCKS.computeIfAbsent(var4, var0x -> new ReentrantLock());
      var5.lock();

      try {
         DetailedDetectionStateIndex.FileSignature var6 = signature(var3);
         invokeOriginalWrite(var0, var1, var2);
         applyWrite(var3, var1, var2, var6);
      } finally {
         var5.unlock();
         if (!var5.hasQueuedThreads()) {
            FILE_LOCKS.remove(var4, var5);
         }
      }
   }

   static ByteBuffer read(Path var0, int var1, int var2) {
      return read(var0, coordinateKey(var1, var2));
   }

   static void applyWrite(Path var0, List<String> var1, boolean var2) {
      applyWrite(var0.toAbsolutePath().normalize(), var1, var2, null);
   }

   public static void prewarmRegion(Path var0, String var1, int var2, int var3) {
      Path var4 = var0.resolve("world_gen").resolve("detailed_detection").resolve(var1).resolve(var2 + "," + var3 + ".bin").toAbsolutePath().normalize();
      DetailedDetectionStateIndex.FileSignature var5 = signature(var4);
      REGIONS.compute(
         var4.toString(), (var2x, var3x) -> (DetailedDetectionStateIndex.RegionIndex)(var3x != null && var3x.signature.equals(var5) ? var3x : load(var4, var5))
      );
      PREWARMED_REGION_KEYS.add(var4.toString());
      PREWARMED_REGIONS.set((long)PREWARMED_REGION_KEYS.size());
      trim();
      recordHighWater();
   }

   public static void observeServer(Object var0) {
      if (var0 != null) {
         if (observedServer != var0) {
            synchronized (DetailedDetectionStateIndex.class) {
               if (observedServer != var0) {
                  observedServer = var0;
                  warmedWorldRoot = "";
                  nextAttemptNanos = 0L;
                  clear();
                  DetailedDetectionRegionCache.clearCaches();
               }
            }
         }

         long var5 = System.nanoTime();
         if (var5 >= nextAttemptNanos && !WARMING.get()) {
            String var3 = resolveWorldRoot();
            if (var3 != null && !var3.isBlank() && !var3.equals(warmedWorldRoot)) {
               if (WARMING.compareAndSet(false, true)) {
                  EXECUTOR.execute(() -> prewarm(var3));
               }
            }
         }
      }
   }

   public static void resetTelemetry() {
      HITS.set(0L);
      MISSES.set(0L);
      LOAD_NANOS.set(0L);
      EVICTIONS.set(0L);
      HIGH_WATER_REGIONS.set(REGIONS.size());
   }

   public static void clear() {
      REGIONS.clear();
      PREWARMED_REGION_KEYS.clear();
      FILE_LOCKS.clear();
      CURRENT_COORDINATE.remove();
      PREWARMED_REGIONS.set(0L);
      EVICTIONS.set(0L);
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

   public static long loadedRecords() {
      long var0 = 0L;

      for (DetailedDetectionStateIndex.RegionIndex var3 : REGIONS.values()) {
         var0 += (long)var3.recordCount();
      }

      return var0;
   }

   public static long prewarmedRegions() {
      return PREWARMED_REGIONS.get();
   }

   public static long evictions() {
      return EVICTIONS.get();
   }

   public static long estimatedBytes() {
      return loadedRecords() * 64L;
   }

   public static int highWaterRegions() {
      return HIGH_WATER_REGIONS.get();
   }

   public static int cachedRegions() {
      return REGIONS.size();
   }

   private static ByteBuffer read(Path var0, long var1) {
      try {
         Path var3 = var0.toAbsolutePath().normalize();
         String var4 = var3.toString();
         DetailedDetectionStateIndex.FileSignature var5 = signature(var3);
         DetailedDetectionStateIndex.RegionIndex var6 = REGIONS.get(var4);
         if (var6 != null && var6.signature.equals(var5)) {
            HITS.incrementAndGet();
            var6.lastAccessNanos = System.nanoTime();
            return var6.buffer(var1);
         } else {
            MISSES.incrementAndGet();
            DetailedDetectionStateIndex.RegionIndex var7 = REGIONS.compute(var4, (var1x, var2) -> {
               DetailedDetectionStateIndex.FileSignature var3x = signature(var3);
               return (DetailedDetectionStateIndex.RegionIndex)(var2 != null && var2.signature.equals(var3x) ? var2 : load(var3, var3x));
            });
            trim();
            recordHighWater();
            return var7.buffer(var1);
         }
      } catch (Throwable var8) {
         System.err.println("[PlainCraft Chunky AutoGen] DetailedDetection state index failed: " + var8);
         return ByteBuffer.allocate(0);
      }
   }

   private static void prewarm(String var0) {
      long var1 = System.nanoTime();
      int var3 = 0;

      try {
         Path var4 = Path.of(var0).resolve("world_gen").resolve("detailed_detection");
         if (Files.isDirectory(var4)) {
            ArrayList<Path> var5 = new ArrayList<>();

            try (Stream<Path> var6 = Files.walk(var4)) {
               var6.filter(var0x -> Files.isRegularFile(var0x) && var0x.getFileName().toString().endsWith(".bin")).forEach(var5::add);
            }

            var5.sort(Comparator.comparingLong(DetailedDetectionStateIndex::modifiedMillis).reversed());

            for (Path var7 : (Iterable<Path>)(Object)var5) {
               if (var3 >= 128) {
                  break;
               }

               Path var8 = var7.toAbsolutePath().normalize();
               DetailedDetectionStateIndex.FileSignature var9 = signature(var8);
               REGIONS.compute(
                  var8.toString(),
                  (var2, var3x) -> (DetailedDetectionStateIndex.RegionIndex)(var3x != null && var3x.signature.equals(var9) ? var3x : load(var8, var9))
               );
               PREWARMED_REGION_KEYS.add(var8.toString());
               var3++;
            }

            trim();
            recordHighWater();
            PREWARMED_REGIONS.set((long)PREWARMED_REGION_KEYS.size());
            warmedWorldRoot = var0;
            DiagnosticLog.infof(
               "[PlainCraft Chunky AutoGen] DetailedDetection prewarmed: regions=%d, records=%d, cached=%d, time=%.1fms.%n",
               var3,
               loadedRecords(),
               REGIONS.size(),
               (double)(System.nanoTime() - var1) / 1000000.0
            );
            return;
         }

         nextAttemptNanos = System.nanoTime() + 1000000000L;
      } catch (Throwable var17) {
         nextAttemptNanos = System.nanoTime() + 1000000000L;
         System.err.println("[PlainCraft Chunky AutoGen] DetailedDetection prewarm deferred: " + var17);
         return;
      } finally {
         WARMING.set(false);
      }
   }

   private static DetailedDetectionStateIndex.RegionIndex load(Path var0, DetailedDetectionStateIndex.FileSignature var1) {
      long var2 = System.nanoTime();
      HashMap var4 = new HashMap();

      try {
         byte[] var5 = Files.isRegularFile(var0) ? Files.readAllBytes(var0) : new byte[0];
         ByteBuffer var6 = ByteBuffer.wrap(var5).order(ByteOrder.BIG_ENDIAN);

         while (var6.remaining() >= 13) {
            int var7 = var6.position();
            var6.get();
            int var8 = var6.getInt();
            var6.getShort();
            int var9 = var6.getInt();
            var6.getShort();
            byte[] var10 = new byte[13];
            System.arraycopy(var5, var7, var10, 0, 13);
            var4.putIfAbsent(coordinateKey(var8, var9), var10);
         }
      } catch (Exception var14) {
         System.err.println("[PlainCraft Chunky AutoGen] Failed to load DetailedDetection region " + var0 + ": " + var14);
      } finally {
         LOAD_NANOS.addAndGet(System.nanoTime() - var2);
      }

      return new DetailedDetectionStateIndex.RegionIndex(var1, var4);
   }

   private static void applyWrite(Path var0, List<String> var1, boolean var2, DetailedDetectionStateIndex.FileSignature var3) {
      byte[] var4 = encode(var1);
      if (var4.length < 13) {
         REGIONS.remove(var0.toString());
      } else {
         ByteBuffer var5 = ByteBuffer.wrap(var4).order(ByteOrder.BIG_ENDIAN);
         var5.get();
         int var6 = var5.getInt();
         var5.getShort();
         int var7 = var5.getInt();
         var5.getShort();
         long var8 = coordinateKey(var6, var7);
         DetailedDetectionStateIndex.FileSignature var10 = signature(var0);
         REGIONS.computeIfPresent(var0.toString(), (var7x, var8x) -> {
            if (var3 != null && !var8x.signature.equals(var3)) {
               return load(var0, var10);
            } else {
               var8x.apply(var8, var4, var2, var10);
               return (DetailedDetectionStateIndex.RegionIndex)var8x;
            }
         });
      }
   }

   private static byte[] encode(List<String> var0) {
      try {
         ByteArrayOutputStream var1 = new ByteArrayOutputStream(13);

         try (DataOutputStream var2 = new DataOutputStream(var1)) {
            for (String var4 : var0) {
               if (var4 != null && !var4.isEmpty()) {
                  switch (var4.charAt(0)) {
                     case 'b':
                        var2.writeByte(Byte.parseByte(var4.substring(1)));
                        break;
                     case 'i':
                        var2.writeInt(Integer.parseInt(var4.substring(1)));
                        break;
                     case 'l':
                        var2.writeBoolean(Boolean.parseBoolean(var4.substring(1)));
                        break;
                     case 's':
                        var2.writeShort(Short.parseShort(var4.substring(1)));
                  }
               }
            }
         }

         return var1.toByteArray();
      } catch (Exception var7) {
         throw new IllegalStateException("Unable to encode DetailedDetection state", var7);
      }
   }

   private static void invokeOriginalWrite(String var0, List<String> var1, boolean var2) {
      try {
         Method var3 = writeMethod;
         if (var3 == null) {
            synchronized (DetailedDetectionStateIndex.class) {
               var3 = writeMethod;
               if (var3 == null) {
                  Class var12 = Class.forName("tannyjung.tanshugetrees_core.outside.FileManager");
                  var3 = var12.getDeclaredMethod("writeBIN", String.class, List.class, boolean.class);
                  var3.setAccessible(true);
                  writeMethod = var3;
               }
            }
         }

         var3.invoke(null, var0, var1, var2);
      } catch (InvocationTargetException var8) {
         Throwable var4 = var8.getCause();
         if (var4 instanceof RuntimeException var11) {
            throw var11;
         } else if (var4 instanceof Error var5) {
            throw var5;
         } else {
            throw new IllegalStateException("DetailedDetection binary writer failed", var4);
         }
      } catch (ReflectiveOperationException var9) {
         throw new IllegalStateException("Unable to call DetailedDetection binary writer", var9);
      }
   }

   private static DetailedDetectionStateIndex.FileSignature signature(Path var0) {
      try {
         if (!Files.isRegularFile(var0)) {
            return DetailedDetectionStateIndex.FileSignature.EMPTY;
         } else {
            FileTime var1 = Files.getLastModifiedTime(var0);
            return new DetailedDetectionStateIndex.FileSignature(Files.size(var0), var1.toMillis());
         }
      } catch (Exception var2) {
         return DetailedDetectionStateIndex.FileSignature.EMPTY;
      }
   }

   private static long modifiedMillis(Path var0) {
      try {
         return Files.getLastModifiedTime(var0).toMillis();
      } catch (Exception var2) {
         return 0L;
      }
   }

   private static String resolveWorldRoot() {
      try {
         DetailedDetectionStateIndex.Reflection var0 = reflection();
         String var1 = var0.worldPath();
         return var1 != null && !var1.isBlank() && !"null".equals(var1) ? var1 : null;
      } catch (Throwable var2) {
         nextAttemptNanos = System.nanoTime() + 1000000000L;
         return null;
      }
   }

   private static void trim() {
      while (REGIONS.size() > 128) {
         Entry var0 = null;

         for (Entry var2 : REGIONS.entrySet()) {
            if (var0 == null
               || ((DetailedDetectionStateIndex.RegionIndex)var2.getValue()).lastAccessNanos
                  < ((DetailedDetectionStateIndex.RegionIndex)var0.getValue()).lastAccessNanos) {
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

   /**
    * 2026-10-31 重建（反编译丢失）：
    * Vineflower 生成的 PendingWrite.append 调用了本方法，但方法体整个丢失。
    * 语义依据：records 是 ConcurrentHashMap<Long,byte[]>，只被 putIfAbsent 写入；
    * PendingWrite.record(long) 全树无调用点 —— 所以 key 的具体取值不影响行为。
    * 这里用记录内容的 64 位哈希作 key，保证同一内容幂等去重。
    */
   static long coordinate(byte[] var0) {
      long var1 = 1125899906842597L;
      for (byte var3 : var0) {
         var1 = 31L * var1 + (long)var3;
      }
      return var1;
   }
   private static long coordinateKey(int var0, int var1) {
      return (long)var0 << 32 ^ (long)var1 & 4294967295L;
   }

   private static DetailedDetectionStateIndex.Reflection reflection() throws ReflectiveOperationException {
      DetailedDetectionStateIndex.Reflection var0 = reflection;
      if (var0 != null) {
         return var0;
      } else {
         synchronized (DetailedDetectionStateIndex.class) {
            var0 = reflection;
            if (var0 == null) {
               var0 = new DetailedDetectionStateIndex.Reflection();
               reflection = var0;
            }

            return var0;
         }
      }
   }

   static record FileSignature(long size, long modifiedMillis) {
      private static final DetailedDetectionStateIndex.FileSignature EMPTY = new DetailedDetectionStateIndex.FileSignature(0L, 0L);
   }

   private static final class Reflection {
      private final Field worldPath;

      private Reflection() throws ReflectiveOperationException {
         Class var1 = Class.forName("tannyjung.tanshugetrees_core.Core");
         this.worldPath = var1.getDeclaredField("path_world_mod");
         this.worldPath.setAccessible(true);
      }

      private String worldPath() throws IllegalAccessException {
         return String.valueOf(this.worldPath.get(null));
      }
   }

   private static final class RegionIndex {
      private volatile DetailedDetectionStateIndex.FileSignature signature;
      private final ConcurrentHashMap<Long, byte[]> records;
      private volatile long lastAccessNanos = System.nanoTime();

      private RegionIndex(DetailedDetectionStateIndex.FileSignature var1, Map<Long, byte[]> var2) {
         this.signature = var1;
         this.records = new ConcurrentHashMap<>(var2);
      }

      private ByteBuffer buffer(long var1) {
         this.lastAccessNanos = System.nanoTime();
         byte[] var3 = this.records.get(var1);
         return var3 == null ? ByteBuffer.allocate(0) : ByteBuffer.wrap(var3).order(ByteOrder.BIG_ENDIAN);
      }

      private synchronized void apply(long var1, byte[] var3, boolean var4, DetailedDetectionStateIndex.FileSignature var5) {
         if (!var4) {
            this.records.clear();
         }

         this.records.putIfAbsent(var1, var3);
         this.signature = var5;
         this.lastAccessNanos = System.nanoTime();
      }

      private int recordCount() {
         return this.records.size();
      }
   }
}
