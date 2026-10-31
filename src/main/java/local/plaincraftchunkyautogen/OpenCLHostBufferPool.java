package local.plaincraftchunkyautogen;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import org.lwjgl.system.MemoryUtil;

public final class OpenCLHostBufferPool {
   private static final long MEBIBYTE = 1048576L;
   private static final long MAX_RETAINED_BYTES = configuredRetainedBytes();
   private static final ConcurrentHashMap<Integer, ConcurrentLinkedQueue<ByteBuffer>> BYTE_BUFFERS = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<Integer, ConcurrentLinkedQueue<IntBuffer>> INT_BUFFERS = new ConcurrentHashMap<>();
   private static final Map<Buffer, OpenCLHostBufferPool.BufferKind> LEASED = Collections.synchronizedMap(new IdentityHashMap<>());
   private static final AtomicLong RETAINED_BYTES = new AtomicLong();
   private static final AtomicLong LEASED_BYTES = new AtomicLong();
   private static final AtomicLong MAX_LEASED_BYTES = new AtomicLong();
   private static final AtomicInteger LEASED_BUFFERS = new AtomicInteger();
   private static final AtomicInteger MAX_LEASED_BUFFERS = new AtomicInteger();
   private static final LongAdder BYTE_HITS = new LongAdder();
   private static final LongAdder BYTE_MISSES = new LongAdder();
   private static final LongAdder INT_HITS = new LongAdder();
   private static final LongAdder INT_MISSES = new LongAdder();
   private static final LongAdder RELEASES = new LongAdder();
   private static final LongAdder DISCARDS = new LongAdder();
   private static final LongAdder ALLOCATED_BYTES = new LongAdder();
   private static final LongAdder REUSED_BYTES = new LongAdder();

   private OpenCLHostBufferPool() {
   }

   public static ByteBuffer acquireByte(int var0) {
      if (var0 <= 0) {
         throw new IllegalArgumentException("capacity must be positive");
      } else {
         ConcurrentLinkedQueue var1 = BYTE_BUFFERS.computeIfAbsent(var0, var0x -> new ConcurrentLinkedQueue<>());
         ByteBuffer var2 = (ByteBuffer)var1.poll();
         if (var2 == null) {
            var2 = MemoryUtil.memAlloc(var0);
            BYTE_MISSES.increment();
            ALLOCATED_BYTES.add((long)var0);
         } else {
            RETAINED_BYTES.addAndGet((long)(-var0));
            BYTE_HITS.increment();
            REUSED_BYTES.add((long)var0);
         }

         var2.clear();
         var2.limit(var0);
         lease(var2, OpenCLHostBufferPool.BufferKind.BYTE, (long)var0);
         return var2;
      }
   }

   public static IntBuffer acquireInt(int var0) {
      if (var0 <= 0) {
         throw new IllegalArgumentException("capacity must be positive");
      } else {
         ConcurrentLinkedQueue var1 = INT_BUFFERS.computeIfAbsent(var0, var0x -> new ConcurrentLinkedQueue<>());
         IntBuffer var2 = (IntBuffer)var1.poll();
         long var3 = (long)var0 * 4L;
         if (var2 == null) {
            var2 = MemoryUtil.memAllocInt(var0);
            INT_MISSES.increment();
            ALLOCATED_BYTES.add(var3);
         } else {
            RETAINED_BYTES.addAndGet(-var3);
            INT_HITS.increment();
            REUSED_BYTES.add(var3);
         }

         var2.clear();
         var2.limit(var0);
         lease(var2, OpenCLHostBufferPool.BufferKind.INT, var3);
         return var2;
      }
   }

   public static boolean release(Buffer var0) {
      if (var0 == null) {
         return false;
      } else {
         OpenCLHostBufferPool.BufferKind var1;
         synchronized (LEASED) {
            var1 = LEASED.remove(var0);
         }

         if (var1 == null) {
            return false;
         } else {
            long var5 = var1 == OpenCLHostBufferPool.BufferKind.INT ? (long)var0.capacity() * 4L : (long)var0.capacity();
            LEASED_BYTES.addAndGet(-var5);
            LEASED_BUFFERS.decrementAndGet();
            RELEASES.increment();
            if (!reserveRetained(var5)) {
               DISCARDS.increment();
               MemoryUtil.memFree(var0);
               return true;
            } else {
               var0.clear();
               if (var1 == OpenCLHostBufferPool.BufferKind.INT) {
                  INT_BUFFERS.computeIfAbsent(var0.capacity(), var0x -> new ConcurrentLinkedQueue<>()).offer((IntBuffer)var0);
               } else {
                  BYTE_BUFFERS.computeIfAbsent(var0.capacity(), var0x -> new ConcurrentLinkedQueue<>()).offer((ByteBuffer)var0);
               }

               return true;
            }
         }
      }
   }

   public static void resetTelemetry() {
      BYTE_HITS.reset();
      BYTE_MISSES.reset();
      INT_HITS.reset();
      INT_MISSES.reset();
      RELEASES.reset();
      DISCARDS.reset();
      ALLOCATED_BYTES.reset();
      REUSED_BYTES.reset();
      MAX_LEASED_BYTES.set(LEASED_BYTES.get());
      MAX_LEASED_BUFFERS.set(LEASED_BUFFERS.get());
   }

   public static void log() {
      long var0 = BYTE_HITS.sum() + INT_HITS.sum();
      long var2 = BYTE_MISSES.sum() + INT_MISSES.sum();
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] OpenCL host direct-buffer pool: byte=%d hits/%d misses, int=%d hits/%d misses, reused=%dMB, allocated=%dMB, releases=%d, discards=%d, leasedPeak=%d buffers/%dMB, retained=%d/%dMB.%n",
         BYTE_HITS.sum(),
         BYTE_MISSES.sum(),
         INT_HITS.sum(),
         INT_MISSES.sum(),
         REUSED_BYTES.sum() / 1048576L,
         ALLOCATED_BYTES.sum() / 1048576L,
         RELEASES.sum(),
         DISCARDS.sum(),
         MAX_LEASED_BUFFERS.get(),
         MAX_LEASED_BYTES.get() / 1048576L,
         RETAINED_BYTES.get() / 1048576L,
         MAX_RETAINED_BYTES / 1048576L
      );
      if (var0 + var2 > 0L && RELEASES.sum() == 0L) {
         DiagnosticLog.infof("[PlainCraft Chunky AutoGen] OpenCL host buffer pool warning: allocations were observed without releases.%n");
      }
   }

   private static void lease(Buffer var0, OpenCLHostBufferPool.BufferKind var1, long var2) {
      synchronized (LEASED) {
         if (LEASED.put(var0, var1) != null) {
            throw new IllegalStateException("OpenCL host buffer leased twice");
         }
      }

      long var8 = LEASED_BYTES.addAndGet(var2);
      int var6 = LEASED_BUFFERS.incrementAndGet();
      MAX_LEASED_BYTES.accumulateAndGet(var8, Math::max);
      MAX_LEASED_BUFFERS.accumulateAndGet(var6, Math::max);
   }

   private static boolean reserveRetained(long var0) {
      long var2;
      do {
         var2 = RETAINED_BYTES.get();
         if (var2 + var0 > MAX_RETAINED_BYTES) {
            return false;
         }
      } while (!RETAINED_BYTES.compareAndSet(var2, var2 + var0));

      return true;
   }

   private static long configuredRetainedBytes() {
      long var0 = Long.getLong("plaincraft.opencl.hostBufferPoolMiB", 256L);
      return Math.max(64L, Math.min(512L, var0)) * 1048576L;
   }

   private static enum BufferKind {
      BYTE,
      INT;
   }
}
