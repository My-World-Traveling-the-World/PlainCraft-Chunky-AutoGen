package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class VoxyChunkReleaseGate {
   private static final long TIMEOUT_NANOS = 3000000000L;
   private static final ScheduledExecutorService CHECKER = Executors.newSingleThreadScheduledExecutor(new VoxyChunkReleaseGate.DaemonFactory());
   private static final AtomicInteger PENDING_RELEASES = new AtomicInteger();
   private static final AtomicLong RELEASED = new AtomicLong();
   private static final AtomicLong FAILED = new AtomicLong();
   private static volatile VoxyChunkReleaseGate.Reflection reflection;

   private VoxyChunkReleaseGate() {
   }

   public static void releaseNow(Object var0, Object var1) {
      try {
         VoxyChunkReleaseGate.Reflection var2 = reflection(var0);
         var2.removeTicket.invoke(var0, var2.chunkyTicket, var1, 0, var2.ticketUnit);
         RELEASED.incrementAndGet();
      } catch (Throwable var3) {
         FAILED.incrementAndGet();
         System.err.println("[PlainCraft Chunky AutoGen] Immediate Chunky ticket release failed: " + var3);
      }
   }

   public static long releasedCount() {
      return RELEASED.get();
   }

   public static long failedCount() {
      return FAILED.get();
   }

   public static void releaseAfterAck(Object var0, Object var1) {
      boolean var2 = false;

      try {
         VoxyChunkReleaseGate.Reflection var3 = reflection(var0);
         Object var4 = var3.server(var0);
         PENDING_RELEASES.incrementAndGet();
         var2 = true;
         var3.execute.invoke(var4, (Runnable)() -> {
            long var4x = VoxyIngestBatchScheduler.submittedWatermark();
            long var6 = System.nanoTime() + 3000000000L;
            check(var3, var4, var0, var1, var4x, var6);
         });
      } catch (Throwable var5) {
         if (var2) {
            PENDING_RELEASES.decrementAndGet();
         }

         System.err.println("[PlainCraft Chunky AutoGen] Voxy acknowledgement gate failed; releasing Chunky ticket directly: " + var5);
         directRelease(var0, var1);
      }
   }

   public static int pendingReleases() {
      return PENDING_RELEASES.get();
   }

   private static void check(VoxyChunkReleaseGate.Reflection var0, Object var1, Object var2, Object var3, long var4, long var6) {
      if (!VoxyIngestBatchScheduler.completed(var4) && System.nanoTime() < var6) {
         CHECKER.schedule(() -> {
            try {
               var0.execute.invoke(var1, (Runnable)() -> check(var0, var1, var2, var3, var4, var6));
            } catch (Throwable var9) {
               directRelease(var2, var3);
               PENDING_RELEASES.decrementAndGet();
            }
         }, 1L, TimeUnit.MILLISECONDS);
      } else {
         try {
            var0.removeTicket.invoke(var2, var0.chunkyTicket, var3, 0, var0.ticketUnit);
            RELEASED.incrementAndGet();
         } catch (Throwable var12) {
            FAILED.incrementAndGet();
            System.err.println("[PlainCraft Chunky AutoGen] Failed to remove acknowledged Chunky ticket: " + var12);
         } finally {
            PENDING_RELEASES.decrementAndGet();
         }
      }
   }

   private static void directRelease(Object var0, Object var1) {
      try {
         VoxyChunkReleaseGate.Reflection var2 = reflection(var0);
         var2.removeTicket.invoke(var0, var2.chunkyTicket, var1, 0, var2.ticketUnit);
         RELEASED.incrementAndGet();
      } catch (Throwable var3) {
         FAILED.incrementAndGet();
         System.err.println("[PlainCraft Chunky AutoGen] Direct Chunky ticket release failed: " + var3);
      }
   }

   private static VoxyChunkReleaseGate.Reflection reflection(Object var0) throws ReflectiveOperationException {
      VoxyChunkReleaseGate.Reflection var1 = reflection;
      if (var1 != null && var1.managerClass.isInstance(var0)) {
         return var1;
      } else {
         Class<VoxyChunkReleaseGate> var3 = VoxyChunkReleaseGate.class;
         synchronized (VoxyChunkReleaseGate.class) {
            var1 = reflection;
            if (var1 == null || !var1.managerClass.isInstance(var0)) {
               reflection = var1 = new VoxyChunkReleaseGate.Reflection(var0.getClass());
            }

            return var1;
         }
      }
   }

   private static Method findMethod(Class<?> var0, String var1, int var2) throws NoSuchMethodException {
      for (Class var3 = var0; var3 != null; var3 = var3.getSuperclass()) {
         for (Method var7 : var3.getDeclaredMethods()) {
            if (var7.getName().equals(var1) && var7.getParameterCount() == var2) {
               var7.setAccessible(true);
               return var7;
            }
         }
      }

      throw new NoSuchMethodException(var0.getName() + "." + var1);
   }

   private static final class DaemonFactory implements ThreadFactory {
      @Override
      public Thread newThread(Runnable var1) {
         Thread var2 = new Thread(var1, "PlainCraft Voxy chunk release gate");
         var2.setDaemon(true);
         return var2;
      }
   }

   private static final class Reflection {
      private final Class<?> managerClass;
      private final Field worldField;
      private final Method getServer;
      private final Method execute;
      private final Method removeTicket;
      private final Object chunkyTicket;
      private final Object ticketUnit;

      private Reflection(Class<?> var1) throws ReflectiveOperationException {
         this.managerClass = var1;
         this.worldField = var1.getDeclaredField("field_13945");
         this.worldField.setAccessible(true);
         Class var2 = Class.forName("net.minecraft.class_3218");
         this.getServer = VoxyChunkReleaseGate.findMethod(var2, "method_8503", 0);
         Class var3 = Class.forName("net.minecraft.server.MinecraftServer");
         this.execute = var3.getMethod("execute", Runnable.class);
         this.execute.setAccessible(true);
         this.removeTicket = VoxyChunkReleaseGate.findMethod(var1, "method_17300", 4);
         Class var4 = Class.forName("org.popcraft.chunky.platform.FabricWorld");
         Field var5 = var4.getDeclaredField("CHUNKY");
         var5.setAccessible(true);
         this.chunkyTicket = var5.get(null);
         Class var6 = Class.forName("net.minecraft.class_3902");
         Field var7 = var6.getDeclaredField("field_17274");
         var7.setAccessible(true);
         this.ticketUnit = var7.get(null);
      }

      private Object server(Object var1) throws ReflectiveOperationException {
         Object var2 = this.worldField.get(var1);
         return this.getServer.invoke(var2);
      }
   }
}
