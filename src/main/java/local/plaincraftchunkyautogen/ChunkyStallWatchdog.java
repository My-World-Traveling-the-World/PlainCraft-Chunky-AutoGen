/*
 * Decompiled with CFR 0.152.
 */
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
        if (ACTIVE_TASKS.updateAndGet(n -> Math.max(0, n - 1)) == 0) {
            armed = false;
            IN_FLIGHT.set(0);
            oldestFutureNanos = 0L;
            ChunkyStallWatchdog.unparkWaiters();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     * Converted monitor instructions to comments
     * Lifted jumps to return sites
     */
    public static void onFutureStarted() {
        long l = System.nanoTime();
        if (!armed) {
            Class<ChunkyStallWatchdog> clazz = ChunkyStallWatchdog.class;
            // MONITORENTER : local.plaincraftchunkyautogen.ChunkyStallWatchdog.class
            if (!armed) {
                firstFutureNanos = l;
                lastCompletionNanos = l;
                oldestFutureNanos = l;
                lastLogNanos = 0L;
                diagnosticLogged = false;
                safetyPauseLogged = false;
                armed = true;
                long l2 = Math.max(0L, l - taskCreatedNanos) / 1000000L;
                System.out.println("[PlainCraft Chunky AutoGen] Stall watchdog armed on first Future; ignored pre-start wait=" + l2 + "ms, notice=15s, diagnostic=30s, safety-pause=60s.");
            }
            // MONITOREXIT : clazz
        }
        if (IN_FLIGHT.getAndIncrement() != 0) return;
        oldestFutureNanos = l;
    }

    public static void onFutureCompleted() {
        long l;
        lastCompletionNanos = l = System.nanoTime();
        COMPLETED.incrementAndGet();
        int n2 = IN_FLIGHT.updateAndGet(n -> Math.max(0, n - 1));
        if (n2 == 0) {
            oldestFutureNanos = 0L;
        }
        if (diagnosticLogged || safetyPauseLogged) {
            System.out.println("[PlainCraft Chunky AutoGen] Stall watchdog recovered; normal adaptive admission resumes immediately.");
        }
        diagnosticLogged = false;
        safetyPauseLogged = false;
        lastLogNanos = 0L;
        ChunkyStallWatchdog.unparkWaiters();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void awaitAdmission() throws InterruptedException {
        while (ACTIVE_TASKS.get() > 0) {
            if (!armed) {
                return;
            }
            long l = System.nanoTime();
            int n = IN_FLIGHT.get();
            long l2 = COMPLETED.get() == 0L ? oldestFutureNanos : lastCompletionNanos;
            long l3 = l2 == 0L ? 0L : Math.max(0L, l - l2);
            int n2 = ChunkyStallWatchdog.levelForTest(l3, n);
            if (n2 > 0) {
                ChunkyStallWatchdog.logStall(l, l3, n, n2);
            }
            if (n2 < 3) {
                return;
            }
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }
            Thread thread = Thread.currentThread();
            WAITERS.add(thread);
            try {
                LockSupport.parkNanos(250000L);
            }
            finally {
                WAITERS.remove(thread);
            }
        }
    }

    public static int reserveCompletionSlots(int n) {
        return n <= 4 ? n : Math.max(4, n - 2);
    }

    public static int currentInFlight() {
        return IN_FLIGHT.get();
    }

    static int levelForTest(long l, int n) {
        if (n <= 0 || l < 15000000000L) {
            return 0;
        }
        if (l >= 60000000000L) {
            return 3;
        }
        return l >= 30000000000L ? 2 : 1;
    }

    private static void logStall(long l, long l2, int n, int n2) {
        if (l - lastLogNanos >= 5000000000L) {
            lastLogNanos = l;
            long l3 = oldestFutureNanos == 0L ? 0L : Math.max(0L, l - oldestFutureNanos);
            String string = n2 >= 3 ? "new admissions paused" : "diagnostic only; admissions remain open";
            System.err.println("[PlainCraft Chunky AutoGen] Stall watchdog level=" + n2 + ", idleMs=" + l2 / 1000000L + ", oldestFutureMs=" + l3 / 1000000L + ", firstFutureAgeMs=" + Math.max(0L, l - firstFutureNanos) / 1000000L + ", completed=" + COMPLETED.get() + ", inFlight=" + n + "; " + string + ".");
        }
        if (n2 >= 2 && !diagnosticLogged) {
            diagnosticLogged = true;
            ChunkyStallWatchdog.logThreadSnapshot();
        }
        if (n2 >= 3 && !safetyPauseLogged) {
            safetyPauseLogged = true;
            System.err.println("[PlainCraft Chunky AutoGen] Stall watchdog safety pause active after 60s without a completed Future.");
        }
    }

    private static void logThreadSnapshot() {
        ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
        ThreadInfo[] threadInfoArray = threadMXBean.getThreadInfo(threadMXBean.getAllThreadIds(), 3);
        int n = 0;
        int n2 = 0;
        int n3 = 0;
        int n4 = 0;
        StringBuilder stringBuilder = new StringBuilder();
        int n5 = 0;
        for (ThreadInfo threadInfo : threadInfoArray) {
            if (threadInfo == null) continue;
            switch (threadInfo.getThreadState()) {
                case RUNNABLE: {
                    ++n;
                    break;
                }
                case BLOCKED: {
                    ++n2;
                    break;
                }
                case WAITING: {
                    ++n3;
                    break;
                }
                case TIMED_WAITING: {
                    ++n4;
                    break;
                }
            }
            String string = threadInfo.getThreadName();
            if (n5 >= 24 || !ChunkyStallWatchdog.isImportant(string)) continue;
            stringBuilder.append(" | ").append(string).append('=').append((Object)threadInfo.getThreadState());
            if (threadInfo.getStackTrace().length > 0) {
                stringBuilder.append('@').append(threadInfo.getStackTrace()[0]);
            }
            ++n5;
        }
        System.err.println("[PlainCraft Chunky AutoGen] Stall thread snapshot: runnable=" + n + ", blocked=" + n2 + ", waiting=" + n3 + ", timedWaiting=" + n4 + ", tracked=" + threadInfoArray.length + String.valueOf(stringBuilder));
    }

    private static boolean isImportant(String string) {
        return string.contains("c2me") || string.contains("Chunky") || string.contains("Voxy") || string.contains("Chunk Render") || string.contains("Server thread") || string.contains("ForkJoin");
    }

    private static void unparkWaiters() {
        for (Thread thread : WAITERS) {
            LockSupport.unpark(thread);
        }
    }
}

