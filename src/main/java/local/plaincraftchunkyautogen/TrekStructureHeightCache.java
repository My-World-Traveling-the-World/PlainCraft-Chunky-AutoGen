package local.plaincraftchunkyautogen;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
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
   private static final ArrayList<TrekStructureHeightCache.ContextCache> CONTEXTS = new ArrayList<>();
   private static final AtomicLong EPOCH = new AtomicLong();
   private static final ThreadLocal<TrekStructureHeightCache.State> STATE = ThreadLocal.withInitial(TrekStructureHeightCache.State::new);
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
   private static final LongAdder[] VARIANT_SCOPES = adders();
   private static final LongAdder[] VARIANT_HITS = adders();
   private static final LongAdder[] VARIANT_MISSES = adders();

   private TrekStructureHeightCache() {
   }

   public static void resetTelemetry() {
      EPOCH.incrementAndGet();
      synchronized (CONTEXT_LOCK) {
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
      reset(VARIANT_SCOPES);
      reset(VARIANT_HITS);
      reset(VARIANT_MISSES);
   }

   public static void begin(Holder<Structure> var0) {
      TrekStructureHeightCache.State var1 = state();
      if (var1.scopeDepth++ == 0) {
         var1.variant = classify(var0);
         var1.pending = false;
         var1.pendingEntry = null;
         if (var1.variant >= 0) {
            SCOPES.increment();
            VARIANT_SCOPES[var1.variant].increment();
         }
      }
   }

   public static void end() {
      TrekStructureHeightCache.State var0 = state();
      if (var0.scopeDepth <= 0) {
         var0.scopeDepth = 0;
         var0.variant = -1;
         var0.pending = false;
         var0.pendingEntry = null;
      } else {
         if (--var0.scopeDepth == 0) {
            var0.variant = -1;
            var0.pending = false;
            var0.pendingEntry = null;
         }
      }
   }

   public static boolean lookup(ChunkGenerator var0, int var1, int var2, Types var3, LevelHeightAccessor var4, RandomState var5) {
      TrekStructureHeightCache.State var6 = state();
      if (var6.variant < 0) {
         return false;
      } else {
         LOOKUPS.increment();
         if (var6.cached
            && var6.generator == var0
            && var6.world == var4
            && var6.noiseConfig == var5
            && var6.heightmap == var3
            && var6.x == var1
            && var6.z == var2) {
            var6.pending = false;
            var6.pendingEntry = null;
            recordHit(var6.variant, LOCAL_HITS);
            return true;
         } else {
            TrekStructureHeightCache.ContextCache var7 = resolveContext(var6, var0, var4, var5, var3);
            long var8 = coordinateKey(var1, var2);
            TrekStructureHeightCache.Entry var10 = var7.getOrCreate(var8, Thread.currentThread());
            if (var10.ready) {
               acceptSharedHit(var6, var0, var1, var2, var3, var4, var5, var7, var8, var10);
               return true;
            } else {
               if (var10.owner != Thread.currentThread()) {
                  WAIT_ATTEMPTS.increment();
                  long var11 = System.nanoTime();
                  boolean var13 = await(var10, 25000000L);
                  WAIT_NANOS.add(System.nanoTime() - var11);
                  if (var13) {
                     WAIT_HITS.increment();
                     acceptSharedHit(var6, var0, var1, var2, var3, var4, var5, var7, var8, var10);
                     return true;
                  }
               }

               bind(var6, var0, var1, var2, var3, var4, var5, var7, var8);
               var6.cached = false;
               var6.pending = true;
               var6.pendingEntry = var10;
               var6.startedNanos = System.nanoTime();
               MISSES.increment();
               VARIANT_MISSES[var6.variant].increment();
               return false;
            }
         }
      }
   }

   public static int cachedValue() {
      return state().value;
   }

   public static void store(ChunkGenerator var0, int var1, int var2, Types var3, LevelHeightAccessor var4, RandomState var5, int var6) {
      TrekStructureHeightCache.State var7 = state();
      if (var7.pending
         && var7.generator == var0
         && var7.world == var4
         && var7.noiseConfig == var5
         && var7.heightmap == var3
         && var7.x == var1
         && var7.z == var2) {
         var7.value = var6;
         var7.cached = true;
         var7.pending = false;
         TrekStructureHeightCache.Entry var8 = var7.pendingEntry;
         var7.pendingEntry = null;
         if (var8 != null) {
            var8.complete(var6);
         }

         COMPUTE_NANOS.add(System.nanoTime() - var7.startedNanos);
      }
   }

   public static void logTelemetry() {
      long var0 = LOOKUPS.sum();
      long var2 = HITS.sum();
      long var4 = MISSES.sum();
      long var6 = COMPUTE_NANOS.sum();
      double var8 = var4 == 0L ? 0.0 : (double)var6 / (double)var4;
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Trek structure height cache: scopes=%d, lookups=%d, hits=%d, misses=%d, hit=%.2f%%, local=%d, shared=%d, waits=%d/%d/%.1fms, entries=%d, evicted=%d, computed=%.1fms, estimatedSaved=%.1fms, variants=%s.%n",
         SCOPES.sum(),
         var0,
         var2,
         var4,
         var0 == 0L ? 0.0 : (double)var2 * 100.0 / (double)var0,
         LOCAL_HITS.sum(),
         SHARED_HITS.sum(),
         WAIT_HITS.sum(),
         WAIT_ATTEMPTS.sum(),
         (double)WAIT_NANOS.sum() / 1000000.0,
         cachedEntries(),
         CACHE_EVICTIONS.sum(),
         (double)var6 / 1000000.0,
         var8 * (double)var2 / 1000000.0,
         variantSummary()
      );
   }

   private static TrekStructureHeightCache.State state() {
      TrekStructureHeightCache.State var0 = STATE.get();
      long var1 = EPOCH.get();
      if (var0.epoch != var1) {
         var0.reset(var1);
      }

      return var0;
   }

   private static TrekStructureHeightCache.ContextCache resolveContext(
      TrekStructureHeightCache.State var0, ChunkGenerator var1, LevelHeightAccessor var2, RandomState var3, Types var4
   ) {
      TrekStructureHeightCache.ContextCache var5 = var0.context;
      if (var5 != null && var5.matches(var1, var2, var3, var4)) {
         return var5;
      } else {
         synchronized (CONTEXT_LOCK) {
            for (TrekStructureHeightCache.ContextCache var8 : CONTEXTS) {
               if (var8.matches(var1, var2, var3, var4)) {
                  var0.context = var8;
                  return var8;
               }
            }

            TrekStructureHeightCache.ContextCache var11 = new TrekStructureHeightCache.ContextCache(var1, var2, var3, var4);
            CONTEXTS.add(var11);
            var0.context = var11;
            return var11;
         }
      }
   }

   private static void acceptSharedHit(
      TrekStructureHeightCache.State var0,
      ChunkGenerator var1,
      int var2,
      int var3,
      Types var4,
      LevelHeightAccessor var5,
      RandomState var6,
      TrekStructureHeightCache.ContextCache var7,
      long var8,
      TrekStructureHeightCache.Entry var10
   ) {
      bind(var0, var1, var2, var3, var4, var5, var6, var7, var8);
      var0.value = var10.value;
      var0.cached = true;
      var0.pending = false;
      var0.pendingEntry = null;
      recordHit(var0.variant, SHARED_HITS);
   }

   private static void bind(
      TrekStructureHeightCache.State var0,
      ChunkGenerator var1,
      int var2,
      int var3,
      Types var4,
      LevelHeightAccessor var5,
      RandomState var6,
      TrekStructureHeightCache.ContextCache var7,
      long var8
   ) {
      var0.generator = var1;
      var0.world = var5;
      var0.noiseConfig = var6;
      var0.heightmap = var4;
      var0.context = var7;
      var0.coordinate = var8;
      var0.x = var2;
      var0.z = var3;
   }

   private static void recordHit(int var0, LongAdder var1) {
      HITS.increment();
      var1.increment();
      VARIANT_HITS[var0].increment();
   }

   private static boolean await(TrekStructureHeightCache.Entry var0, long var1) {
      long var3 = System.nanoTime() + var1;

      while (!var0.ready) {
         long var5 = var3 - System.nanoTime();
         if (var5 <= 0L || Thread.currentThread().isInterrupted()) {
            return var0.ready;
         }

         LockSupport.parkNanos(Math.min(var5, 100000L));
      }

      return true;
   }

   private static long coordinateKey(int var0, int var1) {
      return (long)var0 << 32 ^ (long)var1 & 4294967295L;
   }

   private static int cachedEntries() {
      synchronized (CONTEXT_LOCK) {
         int var1 = 0;

         for (TrekStructureHeightCache.ContextCache var3 : CONTEXTS) {
            var1 += var3.size();
         }

         return var1;
      }
   }

   private static int classify(Holder<Structure> var0) {
      Optional var1 = var0.unwrapKey();
      if (var1.isEmpty()) {
         return -1;
      } else {
         ResourceLocation var2 = ((ResourceKey)var1.get()).location();
         if (!"trek".equals(var2.getNamespace())) {
            return -1;
         } else {
            String var3 = var2.getPath();

            return switch (var3) {
               case "monster_room/upper/dripstone" -> 0;
               case "monster_room/upper/lush" -> 1;
               case "monster_room/upper/oak" -> 2;
               case "monster_room/upper/default" -> 3;
               default -> -1;
            };
         }
      }
   }

   private static LongAdder[] adders() {
      LongAdder[] var0 = new LongAdder[4];

      for (int var1 = 0; var1 < var0.length; var1++) {
         var0[var1] = new LongAdder();
      }

      return var0;
   }

   private static void reset(LongAdder[] var0) {
      for (LongAdder var4 : var0) {
         var4.reset();
      }
   }

   private static String variantSummary() {
      StringBuilder var0 = new StringBuilder();

      for (int var1 = 0; var1 < 4; var1++) {
         if (var1 != 0) {
            var0.append(',');
         }

         var0.append(VARIANT_NAMES[var1])
            .append('=')
            .append(VARIANT_SCOPES[var1].sum())
            .append('/')
            .append(VARIANT_HITS[var1].sum())
            .append('/')
            .append(VARIANT_MISSES[var1].sum());
      }

      return var0.toString();
   }

   private static final class ContextCache {
      private final ChunkGenerator generator;
      private final LevelHeightAccessor world;
      private final RandomState noiseConfig;
      private final Types heightmap;
      private final TrekStructureHeightCache.Segment[] segments = new TrekStructureHeightCache.Segment[16];

      private ContextCache(ChunkGenerator var1, LevelHeightAccessor var2, RandomState var3, Types var4) {
         this.generator = var1;
         this.world = var2;
         this.noiseConfig = var3;
         this.heightmap = var4;

         for (int var5 = 0; var5 < this.segments.length; var5++) {
            this.segments[var5] = new TrekStructureHeightCache.Segment();
         }
      }

      private boolean matches(ChunkGenerator var1, LevelHeightAccessor var2, RandomState var3, Types var4) {
         return this.generator == var1 && this.world == var2 && this.noiseConfig == var3 && this.heightmap == var4;
      }

      private TrekStructureHeightCache.Entry getOrCreate(long var1, Thread var3) {
         int var4 = Long.hashCode(var1);
         var4 ^= var4 >>> 16;
         return this.segments[var4 & 15].getOrCreate(var1, var3);
      }

      private int size() {
         int var1 = 0;

         for (TrekStructureHeightCache.Segment var5 : this.segments) {
            var1 += var5.size();
         }

         return var1;
      }
   }

   private static final class Entry {
      private final Thread owner;
      private volatile int value;
      private volatile boolean ready;

      private Entry(Thread var1) {
         this.owner = var1;
      }

      private void complete(int var1) {
         this.value = var1;
         this.ready = true;
      }
   }

   private static final class Segment {
      private final Long2ObjectOpenHashMap<TrekStructureHeightCache.Entry> entries = new Long2ObjectOpenHashMap<>();

      private synchronized TrekStructureHeightCache.Entry getOrCreate(long var1, Thread var3) {
         TrekStructureHeightCache.Entry var4 = this.entries.get(var1);
         if (var4 != null) {
            return var4;
         } else {
            if (this.entries.size() >= 4096) {
               TrekStructureHeightCache.CACHE_EVICTIONS.add((long)this.entries.size());
               this.entries.clear();
            }

            var4 = new TrekStructureHeightCache.Entry(var3);
            this.entries.put(var1, var4);
            return var4;
         }
      }

      private synchronized int size() {
         return this.entries.size();
      }
   }

   private static final class State {
      private long epoch = Long.MIN_VALUE;
      private int scopeDepth;
      private int variant = -1;
      private ChunkGenerator generator;
      private LevelHeightAccessor world;
      private RandomState noiseConfig;
      private Types heightmap;
      private TrekStructureHeightCache.ContextCache context;
      private TrekStructureHeightCache.Entry pendingEntry;
      private long coordinate;
      private int x;
      private int z;
      private int value;
      private long startedNanos;
      private boolean cached;
      private boolean pending;

      private void reset(long var1) {
         this.epoch = var1;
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
}
