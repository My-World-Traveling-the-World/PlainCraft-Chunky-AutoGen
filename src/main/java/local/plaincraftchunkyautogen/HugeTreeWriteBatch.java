/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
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
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.SystemPressureMonitor;

public final class HugeTreeWriteBatch {
    private static final int WAL_MAGIC = 1346590540;
    private static final int WAL_VERSION = 1;
    private static final ThreadLocal<Batch> CURRENT = new ThreadLocal();
    private static final Map<Path, ReentrantLock> FILE_LOCKS = new ConcurrentHashMap<Path, ReentrantLock>();
    private static final LinkedBlockingQueue<QueuedBatch> WRITE_QUEUE = new LinkedBlockingQueue(128);
    private static final AtomicLong TRANSACTION_IDS = new AtomicLong();
    private static final AtomicLong GROUP_COMMITS = new AtomicLong();
    private static final AtomicLong GROUPED_BATCHES = new AtomicLong();
    private static final Set<Path> RECOVERED_ROOTS = new HashSet<Path>();
    private static volatile Method writeMethod;
    private static volatile long lastGroupLogNanos;

    private HugeTreeWriteBatch() {
    }

    public static void begin() {
        CURRENT.set(new Batch());
    }

    public static void abort() {
        CURRENT.remove();
    }

    public static void write(String string, List<String> list, boolean bl) {
        Batch batch = CURRENT.get();
        if (batch == null) {
            HugeTreeWriteBatch.invokeOriginal(string, list, bl);
            return;
        }
        Path path2 = Path.of(string, new String[0]).toAbsolutePath().normalize();
        Entry entry = batch.entries.computeIfAbsent(path2, path -> new Entry(bl));
        if (!bl) {
            entry.values.clear();
            entry.append = false;
        }
        entry.values.addAll(list);
    }

    public static void commit() {
        Batch batch = CURRENT.get();
        CURRENT.remove();
        if (batch == null || batch.entries.isEmpty()) {
            return;
        }
        QueuedBatch queuedBatch = new QueuedBatch(batch);
        boolean bl = false;
        while (true) {
            try {
                WRITE_QUEUE.put(queuedBatch);
            }
            catch (InterruptedException interruptedException) {
                bl = true;
                continue;
            }
            break;
        }
        try {
            queuedBatch.completion.join();
        }
        catch (CompletionException completionException) {
            Throwable throwable = completionException.getCause();
            if (throwable instanceof RuntimeException) {
                RuntimeException runtimeException = (RuntimeException)throwable;
                throw runtimeException;
            }
            throw completionException;
        }
        finally {
            if (bl) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void writerLoop() {
        while (true) {
            try {
                ArrayList<QueuedBatch> arrayList = new ArrayList<QueuedBatch>(32);
                arrayList.add(WRITE_QUEUE.take());
                LockSupport.parkNanos(2000000L);
                WRITE_QUEUE.drainTo(arrayList, 31);
                LinkedHashMap<Path, List> linkedHashMap = new LinkedHashMap<Path, List>();
                for (QueuedBatch queuedBatch : arrayList) {
                    linkedHashMap.computeIfAbsent(HugeTreeWriteBatch.walRoot(queuedBatch.batch), path -> new ArrayList()).add(queuedBatch);
                }
                Iterator<List> iterator = linkedHashMap.values().iterator();
                while (iterator.hasNext()) {
                    List list = (List)iterator.next();
                    HugeTreeWriteBatch.process(list);
                }
            }
            catch (InterruptedException interruptedException) {
                Thread.interrupted();
                continue;
            }
            catch (Throwable throwable) {
                System.err.println("[PlainCraft Chunky AutoGen] Huge Trees WAL writer loop recovered from: " + String.valueOf(throwable));
                continue;
            }
        }
    }

    private static void process(List<QueuedBatch> list) {
        Path path = null;
        long l = System.nanoTime();
        try {
            Batch batch = HugeTreeWriteBatch.merge(list);
            Path path2 = HugeTreeWriteBatch.walRoot(batch);
            HugeTreeWriteBatch.recoverOnce(path2);
            Map<Path, Long> map = HugeTreeWriteBatch.captureOriginalSizes(batch);
            path = HugeTreeWriteBatch.writeJournal(path2, batch, map);
            HugeTreeWriteBatch.commitEntries(batch.entries);
            Files.deleteIfExists(path);
            SystemPressureMonitor.recordHugeTreeDiskLatency(System.nanoTime() - l);
            for (QueuedBatch queuedBatch : list) {
                queuedBatch.completion.complete(null);
            }
            HugeTreeWriteBatch.recordGroup(list.size());
        }
        catch (Throwable throwable) {
            for (QueuedBatch queuedBatch : list) {
                queuedBatch.completion.completeExceptionally(throwable);
            }
            System.err.println("[PlainCraft Chunky AutoGen] Huge Trees queued write failed; recovery journal retained at " + String.valueOf(path) + ": " + String.valueOf(throwable));
        }
    }

    private static Batch merge(List<QueuedBatch> list) {
        Batch batch = new Batch();
        for (QueuedBatch queuedBatch : list) {
            for (Map.Entry<Path, Entry> entry : queuedBatch.batch.entries.entrySet()) {
                Entry entry2 = entry.getValue();
                Entry entry3 = batch.entries.get(entry.getKey());
                if (entry3 == null) {
                    entry3 = new Entry(entry2.append);
                    batch.entries.put(entry.getKey(), entry3);
                } else if (!entry2.append) {
                    entry3.values.clear();
                    entry3.append = false;
                }
                entry3.values.addAll(entry2.values);
            }
        }
        return batch;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void recordGroup(int n) {
        long l = GROUP_COMMITS.incrementAndGet();
        long l2 = GROUPED_BATCHES.addAndGet(n);
        long l3 = System.nanoTime();
        if (l3 - lastGroupLogNanos < 5000000000L) {
            return;
        }
        Class<HugeTreeWriteBatch> clazz = HugeTreeWriteBatch.class;
        synchronized (HugeTreeWriteBatch.class) {
            if (l3 - lastGroupLogNanos < 5000000000L) {
                // ** MonitorExit[var7_4] (shouldn't be in output)
                return;
            }
            lastGroupLogNanos = l3;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees WAL groups: commits=%d, batches=%d, averageGroup=%.2f.%n", l, l2, l == 0L ? 0.0 : (double)l2 / (double)l);
            // ** MonitorExit[var7_4] (shouldn't be in output)
            return;
        }
    }

    private static void recoverOnce(Path path2) throws Exception {
        if (RECOVERED_ROOTS.contains(path2)) {
            return;
        }
        Files.createDirectories(path2, new FileAttribute[0]);
        try (Stream<Path> stream = Files.list(path2);){
            List<Path> list = stream.filter(path -> path.getFileName().toString().endsWith(".wal")).sorted().toList();
            for (Path path3 : list) {
                try {
                    Journal journal = HugeTreeWriteBatch.readJournal(path3);
                    HashSet<Path> hashSet = new HashSet<Path>();
                    HugeTreeWriteBatch.restoreOriginalSizes(journal.originalSizes, hashSet);
                    if (hashSet.isEmpty()) {
                        HugeTreeWriteBatch.commitEntries(journal.entries);
                    } else {
                        LinkedHashMap<Path, Entry> linkedHashMap = new LinkedHashMap<Path, Entry>(journal.entries);
                        linkedHashMap.keySet().removeAll(hashSet);
                        HugeTreeWriteBatch.commitEntries(linkedHashMap);
                    }
                    Files.deleteIfExists(path3);
                    System.out.println("[PlainCraft Chunky AutoGen] Recovered Huge Trees write transaction: " + String.valueOf(path3.getFileName()));
                }
                catch (Throwable throwable) {
                    // One unreadable transaction must never block the queue forever: quarantine it
                    // and carry on. (This used to be a hard stop that also left RECOVERED_ROOTS
                    // unset, which wedged every later batch on the same journal.)
                    System.err.println("[PlainCraft Chunky AutoGen] Huge Trees WAL quarantined an unrecoverable transaction " + String.valueOf(path3.getFileName()) + ": " + String.valueOf(throwable));
                    try {
                        Path path4 = path2.resolve("skipped");
                        Files.createDirectories(path4, new FileAttribute[0]);
                        Files.move(path3, path4.resolve(path3.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                    }
                    catch (Throwable throwable2) {
                        System.err.println("[PlainCraft Chunky AutoGen] Huge Trees WAL could not quarantine " + String.valueOf(path3.getFileName()) + ": " + String.valueOf(throwable2));
                    }
                }
            }
        }
        RECOVERED_ROOTS.add(path2);
    }

    private static Map<Path, Long> captureOriginalSizes(Batch batch) throws Exception {
        HashMap<Path, Long> hashMap = new HashMap<Path, Long>();
        for (Path path : batch.entries.keySet()) {
            hashMap.put(path, Files.isRegularFile(path, new LinkOption[0]) ? Files.size(path) : -1L);
        }
        return hashMap;
    }

    private static Path writeJournal(Path path, Batch batch, Map<Path, Long> map) throws Exception {
        Files.createDirectories(path, new FileAttribute[0]);
        long l = TRANSACTION_IDS.incrementAndGet();
        Path path2 = path.resolve(String.format("tx-%019d-%06d.wal", System.currentTimeMillis(), l));
        Path path3 = path2.resolveSibling(String.valueOf(path2.getFileName()) + ".tmp");
        try (FileOutputStream fileOutputStream = new FileOutputStream(path3.toFile());
             DataOutputStream dataOutputStream = new DataOutputStream(fileOutputStream);){
            dataOutputStream.writeInt(1346590540);
            dataOutputStream.writeInt(1);
            dataOutputStream.writeInt(batch.entries.size());
            for (Map.Entry<Path, Entry> entry : batch.entries.entrySet()) {
                dataOutputStream.writeUTF(entry.getKey().toString());
                dataOutputStream.writeBoolean(entry.getValue().append);
                dataOutputStream.writeLong(map.getOrDefault(entry.getKey(), -1L));
                dataOutputStream.writeInt(entry.getValue().values.size());
                for (String string : entry.getValue().values) {
                    dataOutputStream.writeUTF(string);
                }
            }
            dataOutputStream.flush();
            fileOutputStream.getChannel().force(true);
        }
        HugeTreeWriteBatch.moveAtomically(path3, path2);
        return path2;
    }

    private static Journal readJournal(Path path) throws Exception {
        Batch batch = new Batch();
        LinkedHashMap<Path, Long> linkedHashMap = new LinkedHashMap<Path, Long>();
        try (DataInputStream dataInputStream = new DataInputStream(new FileInputStream(path.toFile()));){
            if (dataInputStream.readInt() != 1346590540 || dataInputStream.readInt() != 1) {
                throw new IllegalStateException("Unsupported Huge Trees WAL: " + String.valueOf(path));
            }
            int n = dataInputStream.readInt();
            for (int i = 0; i < n; ++i) {
                Path path2 = Path.of(dataInputStream.readUTF(), new String[0]).toAbsolutePath().normalize();
                Entry entry = new Entry(dataInputStream.readBoolean());
                linkedHashMap.put(path2, dataInputStream.readLong());
                int n2 = dataInputStream.readInt();
                for (int j = 0; j < n2; ++j) {
                    entry.values.add(dataInputStream.readUTF());
                }
                batch.entries.put(path2, entry);
            }
        }
        return new Journal(batch.entries, linkedHashMap);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void restoreOriginalSizes(Map<Path, Long> map, Set<Path> set) throws Exception {
        for (Map.Entry<Path, Long> entry : map.entrySet()) {
            Path path = entry.getKey();
            long l = entry.getValue();
            ReentrantLock reentrantLock = HugeTreeWriteBatch.fileLock(path);
            reentrantLock.lock();
            try {
                if (l < 0L) {
                    Files.deleteIfExists(path);
                    continue;
                }
                if (Files.exists(path, new LinkOption[0])) {
                    FileChannel fileChannel = FileChannel.open(path, StandardOpenOption.WRITE);
                    try {
                        fileChannel.truncate(l);
                        fileChannel.force(true);
                        continue;
                    }
                    finally {
                        if (fileChannel != null) {
                            fileChannel.close();
                        }
                        continue;
                    }
                }
                // The journal says this file existed, but on disk it is gone. That happens when a
                // replace is interrupted between removing the old file and putting the new one in
                // place, or when something outside the game deletes it. Throwing here used to abort
                // the whole recovery before the journal was cleared, so every later write re-ran the
                // same failure forever and no Huge Trees data was saved again. Drop the path from
                // this replay instead: the Huge Trees scanner rebuilds a missing data file, and we
                // must never append onto a file that is no longer there.
                set.add(path);
                System.err.println("[PlainCraft Chunky AutoGen] Huge Trees journal expects a file that is missing, dropping it from this replay: " + String.valueOf(path));
            }
            finally {
                HugeTreeWriteBatch.releaseFileLock(path, reentrantLock);
            }
        }
    }

    private static void commitEntries(Map<Path, Entry> map) {
        ArrayList<Map.Entry<Path, Entry>> arrayList = new ArrayList<Map.Entry<Path, Entry>>(map.entrySet());
        arrayList.sort(Comparator.comparing(entry -> HugeTreeWriteBatch.isRegionMarker((Path)entry.getKey())));
        for (Map.Entry entry2 : arrayList) {
            HugeTreeWriteBatch.commitEntry((Path)entry2.getKey(), (Entry)entry2.getValue());
        }
    }

    private static void commitEntry(Path path, Entry entry) {
        ReentrantLock reentrantLock = HugeTreeWriteBatch.fileLock(path);
        reentrantLock.lock();
        try {
            Files.createDirectories(path.getParent(), new FileAttribute[0]);
            Path path2 = path.resolveSibling(String.valueOf(path.getFileName()) + ".plaincraft-" + Thread.currentThread().threadId() + ".tmp");
            Files.deleteIfExists(path2);
            long l = 0L;
            if (entry.append && Files.isRegularFile(path, new LinkOption[0])) {
                Files.copy(path, path2, StandardCopyOption.REPLACE_EXISTING);
                l = Files.size(path2);
            }
            HugeTreeWriteBatch.invokeOriginal(path2.toString(), entry.values, entry.append);
            long l2 = l + HugeTreeWriteBatch.encodedSize(entry.values);
            if (!Files.isRegularFile(path2, new LinkOption[0]) || Files.size(path2) != l2) {
                throw new IllegalStateException("Huge Trees writer produced an unexpected file size for " + String.valueOf(path));
            }
            HugeTreeWriteBatch.moveAtomically(path2, path);
        }
        catch (Exception exception) {
            throw new IllegalStateException("Failed to atomically commit Huge Trees data: " + String.valueOf(path), exception);
        }
        finally {
            HugeTreeWriteBatch.releaseFileLock(path, reentrantLock);
        }
    }

    private static long encodedSize(List<String> list) {
        long l = 0L;
        for (String string : list) {
            if (string == null || string.isEmpty()) continue;
            l += (switch (string.charAt(0)) {
                case 'b', 'l' -> 1L;
                case 's' -> 2L;
                case 'i' -> 4L;
                default -> 0L;
            });
        }
        return l;
    }

    private static Path walRoot(Batch batch) {
        Path path;
        Path path2 = batch.entries.keySet().iterator().next();
        for (path = path2.getParent(); path != null && !path.getFileName().toString().equals("world_gen"); path = path.getParent()) {
        }
        if (path == null) {
            throw new IllegalStateException("Could not locate Huge Trees world_gen root for " + String.valueOf(path2));
        }
        return path.resolve("plaincraft_wal");
    }

    private static boolean isRegionMarker(Path path) {
        return path.toString().replace('\\', '/').contains("/world_gen/regions/");
    }

    private static void moveAtomically(Path path, Path path2) throws Exception {
        try {
            Files.move(path, path2, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (AtomicMoveNotSupportedException atomicMoveNotSupportedException) {
            // Never fall back to a plain move here: on Windows the non-atomic path removes the
            // target before renaming, so a crash inside that window leaves the target missing
            // while the journal still expects it (that is the state that wedged the queue).
            // Overwrite the target in place instead -- it always stays present, so recovery can
            // still roll it back (truncate) or replay it.
            try (FileChannel fileChannel = FileChannel.open(path, StandardOpenOption.READ);
                 FileChannel fileChannel2 = FileChannel.open(path2, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);){
                fileChannel.transferTo(0L, fileChannel.size(), fileChannel2);
                fileChannel2.force(true);
            }
            Files.deleteIfExists(path);
        }
    }

    private static ReentrantLock fileLock(Path path2) {
        return FILE_LOCKS.computeIfAbsent(path2, path -> new ReentrantLock());
    }

    private static void releaseFileLock(Path path, ReentrantLock reentrantLock) {
        reentrantLock.unlock();
        if (!reentrantLock.hasQueuedThreads()) {
            FILE_LOCKS.remove(path, reentrantLock);
        }
    }

    private static void invokeOriginal(String string, List<String> list, boolean bl) {
        try {
            Method method = writeMethod;
            if (method == null) {
                Class<?> clazz = Class.forName("tannyjung.tanshugetrees_core.outside.FileManager");
                method = clazz.getDeclaredMethod("writeBIN", String.class, List.class, Boolean.TYPE);
                method.setAccessible(true);
                writeMethod = method;
            }
            method.invoke(null, string, list, bl);
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            throw new IllegalStateException("Unable to call Huge Trees binary writer", reflectiveOperationException);
        }
    }

    static {
        Thread thread = new Thread(HugeTreeWriteBatch::writerLoop, "PlainCraft Huge Trees WAL writer");
        thread.setDaemon(true);
        thread.setPriority(6);
        thread.start();
    }

    private static final class Batch {
        private final Map<Path, Entry> entries = new LinkedHashMap<Path, Entry>();

        private Batch() {
        }
    }

    private static final class Entry {
        private boolean append;
        private final List<String> values = new ArrayList<String>();

        private Entry(boolean bl) {
            this.append = bl;
        }
    }

    private static final class QueuedBatch {
        private final Batch batch;
        private final CompletableFuture<Void> completion = new CompletableFuture();

        private QueuedBatch(Batch batch) {
            this.batch = batch;
        }
    }

    private record Journal(Map<Path, Entry> entries, Map<Path, Long> originalSizes) {
    }
}

