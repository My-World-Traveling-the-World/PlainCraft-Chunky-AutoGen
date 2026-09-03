/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;
import local.plaincraftchunkyautogen.DetailedDetectionRegionCache;
import local.plaincraftchunkyautogen.DiagnosticLog;

public final class DetailedDetectionStateIndex {
    private static final int RECORD_BYTES = 13;
    private static final int MAXIMUM_REGIONS = 128;
    private static final ConcurrentHashMap<String, RegionIndex> REGIONS = new ConcurrentHashMap();
    private static final Set<String> PREWARMED_REGION_KEYS = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<String, ReentrantLock> FILE_LOCKS = new ConcurrentHashMap();
    private static final ThreadLocal<Long> CURRENT_COORDINATE = new ThreadLocal();
    private static final AtomicLong HITS = new AtomicLong();
    private static final AtomicLong MISSES = new AtomicLong();
    private static final AtomicLong LOAD_NANOS = new AtomicLong();
    private static final AtomicLong PREWARMED_REGIONS = new AtomicLong();
    private static final AtomicLong EVICTIONS = new AtomicLong();
    private static final AtomicInteger HIGH_WATER_REGIONS = new AtomicInteger();
    private static final AtomicBoolean WARMING = new AtomicBoolean();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "PlainCraft DetailedDetection prewarmer");
        thread.setDaemon(true);
        thread.setPriority(4);
        return thread;
    });
    private static volatile Object observedServer;
    private static volatile String warmedWorldRoot;
    private static volatile long nextAttemptNanos;
    private static volatile Reflection reflection;
    private static volatile Method writeMethod;

    private DetailedDetectionStateIndex() {
    }

    public static void enter(int n, int n2) {
        CURRENT_COORDINATE.set(DetailedDetectionStateIndex.coordinateKey(n, n2));
    }

    public static void exit() {
        CURRENT_COORDINATE.remove();
    }

    public static ByteBuffer read(String string) {
        Long l = CURRENT_COORDINATE.get();
        if (l == null) {
            return ByteBuffer.allocate(0);
        }
        return DetailedDetectionStateIndex.read(Path.of(string, new String[0]), l);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void write(String string2, List<String> list, boolean bl) {
        Path path = Path.of(string2, new String[0]).toAbsolutePath().normalize();
        String string3 = path.toString();
        ReentrantLock reentrantLock = FILE_LOCKS.computeIfAbsent(string3, string -> new ReentrantLock());
        reentrantLock.lock();
        try {
            FileSignature fileSignature = DetailedDetectionStateIndex.signature(path);
            DetailedDetectionStateIndex.invokeOriginalWrite(string2, list, bl);
            DetailedDetectionStateIndex.applyWrite(path, list, bl, fileSignature);
        }
        finally {
            reentrantLock.unlock();
            if (!reentrantLock.hasQueuedThreads()) {
                FILE_LOCKS.remove(string3, reentrantLock);
            }
        }
    }

    static ByteBuffer read(Path path, int n, int n2) {
        return DetailedDetectionStateIndex.read(path, DetailedDetectionStateIndex.coordinateKey(n, n2));
    }

    static void applyWrite(Path path, List<String> list, boolean bl) {
        DetailedDetectionStateIndex.applyWrite(path.toAbsolutePath().normalize(), list, bl, null);
    }

    public static void prewarmRegion(Path path, String string2, int n, int n2) {
        Path path2 = path.resolve("world_gen").resolve("detailed_detection").resolve(string2).resolve(n + "," + n2 + ".bin").toAbsolutePath().normalize();
        FileSignature fileSignature = DetailedDetectionStateIndex.signature(path2);
        REGIONS.compute(path2.toString(), (string, regionIndex) -> {
            if (regionIndex != null && regionIndex.signature.equals(fileSignature)) {
                return regionIndex;
            }
            return DetailedDetectionStateIndex.load(path2, fileSignature);
        });
        PREWARMED_REGION_KEYS.add(path2.toString());
        PREWARMED_REGIONS.set(PREWARMED_REGION_KEYS.size());
        DetailedDetectionStateIndex.trim();
        DetailedDetectionStateIndex.recordHighWater();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     * Converted monitor instructions to comments
     * Lifted jumps to return sites
     */
    public static void observeServer(Object object) {
        long l;
        if (object == null) {
            return;
        }
        if (observedServer != object) {
            Class<DetailedDetectionStateIndex> clazz = DetailedDetectionStateIndex.class;
            // MONITORENTER : local.plaincraftchunkyautogen.DetailedDetectionStateIndex.class
            if (observedServer != object) {
                observedServer = object;
                warmedWorldRoot = "";
                nextAttemptNanos = 0L;
                DetailedDetectionStateIndex.clear();
                DetailedDetectionRegionCache.clearCaches();
            }
            // MONITOREXIT : clazz
        }
        if ((l = System.nanoTime()) < nextAttemptNanos) return;
        if (WARMING.get()) {
            return;
        }
        String string = DetailedDetectionStateIndex.resolveWorldRoot();
        if (string == null) return;
        if (string.isBlank()) return;
        if (string.equals(warmedWorldRoot)) {
            return;
        }
        if (!WARMING.compareAndSet(false, true)) {
            return;
        }
        EXECUTOR.execute(() -> DetailedDetectionStateIndex.prewarm(string));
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
        long l = 0L;
        for (RegionIndex regionIndex : REGIONS.values()) {
            l += (long)regionIndex.recordCount();
        }
        return l;
    }

    public static long prewarmedRegions() {
        return PREWARMED_REGIONS.get();
    }

    public static long evictions() {
        return EVICTIONS.get();
    }

    public static long estimatedBytes() {
        return DetailedDetectionStateIndex.loadedRecords() * 64L;
    }

    public static int highWaterRegions() {
        return HIGH_WATER_REGIONS.get();
    }

    public static int cachedRegions() {
        return REGIONS.size();
    }

    private static ByteBuffer read(Path path, long l) {
        try {
            Path path2 = path.toAbsolutePath().normalize();
            String string2 = path2.toString();
            FileSignature fileSignature = DetailedDetectionStateIndex.signature(path2);
            RegionIndex regionIndex2 = REGIONS.get(string2);
            if (regionIndex2 != null && regionIndex2.signature.equals(fileSignature)) {
                HITS.incrementAndGet();
                regionIndex2.lastAccessNanos = System.nanoTime();
                return regionIndex2.buffer(l);
            }
            MISSES.incrementAndGet();
            RegionIndex regionIndex3 = REGIONS.compute(string2, (string, regionIndex) -> {
                FileSignature fileSignature = DetailedDetectionStateIndex.signature(path2);
                if (regionIndex != null && regionIndex.signature.equals(fileSignature)) {
                    return regionIndex;
                }
                return DetailedDetectionStateIndex.load(path2, fileSignature);
            });
            DetailedDetectionStateIndex.trim();
            DetailedDetectionStateIndex.recordHighWater();
            return regionIndex3.buffer(l);
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] DetailedDetection state index failed: " + String.valueOf(throwable));
            return ByteBuffer.allocate(0);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void prewarm(String string2) {
        long l = System.nanoTime();
        int n = 0;
        try {
            Path path2 = Path.of(string2, new String[0]).resolve("world_gen").resolve("detailed_detection");
            if (!Files.isDirectory(path2, new LinkOption[0])) {
                nextAttemptNanos = System.nanoTime() + 1000000000L;
                return;
            }
            ArrayList<Path> arrayList = new ArrayList<Path>();
            try (Stream<Path> stream = Files.walk(path2, new FileVisitOption[0]);){
                stream.filter(path -> Files.isRegularFile(path, new LinkOption[0]) && path.getFileName().toString().endsWith(".bin")).forEach(arrayList::add);
            }
            arrayList.sort(Comparator.comparingLong(DetailedDetectionStateIndex::modifiedMillis).reversed());
            for (Path path3 : arrayList) {
                if (n >= 128) break;
                Path path4 = path3.toAbsolutePath().normalize();
                FileSignature fileSignature = DetailedDetectionStateIndex.signature(path4);
                REGIONS.compute(path4.toString(), (string, regionIndex) -> {
                    if (regionIndex != null && regionIndex.signature.equals(fileSignature)) {
                        return regionIndex;
                    }
                    return DetailedDetectionStateIndex.load(path4, fileSignature);
                });
                PREWARMED_REGION_KEYS.add(path4.toString());
                ++n;
            }
            DetailedDetectionStateIndex.trim();
            DetailedDetectionStateIndex.recordHighWater();
            PREWARMED_REGIONS.set(PREWARMED_REGION_KEYS.size());
            warmedWorldRoot = string2;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] DetailedDetection prewarmed: regions=%d, records=%d, cached=%d, time=%.1fms.%n", n, DetailedDetectionStateIndex.loadedRecords(), REGIONS.size(), (double)(System.nanoTime() - l) / 1000000.0);
        }
        catch (Throwable throwable) {
            nextAttemptNanos = System.nanoTime() + 1000000000L;
            System.err.println("[PlainCraft Chunky AutoGen] DetailedDetection prewarm deferred: " + String.valueOf(throwable));
        }
        finally {
            WARMING.set(false);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static RegionIndex load(Path path, FileSignature fileSignature) {
        long l = System.nanoTime();
        HashMap<Long, byte[]> hashMap = new HashMap<Long, byte[]>();
        try {
            byte[] byArray = Files.isRegularFile(path, new LinkOption[0]) ? Files.readAllBytes(path) : new byte[]{};
            ByteBuffer byteBuffer = ByteBuffer.wrap(byArray).order(ByteOrder.BIG_ENDIAN);
            while (byteBuffer.remaining() >= 13) {
                int n = byteBuffer.position();
                byteBuffer.get();
                int n2 = byteBuffer.getInt();
                byteBuffer.getShort();
                int n3 = byteBuffer.getInt();
                byteBuffer.getShort();
                byte[] byArray2 = new byte[13];
                System.arraycopy(byArray, n, byArray2, 0, 13);
                hashMap.putIfAbsent(DetailedDetectionStateIndex.coordinateKey(n2, n3), byArray2);
            }
        }
        catch (Exception exception) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to load DetailedDetection region " + String.valueOf(path) + ": " + String.valueOf(exception));
        }
        finally {
            LOAD_NANOS.addAndGet(System.nanoTime() - l);
        }
        return new RegionIndex(fileSignature, hashMap);
    }

    private static void applyWrite(Path path, List<String> list, boolean bl, FileSignature fileSignature) {
        byte[] byArray = DetailedDetectionStateIndex.encode(list);
        if (byArray.length < 13) {
            REGIONS.remove(path.toString());
            return;
        }
        ByteBuffer byteBuffer = ByteBuffer.wrap(byArray).order(ByteOrder.BIG_ENDIAN);
        byteBuffer.get();
        int n = byteBuffer.getInt();
        byteBuffer.getShort();
        int n2 = byteBuffer.getInt();
        byteBuffer.getShort();
        long l = DetailedDetectionStateIndex.coordinateKey(n, n2);
        FileSignature fileSignature2 = DetailedDetectionStateIndex.signature(path);
        REGIONS.computeIfPresent(path.toString(), (string, regionIndex) -> {
            if (fileSignature != null && !regionIndex.signature.equals(fileSignature)) {
                return DetailedDetectionStateIndex.load(path, fileSignature2);
            }
            regionIndex.apply(l, byArray, bl, fileSignature2);
            return regionIndex;
        });
    }

    private static byte[] encode(List<String> list) {
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(13);
            try (DataOutputStream dataOutputStream = new DataOutputStream(byteArrayOutputStream);){
                for (String string : list) {
                    if (string == null || string.isEmpty()) continue;
                    switch (string.charAt(0)) {
                        case 'b': {
                            dataOutputStream.writeByte(Byte.parseByte(string.substring(1)));
                            break;
                        }
                        case 's': {
                            dataOutputStream.writeShort(Short.parseShort(string.substring(1)));
                            break;
                        }
                        case 'i': {
                            dataOutputStream.writeInt(Integer.parseInt(string.substring(1)));
                            break;
                        }
                        case 'l': {
                            dataOutputStream.writeBoolean(Boolean.parseBoolean(string.substring(1)));
                            break;
                        }
                    }
                }
            }
            return byteArrayOutputStream.toByteArray();
        }
        catch (Exception exception) {
            throw new IllegalStateException("Unable to encode DetailedDetection state", exception);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     * Converted monitor instructions to comments
     * Lifted jumps to return sites
     */
    private static void invokeOriginalWrite(String string, List<String> list, boolean bl) {
        try {
            Method method = writeMethod;
            if (method == null) {
                Class<DetailedDetectionStateIndex> clazz = DetailedDetectionStateIndex.class;
                // MONITORENTER : local.plaincraftchunkyautogen.DetailedDetectionStateIndex.class
                method = writeMethod;
                if (method == null) {
                    Class<?> clazz2 = Class.forName("tannyjung.tanshugetrees_core.outside.FileManager");
                    method = clazz2.getDeclaredMethod("writeBIN", String.class, List.class, Boolean.TYPE);
                    method.setAccessible(true);
                    writeMethod = method;
                }
                // MONITOREXIT : clazz
            }
            method.invoke(null, string, list, bl);
            return;
        }
        catch (InvocationTargetException invocationTargetException) {
            Throwable throwable = invocationTargetException.getCause();
            if (throwable instanceof RuntimeException) {
                RuntimeException runtimeException = (RuntimeException)throwable;
                throw runtimeException;
            }
            if (!(throwable instanceof Error)) throw new IllegalStateException("DetailedDetection binary writer failed", throwable);
            Error error = (Error)throwable;
            throw error;
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            throw new IllegalStateException("Unable to call DetailedDetection binary writer", reflectiveOperationException);
        }
    }

    private static FileSignature signature(Path path) {
        try {
            if (!Files.isRegularFile(path, new LinkOption[0])) {
                return FileSignature.EMPTY;
            }
            FileTime fileTime = Files.getLastModifiedTime(path, new LinkOption[0]);
            return new FileSignature(Files.size(path), fileTime.toMillis());
        }
        catch (Exception exception) {
            return FileSignature.EMPTY;
        }
    }

    private static long modifiedMillis(Path path) {
        try {
            return Files.getLastModifiedTime(path, new LinkOption[0]).toMillis();
        }
        catch (Exception exception) {
            return 0L;
        }
    }

    private static String resolveWorldRoot() {
        try {
            Reflection reflection = DetailedDetectionStateIndex.reflection();
            String string = reflection.worldPath();
            return string == null || string.isBlank() || "null".equals(string) ? null : string;
        }
        catch (Throwable throwable) {
            nextAttemptNanos = System.nanoTime() + 1000000000L;
            return null;
        }
    }

    private static void trim() {
        while (REGIONS.size() > 128) {
            Map.Entry<String, RegionIndex> entry = null;
            for (Map.Entry<String, RegionIndex> entry2 : REGIONS.entrySet()) {
                if (entry != null && entry2.getValue().lastAccessNanos >= entry.getValue().lastAccessNanos) continue;
                entry = entry2;
            }
            if (entry == null || !REGIONS.remove(entry.getKey(), entry.getValue())) {
                return;
            }
            EVICTIONS.incrementAndGet();
        }
    }

    private static void recordHighWater() {
        HIGH_WATER_REGIONS.accumulateAndGet(REGIONS.size(), Math::max);
    }

    private static long coordinateKey(int n, int n2) {
        return (long)n << 32 ^ (long)n2 & 0xFFFFFFFFL;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection() throws ReflectiveOperationException {
        Reflection reflection = DetailedDetectionStateIndex.reflection;
        if (reflection != null) {
            return reflection;
        }
        Class<DetailedDetectionStateIndex> clazz = DetailedDetectionStateIndex.class;
        synchronized (DetailedDetectionStateIndex.class) {
            reflection = DetailedDetectionStateIndex.reflection;
            if (reflection == null) {
                DetailedDetectionStateIndex.reflection = reflection = new Reflection();
            }
            // ** MonitorExit[var1_1] (shouldn't be in output)
            return reflection;
        }
    }

    static {
        warmedWorldRoot = "";
    }

    private record FileSignature(long size, long modifiedMillis) {
        private static final FileSignature EMPTY = new FileSignature(0L, 0L);
    }

    private static final class RegionIndex {
        private volatile FileSignature signature;
        private final ConcurrentHashMap<Long, byte[]> records;
        private volatile long lastAccessNanos = System.nanoTime();

        private RegionIndex(FileSignature fileSignature, Map<Long, byte[]> map) {
            this.signature = fileSignature;
            this.records = new ConcurrentHashMap<Long, byte[]>(map);
        }

        private ByteBuffer buffer(long l) {
            this.lastAccessNanos = System.nanoTime();
            byte[] byArray = this.records.get(l);
            return byArray == null ? ByteBuffer.allocate(0) : ByteBuffer.wrap(byArray).order(ByteOrder.BIG_ENDIAN);
        }

        private synchronized void apply(long l, byte[] byArray, boolean bl, FileSignature fileSignature) {
            if (!bl) {
                this.records.clear();
            }
            this.records.putIfAbsent(l, byArray);
            this.signature = fileSignature;
            this.lastAccessNanos = System.nanoTime();
        }

        private int recordCount() {
            return this.records.size();
        }
    }

    private static final class Reflection {
        private final Field worldPath;

        private Reflection() throws ReflectiveOperationException {
            Class<?> clazz = Class.forName("tannyjung.tanshugetrees_core.Core");
            this.worldPath = clazz.getDeclaredField("path_world_mod");
            this.worldPath.setAccessible(true);
        }

        private String worldPath() throws IllegalAccessException {
            return String.valueOf(this.worldPath.get(null));
        }
    }
}

