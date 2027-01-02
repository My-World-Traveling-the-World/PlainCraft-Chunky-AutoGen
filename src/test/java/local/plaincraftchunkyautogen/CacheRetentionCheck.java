package local.plaincraftchunkyautogen;

import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import local.plaincraftchunkyautogen.TreeShapeBlueprintCache.IndexCache;
import local.plaincraftchunkyautogen.TreeShapeBlueprintCache.TransformKey;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Exercises the production indexes without creating a world or invoking a generator. */
public final class CacheRetentionCheck {
    public static void main(String[] args) {
        checkTransforms();
        checkBoundedIndexes();
        checkConcurrentBuild();
        checkTrek();
        checkPlacementRetry();
        checkTaskRelease();
        System.out.println("PASS Chunky cache retention, THT rotation and single-flight, transient Trek contexts and LOD marker release");
    }

    private static void checkTransforms() {
        var cache = new IndexCache(8192);
        short[] records = {1, -33, 16, 1, 2, 16, 32, 32, 3, -33, 16, 1, 4, 0, 0, 0};
        for (int rotation = 1; rotation <= 4; rotation++) {
            for (int mirror = 0; mirror <= 2; mirror++) {
                for (int fall = 0; fall <= 4; fall++) {
                    var key = new TransformKey("tree", rotation, mirror, fall, 15, 0);
                    var index = cache.get(key, ignored -> records);
                    int x = -33, z = 1;
                    for (int turn = 1; turn < rotation; turn++) {
                        int oldX = x;
                        x = z;
                        z = -oldX;
                    }
                    if (mirror == 1) x *= -1;
                    if (mirror == 2) z *= -1;
                    if (fall == 1 || fall == 3) x = fall == 1 ? 16 : -16;
                    if (fall == 2 || fall == 4) z = fall == 2 ? 16 : -16;
                    int chunkX = Math.floorDiv(x + 15, 16);
                    int chunkZ = Math.floorDiv(z, 16);
                    short[] actual = index.shards().get(((long) chunkX << 32) | Integer.toUnsignedLong(chunkZ));
                    if (actual == null || !Arrays.equals(Arrays.copyOf(actual, 8), new short[]{1,-33,16,1,3,-33,16,1})) {
                        throw new AssertionError("Wrong slice/order for " + key);
                    }
                    int total = index.shards().values().stream().mapToInt(s -> s.length).sum();
                    if (total != records.length || index.missSentinel().length != 4) throw new AssertionError("Lost tree records");
                }
            }
        }
    }

    private static void checkBoundedIndexes() {
        var cache = new IndexCache(64 * 1024);
        var data = new short[4096];
        for (int i = 0; i < 2048; i++) {
            var key = new TransformKey("test-" + i, 1, 0, 0, 0, 0);
            var index = cache.get(key, ignored -> data);
            if (index.shards().get(0L).length != data.length || cache.estimatedBytes() > 64 * 1024) {
                throw new AssertionError("THT cache exceeds byte budget");
            }
            if (cache.get(key, ignored -> { throw new AssertionError("warm entry recompiled"); }) != index) {
                throw new AssertionError("cache hit lost");
            }
        }
        var oversized = new TransformKey("large-tree", 1, 0, 0, 0, 0);
        long bytes = cache.estimatedBytes();
        var big = cache.get(oversized, ignored -> new short[65536]);
        if (big.shards().get(0L).length != 65536 || cache.estimatedBytes() != bytes) {
            throw new AssertionError("Oversized shapes must still be placed");
        }
    }

    private static void checkConcurrentBuild() {
        var cache = new IndexCache(4096);
        var key = new TransformKey("shared", 1, 0, 0, 0, 0);
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var decodes = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> cache.get(key, ignored -> {
                decodes.incrementAndGet();
                entered.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError("decode gate stalled");
                } catch (InterruptedException ex) { throw new AssertionError(ex); }
                return new short[]{1, 0, 0, 0};
            }));
            if (!entered.await(5, TimeUnit.SECONDS)) throw new AssertionError("decode did not start");
            var second = pool.submit(() -> cache.get(key, ignored -> { throw new AssertionError("duplicate decode"); }));
            release.countDown();
            if (first.get() != second.get() || decodes.get() != 1) throw new AssertionError("lost single flight");
        } catch (Exception ex) { throw new AssertionError(ex); }
    }

    private static void checkTrek() {
        var key = ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("trek", "monster_room/upper/oak"));
        var holder = Holder.Reference.createStandAlone(new HolderOwner<Structure>() {}, key);
        TrekStructureHeightCache.begin(holder);
        try {
            for (int i = 0; i < 4096; i++) {
                var chunk = LevelHeightAccessor.create(-64, 384);
                if (TrekStructureHeightCache.lookup(null, 5, 9, null, chunk, null)) throw new AssertionError("cross-chunk hit");
                TrekStructureHeightCache.store(null, 5, 9, null, chunk, null, i);
                if (!TrekStructureHeightCache.lookup(null, 5, 9, null, chunk, null) || TrekStructureHeightCache.cachedValue() != i) {
                    throw new AssertionError("same-chunk miss");
                }
            }
            if (TrekStructureHeightCache.cachedEntries() > 64) throw new AssertionError("unbounded height contexts");
        } finally {
            TrekStructureHeightCache.end();
        }
    }

    private static void checkPlacementRetry() {
        Object world = new Object();
        for (boolean success : new boolean[]{false, true}) {
            if (!TreePlacementIdempotency.begin(world, "oak", "tree", "settings", 0, 70, 0, 1, 0, 0, 0, true, 0, 0)) {
                throw new AssertionError("failed tree slice blocked retry");
            }
            TreeShapeBlueprintCache.begin(0, 0, 0, 0, 1, 0, 0, 0);
            TreeBodyBudget.acquireRecordsForTest(8192);
            TreeShapeBlueprintCache.end();
            TreePlacementIdempotency.finish(success);
            if (TreeBodyBudget.activeWeight() != 0) throw new AssertionError("tree work permit leaked");
        }
        if (TreePlacementIdempotency.begin(world, "oak", "tree", "settings", 0, 70, 0, 1, 0, 0, 0, true, 0, 0)) {
            throw new AssertionError("completed tree slice accepted twice");
        }
    }

    private static void checkTaskRelease() {
        Object world = new Object();
        for (int i = 0; i < 65536; i++) {
            VoxyNewChunkIngestTracker.markNewChunk(i, -i);
            VoxyNewChunkIngestTracker.finishChunk(i, -i);
        }
        if (VoxyNewChunkIngestTracker.pendingMarkers() != 0) throw new AssertionError("unmatched LOD markers retained");
        HugeTreeDetectionSingleFlight.enter(world, "overworld", "test", "oak", 0, 0);
        // Five chunks per axis straddling two region boundaries, well off the X=Z diagonal.
        DetailedDetectionRegionCache.enter(world, "overworld", -14, 14, -450, 446, -446, 450);
        if (DetailedDetectionRegionCache.regionCount() != 4) throw new AssertionError("THT mixed X and Z bounds");
        Object lock = DetailedDetectionRegionCache.lock();
        TaskMemoryCleanup.releaseColdCaches();
        if (DetailedDetectionRegionCache.lock() != lock || DetailedDetectionRegionCache.regionCount() == 0
                || HugeTreeDetectionSingleFlight.inFlight() == 0) throw new AssertionError("cleared active detection");
        DetailedDetectionRegionCache.exit();
        HugeTreeDetectionSingleFlight.exit();
        if (DetailedDetectionRegionCache.regionCount() != 0 || HugeTreeDetectionSingleFlight.inFlight() != 0
                || TrekStructureHeightCache.cachedEntries() != 0) throw new AssertionError("cold cache retained");
        TaskMemoryCleanup.releaseWorld();
    }
}
