package local.plaincraftchunkyautogen;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/** 共用一次轮询等待 Voxy 摄取，区块票始终由 Chunky 原来的服务器回调释放。 */
public final class VoxyChunkReleaseGate {
   private static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(3);
   private static final ScheduledExecutorService CHECKER = Executors.newSingleThreadScheduledExecutor(
      Thread.ofPlatform().daemon().name("PlainCraft Voxy chunk release gate").factory());
   private static final ConcurrentLinkedQueue<Pending> PENDING = new ConcurrentLinkedQueue<>();
   private static final AtomicBoolean CHECK_SCHEDULED = new AtomicBoolean();

   private VoxyChunkReleaseGate() {
   }

   public static BiConsumer<Void, Throwable> afterIngest(BiConsumer<Void, Throwable> release, Executor server) {
      return (result, failure) -> {
         long target = VoxyIngestBatchScheduler.submittedWatermark();
         if (failure != null || VoxyIngestBatchScheduler.completed(target)) {
            release.accept(result, failure);
            return;
         }
         PENDING.add(new Pending(target, System.nanoTime() + TIMEOUT_NANOS, server, release));
         scheduleCheck();
      };
   }

   private static void scheduleCheck() {
      if (CHECK_SCHEDULED.compareAndSet(false, true)) {
         CHECKER.schedule(VoxyChunkReleaseGate::drain, 5, TimeUnit.MILLISECONDS);
      }
   }

   private static void drain() {
      try {
         // 每张票只等提交时已有的工作，后续区块不会延长它的等待。
         while (true) {
            Pending next = PENDING.peek();
            if (next == null || !next.ready(System.nanoTime())) {
               return;
            }
            PENDING.remove();
            try {
               next.server.execute(() -> next.release.accept(null, null));
            } catch (RejectedExecutionException stopped) {
               // 停服后区块管理器由世界关闭流程回收，计时线程不能直接操作世界。
               System.err.println("[PlainCraft Chunky AutoGen] 服务器已停止接收区块释放回调 " + stopped);
            }
         }
      } finally {
         CHECK_SCHEDULED.set(false);
         if (!PENDING.isEmpty()) {
            scheduleCheck();
         }
      }
   }

   private record Pending(long target, long deadline, Executor server, BiConsumer<Void, Throwable> release) {
      boolean ready(long now) {
         return VoxyIngestBatchScheduler.completed(target) || now - deadline >= 0;
      }
   }
}
