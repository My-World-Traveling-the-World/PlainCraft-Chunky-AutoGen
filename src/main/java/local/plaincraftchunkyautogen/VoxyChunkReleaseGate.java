package local.plaincraftchunkyautogen;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/** 各摄取服务只轮询自己的队首，共用一个检查线程，仍由原服务器回调释放区块票。 */
public final class VoxyChunkReleaseGate {
   private static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(3);
   private static final ScheduledExecutorService CHECKER = Executors.newSingleThreadScheduledExecutor(
      Thread.ofPlatform().daemon().name("PlainCraft Voxy chunk release gate").factory());
   private final ConcurrentLinkedQueue<Pending> pending = new ConcurrentLinkedQueue<>();
   private final AtomicBoolean checkScheduled = new AtomicBoolean();

   VoxyChunkReleaseGate() {
   }

   public static BiConsumer<Void, Throwable> afterIngest(BiConsumer<Void, Throwable> release, Executor server) {
      return (result, failure) -> {
         VoxyIngestProgress jobs = VoxyIngestProgress.current();
         long target = jobs == null ? 0 : jobs.submitted();
         if (failure != null || jobs == null || jobs.settled(target)) {
            release.accept(result, failure);
            return;
         }
         jobs.releaseGate.pending.add(new Pending(jobs, target, System.nanoTime() + TIMEOUT_NANOS, server, release));
         jobs.releaseGate.scheduleCheck();
      };
   }

   private void scheduleCheck() {
      if (checkScheduled.compareAndSet(false, true)) {
         CHECKER.schedule(this::drain, 5, TimeUnit.MILLISECONDS);
      }
   }

   private void drain() {
      try {
         // 每张票只等提交时已有的工作，后续区块不会延长它的等待。
         while (true) {
            Pending next = pending.peek();
            if (next == null || !next.ready(System.nanoTime())) {
               return;
            }
            pending.remove();
            try {
               next.server.execute(() -> next.release.accept(null, null));
            } catch (RejectedExecutionException stopped) {
               // 停服后区块管理器由世界关闭流程回收，计时线程不能直接操作世界。
               System.err.println("[PlainCraft Chunky AutoGen] 服务器已停止接收区块释放回调 " + stopped);
            }
         }
      } finally {
         checkScheduled.set(false);
         if (!pending.isEmpty()) {
            scheduleCheck();
         }
      }
   }

   private record Pending(VoxyIngestProgress jobs, long target, long deadline, Executor server,
                          BiConsumer<Void, Throwable> release) {
      boolean ready(long now) {
         return jobs.settled(target) || now - deadline >= 0;
      }
   }
}
