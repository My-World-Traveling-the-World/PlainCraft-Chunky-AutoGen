/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import local.plaincraftchunkyautogen.HyperSpeedCruiseBridge;
import local.plaincraftchunkyautogen.ThreeStageResourceCoordinator;

public final class SodiumPhaseLimiter {
    private static final AtomicInteger ACTIVE = new AtomicInteger();
    private static final AtomicInteger WAITING = new AtomicInteger();
    private static final AtomicInteger LAST_REPORTED_LIMIT = new AtomicInteger(-1);
    private static final long PARK_NANOS = 200000L;

    private SodiumPhaseLimiter() {
    }

    public static void acquire() {
        boolean bl = false;
        while (true) {
            int n2;
            int n3;
            if ((n3 = ACTIVE.get()) < (n2 = SodiumPhaseLimiter.currentLimit()) && ACTIVE.compareAndSet(n3, n3 + 1)) {
                if (bl) {
                    WAITING.updateAndGet(n -> Math.max(0, n - 1));
                }
                return;
            }
            if (!bl) {
                WAITING.incrementAndGet();
                bl = true;
            }
            LockSupport.parkNanos(200000L);
        }
    }

    public static void release() {
        ACTIVE.updateAndGet(n -> Math.max(0, n - 1));
    }

    public static int activeCount() {
        return ACTIVE.get();
    }

    public static int waitingCount() {
        return WAITING.get();
    }

    public static int currentLimit() {
        int n = ThreeStageResourceCoordinator.sodiumActiveLimit();
        int n2 = LAST_REPORTED_LIMIT.getAndSet(n);
        if (n2 != n) {
            System.out.println("[PlainCraft Chunky AutoGen] Sodium concurrency: active=" + ACTIVE.get() + ", waiting=" + WAITING.get() + ", limit=" + n + ", HyperSpeedStage=" + HyperSpeedCruiseBridge.resourceStageName() + ".");
        }
        return n;
    }

    static int activeForTest() {
        return SodiumPhaseLimiter.activeCount();
    }
}

