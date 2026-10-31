package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

public final class ChunkyTaskDrain {
   /**
    * 2026-10-31 重建（反编译丢失）：TaskMemoryCleanup 日志要打印这两个数，
    * Vineflower 只留调用点、丢了方法体。语义依据：IN_FLIGHT 是
    * ConcurrentHashMap<Object,AtomicInteger> 的任务计数表 ——
    * trackedTasks 取被跟踪任务数（键数），totalInFlight 取在飞计数总和。
    */
   public static int trackedTasks() {
      return IN_FLIGHT.size();
   }

   public static int totalInFlight() {
      int var0 = 0;
      for (AtomicInteger var2 : IN_FLIGHT.values()) {
         var0 += var2.get();
      }
      return var0;
   }
   private static volatile ChunkyTaskDrain.Settings SETTINGS = ChunkyTaskDrain.Settings.load();
   private static final ConcurrentHashMap<Object, AtomicInteger> IN_FLIGHT = new ConcurrentHashMap<>();

   private ChunkyTaskDrain() {
   }

   static void reloadSettings() {
      SETTINGS = ChunkyTaskDrain.Settings.load();
   }

   public static void onTaskStart(Object var0) {
      if (SETTINGS.enabled) {
         IN_FLIGHT.put(var0, new AtomicInteger());
      }
   }

   public static void onPermitAcquired(Object var0) {
      if (SETTINGS.enabled) {
         IN_FLIGHT.computeIfAbsent(var0, var0x -> new AtomicInteger()).incrementAndGet();
      }
   }

   public static void onChunkCallbackFinished(Object var0) {
      AtomicInteger var1 = IN_FLIGHT.get(var0);
      if (var1 != null) {
         int var2 = var1.decrementAndGet();
         if (var2 < 0) {
            var1.compareAndSet(var2, 0);
         }
      }
   }

   public static void awaitTaskDrain(Object var0) {
      if (SETTINGS.enabled) {
         AtomicInteger var1 = IN_FLIGHT.get(var0);
         if (var1 != null && var1.get() > 0) {
            long var2 = System.nanoTime();

            for (long var4 = var2; var1.get() > 0; LockSupport.parkNanos(SETTINGS.pollNanos)) {
               if (Thread.interrupted()) {
                  Thread.currentThread().interrupt();
                  return;
               }

               long var6 = System.nanoTime();
               if (var6 - var2 >= SETTINGS.maxWaitNanos) {
                  System.err.println("[PlainCraft Chunky AutoGen] Timed out waiting for " + var1.get() + " final Chunky callbacks.");
                  return;
               }

               if (var6 - var4 >= SETTINGS.logIntervalNanos) {
                  var4 = var6;
                  System.out.println("[PlainCraft Chunky AutoGen] Waiting for " + var1.get() + " final Chunky callbacks before completing the task.");
               }
            }
         }
      }
   }

   public static void onTaskEnd(Object var0) {
      AtomicInteger var1 = IN_FLIGHT.remove(var0);
      if (var1 != null && var1.get() > 0) {
         System.err.println("[PlainCraft Chunky AutoGen] Chunky task ended with " + var1.get() + " callbacks still in flight.");
      }
   }

   public static int inFlight(Object var0) {
      AtomicInteger var1 = IN_FLIGHT.get(var0);
      return var1 == null ? 0 : Math.max(0, var1.get());
   }

   private static record Settings(boolean enabled, long pollNanos, long maxWaitNanos, long logIntervalNanos) {
      private static ChunkyTaskDrain.Settings load() {
         Properties var0 = loadProperties();
         int var1 = readInt(var0, "chunkyDrainPollMicros", 500, 50, 10000);
         int var2 = readInt(var0, "chunkyDrainMaxWaitSeconds", 300, 5, 1800);
         int var3 = readInt(var0, "chunkyDrainLogSeconds", 5, 1, 60);
         return new ChunkyTaskDrain.Settings(
            readBoolean(var0, "chunkyDrainEnabled", true), (long)var1 * 1000L, (long)var2 * 1000000000L, (long)var3 * 1000000000L
         );
      }

      private static Properties loadProperties() {
         Properties var0 = new Properties();
         Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
         if (!Files.isRegularFile(var1)) {
            return var0;
         } else {
            try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
               var0.load(var2);
            } catch (IOException var7) {
               System.err.println("[PlainCraft Chunky AutoGen] Failed to read Chunky drain settings: " + var7.getMessage());
            }

            return var0;
         }
      }

      private static boolean readBoolean(Properties var0, String var1, boolean var2) {
         String var3 = var0.getProperty(var1);
         return var3 == null ? var2 : Boolean.parseBoolean(var3.trim());
      }

      private static int readInt(Properties var0, String var1, int var2, int var3, int var4) {
         String var5 = var0.getProperty(var1);
         if (var5 == null) {
            return var2;
         } else {
            try {
               return Math.max(var3, Math.min(var4, Integer.parseInt(var5.trim())));
            } catch (NumberFormatException var7) {
               return var2;
            }
         }
      }
   }
}
