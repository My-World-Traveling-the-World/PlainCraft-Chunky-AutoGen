package local.plaincraftchunkyautogen;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;

public final class ChunkyStallWatchdog {
   private static final long NOTICE_NANOS = 15000000000L;
   private static final long DIAGNOSTIC_NANOS = 30000000000L;
   private static final long SAFETY_PAUSE_NANOS = 60000000000L;
   private static final long LOG_INTERVAL_NANOS = 5000000000L;
   private static final long POLL_NANOS = 250000L;
   private static final int COMPLETION_SLOT_RESERVE = 2;
   private static final AtomicInteger ACTIVE_TASKS = new AtomicInteger();
   private static final AtomicInteger IN_FLIGHT = new AtomicInteger();
   private static final AtomicLong COMPLETED = new AtomicLong();
   private static final Set<Thread> WAITERS = ConcurrentHashMap.newKeySet();
   private static volatile long taskCreatedNanos;
   private static volatile long firstFutureNanos;
   private static volatile long lastCompletionNanos;
   private static volatile long oldestFutureNanos;
   private static volatile long lastLogNanos;
   private static volatile boolean armed;
   private static volatile boolean diagnosticLogged;
   private static volatile boolean safetyPauseLogged;

   private ChunkyStallWatchdog() {
   }

   public static void onTaskStart() {
      if (ACTIVE_TASKS.getAndIncrement() == 0) {
         taskCreatedNanos = System.nanoTime();
         firstFutureNanos = 0L;
         lastCompletionNanos = 0L;
         oldestFutureNanos = 0L;
         lastLogNanos = 0L;
         armed = false;
         diagnosticLogged = false;
         safetyPauseLogged = false;
         IN_FLIGHT.set(0);
         COMPLETED.set(0L);
         System.out.println("[PlainCraft Chunky AutoGen] Stall watchdog reset; external waits are ignored until the first Chunk Future is submitted.");
      }
   }

   public static void onTaskEnd() {
      if (ACTIVE_TASKS.updateAndGet(var0 -> Math.max(0, var0 - 1)) == 0) {
         armed = false;
         IN_FLIGHT.set(0);
         oldestFutureNanos = 0L;
         unparkWaiters();
      }
   }

   public static void onFutureStarted() {
      long var0 = System.nanoTime();
      if (!armed) {
         synchronized (ChunkyStallWatchdog.class) {
            if (!armed) {
               firstFutureNanos = var0;
               lastCompletionNanos = var0;
               oldestFutureNanos = var0;
               lastLogNanos = 0L;
               diagnosticLogged = false;
               safetyPauseLogged = false;
               armed = true;
               long var3 = Math.max(0L, var0 - taskCreatedNanos) / 1000000L;
               System.out
                  .println(
                     "[PlainCraft Chunky AutoGen] Stall watchdog armed on first Future; ignored pre-start wait="
                        + var3
                        + "ms, notice=15s, diagnostic=30s, safety-pause=60s."
                  );
            }
         }
      }

      if (IN_FLIGHT.getAndIncrement() == 0) {
         oldestFutureNanos = var0;
      }
   }

   public static void onFutureCompleted() {
      long var0 = System.nanoTime();
      lastCompletionNanos = var0;
      COMPLETED.incrementAndGet();
      int var2 = IN_FLIGHT.updateAndGet(var0x -> Math.max(0, var0x - 1));
      if (var2 == 0) {
         oldestFutureNanos = 0L;
      }

      if (diagnosticLogged || safetyPauseLogged) {
         System.out.println("[PlainCraft Chunky AutoGen] Stall watchdog recovered; normal adaptive admission resumes immediately.");
      }

      diagnosticLogged = false;
      safetyPauseLogged = false;
      lastLogNanos = 0L;
      unparkWaiters();
   }

   public static void awaitAdmission() throws InterruptedException {
      while (ACTIVE_TASKS.get() > 0) {
         if (!armed) {
            return;
         }

         long var0 = System.nanoTime();
         int var2 = IN_FLIGHT.get();
         long var3 = COMPLETED.get() == 0L ? oldestFutureNanos : lastCompletionNanos;
         long var5 = var3 == 0L ? 0L : Math.max(0L, var0 - var3);
         int var7 = levelForTest(var5, var2);
         if (var7 > 0) {
            logStall(var0, var5, var2, var7);
         }

         if (var7 < 3) {
            return;
         }

         if (Thread.interrupted()) {
            throw new InterruptedException();
         }

         Thread var8 = Thread.currentThread();
         WAITERS.add(var8);

         try {
            LockSupport.parkNanos(250000L);
         } finally {
            WAITERS.remove(var8);
         }
      }
   }

   public static int reserveCompletionSlots(int var0) {
      return var0 <= 4 ? var0 : Math.max(4, var0 - 2);
   }

   public static int currentInFlight() {
      return IN_FLIGHT.get();
   }

   static int levelForTest(long var0, int var2) {
      if (var2 <= 0 || var0 < 15000000000L) {
         return 0;
      } else if (var0 >= 60000000000L) {
         return 3;
      } else {
         return var0 >= 30000000000L ? 2 : 1;
      }
   }

   private static void logStall(long var0, long var2, int var4, int var5) {
      if (var0 - lastLogNanos >= 5000000000L) {
         lastLogNanos = var0;
         long var6 = oldestFutureNanos == 0L ? 0L : Math.max(0L, var0 - oldestFutureNanos);
         String var8 = var5 >= 3 ? "new admissions paused" : "diagnostic only; admissions remain open";
         System.err
            .println(
               "[PlainCraft Chunky AutoGen] Stall watchdog level="
                  + var5
                  + ", idleMs="
                  + var2 / 1000000L
                  + ", oldestFutureMs="
                  + var6 / 1000000L
                  + ", firstFutureAgeMs="
                  + Math.max(0L, var0 - firstFutureNanos) / 1000000L
                  + ", completed="
                  + COMPLETED.get()
                  + ", inFlight="
                  + var4
                  + "; "
                  + var8
                  + "."
            );
      }

      if (var5 >= 2 && !diagnosticLogged) {
         diagnosticLogged = true;
         logThreadSnapshot();
      }

      if (var5 >= 3 && !safetyPauseLogged) {
         safetyPauseLogged = true;
         System.err.println("[PlainCraft Chunky AutoGen] Stall watchdog safety pause active after 60s without a completed Future.");
      }
   }

   private static void logThreadSnapshot() {
      ThreadMXBean var0 = ManagementFactory.getThreadMXBean();
      ThreadInfo[] var1 = var0.getThreadInfo(var0.getAllThreadIds(), 3);
      int var2 = 0;
      int var3 = 0;
      int var4 = 0;
      int var5 = 0;
      StringBuilder var6 = new StringBuilder();
      int var7 = 0;

      for (ThreadInfo var11 : var1) {
         if (var11 != null) {
            switch (var11.getThreadState()) {
               case RUNNABLE:
                  var2++;
                  break;
               case BLOCKED:
                  var3++;
                  break;
               case WAITING:
                  var4++;
                  break;
               case TIMED_WAITING:
                  var5++;
            }

            String var12 = var11.getThreadName();
            if (var7 < 24 && isImportant(var12)) {
               var6.append(" | ").append(var12).append('=').append(var11.getThreadState());
               if (var11.getStackTrace().length > 0) {
                  var6.append('@').append(var11.getStackTrace()[0]);
               }

               var7++;
            }
         }
      }

      System.err
         .println(
            "[PlainCraft Chunky AutoGen] Stall thread snapshot: runnable="
               + var2
               + ", blocked="
               + var3
               + ", waiting="
               + var4
               + ", timedWaiting="
               + var5
               + ", tracked="
               + var1.length
               + var6
         );
   }

   private static boolean isImportant(String var0) {
      return var0.contains("c2me")
         || var0.contains("Chunky")
         || var0.contains("Voxy")
         || var0.contains("Chunk Render")
         || var0.contains("Server thread")
         || var0.contains("ForkJoin");
   }

   private static void unparkWaiters() {
      for (Thread var1 : WAITERS) {
         LockSupport.unpark(var1);
      }
   }
}
