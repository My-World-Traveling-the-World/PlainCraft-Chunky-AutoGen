package local.plaincraftchunkyautogen;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;

public final class HugeTreeWriteBatch {
   private static final int WAL_MAGIC = 1346590540;
   private static final int WAL_VERSION = 1;
   private static final ThreadLocal<HugeTreeWriteBatch.Batch> CURRENT = new ThreadLocal<>();
   private static final Map<Path, ReentrantLock> FILE_LOCKS = new ConcurrentHashMap<>();
   private static final LinkedBlockingQueue<HugeTreeWriteBatch.QueuedBatch> WRITE_QUEUE = new LinkedBlockingQueue<>(128);
   private static final AtomicLong TRANSACTION_IDS = new AtomicLong();
   private static final AtomicLong GROUP_COMMITS = new AtomicLong();
   private static final AtomicLong GROUPED_BATCHES = new AtomicLong();
   private static final Set<Path> RECOVERED_ROOTS = new HashSet<>();
   private static volatile Method writeMethod;
   private static volatile long lastGroupLogNanos;

   private HugeTreeWriteBatch() {
   }

   public static void begin() {
      CURRENT.set(new HugeTreeWriteBatch.Batch());
   }

   public static void abort() {
      CURRENT.remove();
   }

   public static void write(String var0, List<String> var1, boolean var2) {
      HugeTreeWriteBatch.Batch var3 = CURRENT.get();
      if (var3 == null) {
         invokeOriginal(var0, var1, var2);
      } else {
         Path var4 = Path.of(var0).toAbsolutePath().normalize();
         HugeTreeWriteBatch.Entry var5 = var3.entries.computeIfAbsent(var4, var1x -> new HugeTreeWriteBatch.Entry(var2));
         if (!var2) {
            var5.values.clear();
            var5.append = false;
         }

         var5.values.addAll(var1);
      }
   }

   public static void commit() {
      HugeTreeWriteBatch.Batch var0 = CURRENT.get();
      CURRENT.remove();
      if (var0 != null && !var0.entries.isEmpty()) {
         HugeTreeWriteBatch.QueuedBatch var1 = new HugeTreeWriteBatch.QueuedBatch(var0);
         boolean var2 = false;

         while (true) {
            try {
               WRITE_QUEUE.put(var1);
               break;
            } catch (InterruptedException var12) {
               var2 = true;
            }
         }

         try {
            var1.completion.join();
         } catch (CompletionException var10) {
            if (var10.getCause() instanceof RuntimeException var5) {
               throw var5;
            }

            throw var10;
         } finally {
            if (var2) {
               Thread.currentThread().interrupt();
            }
         }
      }
   }

   private static void writerLoop() {
      while (true) {
         try {
            ArrayList var0 = new ArrayList(32);
            var0.add(WRITE_QUEUE.take());
            LockSupport.parkNanos(2000000L);
            WRITE_QUEUE.drainTo(var0, 31);
            LinkedHashMap<Path, List<HugeTreeWriteBatch.QueuedBatch>> var1 = new LinkedHashMap<>();

            for (HugeTreeWriteBatch.QueuedBatch var3 : (Iterable<HugeTreeWriteBatch.QueuedBatch>)(Object)var0) {
               var1.computeIfAbsent(walRoot(var3.batch), var0x -> new ArrayList<>()).add(var3);
            }

            for (List<HugeTreeWriteBatch.QueuedBatch> var7 : var1.values()) {
               process(var7);
            }
         } catch (InterruptedException var4) {
            Thread.interrupted();
         } catch (Throwable var5) {
            System.err.println("[PlainCraft Chunky AutoGen] Huge Trees WAL writer loop recovered from: " + var5);
         }
      }
   }

   private static void process(List<HugeTreeWriteBatch.QueuedBatch> var0) {
      Path var1 = null;
      long var2 = System.nanoTime();

      try {
         HugeTreeWriteBatch.Batch var10 = merge(var0);
         Path var11 = walRoot(var10);
         recoverOnce(var11);
         Map var12 = captureOriginalSizes(var10);
         var1 = writeJournal(var11, var10, var12);
         commitEntries(var10.entries);
         Files.deleteIfExists(var1);
         SystemPressureMonitor.recordHugeTreeDiskLatency(System.nanoTime() - var2);

         for (HugeTreeWriteBatch.QueuedBatch var8 : var0) {
            var8.completion.complete(null);
         }

         recordGroup(var0.size());
      } catch (Throwable var9) {
         Throwable var4 = var9;

         for (HugeTreeWriteBatch.QueuedBatch var6 : var0) {
            var6.completion.completeExceptionally(var4);
         }

         System.err.println("[PlainCraft Chunky AutoGen] Huge Trees queued write failed; recovery journal retained at " + var1 + ": " + var4);
      }
   }

   private static HugeTreeWriteBatch.Batch merge(List<HugeTreeWriteBatch.QueuedBatch> var0) {
      HugeTreeWriteBatch.Batch var1 = new HugeTreeWriteBatch.Batch();

      for (HugeTreeWriteBatch.QueuedBatch var3 : (Iterable<HugeTreeWriteBatch.QueuedBatch>)(Object)var0) {
         for (Map.Entry var5 : var3.batch.entries.entrySet()) {
            HugeTreeWriteBatch.Entry var6 = (HugeTreeWriteBatch.Entry)var5.getValue();
            HugeTreeWriteBatch.Entry var7 = var1.entries.get(var5.getKey());
            if (var7 == null) {
               var7 = new HugeTreeWriteBatch.Entry(var6.append);
               var1.entries.put((Path)var5.getKey(), var7);
            } else if (!var6.append) {
               var7.values.clear();
               var7.append = false;
            }

            var7.values.addAll(var6.values);
         }
      }

      return var1;
   }

   private static void recordGroup(int var0) {
      long var1 = GROUP_COMMITS.incrementAndGet();
      long var3 = GROUPED_BATCHES.addAndGet((long)var0);
      long var5 = System.nanoTime();
      if (var5 - lastGroupLogNanos >= 5000000000L) {
         Class<HugeTreeWriteBatch> var8 = HugeTreeWriteBatch.class;
         synchronized (HugeTreeWriteBatch.class) {
            if (var5 - lastGroupLogNanos >= 5000000000L) {
               lastGroupLogNanos = var5;
               DiagnosticLog.infof(
                  "[PlainCraft Chunky AutoGen] Huge Trees WAL groups: commits=%d, batches=%d, averageGroup=%.2f.%n",
                  var1,
                  var3,
                  var1 == 0L ? 0.0 : (double)var3 / (double)var1
               );
            }
         }
      }
   }

   private static void recoverOnce(Path var0) throws Exception {
      if (!RECOVERED_ROOTS.contains(var0)) {
         Files.createDirectories(var0);

         try (Stream var1 = Files.list(var0)) {
            for (Path var4 : ((java.util.stream.Stream<Path>)(Object)var1).filter(var0x -> var0x.getFileName().toString().endsWith(".wal")).sorted().toList()) {
               try {
                  HugeTreeWriteBatch.Journal var5 = readJournal(var4);
                  HashSet var12 = new HashSet();
                  restoreOriginalSizes(var5.originalSizes, var12);
                  if (var12.isEmpty()) {
                     commitEntries(var5.entries);
                  } else {
                     LinkedHashMap var7 = new LinkedHashMap<>(var5.entries);
                     var7.keySet().removeAll(var12);
                     commitEntries(var7);
                  }

                  Files.deleteIfExists(var4);
                  System.out.println("[PlainCraft Chunky AutoGen] Recovered Huge Trees write transaction: " + var4.getFileName());
               } catch (Throwable var10) {
                  System.err
                     .println("[PlainCraft Chunky AutoGen] Huge Trees WAL quarantined an unrecoverable transaction " + var4.getFileName() + ": " + var10);

                  try {
                     Path var6 = var0.resolve("skipped");
                     Files.createDirectories(var6);
                     Files.move(var4, var6.resolve(var4.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                  } catch (Throwable var9) {
                     System.err.println("[PlainCraft Chunky AutoGen] Huge Trees WAL could not quarantine " + var4.getFileName() + ": " + var9);
                  }
               }
            }
         }

         RECOVERED_ROOTS.add(var0);
      }
   }

   private static Map<Path, Long> captureOriginalSizes(HugeTreeWriteBatch.Batch var0) throws Exception {
      HashMap var1 = new HashMap();

      for (Path var3 : var0.entries.keySet()) {
         var1.put(var3, Files.isRegularFile(var3) ? Files.size(var3) : -1L);
      }

      return var1;
   }

   private static Path writeJournal(Path var0, HugeTreeWriteBatch.Batch var1, Map<Path, Long> var2) throws Exception {
      Files.createDirectories(var0);
      long var3 = TRANSACTION_IDS.incrementAndGet();
      Path var5 = var0.resolve(String.format("tx-%019d-%06d.wal", System.currentTimeMillis(), var3));
      Path var6 = var5.resolveSibling(var5.getFileName() + ".tmp");

      try (
         FileOutputStream var7 = new FileOutputStream(var6.toFile());
         DataOutputStream var8 = new DataOutputStream(var7);
      ) {
         var8.writeInt(1346590540);
         var8.writeInt(1);
         var8.writeInt(var1.entries.size());

         for (Map.Entry var10 : var1.entries.entrySet()) {
            var8.writeUTF(((Path)var10.getKey()).toString());
            var8.writeBoolean(((HugeTreeWriteBatch.Entry)var10.getValue()).append);
            var8.writeLong(var2.getOrDefault(var10.getKey(), -1L));
            var8.writeInt(((HugeTreeWriteBatch.Entry)var10.getValue()).values.size());

            for (String var12 : ((HugeTreeWriteBatch.Entry)var10.getValue()).values) {
               var8.writeUTF(var12);
            }
         }

         var8.flush();
         var7.getChannel().force(true);
      }

      moveAtomically(var6, var5);
      return var5;
   }

   private static HugeTreeWriteBatch.Journal readJournal(Path var0) throws Exception {
      HugeTreeWriteBatch.Batch var1 = new HugeTreeWriteBatch.Batch();
      LinkedHashMap var2 = new LinkedHashMap();

      try (DataInputStream var3 = new DataInputStream(new FileInputStream(var0.toFile()))) {
         if (var3.readInt() != 1346590540 || var3.readInt() != 1) {
            throw new IllegalStateException("Unsupported Huge Trees WAL: " + var0);
         }

         int var4 = var3.readInt();

         for (int var5 = 0; var5 < var4; var5++) {
            Path var6 = Path.of(var3.readUTF()).toAbsolutePath().normalize();
            HugeTreeWriteBatch.Entry var7 = new HugeTreeWriteBatch.Entry(var3.readBoolean());
            var2.put(var6, Long.valueOf(var3.readLong()));
            int var8 = var3.readInt();

            for (int var9 = 0; var9 < var8; var9++) {
               var7.values.add(var3.readUTF());
            }

            var1.entries.put(var6, var7);
         }
      }

      return new HugeTreeWriteBatch.Journal(var1.entries, var2);
   }

   private static void restoreOriginalSizes(Map<Path, Long> var0, Set<Path> var1) throws Exception {
      for (Map.Entry var3 : var0.entrySet()) {
         Path var4 = (Path)var3.getKey();
         long var5 = (Long)var3.getValue();
         ReentrantLock var7 = fileLock(var4);
         var7.lock();

         try {
            if (var5 < 0L) {
               Files.deleteIfExists(var4);
            } else if (Files.exists(var4)) {
               FileChannel var8 = FileChannel.open(var4, StandardOpenOption.WRITE);

               try {
                  var8.truncate(var5);
                  var8.force(true);
               } finally {
                  if (var8 != null) {
                     var8.close();
                  }
                  continue;
               }
            } else {
               var1.add(var4);
               System.err.println("[PlainCraft Chunky AutoGen] Huge Trees journal expects a file that is missing, dropping it from this replay: " + var4);
            }
         } finally {
            releaseFileLock(var4, var7);
         }
      }
   }

   private static void commitEntries(Map<Path, HugeTreeWriteBatch.Entry> var0) {
      ArrayList<Map.Entry<Path, HugeTreeWriteBatch.Entry>> var1 = new ArrayList<>(var0.entrySet());
      var1.sort(Comparator.comparing((Map.Entry<Path, HugeTreeWriteBatch.Entry> var0x) -> isRegionMarker(var0x.getKey())));

      for (Map.Entry var3 : (Iterable<Map.Entry>)(Object)var1) {
         commitEntry((Path)var3.getKey(), (HugeTreeWriteBatch.Entry)var3.getValue());
      }
   }

   private static void commitEntry(Path var0, HugeTreeWriteBatch.Entry var1) {
      ReentrantLock var2 = fileLock(var0);
      var2.lock();

      try {
         Files.createDirectories(var0.getParent());
         Path var3 = var0.resolveSibling(var0.getFileName() + ".plaincraft-" + Thread.currentThread().threadId() + ".tmp");
         Files.deleteIfExists(var3);
         long var4 = 0L;
         if (var1.append && Files.isRegularFile(var0)) {
            Files.copy(var0, var3, StandardCopyOption.REPLACE_EXISTING);
            var4 = Files.size(var3);
         }

         invokeOriginal(var3.toString(), var1.values, var1.append);
         long var6 = var4 + encodedSize(var1.values);
         if (!Files.isRegularFile(var3) || Files.size(var3) != var6) {
            throw new IllegalStateException("Huge Trees writer produced an unexpected file size for " + var0);
         }

         moveAtomically(var3, var0);
      } catch (Exception var11) {
         throw new IllegalStateException("Failed to atomically commit Huge Trees data: " + var0, var11);
      } finally {
         releaseFileLock(var0, var2);
      }
   }

   private static long encodedSize(List<String> var0) {
      long var1 = 0L;

      for (String var4 : var0) {
         if (var4 != null && !var4.isEmpty()) {
            var1 += switch (var4.charAt(0)) {
               case 'b', 'l' -> 1L;
               case 'i' -> 4L;
               case 's' -> 2L;
               default -> 0L;
            };
         }
      }

      return var1;
   }

   private static Path walRoot(HugeTreeWriteBatch.Batch var0) {
      Path var2 = var0.entries.keySet().iterator().next();
      Path var1 = var2.getParent();

      while (var1 != null && !var1.getFileName().toString().equals("world_gen")) {
         var1 = var1.getParent();
      }

      if (var1 == null) {
         throw new IllegalStateException("Could not locate Huge Trees world_gen root for " + var2);
      } else {
         return var1.resolve("plaincraft_wal");
      }
   }

   private static boolean isRegionMarker(Path var0) {
      return var0.toString().replace('\\', '/').contains("/world_gen/regions/");
   }

   private static void moveAtomically(Path var0, Path var1) throws Exception {
      try {
         Files.move(var0, var1, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException var11) {
         try (
            FileChannel var3 = FileChannel.open(var0, StandardOpenOption.READ);
            FileChannel var4 = FileChannel.open(var1, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
         ) {
            var3.transferTo(0L, var3.size(), var4);
            var4.force(true);
         }

         Files.deleteIfExists(var0);
      }
   }

   private static ReentrantLock fileLock(Path var0) {
      return FILE_LOCKS.computeIfAbsent(var0, var0x -> new ReentrantLock());
   }

   private static void releaseFileLock(Path var0, ReentrantLock var1) {
      var1.unlock();
      if (!var1.hasQueuedThreads()) {
         FILE_LOCKS.remove(var0, var1);
      }
   }

   private static void invokeOriginal(String var0, List<String> var1, boolean var2) {
      try {
         Method var3 = writeMethod;
         if (var3 == null) {
            Class var4 = Class.forName("tannyjung.tanshugetrees_core.outside.FileManager");
            var3 = var4.getDeclaredMethod("writeBIN", String.class, List.class, boolean.class);
            var3.setAccessible(true);
            writeMethod = var3;
         }

         var3.invoke(null, var0, var1, var2);
      } catch (ReflectiveOperationException var5) {
         throw new IllegalStateException("Unable to call Huge Trees binary writer", var5);
      }
   }

   static {
      Thread var0 = new Thread(HugeTreeWriteBatch::writerLoop, "PlainCraft Huge Trees WAL writer");
      var0.setDaemon(true);
      var0.setPriority(6);
      var0.start();
   }

   private static final class Batch {
      private final Map<Path, HugeTreeWriteBatch.Entry> entries = new LinkedHashMap<>();
   }

   private static final class Entry {
      private boolean append;
      private final List<String> values = new ArrayList<>();

      private Entry(boolean var1) {
         this.append = var1;
      }
   }

   private static record Journal(Map<Path, HugeTreeWriteBatch.Entry> entries, Map<Path, Long> originalSizes) {
   }

   private static final class QueuedBatch {
      private final HugeTreeWriteBatch.Batch batch;
      private final CompletableFuture<Void> completion = new CompletableFuture<>();

      private QueuedBatch(HugeTreeWriteBatch.Batch var1) {
         this.batch = var1;
      }
   }
}
