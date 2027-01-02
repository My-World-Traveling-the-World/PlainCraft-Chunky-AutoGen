package local.plaincraftchunkyautogen;

import java.util.Arrays;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** 每个摄取服务独立编号，额外空间只随同时执行的任务数增长。 */
public final class VoxyIngestProgress {
   private static final AtomicReference<VoxyIngestProgress> CURRENT = new AtomicReference<>();
   final VoxyChunkReleaseGate releaseGate = new VoxyChunkReleaseGate();
   // 采样期间可能切换服务，迟到的样本只属于原队列。
   final AtomicBoolean burstActive = new AtomicBoolean();
   volatile int observedJobs;
   private long submitted;
   private long claimed;
   private long completed;
   private long[] running = new long[16];
   private int count;
   private int stolen;
   private volatile int outstanding;
   private volatile boolean closed;

   static VoxyIngestProgress current() {
      return CURRENT.get();
   }

   /** Called by C2ME's NoTickVD producer. Never query the live service under a worker lock. */
   public static boolean backlogHigh() {
      VoxyIngestProgress jobs = CURRENT.get();
      if (jobs == null) return false;
      int remaining = jobs.outstanding;
      return remaining >= VoxyChunkyBackpressure.highWatermarkSections()
            || remaining > VoxyChunkyBackpressure.resumeWatermarkSections() && jobs.burstActive.get();
   }

   synchronized void activate() {
      if (!closed) CURRENT.set(this);
   }

   // Voxy 0.2.15 的三个提交点都是 add 后另调 execute。只锁住真实队列操作和编号，
   // 防止生产者在两步之间切换，或消费者在 pop 返回后切换导致编号颠倒。
   public synchronized boolean add(ConcurrentLinkedDeque<Object> queue, Object job) {
      boolean added = queue.add(job);
      if (added && !closed) {
         if (CURRENT.get() == null) CURRENT.compareAndSet(null, this);
         submitted++;
         outstanding++;
         VoxyIngestBatchScheduler.recordSubmission();
      }
      return added;
   }

   public synchronized Object pop(ConcurrentLinkedDeque<?> queue) {
      // 自己的排空线程可能已从 Service 取走许可，但尚未进入 processJob。
      boolean reserved = stolen != 0 && VoxyIngestBatchScheduler.draining();
      if (reserved) stolen--;
      Object job = queue.pop();
      if ((!closed || reserved) && claimed < submitted) {
         if (count == running.length) running = Arrays.copyOf(running, running.length * 2);
         running[count++] = ++claimed;
         VoxyIngestBatchScheduler.processClaimed(claimed);
      }
      return job;
   }

   synchronized boolean steal(Object service) {
      if (closed || !VoxyIngestBatchScheduler.steal(service)) return false;
      stolen++;
      return true;
   }

   synchronized void finish(long sequence, boolean success) {
      for (int i = 0; i < count; i++) {
         if (running[i] == sequence) {
            running[i] = running[--count];
            outstanding--;
            if (success) completed++;
            return;
         }
      }
   }

   synchronized long submitted() {
      return submitted;
   }

   synchronized long completed() {
      return completed;
   }

   synchronized boolean settled(long target) {
      if (claimed < target && (!closed || stolen != 0)) return false;
      for (int i = 0; i < count; i++) {
         if (running[i] <= target) return false;
      }
      return true;
   }

   int outstanding() {
      return outstanding;
   }

   boolean closed() {
      return closed;
   }

   /** 退出时注销未领取的任务，包括 add 与 execute 之间尚无许可的任务。 */
   synchronized long close() {
      if (closed) return 0L;
      closed = true;
      CURRENT.compareAndSet(this, null);
      outstanding = stolen + count;
      return Math.max(0L, submitted - claimed - stolen);
   }
}
