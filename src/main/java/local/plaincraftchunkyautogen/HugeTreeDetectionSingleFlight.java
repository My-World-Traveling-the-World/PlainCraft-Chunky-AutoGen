/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import local.plaincraftchunkyautogen.DiagnosticLog;

public final class HugeTreeDetectionSingleFlight {
    private static final ConcurrentHashMap<TreeKey, CompletableFuture<Void>> FLIGHTS = new ConcurrentHashMap();
    private static final ThreadLocal<Owner> CURRENT_OWNER = new ThreadLocal();
    private static final AtomicLong OWNERS = new AtomicLong();
    private static final AtomicLong WAITS = new AtomicLong();
    private static final AtomicLong WAIT_NANOS = new AtomicLong();
    private static final AtomicLong FAST_PATHS = new AtomicLong();

    private HugeTreeDetectionSingleFlight() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void enter(Object object, String string, String string2, String string3, int n, int n2) {
        CURRENT_OWNER.remove();
        TreeKey treeKey = new TreeKey(object, string, string2, string3, n, n2);
        CompletableFuture<Void> completableFuture = new CompletableFuture<Void>();
        CompletableFuture<Void> completableFuture2 = FLIGHTS.putIfAbsent(treeKey, completableFuture);
        if (completableFuture2 == null) {
            OWNERS.incrementAndGet();
            CURRENT_OWNER.set(new Owner(treeKey, completableFuture));
            return;
        }
        if (completableFuture2.isDone()) {
            FAST_PATHS.incrementAndGet();
            HugeTreeDetectionSingleFlight.await(completableFuture2);
            return;
        }
        WAITS.incrementAndGet();
        long l = System.nanoTime();
        try {
            HugeTreeDetectionSingleFlight.await(completableFuture2);
        }
        finally {
            WAIT_NANOS.addAndGet(System.nanoTime() - l);
        }
    }

    public static void exit() {
        Owner owner = CURRENT_OWNER.get();
        CURRENT_OWNER.remove();
        if (owner != null) {
            owner.future.complete(null);
        }
    }

    public static void reset() {
        for (CompletableFuture<Void> completableFuture : FLIGHTS.values()) {
            completableFuture.completeExceptionally(new IllegalStateException("Huge Trees task reset"));
        }
        FLIGHTS.clear();
        CURRENT_OWNER.remove();
        OWNERS.set(0L);
        WAITS.set(0L);
        WAIT_NANOS.set(0L);
        FAST_PATHS.set(0L);
    }

    public static void logTelemetry() {
        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Huge Trees detection SingleFlight: owners=%d, waits=%d/%.1fms, fastPaths=%d, cached=%d.%n", OWNERS.get(), WAITS.get(), (double)WAIT_NANOS.get() / 1000000.0, FAST_PATHS.get(), FLIGHTS.size());
    }

    static long owners() {
        return OWNERS.get();
    }

    static long waits() {
        return WAITS.get();
    }

    static long fastPaths() {
        return FAST_PATHS.get();
    }

    private static void await(CompletableFuture<Void> completableFuture) {
        try {
            completableFuture.join();
        }
        catch (CompletionException completionException) {
            Throwable throwable = completionException.getCause();
            if (throwable instanceof RuntimeException) {
                RuntimeException runtimeException = (RuntimeException)throwable;
                throw runtimeException;
            }
            throw completionException;
        }
    }

    private static final class TreeKey {
        private final Object world;
        private final String dimension;
        private final String id;
        private final String chosen;
        private final int centerX;
        private final int centerZ;
        private final int hash;

        private TreeKey(Object object, String string, String string2, String string3, int n, int n2) {
            this.world = object;
            this.dimension = string;
            this.id = string2;
            this.chosen = string3;
            this.centerX = n;
            this.centerZ = n2;
            int n3 = System.identityHashCode(object);
            n3 = 31 * n3 + string.hashCode();
            n3 = 31 * n3 + string2.hashCode();
            n3 = 31 * n3 + string3.hashCode();
            n3 = 31 * n3 + n;
            this.hash = n3 = 31 * n3 + n2;
        }

        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof TreeKey)) {
                return false;
            }
            TreeKey treeKey = (TreeKey)object;
            return this.world == treeKey.world && this.centerX == treeKey.centerX && this.centerZ == treeKey.centerZ && this.dimension.equals(treeKey.dimension) && this.id.equals(treeKey.id) && this.chosen.equals(treeKey.chosen);
        }

        public int hashCode() {
            return this.hash;
        }
    }

    private record Owner(TreeKey key, CompletableFuture<Void> future) {
    }
}

