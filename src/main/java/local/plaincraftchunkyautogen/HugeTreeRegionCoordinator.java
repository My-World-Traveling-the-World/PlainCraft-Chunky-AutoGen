/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import java.util.concurrent.locks.ReentrantLock;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.DeterministicRegionScanPlanner;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.HugeTreeBiomeIndex;
import local.plaincraftchunkyautogen.HugeTreeCacheLifecycle;
import local.plaincraftchunkyautogen.HugeTreeCachePrewarmer;
import local.plaincraftchunkyautogen.HugeTreeConfigValueCache;
import local.plaincraftchunkyautogen.HugeTreeRegionPrewarmer;
import local.plaincraftchunkyautogen.HugeTreeRegionTuner;
import local.plaincraftchunkyautogen.HugeTreeSpatialIndex;
import local.plaincraftchunkyautogen.HugeTreeThreadContext;
import local.plaincraftchunkyautogen.HugeTreeWriteBatch;
import local.plaincraftchunkyautogen.RegionStateBarrier;
import local.plaincraftchunkyautogen.SystemPressureMonitor;

public final class HugeTreeRegionCoordinator {
    private static final int MAX_CHUNKS_PER_BATCH = 16;
    private static final int CORRECTNESS_SCAN_SLICE_CANDIDATES = 64;
    private static final long CORRECTNESS_SCAN_SLICE_NANOS = 12000000L;
    private static final ConcurrentHashMap<String, RegionState> REGIONS = new ConcurrentHashMap();
    private static final AtomicInteger ACTIVE_SCANS = new AtomicInteger();
    private static final AtomicBoolean CLEAR_TREE_PLACER_CACHE = new AtomicBoolean();
    private static final AtomicLong COMPLETED_BATCHES = new AtomicLong();
    private static final AtomicLong COMPLETED_CHUNKS = new AtomicLong();
    private static final AtomicLong COMPLETED_TREES = new AtomicLong();
    private static final AtomicLong BARRIER_OWNERS = new AtomicLong();
    private static final AtomicLong BARRIER_WAITS = new AtomicLong();
    private static final AtomicLong BARRIER_FAST_PATHS = new AtomicLong();
    private static final AtomicLong BARRIER_FLUSHES = new AtomicLong();
    private static final AtomicLong BARRIER_FAILURES = new AtomicLong();
    private static final AtomicLong CORRECTNESS_SCAN_SLICES = new AtomicLong();
    private static final AtomicLong CORRECTNESS_SCAN_YIELD_NANOS = new AtomicLong();
    private static volatile long lastBatchLogNanos;
    private static volatile long lastGatewayForegroundLogNanos;
    private static volatile Reflection reflection;
    private static volatile GatewayForegroundProbe gatewayForegroundProbe;

    private HugeTreeRegionCoordinator() {
    }

    public static boolean scan(Object object, String string, Object object2) {
        try {
            String string2;
            int n;
            Reflection reflection = HugeTreeRegionCoordinator.reflection();
            reflection.globalLockTest.invoke(null, new Object[0]);
            Map map = (Map)reflection.getConfig.invoke(null, "world_gen");
            reflection.logConfig.invoke(null, map);
            HugeTreeBiomeIndex.observeConfig(map);
            HugeTreeConfigValueCache.observe(map);
            HugeTreeCachePrewarmer.observe(map);
            if (map.isEmpty()) {
                return true;
            }
            int n2 = reflection.chunkX.getInt(object2);
            if (HugeTreeRegionCoordinator.gatewayForegroundPausesScan(string, n2, n = reflection.chunkZ.getInt(object2))) {
                HugeTreeRegionCoordinator.logGatewayForegroundDeferral(string, n2, n);
            }
            if (HugeTreeCacheLifecycle.observe(string2 = reflection.worldPath(), map) && ACTIVE_SCANS.get() == 0) {
                REGIONS.clear();
            }
            HugeTreeRegionPrewarmer.observe(string2, string, n2, n);
            LinkedHashMap linkedHashMap = new LinkedHashMap();
            int[] nArray = new int[]{4, -4};
            for (int n3 : nArray) {
                for (int n4 : nArray) {
                    int n5 = n2 + n3;
                    int n6 = n + n4;
                    RegionState regionState = HugeTreeRegionCoordinator.regionState(string2, string, n5, n6);
                    linkedHashMap.putIfAbsent(regionState, reflection.chunkConstructor.newInstance(n5, n6));
                }
            }
            Object object3 = linkedHashMap.entrySet().iterator();
            while (object3.hasNext()) {
                Map.Entry entry = (Map.Entry)object3.next();
                HugeTreeRegionCoordinator.scanIncrementalRegion(reflection, (RegionState)entry.getKey(), object, entry.getValue(), map);
            }
            return true;
        }
        catch (Throwable throwable) {
            Throwable throwable2 = throwable instanceof InvocationTargetException && throwable.getCause() != null ? throwable.getCause() : throwable;
            System.err.println("[PlainCraft Chunky AutoGen] Huge Trees lazy scan fell back to the original region scan: " + String.valueOf(throwable2));
            return false;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void scanCompleteRegion(Reflection reflection, RegionState regionState, Object object, Object object2, Map<String, Map<String, String>> map) throws Exception {
        HugeTreeRegionPrewarmer.recordUse(regionState.worldRoot.toString(), regionState.dimension, regionState.regionX, regionState.regionZ);
        RegionStateBarrier.Ticket ticket = regionState.barrier.acquire();
        if (!ticket.owner()) {
            if (ticket.completion().isDone()) {
                BARRIER_FAST_PATHS.incrementAndGet();
            } else {
                BARRIER_WAITS.incrementAndGet();
            }
            ticket.await();
            return;
        }
        BARRIER_OWNERS.incrementAndGet();
        try {
            regionState.lock.lockInterruptibly();
        }
        catch (InterruptedException interruptedException) {
            regionState.barrier.failed(interruptedException);
            BARRIER_FAILURES.incrementAndGet();
            throw interruptedException;
        }
        try {
            if (Files.isRegularFile(regionState.fullRegionMarker(), new LinkOption[0])) {
                regionState.barrier.existingMarker();
                BARRIER_FLUSHES.incrementAndGet();
                return;
            }
            HugeTreeRegionTuner.acquire();
            ACTIVE_SCANS.incrementAndGet();
            HugeTreeThreadContext.reset();
            HugeTreeSpatialIndex.begin();
            HugeTreeWriteBatch.begin();
            boolean bl = false;
            try {
                HugeTreeRegionCoordinator.runPreparedRegion(reflection, regionState, object, map);
                int n = Math.max(0, HugeTreeThreadContext.getInt(0));
                regionState.barrier.ready();
                HugeTreeWriteBatch.commit();
                HugeTreeSpatialIndex.commit();
                regionState.setTreeCount(n);
                bl = true;
                regionState.barrier.flushed();
                BARRIER_FLUSHES.incrementAndGet();
                HugeTreeRegionCoordinator.recordBatch(1024, n);
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees correctness scan completed: %s %d,%d, scheduled=%d.%n", regionState.dimension, regionState.regionX, regionState.regionZ, n);
            }
            finally {
                if (!bl) {
                    HugeTreeWriteBatch.abort();
                    HugeTreeSpatialIndex.abort();
                }
                HugeTreeThreadContext.remove();
                if (ACTIVE_SCANS.decrementAndGet() == 0) {
                    HugeTreeRegionCoordinator.clearTreePlacerCache(reflection);
                }
                HugeTreeRegionTuner.release();
            }
        }
        catch (Throwable throwable) {
            regionState.barrier.failed(throwable);
            BARRIER_FAILURES.incrementAndGet();
            if (throwable instanceof Exception) {
                Exception exception = (Exception)throwable;
                throw exception;
            }
            if (throwable instanceof Error) {
                Error error = (Error)throwable;
                throw error;
            }
            throw new RuntimeException(throwable);
        }
        finally {
            regionState.lock.unlock();
        }
    }

    private static void scanIncrementalRegion(Reflection reflection, RegionState regionState, Object object, Object object2, Map<String, Map<String, String>> map) throws Exception {
        int n;
        int n2 = reflection.chunkX.getInt(object2);
        if (regionState.request(object, n2, n = reflection.chunkZ.getInt(object2)) == null) {
            return;
        }
        HugeTreeRegionCoordinator.drainRegion(reflection, regionState, map);
    }

    private static void runPreparedRegion(Reflection reflection, RegionState regionState, Object object, Map<String, Map<String, String>> map) throws Exception {
        reflection.resetScanDiagnostics.invoke(null, new Object[0]);
        HugeTreeWriteBatch.write(regionState.fullRegionMarker().toString(), Collections.emptyList(), false);
        long l = reflection.worldSeed(object);
        int n = reflection.regionScanPercent.getInt(null);
        int n2 = Math.max(0, reflection.maxTreeLocationsPerRegion.getInt(null));
        boolean[] blArray = DeterministicRegionScanPlanner.prepare(l, regionState.regionX, regionState.regionZ, n, reflection::sampleSeed);
        int n3 = 0;
        int n4 = 0;
        int n5 = 0;
        long l2 = 0L;
        long l3 = System.nanoTime();
        for (int i = 0; i < blArray.length; ++i) {
            if (!blArray[i]) continue;
            if (n2 > 0 && HugeTreeThreadContext.getInt(0) >= n2) {
                HugeTreeThreadContext.limitedByRegionCap(true);
                break;
            }
            int n6 = DeterministicRegionScanPlanner.chunkX(regionState.regionX, i);
            int n7 = DeterministicRegionScanPlanner.chunkZ(regionState.regionZ, i);
            Object obj = reflection.chunkConstructor.newInstance(n6, n7);
            reflection.getData.invoke(null, object, regionState.dimension, obj, map);
            ++n3;
            long l4 = System.nanoTime();
            if (!AdaptiveChunkController.postTaskStabilizationActive() || ++n4 < 64 && l4 - l3 < 12000000L) continue;
            long l5 = HugeTreeRegionCoordinator.postTaskScanYieldNanos();
            LockSupport.parkNanos(l5);
            l2 += l5;
            ++n5;
            n4 = 0;
            l3 = System.nanoTime();
        }
        CORRECTNESS_SCAN_SLICES.addAndGet(n5);
        CORRECTNESS_SCAN_YIELD_NANOS.addAndGet(l2);
        HugeTreeRegionCoordinator.flushPlacementCaches(reflection, regionState.worldRoot, regionState.dimension);
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees deterministic filter: %s %d,%d, selected=%d, committed=%d, slices=%d, yielded=%.1fms, numericCache=%d/%d.%n", regionState.dimension, regionState.regionX, regionState.regionZ, HugeTreeRegionCoordinator.countSelected(blArray), n3, n5, (double)l2 / 1000000.0, HugeTreeConfigValueCache.doubleCount(), HugeTreeConfigValueCache.integerCount());
    }

    private static long postTaskScanYieldNanos() {
        double d = SystemPressureMonitor.cpuLoad();
        if (d >= 0.9) {
            return 6000000L;
        }
        if (d >= 0.8) {
            return 4000000L;
        }
        return 2000000L;
    }

    private static int countSelected(boolean[] blArray) {
        int n = 0;
        for (boolean bl : blArray) {
            if (!bl) continue;
            ++n;
        }
        return n;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    private static boolean gatewayForegroundPausesScan(String string, int n, int n2) {
        GatewayForegroundProbe gatewayForegroundProbe = HugeTreeRegionCoordinator.gatewayForegroundProbe;
        if (gatewayForegroundProbe != null) return gatewayForegroundProbe.pausesScan(string, n, n2);
        Class<HugeTreeRegionCoordinator> clazz = HugeTreeRegionCoordinator.class;
        synchronized (HugeTreeRegionCoordinator.class) {
            gatewayForegroundProbe = HugeTreeRegionCoordinator.gatewayForegroundProbe;
            if (gatewayForegroundProbe != null) return gatewayForegroundProbe.pausesScan(string, n, n2);
            HugeTreeRegionCoordinator.gatewayForegroundProbe = gatewayForegroundProbe = GatewayForegroundProbe.resolve();
            // ** MonitorExit[var4_4] (shouldn't be in output)
            return gatewayForegroundProbe.pausesScan(string, n, n2);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void logGatewayForegroundDeferral(String string, int n, int n2) {
        long l = System.nanoTime();
        if (l - lastGatewayForegroundLogNanos < 5000000000L) {
            return;
        }
        Class<HugeTreeRegionCoordinator> clazz = HugeTreeRegionCoordinator.class;
        synchronized (HugeTreeRegionCoordinator.class) {
            if (l - lastGatewayForegroundLogNanos < 5000000000L) {
                // ** MonitorExit[var5_4] (shouldn't be in output)
                return;
            }
            lastGatewayForegroundLogNanos = l;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees gateway foreground uses incremental target scan: %s %d,%d; full-region scan remains deferred.%n", string, n, n2);
            // ** MonitorExit[var5_4] (shouldn't be in output)
            return;
        }
    }

    public static void deferTreePlacerCacheClear() {
        CLEAR_TREE_PLACER_CACHE.set(true);
    }

    private static RegionState regionState(String string, String string2, int n, int n2) {
        int n3 = n >> 5;
        int n4 = n2 >> 5;
        return HugeTreeRegionCoordinator.regionStateForRegion(Path.of(string, new String[0]), string2, n3, n4);
    }

    private static RegionState regionStateForRegion(Path path, String string, int n, int n2) {
        String string3 = String.valueOf(path) + "|" + string + "|" + n + "," + n2;
        return REGIONS.computeIfAbsent(string3, string2 -> new RegionState(path, string, n, n2));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void drainRegion(Reflection reflection, RegionState regionState, Map<String, Map<String, String>> map) throws Exception {
        int n = regionState.pendingCount();
        if (n < 8) {
            long l;
            double d = SystemPressureMonitor.hugeTreeDiskLatencyMillis();
            long l2 = d >= 30.0 ? 1000000L : (d >= 15.0 ? 3000000L : 8000000L);
            long l3 = System.nanoTime() + l2;
            while (regionState.pendingCount() < 8 && (l = l3 - System.nanoTime()) > 0L) {
                LockSupport.parkNanos(Math.min(l, 1000000L));
            }
        }
        regionState.lock.lockInterruptibly();
        try {
            List<Request> list = regionState.takeBatch();
            if (list.isEmpty()) {
                return;
            }
            Path path = regionState.fullRegionMarker();
            if (Files.isRegularFile(path, new LinkOption[0])) {
                regionState.complete(list, null, false, false);
                return;
            }
            HugeTreeRegionTuner.acquire();
            ACTIVE_SCANS.incrementAndGet();
            HugeTreeThreadContext.reset();
            HugeTreeSpatialIndex.begin();
            HugeTreeWriteBatch.begin();
            boolean bl = false;
            try {
                reflection.resetScanDiagnostics.invoke(null, new Object[0]);
                int n2 = regionState.treeCount();
                HugeTreeThreadContext.setInt(0, n2);
                for (Request request : list) {
                    if (regionState.isScanned(request.chunkX, request.chunkZ)) continue;
                    Object obj = reflection.chunkConstructor.newInstance(request.chunkX, request.chunkZ);
                    reflection.getData.invoke(null, request.levelAccessor, regionState.dimension, obj, map);
                }
                HugeTreeRegionCoordinator.flushPlacementCaches(reflection, regionState.worldRoot, regionState.dimension);
                boolean bl2 = regionState.shouldFlushIndex(list.size());
                if (bl2) {
                    HugeTreeWriteBatch.write(regionState.scanIndex().toString(), regionState.bitmapValues(list), false);
                }
                int n3 = Math.max(n2, HugeTreeThreadContext.getInt(0));
                HugeTreeWriteBatch.commit();
                HugeTreeSpatialIndex.commit();
                regionState.setTreeCount(n3);
                regionState.complete(list, null, true, bl2);
                bl = true;
                HugeTreeRegionCoordinator.recordBatch(list.size(), Math.max(0, n3 - n2));
            }
            finally {
                if (!bl) {
                    HugeTreeWriteBatch.abort();
                    HugeTreeSpatialIndex.abort();
                    regionState.complete(list, new IllegalStateException("Huge Trees lazy batch failed"), false, false);
                }
                HugeTreeThreadContext.remove();
                if (ACTIVE_SCANS.decrementAndGet() == 0) {
                    HugeTreeRegionCoordinator.clearTreePlacerCache(reflection);
                }
                HugeTreeRegionTuner.release();
            }
        }
        finally {
            regionState.lock.unlock();
        }
    }

    public static void flushScanIndexes() {
        for (RegionState regionState : REGIONS.values()) {
            regionState.flushIndex();
        }
    }

    public static void preloadRegion(Path path, String string, int n, int n2) {
        HugeTreeRegionCoordinator.regionStateForRegion(path, string, n, n2).preload();
    }

    public static void resetBarrierTelemetry() {
        BARRIER_OWNERS.set(0L);
        BARRIER_WAITS.set(0L);
        BARRIER_FAST_PATHS.set(0L);
        BARRIER_FLUSHES.set(0L);
        BARRIER_FAILURES.set(0L);
        CORRECTNESS_SCAN_SLICES.set(0L);
        CORRECTNESS_SCAN_YIELD_NANOS.set(0L);
        HugeTreeRegionPrewarmer.resetTelemetry();
        DeterministicRegionScanPlanner.resetTelemetry();
    }

    public static void logBarrierTelemetry() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees region pipeline: owners=%d, waits=%d, fastPaths=%d, flushed=%d, failures=%d, scanSlices=%d/%.1fms yield, prewarm=%d scheduled/%d unique completed/%.1fms, deterministic=%d plans/%d candidates/%d selected/%.1fms.%n", BARRIER_OWNERS.get(), BARRIER_WAITS.get(), BARRIER_FAST_PATHS.get(), BARRIER_FLUSHES.get(), BARRIER_FAILURES.get(), CORRECTNESS_SCAN_SLICES.get(), (double)CORRECTNESS_SCAN_YIELD_NANOS.get() / 1000000.0, HugeTreeRegionPrewarmer.scheduled(), HugeTreeRegionPrewarmer.uniqueCompletedRegions(), (double)HugeTreeRegionPrewarmer.prewarmNanos() / 1000000.0, DeterministicRegionScanPlanner.plans(), DeterministicRegionScanPlanner.candidates(), DeterministicRegionScanPlanner.selected(), (double)DeterministicRegionScanPlanner.planNanos() / 1000000.0);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void recordBatch(int n, int n2) {
        long l = COMPLETED_BATCHES.incrementAndGet();
        long l2 = COMPLETED_CHUNKS.addAndGet(n);
        long l3 = COMPLETED_TREES.addAndGet(n2);
        long l4 = System.nanoTime();
        if (l4 - lastBatchLogNanos < 5000000000L) {
            return;
        }
        Class<HugeTreeRegionCoordinator> clazz = HugeTreeRegionCoordinator.class;
        synchronized (HugeTreeRegionCoordinator.class) {
            if (l4 - lastBatchLogNanos < 5000000000L) {
                // ** MonitorExit[var10_6] (shouldn't be in output)
                return;
            }
            lastBatchLogNanos = l4;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees lazy totals: batches=%d, chunks=%d, trees=%d, averageBatch=%.2f.%n", l, l2, l3, l == 0L ? 0.0 : (double)l2 / (double)l);
            // ** MonitorExit[var10_6] (shouldn't be in output)
            return;
        }
    }

    private static void flushPlacementCaches(Reflection reflection, Path path, String string) throws Exception {
        for (Map.Entry<Object, Map<Object, String>> entry : HugeTreeThreadContext.treeLocations().entrySet()) {
            int n = reflection.chunkX.getInt(entry.getKey());
            int n2 = reflection.chunkZ.getInt(entry.getKey());
            ArrayList<String> arrayList = new ArrayList<String>(entry.getValue().size() * 3);
            for (Map.Entry<Object, String> entry2 : entry.getValue().entrySet()) {
                arrayList.add("s" + entry2.getValue());
                arrayList.add("i" + String.valueOf(reflection.blockX.invoke(entry2.getKey(), new Object[0])));
                arrayList.add("i" + String.valueOf(reflection.blockZ.invoke(entry2.getKey(), new Object[0])));
            }
            Path path2 = path.resolve("world_gen").resolve("tree_locations").resolve(string).resolve((n >> 5) + "," + (n2 >> 5) + ".bin");
            HugeTreeWriteBatch.write(path2.toString(), arrayList, true);
        }
        for (Map.Entry<Object, Object> entry : HugeTreeThreadContext.places().entrySet()) {
            Path path3 = path.resolve("world_gen").resolve("place").resolve(string).resolve((String)entry.getKey() + ".bin");
            HugeTreeWriteBatch.write(path3.toString(), (List)entry.getValue(), true);
        }
        HugeTreeThreadContext.treeLocations().clear();
        HugeTreeThreadContext.places().clear();
        HugeTreeThreadContext.otherRegions().clear();
        HugeTreeThreadContext.biomes().clear();
        HugeTreeRegionCoordinator.deferTreePlacerCacheClear();
    }

    private static void clearTreePlacerCache(Reflection reflection) {
        if (!CLEAR_TREE_PLACER_CACHE.compareAndSet(true, false)) {
            return;
        }
        try {
            reflection.clearTreePlacerData.invoke(null, new Object[0]);
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            System.err.println("[PlainCraft Chunky AutoGen] Could not invalidate Huge Trees placement cache: " + String.valueOf(reflectiveOperationException));
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection() throws ReflectiveOperationException {
        Reflection reflection = HugeTreeRegionCoordinator.reflection;
        if (reflection != null) {
            return reflection;
        }
        Class<HugeTreeRegionCoordinator> clazz = HugeTreeRegionCoordinator.class;
        synchronized (HugeTreeRegionCoordinator.class) {
            reflection = HugeTreeRegionCoordinator.reflection;
            if (reflection == null) {
                HugeTreeRegionCoordinator.reflection = reflection = new Reflection();
            }
            // ** MonitorExit[var1_1] (shouldn't be in output)
            return reflection;
        }
    }

    private static long chunkKey(int n, int n2) {
        return (long)n << 32 ^ (long)n2 & 0xFFFFFFFFL;
    }

    private static Method findMethod(Class<?> clazz, String string, int n) throws NoSuchMethodException {
        for (Method method : clazz.getDeclaredMethods()) {
            if (!method.getName().equals(string) || method.getParameterCount() != n) continue;
            method.setAccessible(true);
            return method;
        }
        throw new NoSuchMethodException(clazz.getName() + "." + string);
    }

    private static final class Reflection {
        private final Constructor<?> chunkConstructor;
        private final Field chunkX;
        private final Field chunkZ;
        private final Method blockX;
        private final Method blockZ;
        private final Method getConfig;
        private final Method logConfig;
        private final Method run;
        private final Method getData;
        private final Method resetScanDiagnostics;
        private final Method globalLockTest;
        private final Method clearTreePlacerData;
        private final Field worldPath;
        private final Method randomCreate;
        private final Method randomNextDouble;
        private final Method levelServer;
        private final Method serverSession;
        private final Method sessionSeed;
        private final Field regionScanPercent;
        private final Field maxTreeLocationsPerRegion;

        private Reflection() throws ReflectiveOperationException {
            Class<?> clazz = Class.forName("tannyjung.tanshugetrees_handcode.systems.world_gen.TreeLocation");
            Class<?> clazz2 = Class.forName("net.minecraft.class_1923");
            Class<?> clazz3 = Class.forName("net.minecraft.class_2338");
            Class<?> clazz4 = Class.forName("tannyjung.tanshugetrees_core.outside.ConfigDynamic");
            Class<?> clazz5 = Class.forName("tannyjung.tanshugetrees_core.Core$GlobalLocking");
            Class<?> clazz6 = Class.forName("tannyjung.tanshugetrees_core.Core");
            Class<?> clazz7 = Class.forName("tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer$Data");
            Class<?> clazz8 = Class.forName("net.minecraft.class_5819");
            Class<?> clazz9 = Class.forName("net.minecraft.class_1936");
            Class<?> clazz10 = Class.forName("tannyjung.tanshugetrees_handcode.Handcode$Config");
            this.chunkConstructor = clazz2.getDeclaredConstructor(Integer.TYPE, Integer.TYPE);
            this.chunkConstructor.setAccessible(true);
            this.chunkX = clazz2.getDeclaredField("field_9181");
            this.chunkZ = clazz2.getDeclaredField("field_9180");
            this.chunkX.setAccessible(true);
            this.chunkZ.setAccessible(true);
            this.blockX = clazz3.getMethod("method_10263", new Class[0]);
            this.blockZ = clazz3.getMethod("method_10260", new Class[0]);
            this.blockX.setAccessible(true);
            this.blockZ.setAccessible(true);
            this.getConfig = clazz4.getDeclaredMethod("getData", String.class);
            this.getConfig.setAccessible(true);
            this.logConfig = HugeTreeRegionCoordinator.findMethod(clazz, "logWorldGenConfig", 1);
            this.run = HugeTreeRegionCoordinator.findMethod(clazz, "run", 4);
            this.getData = HugeTreeRegionCoordinator.findMethod(clazz, "getData", 4);
            this.resetScanDiagnostics = HugeTreeRegionCoordinator.findMethod(clazz, "resetScanDiagnostics", 0);
            this.globalLockTest = clazz5.getDeclaredMethod("test", new Class[0]);
            this.globalLockTest.setAccessible(true);
            this.clearTreePlacerData = clazz7.getDeclaredMethod("clear", new Class[0]);
            this.clearTreePlacerData.setAccessible(true);
            this.worldPath = clazz6.getDeclaredField("path_world_mod");
            this.worldPath.setAccessible(true);
            this.randomCreate = clazz8.getDeclaredMethod("method_43049", Long.TYPE);
            this.randomCreate.setAccessible(true);
            this.randomNextDouble = clazz8.getMethod("method_43058", new Class[0]);
            this.randomNextDouble.setAccessible(true);
            this.levelServer = HugeTreeRegionCoordinator.findMethod(clazz9, "method_8503", 0);
            this.serverSession = HugeTreeRegionCoordinator.findMethod(this.levelServer.getReturnType(), "method_30002", 0);
            this.sessionSeed = HugeTreeRegionCoordinator.findMethod(this.serverSession.getReturnType(), "method_8412", 0);
            this.regionScanPercent = clazz10.getDeclaredField("region_scan_percent");
            this.regionScanPercent.setAccessible(true);
            this.maxTreeLocationsPerRegion = clazz10.getDeclaredField("max_tree_locations_per_region");
            this.maxTreeLocationsPerRegion.setAccessible(true);
        }

        private String worldPath() throws IllegalAccessException {
            return String.valueOf(this.worldPath.get(null));
        }

        private long worldSeed(Object object) throws ReflectiveOperationException {
            Object object2 = this.levelServer.invoke(object, new Object[0]);
            Object object3 = this.serverSession.invoke(object2, new Object[0]);
            return ((Number)this.sessionSeed.invoke(object3, new Object[0])).longValue();
        }

        private double sampleSeed(long l) {
            try {
                Object object = this.randomCreate.invoke(null, l);
                return ((Number)this.randomNextDouble.invoke(object, new Object[0])).doubleValue();
            }
            catch (ReflectiveOperationException reflectiveOperationException) {
                throw new IllegalStateException(reflectiveOperationException);
            }
        }
    }

    private static final class RegionState {
        private final Path worldRoot;
        private final String dimension;
        private final int regionX;
        private final int regionZ;
        private final ReentrantLock lock = new ReentrantLock();
        private final RegionStateBarrier barrier = new RegionStateBarrier();
        private final ConcurrentHashMap<Long, Request> pending = new ConcurrentHashMap();
        private final Set<Long> scanned = ConcurrentHashMap.newKeySet();
        private final byte[] scanBitmap = new byte[128];
        private volatile boolean scanIndexLoaded;
        private volatile int treeCount = -1;
        private int dirtyScans;

        private RegionState(Path path, String string, int n, int n2) {
            this.worldRoot = path;
            this.dimension = string;
            this.regionX = n;
            this.regionZ = n2;
        }

        private void preload() {
            this.loadScanIndex();
            this.treeCount();
            if (Files.isRegularFile(this.fullRegionMarker(), new LinkOption[0])) {
                this.barrier.existingMarker();
            }
        }

        private Request request(Object object, int n, int n2) {
            this.loadScanIndex();
            long l2 = HugeTreeRegionCoordinator.chunkKey(n, n2);
            if (this.scanned.contains(l2) || Files.isRegularFile(this.fullRegionMarker(), new LinkOption[0])) {
                return null;
            }
            return this.pending.computeIfAbsent(l2, l -> new Request(object, n, n2));
        }

        private List<Request> takeBatch() {
            if (this.pending.isEmpty()) {
                return Collections.emptyList();
            }
            ArrayList<Request> arrayList = new ArrayList<Request>(16);
            for (Request request : this.pending.values()) {
                if (request.completion.isDone()) continue;
                arrayList.add(request);
                if (arrayList.size() < 16) continue;
                break;
            }
            return arrayList;
        }

        private int pendingCount() {
            return this.pending.size();
        }

        private void complete(List<Request> list, Throwable throwable, boolean bl, boolean bl2) {
            for (Request request : list) {
                long l = HugeTreeRegionCoordinator.chunkKey(request.chunkX, request.chunkZ);
                if (bl) {
                    this.scanned.add(l);
                    RegionState.markBitmap(this.scanBitmap, request.chunkX, request.chunkZ);
                    ++this.dirtyScans;
                }
                this.pending.remove(l, request);
                if (throwable == null) {
                    request.completion.complete(null);
                    continue;
                }
                request.completion.completeExceptionally(throwable);
            }
            if (bl2) {
                this.dirtyScans = 0;
            }
        }

        private boolean isScanned(int n, int n2) {
            return this.scanned.contains(HugeTreeRegionCoordinator.chunkKey(n, n2));
        }

        private synchronized void loadScanIndex() {
            if (this.scanIndexLoaded) {
                return;
            }
            Path path = this.scanIndex();
            if (Files.isRegularFile(path, new LinkOption[0])) {
                try {
                    byte[] byArray = Files.readAllBytes(path);
                    if (byArray.length == this.scanBitmap.length) {
                        System.arraycopy(byArray, 0, this.scanBitmap, 0, this.scanBitmap.length);
                        for (int i = 0; i < 32; ++i) {
                            for (int j = 0; j < 32; ++j) {
                                int n = this.regionX * 32 + j;
                                int n2 = this.regionZ * 32 + i;
                                if (!RegionState.bitmapContains(this.scanBitmap, n, n2)) continue;
                                this.scanned.add(HugeTreeRegionCoordinator.chunkKey(n, n2));
                            }
                        }
                    } else {
                        ByteBuffer byteBuffer = ByteBuffer.wrap(byArray).order(ByteOrder.BIG_ENDIAN);
                        while (byteBuffer.remaining() >= 8) {
                            int n = byteBuffer.getInt();
                            int n3 = byteBuffer.getInt();
                            this.scanned.add(HugeTreeRegionCoordinator.chunkKey(n, n3));
                            RegionState.markBitmap(this.scanBitmap, n, n3);
                        }
                        this.dirtyScans = 64;
                    }
                }
                catch (Exception exception) {
                    System.err.println("[PlainCraft Chunky AutoGen] Failed to read Huge Trees chunk scan index " + String.valueOf(path) + ": " + String.valueOf(exception));
                }
            }
            this.scanIndexLoaded = true;
        }

        private boolean shouldFlushIndex(int n) {
            int n2 = AdaptiveChunkController.hasActiveTasks() ? 64 : 8;
            return this.dirtyScans + n >= n2;
        }

        private List<String> bitmapValues(List<Request> list) {
            byte[] byArray = (byte[])this.scanBitmap.clone();
            for (Request request : list) {
                RegionState.markBitmap(byArray, request.chunkX, request.chunkZ);
            }
            return RegionState.bitmapValues(byArray);
        }

        private void flushIndex() {
            this.lock.lock();
            try {
                if (this.dirtyScans == 0) {
                    return;
                }
                HugeTreeWriteBatch.begin();
                try {
                    HugeTreeWriteBatch.write(this.scanIndex().toString(), RegionState.bitmapValues(this.scanBitmap), false);
                    HugeTreeWriteBatch.commit();
                    this.dirtyScans = 0;
                }
                catch (Throwable throwable) {
                    HugeTreeWriteBatch.abort();
                    throw throwable;
                }
            }
            finally {
                this.lock.unlock();
            }
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        private int treeCount() {
            int n = this.treeCount;
            if (n >= 0) {
                return n;
            }
            RegionState regionState = this;
            synchronized (regionState) {
                if (this.treeCount < 0) {
                    Path path = this.worldRoot.resolve("world_gen").resolve("tree_locations").resolve(this.dimension).resolve(this.regionX + "," + this.regionZ + ".bin");
                    try {
                        this.treeCount = Files.isRegularFile(path, new LinkOption[0]) ? (int)(Files.size(path) / 10L) : 0;
                    }
                    catch (Exception exception) {
                        this.treeCount = 0;
                    }
                }
                return this.treeCount;
            }
        }

        private void setTreeCount(int n) {
            this.treeCount = Math.max(0, n);
        }

        private Path fullRegionMarker() {
            return this.worldRoot.resolve("world_gen").resolve("regions").resolve(this.dimension).resolve(this.regionX + "," + this.regionZ + ".bin");
        }

        private Path scanIndex() {
            return this.worldRoot.resolve("world_gen").resolve("chunk_scans").resolve(this.dimension).resolve(this.regionX + "," + this.regionZ + ".bin");
        }

        private static List<String> bitmapValues(byte[] byArray) {
            ArrayList<String> arrayList = new ArrayList<String>(byArray.length);
            for (byte by : byArray) {
                arrayList.add("b" + by);
            }
            return arrayList;
        }

        private static boolean bitmapContains(byte[] byArray, int n, int n2) {
            int n3 = n & 0x1F | (n2 & 0x1F) << 5;
            return (byArray[n3 >>> 3] & 1 << (n3 & 7)) != 0;
        }

        private static void markBitmap(byte[] byArray, int n, int n2) {
            int n3 = n & 0x1F | (n2 & 0x1F) << 5;
            byArray[n3 >>> 3] = (byte)(byArray[n3 >>> 3] | 1 << (n3 & 7));
        }
    }

    private static final class Request {
        private final Object levelAccessor;
        private final int chunkX;
        private final int chunkZ;
        private final CompletableFuture<Void> completion = new CompletableFuture();

        private Request(Object object, int n, int n2) {
            this.levelAccessor = object;
            this.chunkX = n;
            this.chunkZ = n2;
        }
    }

    private static final class GatewayForegroundProbe {
        private static final GatewayForegroundProbe UNAVAILABLE = new GatewayForegroundProbe(null);
        private final Method method;

        private GatewayForegroundProbe(Method method) {
            this.method = method;
        }

        private static GatewayForegroundProbe resolve() {
            try {
                Class<?> clazz = Class.forName("local.plaincraft.immersivegatewaysstability.GatewayPrewarmManager", false, HugeTreeRegionCoordinator.class.getClassLoader());
                return new GatewayForegroundProbe(clazz.getMethod("shouldPauseHugeTreeScan", String.class, Integer.TYPE, Integer.TYPE));
            }
            catch (ClassNotFoundException | LinkageError | NoSuchMethodException | RuntimeException throwable) {
                return UNAVAILABLE;
            }
        }

        private boolean pausesScan(String string, int n, int n2) {
            if (this.method == null) {
                return false;
            }
            try {
                return Boolean.TRUE.equals(this.method.invoke(null, string, n, n2));
            }
            catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
                return false;
            }
        }
    }
}

