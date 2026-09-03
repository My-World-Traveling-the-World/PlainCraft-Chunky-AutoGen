/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.lwjgl.system.MemoryUtil
 */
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
import local.plaincraftchunkyautogen.DiagnosticLog;
import org.lwjgl.system.MemoryUtil;

public final class OpenCLHostBufferPool {
    private static final long MEBIBYTE = 0x100000L;
    private static final long MAX_RETAINED_BYTES = OpenCLHostBufferPool.configuredRetainedBytes();
    private static final ConcurrentHashMap<Integer, ConcurrentLinkedQueue<ByteBuffer>> BYTE_BUFFERS = new ConcurrentHashMap();
    private static final ConcurrentHashMap<Integer, ConcurrentLinkedQueue<IntBuffer>> INT_BUFFERS = new ConcurrentHashMap();
    private static final Map<Buffer, BufferKind> LEASED = Collections.synchronizedMap(new IdentityHashMap());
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

    public static ByteBuffer acquireByte(int n2) {
        if (n2 <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        ConcurrentLinkedQueue concurrentLinkedQueue = BYTE_BUFFERS.computeIfAbsent(n2, n -> new ConcurrentLinkedQueue());
        ByteBuffer byteBuffer = (ByteBuffer)concurrentLinkedQueue.poll();
        if (byteBuffer == null) {
            byteBuffer = MemoryUtil.memAlloc((int)n2);
            BYTE_MISSES.increment();
            ALLOCATED_BYTES.add(n2);
        } else {
            RETAINED_BYTES.addAndGet(-n2);
            BYTE_HITS.increment();
            REUSED_BYTES.add(n2);
        }
        byteBuffer.clear();
        byteBuffer.limit(n2);
        OpenCLHostBufferPool.lease(byteBuffer, BufferKind.BYTE, n2);
        return byteBuffer;
    }

    public static IntBuffer acquireInt(int n2) {
        if (n2 <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        ConcurrentLinkedQueue concurrentLinkedQueue = INT_BUFFERS.computeIfAbsent(n2, n -> new ConcurrentLinkedQueue());
        IntBuffer intBuffer = (IntBuffer)concurrentLinkedQueue.poll();
        long l = (long)n2 * 4L;
        if (intBuffer == null) {
            intBuffer = MemoryUtil.memAllocInt((int)n2);
            INT_MISSES.increment();
            ALLOCATED_BYTES.add(l);
        } else {
            RETAINED_BYTES.addAndGet(-l);
            INT_HITS.increment();
            REUSED_BYTES.add(l);
        }
        intBuffer.clear();
        intBuffer.limit(n2);
        OpenCLHostBufferPool.lease(intBuffer, BufferKind.INT, l);
        return intBuffer;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean release(Buffer buffer) {
        BufferKind bufferKind;
        if (buffer == null) {
            return false;
        }
        Map<Buffer, BufferKind> map = LEASED;
        synchronized (map) {
            bufferKind = LEASED.remove(buffer);
        }
        if (bufferKind == null) {
            return false;
        }
        long l = bufferKind == BufferKind.INT ? (long)buffer.capacity() * 4L : (long)buffer.capacity();
        LEASED_BYTES.addAndGet(-l);
        LEASED_BUFFERS.decrementAndGet();
        RELEASES.increment();
        if (!OpenCLHostBufferPool.reserveRetained(l)) {
            DISCARDS.increment();
            MemoryUtil.memFree((Buffer)buffer);
            return true;
        }
        buffer.clear();
        if (bufferKind == BufferKind.INT) {
            INT_BUFFERS.computeIfAbsent(buffer.capacity(), n -> new ConcurrentLinkedQueue()).offer((IntBuffer)buffer);
        } else {
            BYTE_BUFFERS.computeIfAbsent(buffer.capacity(), n -> new ConcurrentLinkedQueue()).offer((ByteBuffer)buffer);
        }
        return true;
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
        long l = BYTE_HITS.sum() + INT_HITS.sum();
        long l2 = BYTE_MISSES.sum() + INT_MISSES.sum();
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] OpenCL host direct-buffer pool: byte=%d hits/%d misses, int=%d hits/%d misses, reused=%dMB, allocated=%dMB, releases=%d, discards=%d, leasedPeak=%d buffers/%dMB, retained=%d/%dMB.%n", BYTE_HITS.sum(), BYTE_MISSES.sum(), INT_HITS.sum(), INT_MISSES.sum(), REUSED_BYTES.sum() / 0x100000L, ALLOCATED_BYTES.sum() / 0x100000L, RELEASES.sum(), DISCARDS.sum(), MAX_LEASED_BUFFERS.get(), MAX_LEASED_BYTES.get() / 0x100000L, RETAINED_BYTES.get() / 0x100000L, MAX_RETAINED_BYTES / 0x100000L);
        if (l + l2 > 0L && RELEASES.sum() == 0L) {
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] OpenCL host buffer pool warning: allocations were observed without releases.%n", new Object[0]);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void lease(Buffer buffer, BufferKind bufferKind, long l) {
        Map<Buffer, BufferKind> map = LEASED;
        synchronized (map) {
            if (LEASED.put(buffer, bufferKind) != null) {
                throw new IllegalStateException("OpenCL host buffer leased twice");
            }
        }
        long l2 = LEASED_BYTES.addAndGet(l);
        int n = LEASED_BUFFERS.incrementAndGet();
        MAX_LEASED_BYTES.accumulateAndGet(l2, Math::max);
        MAX_LEASED_BUFFERS.accumulateAndGet(n, Math::max);
    }

    private static boolean reserveRetained(long l) {
        long l2;
        do {
            if ((l2 = RETAINED_BYTES.get()) + l <= MAX_RETAINED_BYTES) continue;
            return false;
        } while (!RETAINED_BYTES.compareAndSet(l2, l2 + l));
        return true;
    }

    private static long configuredRetainedBytes() {
        long l = Long.getLong("plaincraft.opencl.hostBufferPoolMiB", 256L);
        return Math.max(64L, Math.min(512L, l)) * 0x100000L;
    }

    private static enum BufferKind {
        BYTE,
        INT;

    }
}

