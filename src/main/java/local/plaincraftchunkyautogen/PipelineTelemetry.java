/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.DynamicPipelineWindow;

public final class PipelineTelemetry {
    private static final ThreadLocal<Long> OPENCL_BORROW_START = new ThreadLocal();
    private static final ThreadLocal<Long> OPENCL_EXECUTE_START = new ThreadLocal();
    private static final ThreadLocal<Long> OPENCL_PREPARE_START = new ThreadLocal();
    private static final ThreadLocal<Long> OPENCL_UPLOAD_SUBMIT_START = new ThreadLocal();
    private static final ThreadLocal<Long> OPENCL_KERNEL_SUBMIT_START = new ThreadLocal();
    private static final ThreadLocal<Long> OPENCL_READBACK_SUBMIT_START = new ThreadLocal();
    private static final ThreadLocal<Long> OPENCL_BIOME_COPY_START = new ThreadLocal();
    private static final ThreadLocal<Long> OPENCL_BLOCK_COPY_START = new ThreadLocal();
    private static final ThreadLocal<Long> CHUNK_STATUS_START = new ThreadLocal();
    private static final ConcurrentHashMap<Object, Long> CHUNK_FUTURES = new ConcurrentHashMap();
    private static final AtomicLong CHUNKY_ADMISSION_CALLS = new AtomicLong();
    private static final AtomicLong CHUNKY_ADMISSION_NANOS = new AtomicLong();
    private static final AtomicLong CHUNKY_SEMAPHORE_CALLS = new AtomicLong();
    private static final AtomicLong CHUNKY_SEMAPHORE_NANOS = new AtomicLong();
    private static final AtomicLong CHUNK_FUTURE_CALLS = new AtomicLong();
    private static final AtomicLong CHUNK_FUTURE_NANOS = new AtomicLong();
    private static final AtomicLong ALREADY_GENERATED = new AtomicLong();
    private static final AtomicLong CHUNK_STATUS_CALLS = new AtomicLong();
    private static final AtomicLong CHUNK_STATUS_NANOS = new AtomicLong();
    private static final AtomicLong CHUNK_STATUS_GENERATED = new AtomicLong();
    private static final AtomicLong FINAL_DRAIN_NANOS = new AtomicLong();
    private static final AtomicLong OPENCL_BORROW_CALLS = new AtomicLong();
    private static final AtomicLong OPENCL_BORROW_NANOS = new AtomicLong();
    private static final AtomicLong OPENCL_EXECUTE_CALLS = new AtomicLong();
    private static final AtomicLong OPENCL_DISPATCH_NANOS = new AtomicLong();
    private static final AtomicLong OPENCL_COMPLETE_NANOS = new AtomicLong();
    private static final AtomicLong OPENCL_PREPARE_CALLS = new AtomicLong();
    private static final AtomicLong OPENCL_PREPARE_NANOS = new AtomicLong();
    private static final AtomicLong OPENCL_UPLOAD_SUBMIT_CALLS = new AtomicLong();
    private static final AtomicLong OPENCL_UPLOAD_SUBMIT_NANOS = new AtomicLong();
    private static final AtomicLong OPENCL_KERNEL_SUBMIT_CALLS = new AtomicLong();
    private static final AtomicLong OPENCL_KERNEL_SUBMIT_NANOS = new AtomicLong();
    private static final AtomicLong OPENCL_READBACK_SUBMIT_CALLS = new AtomicLong();
    private static final AtomicLong OPENCL_READBACK_SUBMIT_NANOS = new AtomicLong();
    private static final AtomicLong OPENCL_BIOME_COPY_CALLS = new AtomicLong();
    private static final AtomicLong OPENCL_BIOME_COPY_NANOS = new AtomicLong();
    private static final AtomicLong OPENCL_BLOCK_COPY_CALLS = new AtomicLong();
    private static final AtomicLong OPENCL_BLOCK_COPY_NANOS = new AtomicLong();

    private PipelineTelemetry() {
    }

    public static void reset() {
        CHUNK_FUTURES.clear();
        CHUNKY_ADMISSION_CALLS.set(0L);
        CHUNKY_ADMISSION_NANOS.set(0L);
        CHUNKY_SEMAPHORE_CALLS.set(0L);
        CHUNKY_SEMAPHORE_NANOS.set(0L);
        CHUNK_FUTURE_CALLS.set(0L);
        CHUNK_FUTURE_NANOS.set(0L);
        ALREADY_GENERATED.set(0L);
        CHUNK_STATUS_CALLS.set(0L);
        CHUNK_STATUS_NANOS.set(0L);
        CHUNK_STATUS_GENERATED.set(0L);
        FINAL_DRAIN_NANOS.set(0L);
        OPENCL_BORROW_CALLS.set(0L);
        OPENCL_BORROW_NANOS.set(0L);
        OPENCL_EXECUTE_CALLS.set(0L);
        OPENCL_DISPATCH_NANOS.set(0L);
        OPENCL_COMPLETE_NANOS.set(0L);
        OPENCL_PREPARE_CALLS.set(0L);
        OPENCL_PREPARE_NANOS.set(0L);
        OPENCL_UPLOAD_SUBMIT_CALLS.set(0L);
        OPENCL_UPLOAD_SUBMIT_NANOS.set(0L);
        OPENCL_KERNEL_SUBMIT_CALLS.set(0L);
        OPENCL_KERNEL_SUBMIT_NANOS.set(0L);
        OPENCL_READBACK_SUBMIT_CALLS.set(0L);
        OPENCL_READBACK_SUBMIT_NANOS.set(0L);
        OPENCL_BIOME_COPY_CALLS.set(0L);
        OPENCL_BIOME_COPY_NANOS.set(0L);
        OPENCL_BLOCK_COPY_CALLS.set(0L);
        OPENCL_BLOCK_COPY_NANOS.set(0L);
    }

    public static void recordChunkyAdmission(long l) {
        CHUNKY_ADMISSION_CALLS.incrementAndGet();
        CHUNKY_ADMISSION_NANOS.addAndGet(Math.max(0L, l));
    }

    public static void recordChunkySemaphore(long l) {
        CHUNKY_SEMAPHORE_CALLS.incrementAndGet();
        CHUNKY_SEMAPHORE_NANOS.addAndGet(Math.max(0L, l));
    }

    public static void beginChunkFuture(Object object, boolean bl) {
        if (bl) {
            ALREADY_GENERATED.incrementAndGet();
        } else if (object != null) {
            CHUNK_FUTURES.put(object, System.nanoTime());
        }
    }

    public static void finishChunkFuture(Object object) {
        Long l;
        Long l2 = l = object == null ? null : CHUNK_FUTURES.remove(object);
        if (l != null) {
            long l3 = System.nanoTime() - l;
            CHUNK_FUTURE_CALLS.incrementAndGet();
            CHUNK_FUTURE_NANOS.addAndGet(l3);
            DynamicPipelineWindow.onChunkCompleted(l3);
        }
    }

    public static void recordFinalDrain(long l) {
        FINAL_DRAIN_NANOS.addAndGet(Math.max(0L, l));
    }

    public static void beginChunkStatusQuery() {
        if (Thread.currentThread().getName().startsWith("Chunky-")) {
            CHUNK_STATUS_START.set(System.nanoTime());
        }
    }

    public static void finishChunkStatusQuery(CompletableFuture<Boolean> completableFuture) {
        Long l = CHUNK_STATUS_START.get();
        CHUNK_STATUS_START.remove();
        if (l == null || completableFuture == null) {
            return;
        }
        completableFuture.whenComplete((bl, throwable) -> {
            CHUNK_STATUS_CALLS.incrementAndGet();
            CHUNK_STATUS_NANOS.addAndGet(System.nanoTime() - l);
            if (Boolean.TRUE.equals(bl)) {
                CHUNK_STATUS_GENERATED.incrementAndGet();
            }
        });
    }

    public static void beginOpenCLBorrow() {
        OPENCL_BORROW_START.set(System.nanoTime());
    }

    public static void finishOpenCLBorrow() {
        Long l = OPENCL_BORROW_START.get();
        OPENCL_BORROW_START.remove();
        if (l != null) {
            OPENCL_BORROW_CALLS.incrementAndGet();
            OPENCL_BORROW_NANOS.addAndGet(System.nanoTime() - l);
        }
    }

    public static void beginOpenCLExecute() {
        OPENCL_EXECUTE_START.set(System.nanoTime());
    }

    public static void beginOpenCLPrepare() {
        OPENCL_PREPARE_START.set(System.nanoTime());
    }

    public static void finishOpenCLPrepare() {
        PipelineTelemetry.recordPhase(OPENCL_PREPARE_START, OPENCL_PREPARE_CALLS, OPENCL_PREPARE_NANOS);
    }

    public static void beginOpenCLUploadSubmit() {
        OPENCL_UPLOAD_SUBMIT_START.set(System.nanoTime());
    }

    public static void finishOpenCLUploadSubmit() {
        PipelineTelemetry.recordPhase(OPENCL_UPLOAD_SUBMIT_START, OPENCL_UPLOAD_SUBMIT_CALLS, OPENCL_UPLOAD_SUBMIT_NANOS);
    }

    public static void beginOpenCLKernelSubmit() {
        OPENCL_KERNEL_SUBMIT_START.set(System.nanoTime());
    }

    public static void finishOpenCLKernelSubmit() {
        PipelineTelemetry.recordPhase(OPENCL_KERNEL_SUBMIT_START, OPENCL_KERNEL_SUBMIT_CALLS, OPENCL_KERNEL_SUBMIT_NANOS);
    }

    public static void beginOpenCLReadbackSubmit() {
        OPENCL_READBACK_SUBMIT_START.set(System.nanoTime());
    }

    public static void finishOpenCLReadbackSubmit() {
        PipelineTelemetry.recordPhase(OPENCL_READBACK_SUBMIT_START, OPENCL_READBACK_SUBMIT_CALLS, OPENCL_READBACK_SUBMIT_NANOS);
    }

    public static void beginOpenCLBiomeCopy() {
        OPENCL_BIOME_COPY_START.set(System.nanoTime());
    }

    public static void finishOpenCLBiomeCopy() {
        PipelineTelemetry.recordPhase(OPENCL_BIOME_COPY_START, OPENCL_BIOME_COPY_CALLS, OPENCL_BIOME_COPY_NANOS);
    }

    public static void beginOpenCLBlockCopy() {
        OPENCL_BLOCK_COPY_START.set(System.nanoTime());
    }

    public static void finishOpenCLBlockCopy() {
        PipelineTelemetry.recordPhase(OPENCL_BLOCK_COPY_START, OPENCL_BLOCK_COPY_CALLS, OPENCL_BLOCK_COPY_NANOS);
    }

    public static void finishOpenCLExecute(CompletableFuture<?> completableFuture) {
        Long l = OPENCL_EXECUTE_START.get();
        OPENCL_EXECUTE_START.remove();
        if (l == null) {
            return;
        }
        OPENCL_EXECUTE_CALLS.incrementAndGet();
        long l2 = System.nanoTime() - l;
        OPENCL_DISPATCH_NANOS.addAndGet(l2);
        DynamicPipelineWindow.onOpenClDispatched(l2);
        if (completableFuture != null) {
            completableFuture.whenComplete((object, throwable) -> {
                long l2 = System.nanoTime() - l;
                OPENCL_COMPLETE_NANOS.addAndGet(l2);
                DynamicPipelineWindow.onOpenClCompleted(l2);
            });
        }
    }

    public static void log() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Unified pipeline telemetry: chunkyAdmission=%d/%.1fms, semaphore=%d/%.1fms, statusQuery=%d/%.1fms/%d generated, chunkFuture=%d/%.1fms, existing=%d, finalDrain=%.1fms, openclBorrow=%d/%.1fms, openclExecute=%d dispatch/%.1fms complete/%.1fms, pendingChunkFutures=%d.%n", CHUNKY_ADMISSION_CALLS.get(), PipelineTelemetry.millis(CHUNKY_ADMISSION_NANOS.get()), CHUNKY_SEMAPHORE_CALLS.get(), PipelineTelemetry.millis(CHUNKY_SEMAPHORE_NANOS.get()), CHUNK_STATUS_CALLS.get(), PipelineTelemetry.millis(CHUNK_STATUS_NANOS.get()), CHUNK_STATUS_GENERATED.get(), CHUNK_FUTURE_CALLS.get(), PipelineTelemetry.millis(CHUNK_FUTURE_NANOS.get()), ALREADY_GENERATED.get(), PipelineTelemetry.millis(FINAL_DRAIN_NANOS.get()), OPENCL_BORROW_CALLS.get(), PipelineTelemetry.millis(OPENCL_BORROW_NANOS.get()), OPENCL_EXECUTE_CALLS.get(), PipelineTelemetry.millis(OPENCL_DISPATCH_NANOS.get()), PipelineTelemetry.millis(OPENCL_COMPLETE_NANOS.get()), CHUNK_FUTURES.size());
        long l = OPENCL_BIOME_COPY_NANOS.get() + OPENCL_BLOCK_COPY_NANOS.get();
        long l2 = Math.max(0L, OPENCL_COMPLETE_NANOS.get() - OPENCL_DISPATCH_NANOS.get() - l);
        long l3 = OPENCL_UPLOAD_SUBMIT_NANOS.get() + OPENCL_KERNEL_SUBMIT_NANOS.get() + OPENCL_READBACK_SUBMIT_NANOS.get();
        long l4 = Math.max(0L, OPENCL_DISPATCH_NANOS.get() - l3);
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] OpenCL phase telemetry: cpuPrepare=%d/%.1fms, uploadSubmit=%d/%.1fms, kernelSubmit=%d/%.1fms, readbackSubmit=%d/%.1fms, dispatchOther=%.1fms, gpuAwaitEstimate=%.1fms, biomeCopy=%d/%.1fms, blockCopy=%d/%.1fms.%n", OPENCL_PREPARE_CALLS.get(), PipelineTelemetry.millis(OPENCL_PREPARE_NANOS.get()), OPENCL_UPLOAD_SUBMIT_CALLS.get(), PipelineTelemetry.millis(OPENCL_UPLOAD_SUBMIT_NANOS.get()), OPENCL_KERNEL_SUBMIT_CALLS.get(), PipelineTelemetry.millis(OPENCL_KERNEL_SUBMIT_NANOS.get()), OPENCL_READBACK_SUBMIT_CALLS.get(), PipelineTelemetry.millis(OPENCL_READBACK_SUBMIT_NANOS.get()), PipelineTelemetry.millis(l4), PipelineTelemetry.millis(l2), OPENCL_BIOME_COPY_CALLS.get(), PipelineTelemetry.millis(OPENCL_BIOME_COPY_NANOS.get()), OPENCL_BLOCK_COPY_CALLS.get(), PipelineTelemetry.millis(OPENCL_BLOCK_COPY_NANOS.get()));
        DynamicPipelineWindow.logTelemetry();
    }

    public static long chunkyAdmissionCalls() {
        return CHUNKY_ADMISSION_CALLS.get();
    }

    public static long chunkySemaphoreCalls() {
        return CHUNKY_SEMAPHORE_CALLS.get();
    }

    public static long chunkFutureCalls() {
        return CHUNK_FUTURE_CALLS.get();
    }

    public static int pendingChunkFutures() {
        return CHUNK_FUTURES.size();
    }

    static long openClPrepareCalls() {
        return OPENCL_PREPARE_CALLS.get();
    }

    static long openClUploadSubmitCalls() {
        return OPENCL_UPLOAD_SUBMIT_CALLS.get();
    }

    static long openClKernelSubmitCalls() {
        return OPENCL_KERNEL_SUBMIT_CALLS.get();
    }

    static long openClReadbackSubmitCalls() {
        return OPENCL_READBACK_SUBMIT_CALLS.get();
    }

    static long openClBiomeCopyCalls() {
        return OPENCL_BIOME_COPY_CALLS.get();
    }

    static long openClBlockCopyCalls() {
        return OPENCL_BLOCK_COPY_CALLS.get();
    }

    private static void recordPhase(ThreadLocal<Long> threadLocal, AtomicLong atomicLong, AtomicLong atomicLong2) {
        Long l = threadLocal.get();
        threadLocal.remove();
        if (l != null) {
            atomicLong.incrementAndGet();
            atomicLong2.addAndGet(Math.max(0L, System.nanoTime() - l));
        }
    }

    private static double millis(long l) {
        return (double)l / 1000000.0;
    }
}

