package local.plaincraftchunkyautogen;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class PipelineTelemetry {
   private static final ThreadLocal<Long> OPENCL_BORROW_START = new ThreadLocal<>();
   private static final ThreadLocal<Long> OPENCL_EXECUTE_START = new ThreadLocal<>();
   private static final ThreadLocal<Long> OPENCL_PREPARE_START = new ThreadLocal<>();
   private static final ThreadLocal<Long> OPENCL_UPLOAD_SUBMIT_START = new ThreadLocal<>();
   private static final ThreadLocal<Long> OPENCL_KERNEL_SUBMIT_START = new ThreadLocal<>();
   private static final ThreadLocal<Long> OPENCL_READBACK_SUBMIT_START = new ThreadLocal<>();
   private static final ThreadLocal<Long> OPENCL_BIOME_COPY_START = new ThreadLocal<>();
   private static final ThreadLocal<Long> OPENCL_BLOCK_COPY_START = new ThreadLocal<>();
   private static final ThreadLocal<Long> CHUNK_STATUS_START = new ThreadLocal<>();
   private static final ConcurrentHashMap<Object, Long> CHUNK_FUTURES = new ConcurrentHashMap<>();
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

   public static void recordChunkyAdmission(long var0) {
      CHUNKY_ADMISSION_CALLS.incrementAndGet();
      CHUNKY_ADMISSION_NANOS.addAndGet(Math.max(0L, var0));
   }

   public static void recordChunkySemaphore(long var0) {
      CHUNKY_SEMAPHORE_CALLS.incrementAndGet();
      CHUNKY_SEMAPHORE_NANOS.addAndGet(Math.max(0L, var0));
   }

   public static void beginChunkFuture(Object var0, boolean var1) {
      if (var1) {
         ALREADY_GENERATED.incrementAndGet();
      } else if (var0 != null) {
         CHUNK_FUTURES.put(var0, System.nanoTime());
      }
   }

   public static void finishChunkFuture(Object var0) {
      Long var1 = var0 == null ? null : CHUNK_FUTURES.remove(var0);
      if (var1 != null) {
         long var2 = System.nanoTime() - var1;
         CHUNK_FUTURE_CALLS.incrementAndGet();
         CHUNK_FUTURE_NANOS.addAndGet(var2);
         DynamicPipelineWindow.onChunkCompleted(var2);
      }
   }

   public static void recordFinalDrain(long var0) {
      FINAL_DRAIN_NANOS.addAndGet(Math.max(0L, var0));
   }

   public static void beginChunkStatusQuery() {
      if (Thread.currentThread().getName().startsWith("Chunky-")) {
         CHUNK_STATUS_START.set(System.nanoTime());
      }
   }

   public static void finishChunkStatusQuery(CompletableFuture<Boolean> var0) {
      Long var1 = CHUNK_STATUS_START.get();
      CHUNK_STATUS_START.remove();
      if (var1 != null && var0 != null) {
         var0.whenComplete((var1x, var2) -> {
            CHUNK_STATUS_CALLS.incrementAndGet();
            CHUNK_STATUS_NANOS.addAndGet(System.nanoTime() - var1);
            if (Boolean.TRUE.equals(var1x)) {
               CHUNK_STATUS_GENERATED.incrementAndGet();
            }
         });
      }
   }

   public static void beginOpenCLBorrow() {
      OPENCL_BORROW_START.set(System.nanoTime());
   }

   public static void finishOpenCLBorrow() {
      Long var0 = OPENCL_BORROW_START.get();
      OPENCL_BORROW_START.remove();
      if (var0 != null) {
         OPENCL_BORROW_CALLS.incrementAndGet();
         OPENCL_BORROW_NANOS.addAndGet(System.nanoTime() - var0);
      }
   }

   public static void beginOpenCLExecute() {
      OPENCL_EXECUTE_START.set(System.nanoTime());
   }

   public static void beginOpenCLPrepare() {
      OPENCL_PREPARE_START.set(System.nanoTime());
   }

   public static void finishOpenCLPrepare() {
      recordPhase(OPENCL_PREPARE_START, OPENCL_PREPARE_CALLS, OPENCL_PREPARE_NANOS);
   }

   public static void beginOpenCLUploadSubmit() {
      OPENCL_UPLOAD_SUBMIT_START.set(System.nanoTime());
   }

   public static void finishOpenCLUploadSubmit() {
      recordPhase(OPENCL_UPLOAD_SUBMIT_START, OPENCL_UPLOAD_SUBMIT_CALLS, OPENCL_UPLOAD_SUBMIT_NANOS);
   }

   public static void beginOpenCLKernelSubmit() {
      OPENCL_KERNEL_SUBMIT_START.set(System.nanoTime());
   }

   public static void finishOpenCLKernelSubmit() {
      recordPhase(OPENCL_KERNEL_SUBMIT_START, OPENCL_KERNEL_SUBMIT_CALLS, OPENCL_KERNEL_SUBMIT_NANOS);
   }

   public static void beginOpenCLReadbackSubmit() {
      OPENCL_READBACK_SUBMIT_START.set(System.nanoTime());
   }

   public static void finishOpenCLReadbackSubmit() {
      recordPhase(OPENCL_READBACK_SUBMIT_START, OPENCL_READBACK_SUBMIT_CALLS, OPENCL_READBACK_SUBMIT_NANOS);
   }

   public static void beginOpenCLBiomeCopy() {
      OPENCL_BIOME_COPY_START.set(System.nanoTime());
   }

   public static void finishOpenCLBiomeCopy() {
      recordPhase(OPENCL_BIOME_COPY_START, OPENCL_BIOME_COPY_CALLS, OPENCL_BIOME_COPY_NANOS);
   }

   public static void beginOpenCLBlockCopy() {
      OPENCL_BLOCK_COPY_START.set(System.nanoTime());
   }

   public static void finishOpenCLBlockCopy() {
      recordPhase(OPENCL_BLOCK_COPY_START, OPENCL_BLOCK_COPY_CALLS, OPENCL_BLOCK_COPY_NANOS);
   }

   public static void finishOpenCLExecute(CompletableFuture<?> var0) {
      Long var1 = OPENCL_EXECUTE_START.get();
      OPENCL_EXECUTE_START.remove();
      if (var1 != null) {
         OPENCL_EXECUTE_CALLS.incrementAndGet();
         long var2 = System.nanoTime() - var1;
         OPENCL_DISPATCH_NANOS.addAndGet(var2);
         DynamicPipelineWindow.onOpenClDispatched(var2);
         if (var0 != null) {
            var0.whenComplete((var1x, var2x) -> {
               long var3 = System.nanoTime() - var1;
               OPENCL_COMPLETE_NANOS.addAndGet(var3);
               DynamicPipelineWindow.onOpenClCompleted(var3);
            });
         }
      }
   }

   public static void log() {
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] Unified pipeline telemetry: chunkyAdmission=%d/%.1fms, semaphore=%d/%.1fms, statusQuery=%d/%.1fms/%d generated, chunkFuture=%d/%.1fms, existing=%d, finalDrain=%.1fms, openclBorrow=%d/%.1fms, openclExecute=%d dispatch/%.1fms complete/%.1fms, pendingChunkFutures=%d.%n",
         CHUNKY_ADMISSION_CALLS.get(),
         millis(CHUNKY_ADMISSION_NANOS.get()),
         CHUNKY_SEMAPHORE_CALLS.get(),
         millis(CHUNKY_SEMAPHORE_NANOS.get()),
         CHUNK_STATUS_CALLS.get(),
         millis(CHUNK_STATUS_NANOS.get()),
         CHUNK_STATUS_GENERATED.get(),
         CHUNK_FUTURE_CALLS.get(),
         millis(CHUNK_FUTURE_NANOS.get()),
         ALREADY_GENERATED.get(),
         millis(FINAL_DRAIN_NANOS.get()),
         OPENCL_BORROW_CALLS.get(),
         millis(OPENCL_BORROW_NANOS.get()),
         OPENCL_EXECUTE_CALLS.get(),
         millis(OPENCL_DISPATCH_NANOS.get()),
         millis(OPENCL_COMPLETE_NANOS.get()),
         CHUNK_FUTURES.size()
      );
      long var0 = OPENCL_BIOME_COPY_NANOS.get() + OPENCL_BLOCK_COPY_NANOS.get();
      long var2 = Math.max(0L, OPENCL_COMPLETE_NANOS.get() - OPENCL_DISPATCH_NANOS.get() - var0);
      long var4 = OPENCL_UPLOAD_SUBMIT_NANOS.get() + OPENCL_KERNEL_SUBMIT_NANOS.get() + OPENCL_READBACK_SUBMIT_NANOS.get();
      long var6 = Math.max(0L, OPENCL_DISPATCH_NANOS.get() - var4);
      DiagnosticLog.infof(
         "[PlainCraft Chunky AutoGen] OpenCL phase telemetry: cpuPrepare=%d/%.1fms, uploadSubmit=%d/%.1fms, kernelSubmit=%d/%.1fms, readbackSubmit=%d/%.1fms, dispatchOther=%.1fms, gpuAwaitEstimate=%.1fms, biomeCopy=%d/%.1fms, blockCopy=%d/%.1fms.%n",
         OPENCL_PREPARE_CALLS.get(),
         millis(OPENCL_PREPARE_NANOS.get()),
         OPENCL_UPLOAD_SUBMIT_CALLS.get(),
         millis(OPENCL_UPLOAD_SUBMIT_NANOS.get()),
         OPENCL_KERNEL_SUBMIT_CALLS.get(),
         millis(OPENCL_KERNEL_SUBMIT_NANOS.get()),
         OPENCL_READBACK_SUBMIT_CALLS.get(),
         millis(OPENCL_READBACK_SUBMIT_NANOS.get()),
         millis(var6),
         millis(var2),
         OPENCL_BIOME_COPY_CALLS.get(),
         millis(OPENCL_BIOME_COPY_NANOS.get()),
         OPENCL_BLOCK_COPY_CALLS.get(),
         millis(OPENCL_BLOCK_COPY_NANOS.get())
      );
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

   private static void recordPhase(ThreadLocal<Long> var0, AtomicLong var1, AtomicLong var2) {
      Long var3 = (Long)var0.get();
      var0.remove();
      if (var3 != null) {
         var1.incrementAndGet();
         var2.addAndGet(Math.max(0L, System.nanoTime() - var3));
      }
   }

   private static double millis(long var0) {
      return (double)var0 / 1000000.0;
   }
}
