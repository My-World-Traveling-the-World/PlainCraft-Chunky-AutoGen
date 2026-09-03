/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
 *  net.minecraft.core.Holder
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.level.LevelHeightAccessor
 *  net.minecraft.world.level.chunk.ChunkGenerator
 *  net.minecraft.world.level.levelgen.Heightmap$Types
 *  net.minecraft.world.level.levelgen.RandomState
 *  net.minecraft.world.level.levelgen.structure.Structure
 */
package local.plaincraftchunkyautogen;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.LockSupport;
import local.plaincraftchunkyautogen.DiagnosticLog;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class TrekStructureHeightCache {
    private static final int DRIPSTONE = 0;
    private static final int LUSH = 1;
    private static final int OAK = 2;
    private static final int DEFAULT = 3;
    private static final int VARIANT_COUNT = 4;
    private static final int SEGMENT_COUNT = 16;
    private static final int SEGMENT_MASK = 15;
    private static final int MAX_ENTRIES_PER_SEGMENT = 4096;
    private static final long SINGLE_FLIGHT_WAIT_NANOS = 25000000L;
    private static final long SINGLE_FLIGHT_PARK_NANOS = 100000L;
    private static final String[] VARIANT_NAMES = new String[]{"dripstone", "lush", "oak", "default"};
    private static final Object CONTEXT_LOCK = new Object();
    private static final ArrayList<ContextCache> CONTEXTS = new ArrayList();
    private static final AtomicLong EPOCH = new AtomicLong();
    private static final ThreadLocal<State> STATE = ThreadLocal.withInitial(State::new);
    private static final LongAdder SCOPES = new LongAdder();
    private static final LongAdder LOOKUPS = new LongAdder();
    private static final LongAdder HITS = new LongAdder();
    private static final LongAdder LOCAL_HITS = new LongAdder();
    private static final LongAdder SHARED_HITS = new LongAdder();
    private static final LongAdder WAIT_ATTEMPTS = new LongAdder();
    private static final LongAdder WAIT_HITS = new LongAdder();
    private static final LongAdder WAIT_NANOS = new LongAdder();
    private static final LongAdder MISSES = new LongAdder();
    private static final LongAdder COMPUTE_NANOS = new LongAdder();
    private static final LongAdder CACHE_EVICTIONS = new LongAdder();
    private static final LongAdder[] VARIANT_SCOPES = TrekStructureHeightCache.adders();
    private static final LongAdder[] VARIANT_HITS = TrekStructureHeightCache.adders();
    private static final LongAdder[] VARIANT_MISSES = TrekStructureHeightCache.adders();

    private TrekStructureHeightCache() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void resetTelemetry() {
        EPOCH.incrementAndGet();
        Object object = CONTEXT_LOCK;
        synchronized (object) {
            CONTEXTS.clear();
        }
        SCOPES.reset();
        LOOKUPS.reset();
        HITS.reset();
        LOCAL_HITS.reset();
        SHARED_HITS.reset();
        WAIT_ATTEMPTS.reset();
        WAIT_HITS.reset();
        WAIT_NANOS.reset();
        MISSES.reset();
        COMPUTE_NANOS.reset();
        CACHE_EVICTIONS.reset();
        TrekStructureHeightCache.reset(VARIANT_SCOPES);
        TrekStructureHeightCache.reset(VARIANT_HITS);
        TrekStructureHeightCache.reset(VARIANT_MISSES);
    }

    public static void begin(Holder<Structure> holder) {
        State state = TrekStructureHeightCache.state();
        if (state.scopeDepth++ != 0) {
            return;
        }
        state.variant = TrekStructureHeightCache.classify(holder);
        state.pending = false;
        state.pendingEntry = null;
        if (state.variant >= 0) {
            SCOPES.increment();
            VARIANT_SCOPES[state.variant].increment();
        }
    }

    public static void end() {
        State state = TrekStructureHeightCache.state();
        if (state.scopeDepth <= 0) {
            state.scopeDepth = 0;
            state.variant = -1;
            state.pending = false;
            state.pendingEntry = null;
            return;
        }
        if (--state.scopeDepth == 0) {
            state.variant = -1;
            state.pending = false;
            state.pendingEntry = null;
        }
    }

    public static boolean lookup(ChunkGenerator chunkGenerator, int n, int n2, Heightmap.Types types, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
        State state = TrekStructureHeightCache.state();
        if (state.variant < 0) {
            return false;
        }
        LOOKUPS.increment();
        if (state.cached && state.generator == chunkGenerator && state.world == levelHeightAccessor && state.noiseConfig == randomState && state.heightmap == types && state.x == n && state.z == n2) {
            state.pending = false;
            state.pendingEntry = null;
            TrekStructureHeightCache.recordHit(state.variant, LOCAL_HITS);
            return true;
        }
        ContextCache contextCache = TrekStructureHeightCache.resolveContext(state, chunkGenerator, levelHeightAccessor, randomState, types);
        long l = TrekStructureHeightCache.coordinateKey(n, n2);
        Entry entry = contextCache.getOrCreate(l, Thread.currentThread());
        if (entry.ready) {
            TrekStructureHeightCache.acceptSharedHit(state, chunkGenerator, n, n2, types, levelHeightAccessor, randomState, contextCache, l, entry);
            return true;
        }
        if (entry.owner != Thread.currentThread()) {
            WAIT_ATTEMPTS.increment();
            long l2 = System.nanoTime();
            boolean bl = TrekStructureHeightCache.await(entry, 25000000L);
            WAIT_NANOS.add(System.nanoTime() - l2);
            if (bl) {
                WAIT_HITS.increment();
                TrekStructureHeightCache.acceptSharedHit(state, chunkGenerator, n, n2, types, levelHeightAccessor, randomState, contextCache, l, entry);
                return true;
            }
        }
        TrekStructureHeightCache.bind(state, chunkGenerator, n, n2, types, levelHeightAccessor, randomState, contextCache, l);
        state.cached = false;
        state.pending = true;
        state.pendingEntry = entry;
        state.startedNanos = System.nanoTime();
        MISSES.increment();
        VARIANT_MISSES[state.variant].increment();
        return false;
    }

    public static int cachedValue() {
        return TrekStructureHeightCache.state().value;
    }

    public static void store(ChunkGenerator chunkGenerator, int n, int n2, Heightmap.Types types, LevelHeightAccessor levelHeightAccessor, RandomState randomState, int n3) {
        State state = TrekStructureHeightCache.state();
        if (!state.pending || state.generator != chunkGenerator || state.world != levelHeightAccessor || state.noiseConfig != randomState || state.heightmap != types || state.x != n || state.z != n2) {
            return;
        }
        state.value = n3;
        state.cached = true;
        state.pending = false;
        Entry entry = state.pendingEntry;
        state.pendingEntry = null;
        if (entry != null) {
            entry.complete(n3);
        }
        COMPUTE_NANOS.add(System.nanoTime() - state.startedNanos);
    }

    public static void logTelemetry() {
        long l = LOOKUPS.sum();
        long l2 = HITS.sum();
        long l3 = MISSES.sum();
        long l4 = COMPUTE_NANOS.sum();
        double d = l3 == 0L ? 0.0 : (double)l4 / (double)l3;
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Trek structure height cache: scopes=%d, lookups=%d, hits=%d, misses=%d, hit=%.2f%%, local=%d, shared=%d, waits=%d/%d/%.1fms, entries=%d, evicted=%d, computed=%.1fms, estimatedSaved=%.1fms, variants=%s.%n", SCOPES.sum(), l, l2, l3, l == 0L ? 0.0 : (double)l2 * 100.0 / (double)l, LOCAL_HITS.sum(), SHARED_HITS.sum(), WAIT_HITS.sum(), WAIT_ATTEMPTS.sum(), (double)WAIT_NANOS.sum() / 1000000.0, TrekStructureHeightCache.cachedEntries(), CACHE_EVICTIONS.sum(), (double)l4 / 1000000.0, d * (double)l2 / 1000000.0, TrekStructureHeightCache.variantSummary());
    }

    private static State state() {
        State state = STATE.get();
        long l = EPOCH.get();
        if (state.epoch != l) {
            state.reset(l);
        }
        return state;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static ContextCache resolveContext(State state, ChunkGenerator chunkGenerator, LevelHeightAccessor levelHeightAccessor, RandomState randomState, Heightmap.Types types) {
        ContextCache contextCache = state.context;
        if (contextCache != null && contextCache.matches(chunkGenerator, levelHeightAccessor, randomState, types)) {
            return contextCache;
        }
        Object object = CONTEXT_LOCK;
        synchronized (object) {
            for (ContextCache contextCache2 : CONTEXTS) {
                if (!contextCache2.matches(chunkGenerator, levelHeightAccessor, randomState, types)) continue;
                state.context = contextCache2;
                return contextCache2;
            }
            ContextCache contextCache3 = new ContextCache(chunkGenerator, levelHeightAccessor, randomState, types);
            CONTEXTS.add(contextCache3);
            state.context = contextCache3;
            return contextCache3;
        }
    }

    private static void acceptSharedHit(State state, ChunkGenerator chunkGenerator, int n, int n2, Heightmap.Types types, LevelHeightAccessor levelHeightAccessor, RandomState randomState, ContextCache contextCache, long l, Entry entry) {
        TrekStructureHeightCache.bind(state, chunkGenerator, n, n2, types, levelHeightAccessor, randomState, contextCache, l);
        state.value = entry.value;
        state.cached = true;
        state.pending = false;
        state.pendingEntry = null;
        TrekStructureHeightCache.recordHit(state.variant, SHARED_HITS);
    }

    private static void bind(State state, ChunkGenerator chunkGenerator, int n, int n2, Heightmap.Types types, LevelHeightAccessor levelHeightAccessor, RandomState randomState, ContextCache contextCache, long l) {
        state.generator = chunkGenerator;
        state.world = levelHeightAccessor;
        state.noiseConfig = randomState;
        state.heightmap = types;
        state.context = contextCache;
        state.coordinate = l;
        state.x = n;
        state.z = n2;
    }

    private static void recordHit(int n, LongAdder longAdder) {
        HITS.increment();
        longAdder.increment();
        VARIANT_HITS[n].increment();
    }

    private static boolean await(Entry entry, long l) {
        long l2 = System.nanoTime() + l;
        while (!entry.ready) {
            long l3 = l2 - System.nanoTime();
            if (l3 <= 0L || Thread.currentThread().isInterrupted()) {
                return entry.ready;
            }
            LockSupport.parkNanos(Math.min(l3, 100000L));
        }
        return true;
    }

    private static long coordinateKey(int n, int n2) {
        return (long)n << 32 ^ (long)n2 & 0xFFFFFFFFL;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static int cachedEntries() {
        Object object = CONTEXT_LOCK;
        synchronized (object) {
            int n = 0;
            for (ContextCache contextCache : CONTEXTS) {
                n += contextCache.size();
            }
            return n;
        }
    }

    private static int classify(Holder<Structure> holder) {
        Optional optional = holder.method_40230();
        if (optional.isEmpty()) {
            return -1;
        }
        ResourceLocation resourceLocation = ((ResourceKey)optional.get()).method_29177();
        if (!"trek".equals(resourceLocation.method_12836())) {
            return -1;
        }
        return switch (resourceLocation.method_12832()) {
            case "monster_room/upper/dripstone" -> 0;
            case "monster_room/upper/lush" -> 1;
            case "monster_room/upper/oak" -> 2;
            case "monster_room/upper/default" -> 3;
            default -> -1;
        };
    }

    private static LongAdder[] adders() {
        LongAdder[] longAdderArray = new LongAdder[4];
        for (int i = 0; i < longAdderArray.length; ++i) {
            longAdderArray[i] = new LongAdder();
        }
        return longAdderArray;
    }

    private static void reset(LongAdder[] longAdderArray) {
        for (LongAdder longAdder : longAdderArray) {
            longAdder.reset();
        }
    }

    private static String variantSummary() {
        StringBuilder stringBuilder = new StringBuilder();
        for (int i = 0; i < 4; ++i) {
            if (i != 0) {
                stringBuilder.append(',');
            }
            stringBuilder.append(VARIANT_NAMES[i]).append('=').append(VARIANT_SCOPES[i].sum()).append('/').append(VARIANT_HITS[i].sum()).append('/').append(VARIANT_MISSES[i].sum());
        }
        return stringBuilder.toString();
    }

    private static final class State {
        private long epoch = Long.MIN_VALUE;
        private int scopeDepth;
        private int variant = -1;
        private ChunkGenerator generator;
        private LevelHeightAccessor world;
        private RandomState noiseConfig;
        private Heightmap.Types heightmap;
        private ContextCache context;
        private Entry pendingEntry;
        private long coordinate;
        private int x;
        private int z;
        private int value;
        private long startedNanos;
        private boolean cached;
        private boolean pending;

        private State() {
        }

        private void reset(long l) {
            this.epoch = l;
            this.scopeDepth = 0;
            this.variant = -1;
            this.generator = null;
            this.world = null;
            this.noiseConfig = null;
            this.heightmap = null;
            this.context = null;
            this.pendingEntry = null;
            this.cached = false;
            this.pending = false;
        }
    }

    private static final class Entry {
        private final Thread owner;
        private volatile int value;
        private volatile boolean ready;

        private Entry(Thread thread) {
            this.owner = thread;
        }

        private void complete(int n) {
            this.value = n;
            this.ready = true;
        }
    }

    private static final class ContextCache {
        private final ChunkGenerator generator;
        private final LevelHeightAccessor world;
        private final RandomState noiseConfig;
        private final Heightmap.Types heightmap;
        private final Segment[] segments = new Segment[16];

        private ContextCache(ChunkGenerator chunkGenerator, LevelHeightAccessor levelHeightAccessor, RandomState randomState, Heightmap.Types types) {
            this.generator = chunkGenerator;
            this.world = levelHeightAccessor;
            this.noiseConfig = randomState;
            this.heightmap = types;
            for (int i = 0; i < this.segments.length; ++i) {
                this.segments[i] = new Segment();
            }
        }

        private boolean matches(ChunkGenerator chunkGenerator, LevelHeightAccessor levelHeightAccessor, RandomState randomState, Heightmap.Types types) {
            return this.generator == chunkGenerator && this.world == levelHeightAccessor && this.noiseConfig == randomState && this.heightmap == types;
        }

        private Entry getOrCreate(long l, Thread thread) {
            int n = Long.hashCode(l);
            n ^= n >>> 16;
            return this.segments[n & 0xF].getOrCreate(l, thread);
        }

        private int size() {
            int n = 0;
            for (Segment segment : this.segments) {
                n += segment.size();
            }
            return n;
        }
    }

    private static final class Segment {
        private final Long2ObjectOpenHashMap<Entry> entries = new Long2ObjectOpenHashMap();

        private Segment() {
        }

        private synchronized Entry getOrCreate(long l, Thread thread) {
            Entry entry = (Entry)this.entries.get(l);
            if (entry != null) {
                return entry;
            }
            if (this.entries.size() >= 4096) {
                CACHE_EVICTIONS.add(this.entries.size());
                this.entries.clear();
            }
            entry = new Entry(thread);
            this.entries.put(l, (Object)entry);
            return entry;
        }

        private synchronized int size() {
            return this.entries.size();
        }
    }
}

