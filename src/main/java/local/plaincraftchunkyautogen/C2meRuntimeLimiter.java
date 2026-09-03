/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class C2meRuntimeLimiter {
    private static final Object MONITOR = new Object();
    private static final ThreadLocal<Boolean> ADMITTED = new ThreadLocal();
    private static final AtomicBoolean REPORTED = new AtomicBoolean();
    private static final AtomicLong POLL_CALLS = new AtomicLong();
    private static final long HARDWARE_REFRESH_NANOS = 1000000000L;
    private static final Method C2ME_CURRENT_LIMIT = C2meRuntimeLimiter.findC2meMethod("currentLimit", new Class[0]);
    private static final Method C2ME_WORKER_POOL_SIZE = C2meRuntimeLimiter.findC2meMethod("workerPoolSize", Integer.TYPE);
    private static final int MANUAL_LIMIT = C2meRuntimeLimiter.loadManualLimit();
    private static volatile long refreshNanos;
    private static volatile int fallbackBudget;
    private static int active;
    private static int maximumObservedActive;

    private C2meRuntimeLimiter() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void beforeTaskPoll() {
        POLL_CALLS.incrementAndGet();
        if (REPORTED.compareAndSet(false, true)) {
            System.out.printf("[PlainCraft Chunky AutoGen] Dynamic C2ME admission active: mode=%s, logical=%d, limit=%d.%n", MANUAL_LIMIT > 0 ? "manual" : "auto", Runtime.getRuntime().availableProcessors(), C2meRuntimeLimiter.currentLimit());
        }
        if (Boolean.TRUE.equals(ADMITTED.get())) {
            return;
        }
        boolean bl = false;
        Object object = MONITOR;
        synchronized (object) {
            while (active >= C2meRuntimeLimiter.currentLimit()) {
                try {
                    MONITOR.wait(1L);
                }
                catch (InterruptedException interruptedException) {
                    bl = true;
                }
            }
            maximumObservedActive = Math.max(maximumObservedActive, ++active);
            ADMITTED.set(Boolean.TRUE);
        }
        if (bl) {
            Thread.currentThread().interrupt();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void afterTaskPoll() {
        if (!Boolean.TRUE.equals(ADMITTED.get())) {
            return;
        }
        ADMITTED.remove();
        Object object = MONITOR;
        synchronized (object) {
            if (active > 0) {
                --active;
            }
            MONITOR.notifyAll();
        }
    }

    public static int currentLimit() {
        C2meRuntimeLimiter.refreshFallbackBudget();
        int n = C2meRuntimeLimiter.invokeC2meLimit();
        int n2 = n > 0 ? n : fallbackBudget;
        return MANUAL_LIMIT > 0 ? Math.max(1, Math.min(MANUAL_LIMIT, n2)) : Math.max(1, n2);
    }

    public static long pollCalls() {
        return POLL_CALLS.get();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static int maximumObservedActive() {
        Object object = MONITOR;
        synchronized (object) {
            return maximumObservedActive;
        }
    }

    static int limitForTest(int n, int n2, double d, int n3) {
        int n4 = C2meRuntimeLimiter.hardwareBudget(n, n2, d);
        return n3 > 0 ? Math.max(1, Math.min(n3, n4)) : n4;
    }

    private static int invokeC2meLimit() {
        Number number;
        Object object;
        if (C2ME_CURRENT_LIMIT != null) {
            try {
                object = C2ME_CURRENT_LIMIT.invoke(null, new Object[0]);
                if (object instanceof Number && (number = (Number)object).intValue() > 0) {
                    return number.intValue();
                }
            }
            catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
                // empty catch block
            }
        }
        if (C2ME_WORKER_POOL_SIZE != null) {
            try {
                object = C2ME_WORKER_POOL_SIZE.invoke(null, 0);
                if (object instanceof Number && (number = (Number)object).intValue() > 0) {
                    return number.intValue();
                }
            }
            catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
                // empty catch block
            }
        }
        return 0;
    }

    private static Method findC2meMethod(String string, Class<?> ... classArray) {
        try {
            Class<?> clazz = Class.forName("local.plaincraftc2meqos.RuntimeLimiter", false, C2meRuntimeLimiter.class.getClassLoader());
            return clazz.getMethod(string, classArray);
        }
        catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
            return null;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void refreshFallbackBudget() {
        long l = System.nanoTime();
        if (l - refreshNanos < 1000000000L) {
            return;
        }
        Class<C2meRuntimeLimiter> clazz = C2meRuntimeLimiter.class;
        synchronized (C2meRuntimeLimiter.class) {
            l = System.nanoTime();
            if (l - refreshNanos >= 1000000000L) {
                Runtime runtime = Runtime.getRuntime();
                long l2 = runtime.totalMemory();
                long l3 = l2 - runtime.freeMemory();
                double d = l2 <= 0L ? 0.0 : (double)l3 / (double)l2;
                fallbackBudget = C2meRuntimeLimiter.hardwareBudget(runtime.availableProcessors(), (int)Math.min(Integer.MAX_VALUE, runtime.maxMemory() / 1024L / 1024L), d);
                refreshNanos = l;
                System.out.printf("[PlainCraft Chunky AutoGen] Dynamic hardware budget: logical=%d, heap=%.1f%%, fallback=%d, mode=%s.%n", runtime.availableProcessors(), d * 100.0, fallbackBudget, MANUAL_LIMIT > 0 ? "manual" : "auto");
            }
            // ** MonitorExit[var2_1] (shouldn't be in output)
            return;
        }
    }

    private static int fallbackBudget() {
        Runtime runtime = Runtime.getRuntime();
        return C2meRuntimeLimiter.hardwareBudget(runtime.availableProcessors(), (int)Math.min(Integer.MAX_VALUE, runtime.maxMemory() / 1024L / 1024L), 0.0);
    }

    private static int hardwareBudget(int n, int n2, double d) {
        int n3;
        int n4 = Math.max(1, n);
        int n5 = n4 <= 4 ? 1 : Math.max(2, n4 / 6);
        int n6 = Math.max(1, n4 - n5);
        int n7 = n2 < 4096 ? Math.max(2, n4 / 2) : (n3 = n2 < 8192 ? Math.max(3, n4 * 3 / 4) : n4);
        int n8 = d >= 0.9 ? Math.max(1, n6 / 2) : (d >= 0.8 ? Math.max(1, n6 * 3 / 4) : n6);
        return Math.max(1, Math.min(64, Math.min(n6, Math.min(n3, n8))));
    }

    private static int loadManualLimit() {
        Properties properties = new Properties();
        Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
        if (Files.isRegularFile(path, new LinkOption[0])) {
            try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
                properties.load(bufferedReader);
            }
            catch (IOException iOException) {
                return 0;
            }
        }
        if (!"manual".equalsIgnoreCase(properties.getProperty("performanceC2meParallelismMode", "auto").trim())) {
            return 0;
        }
        try {
            return Math.max(1, Math.min(128, Integer.parseInt(properties.getProperty("performanceC2meParallelism", "0").trim())));
        }
        catch (NumberFormatException numberFormatException) {
            return 0;
        }
    }

    static {
        fallbackBudget = C2meRuntimeLimiter.fallbackBudget();
    }
}

