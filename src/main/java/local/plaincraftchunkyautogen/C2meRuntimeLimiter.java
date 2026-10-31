package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class C2meRuntimeLimiter {
   private static final Object MONITOR = new Object();
   private static final ThreadLocal<Boolean> ADMITTED = new ThreadLocal<>();
   private static final AtomicBoolean REPORTED = new AtomicBoolean();
   private static final AtomicLong POLL_CALLS = new AtomicLong();
   private static final long HARDWARE_REFRESH_NANOS = 1000000000L;
   private static final Method C2ME_CURRENT_LIMIT = findC2meMethod("currentLimit");
   private static final Method C2ME_WORKER_POOL_SIZE = findC2meMethod("workerPoolSize", int.class);
   private static final int MANUAL_LIMIT = loadManualLimit();
   private static volatile long refreshNanos;
   private static volatile int fallbackBudget = fallbackBudget();
   private static int active;
   private static int maximumObservedActive;

   private C2meRuntimeLimiter() {
   }

   public static void beforeTaskPoll() {
      POLL_CALLS.incrementAndGet();
      if (REPORTED.compareAndSet(false, true)) {
         System.out
            .printf(
               "[PlainCraft Chunky AutoGen] Dynamic C2ME admission active: mode=%s, logical=%d, limit=%d.%n",
               MANUAL_LIMIT > 0 ? "manual" : "auto",
               Runtime.getRuntime().availableProcessors(),
               currentLimit()
            );
      }

      if (!Boolean.TRUE.equals(ADMITTED.get())) {
         boolean var0 = false;
         synchronized (MONITOR) {
            while (active >= currentLimit()) {
               try {
                  MONITOR.wait(1L);
               } catch (InterruptedException var4) {
                  var0 = true;
               }
            }

            maximumObservedActive = Math.max(maximumObservedActive, ++active);
            ADMITTED.set(Boolean.TRUE);
         }

         if (var0) {
            Thread.currentThread().interrupt();
         }
      }
   }

   public static void afterTaskPoll() {
      if (Boolean.TRUE.equals(ADMITTED.get())) {
         ADMITTED.remove();
         synchronized (MONITOR) {
            if (active > 0) {
               active--;
            }

            MONITOR.notifyAll();
         }
      }
   }

   public static int currentLimit() {
      refreshFallbackBudget();
      int var0 = invokeC2meLimit();
      int var1 = var0 > 0 ? var0 : fallbackBudget;
      return MANUAL_LIMIT > 0 ? Math.max(1, Math.min(MANUAL_LIMIT, var1)) : Math.max(1, var1);
   }

   public static long pollCalls() {
      return POLL_CALLS.get();
   }

   public static int maximumObservedActive() {
      synchronized (MONITOR) {
         return maximumObservedActive;
      }
   }

   static int limitForTest(int var0, int var1, double var2, int var4) {
      int var5 = hardwareBudget(var0, var1, var2);
      return var4 > 0 ? Math.max(1, Math.min(var4, var5)) : var5;
   }

   private static int invokeC2meLimit() {
      if (C2ME_CURRENT_LIMIT != null) {
         try {
            if (C2ME_CURRENT_LIMIT.invoke(null) instanceof Number var1 && var1.intValue() > 0) {
               return var1.intValue();
            }
         } catch (LinkageError | RuntimeException | ReflectiveOperationException var3) {
         }
      }

      if (C2ME_WORKER_POOL_SIZE != null) {
         try {
            if (C2ME_WORKER_POOL_SIZE.invoke(null, 0) instanceof Number var5 && var5.intValue() > 0) {
               return var5.intValue();
            }
         } catch (LinkageError | RuntimeException | ReflectiveOperationException var2) {
         }
      }

      return 0;
   }

   private static Method findC2meMethod(String var0, Class<?>... var1) {
      try {
         Class var2 = Class.forName("local.plaincraftc2meqos.RuntimeLimiter", false, C2meRuntimeLimiter.class.getClassLoader());
         return var2.getMethod(var0, var1);
      } catch (LinkageError | RuntimeException | ReflectiveOperationException var3) {
         return null;
      }
   }

   private static void refreshFallbackBudget() {
      long var0 = System.nanoTime();
      if (var0 - refreshNanos >= 1000000000L) {
         synchronized (C2meRuntimeLimiter.class) {
            var0 = System.nanoTime();
            if (var0 - refreshNanos >= 1000000000L) {
               Runtime var3 = Runtime.getRuntime();
               long var4 = var3.totalMemory();
               long var6 = var4 - var3.freeMemory();
               double var8 = var4 <= 0L ? 0.0 : (double)var6 / (double)var4;
               fallbackBudget = hardwareBudget(var3.availableProcessors(), (int)Math.min(2147483647L, var3.maxMemory() / 1024L / 1024L), var8);
               refreshNanos = var0;
               System.out
                  .printf(
                     "[PlainCraft Chunky AutoGen] Dynamic hardware budget: logical=%d, heap=%.1f%%, fallback=%d, mode=%s.%n",
                     var3.availableProcessors(),
                     var8 * 100.0,
                     fallbackBudget,
                     MANUAL_LIMIT > 0 ? "manual" : "auto"
                  );
            }
         }
      }
   }

   private static int fallbackBudget() {
      Runtime var0 = Runtime.getRuntime();
      return hardwareBudget(var0.availableProcessors(), (int)Math.min(2147483647L, var0.maxMemory() / 1024L / 1024L), 0.0);
   }

   private static int hardwareBudget(int var0, int var1, double var2) {
      int var4 = Math.max(1, var0);
      int var5 = var4 <= 4 ? 1 : Math.max(2, var4 / 6);
      int var6 = Math.max(1, var4 - var5);
      int var7 = var1 < 4096 ? Math.max(2, var4 / 2) : (var1 < 8192 ? Math.max(3, var4 * 3 / 4) : var4);
      int var8 = var2 >= 0.9 ? Math.max(1, var6 / 2) : (var2 >= 0.8 ? Math.max(1, var6 * 3 / 4) : var6);
      return Math.max(1, Math.min(64, Math.min(var6, Math.min(var7, var8))));
   }

   private static int loadManualLimit() {
      Properties var0 = new Properties();
      Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
      if (Files.isRegularFile(var1)) {
         try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
            var0.load(var2);
         } catch (IOException var8) {
            return 0;
         }
      }

      if (!"manual".equalsIgnoreCase(var0.getProperty("performanceC2meParallelismMode", "auto").trim())) {
         return 0;
      } else {
         try {
            return Math.max(1, Math.min(128, Integer.parseInt(var0.getProperty("performanceC2meParallelism", "0").trim())));
         } catch (NumberFormatException var6) {
            return 0;
         }
      }
   }
}
