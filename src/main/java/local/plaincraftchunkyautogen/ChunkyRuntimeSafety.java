package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Executor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class ChunkyRuntimeSafety {
   private static final AtomicBoolean CORRUPTION_FUSE = new AtomicBoolean();
   private static final AtomicBoolean PAUSE_QUEUED = new AtomicBoolean();
   private static final AtomicBoolean NO_PLAYER_CLAMP_LOGGED = new AtomicBoolean();
   private static final AtomicBoolean PLAYER_CLAMP_LOGGED = new AtomicBoolean();
   private static final AtomicBoolean ADMISSION_TIMEOUT_LOGGED = new AtomicBoolean();
   private static final AtomicBoolean TWILIGHT_BRIDGE_FAILURE_LOGGED = new AtomicBoolean();
   private static final AtomicBoolean STOP_LIFECYCLE_REGISTRATION_ATTEMPTED = new AtomicBoolean();
   private static final AtomicLong NEXT_TELEPORT_TOKEN = new AtomicLong(1L);
   private static final Object TELEPORT_ADMISSION_MONITOR = new Object();
   private static final Object AUTOMATIC_TELEPORT_BRIDGE_MONITOR = new Object();
   private static final Map<Long, ChunkyRuntimeSafety.TeleportAdmissionToken> TELEPORT_ADMISSION_TOKENS = new HashMap<>();
   private static final int FOREGROUND_C2ME_RESERVE = 2;
   private static final long ACQUIRE_POLL_MILLIS = 250L;
   private static final long PLAYER_ACQUIRE_TIMEOUT_MILLIS = 20000L;
   private static final long BACKGROUND_ACQUIRE_TIMEOUT_MILLIS = 45000L;
   private static final long TELEPORT_TOKEN_LIFETIME_NANOS = TimeUnit.MINUTES.toNanos(5L);
   private static final long TELEPORT_TOKEN_RENEW_NANOS = TimeUnit.MINUTES.toNanos(4L);
   private static final long TWILIGHT_ACTIVE_REFRESH_NANOS = TimeUnit.MILLISECONDS.toNanos(25L);
   private static final Method TWILIGHT_PREWARM_ACTIVE = findBooleanMethod("local.plaincraft.twilightteleportintent.TeleportDestinationPrewarmer", "active");
   private static final Method GATEWAY_PREWARM_ACTIVE = findBooleanMethod("local.plaincraft.immersivegatewaysstability.GatewayPrewarmManager", "active");
   private static volatile Object server;
   private static volatile int onlinePlayers = -1;
   private static volatile int configuredC2meParallelism = loadC2meParallelism();
   private static volatile int teleportAdmissionTokenCount;
   private static volatile long teleportLatestExpiryNanos;
   private static volatile long twilightRefreshAfterNanos;
   private static volatile boolean cachedTwilightPrewarmActive;
   private static long automaticTeleportAdmissionToken;
   private static long automaticTeleportRenewAfterNanos;
   private static Object stopLifecycleCallback;

   private ChunkyRuntimeSafety() {
   }

   public static void observeServer(Object var0) {
      registerStopLifecycleIfAvailable();
      Object var1 = server;
      if (var1 != null && var1 != var0) {
         resetTwilightBridgeCache();
         applyAutomaticTeleportState(false, System.nanoTime(), "server-changed");
      }

      server = var0;
      if (var0 == null) {
         resetTwilightBridgeCache();
         applyAutomaticTeleportState(false, System.nanoTime(), "server-stopped");
         onlinePlayers = -1;
      } else {
         syncAutomaticTeleportAdmission();
         onlinePlayers = inspectOnlinePlayers(var0);
         if (!AdaptiveChunkController.hasActiveTasks()) {
            CORRUPTION_FUSE.set(false);
            PAUSE_QUEUED.set(false);
            NO_PLAYER_CLAMP_LOGGED.set(false);
            PLAYER_CLAMP_LOGGED.set(false);
            ADMISSION_TIMEOUT_LOGGED.set(false);
            configuredC2meParallelism = loadC2meParallelism();
         }
      }
   }

   public static int clampInitialWorkingCount(int var0) {
      return var0;
   }

   public static int clampAdaptiveWorkingCount(int var0, int var1) {
      return var0;
   }

   public static void acquireChunkyPermit(Semaphore var0) throws InterruptedException {
      long var1 = System.nanoTime();
      long var3 = onlinePlayers > 0 ? 20000L : 45000L;

      while (true) {
         if (awaitTeleportAdmissionWindow()) {
            var1 = System.nanoTime();
         }

         if (var0.tryAcquire(250L, TimeUnit.MILLISECONDS)) {
            synchronized (TELEPORT_ADMISSION_MONITOR) {
               purgeExpiredTeleportTokens(System.nanoTime());
               if (TELEPORT_ADMISSION_TOKENS.isEmpty()) {
                  return;
               }
            }

            var0.release();
         } else {
            long var5 = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - var1);
            if (var5 >= var3) {
               String var7 = "admission-timeout-online-players-" + Math.max(0, onlinePlayers);
               if (ADMISSION_TIMEOUT_LOGGED.compareAndSet(false, true)) {
                  System.err
                     .println(
                        "[PlainCraft Chunky AutoGen] ADMISSION FUSE: no Chunky semaphore permit for "
                           + var5
                           + "ms, onlinePlayers="
                           + onlinePlayers
                           + ", availablePermits="
                           + var0.availablePermits()
                           + ", inFlight="
                           + ChunkyStallWatchdog.currentInFlight()
                           + ". Aborting this scheduler admission and requesting 'chunky pause' before the 60s server Watchdog limit."
                     );
               }

               queuePause(var7);
               throw new InterruptedException("PlainCraft Chunky admission timed out after " + var5 + "ms");
            }
         }
      }
   }

   public static long acquireTeleportAdmissionPause(String var0) {
      String var1 = var0 != null && !var0.isBlank() ? var0.trim() : "unknown";
      long var2 = System.nanoTime();
      long var4 = NEXT_TELEPORT_TOKEN.getAndIncrement();
      synchronized (TELEPORT_ADMISSION_MONITOR) {
         purgeExpiredTeleportTokens(var2);
         boolean var7 = TELEPORT_ADMISSION_TOKENS.isEmpty();
         TELEPORT_ADMISSION_TOKENS.put(var4, new ChunkyRuntimeSafety.TeleportAdmissionToken(var1, var2 + TELEPORT_TOKEN_LIFETIME_NANOS));
         refreshTeleportTokenSnapshot();
         TELEPORT_ADMISSION_MONITOR.notifyAll();
         if (var7) {
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Teleport foreground window active; new Chunky admissions are paused without cancelling in-flight or save tasks. token="
                     + var4
                     + ", owner="
                     + var1
                     + "."
               );
         }

         return var4;
      }
   }

   public static boolean releaseTeleportAdmissionPause(long var0) {
      synchronized (TELEPORT_ADMISSION_MONITOR) {
         purgeExpiredTeleportTokens(System.nanoTime());
         ChunkyRuntimeSafety.TeleportAdmissionToken var3 = TELEPORT_ADMISSION_TOKENS.remove(var0);
         if (var3 == null) {
            return false;
         } else {
            refreshTeleportTokenSnapshot();
            TELEPORT_ADMISSION_MONITOR.notifyAll();
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Teleport foreground token released: token="
                     + var0
                     + ", owner="
                     + var3.owner
                     + ", remaining="
                     + TELEPORT_ADMISSION_TOKENS.size()
                     + ". Existing manual Chunky pause state was not changed."
               );
            return true;
         }
      }
   }

   public static boolean teleportAdmissionPauseActive() {
      return teleportAdmissionTokenCount > 0 && System.nanoTime() - teleportLatestExpiryNanos < 0L;
   }

   public static int teleportAdmissionPauseCount() {
      return teleportAdmissionPauseActive() ? teleportAdmissionTokenCount : 0;
   }

   public static void onInvalidChunkPosition(Object var0, Object var1) {
      if (AdaptiveChunkController.hasActiveTasks() && CORRUPTION_FUSE.compareAndSet(false, true)) {
         int var2 = coordinate(var0, "field_9181");
         int var3 = coordinate(var0, "field_9180");
         int var4 = coordinate(var1, "field_9181");
         int var5 = coordinate(var1, "field_9180");
         String var6 = regionFileName(var4, var5);
         System.err
            .println(
               "[PlainCraft Chunky AutoGen] SAFETY FUSE: Chunk found in invalid location; stored=["
                  + var2
                  + ","
                  + var3
                  + "], requested=["
                  + var4
                  + ","
                  + var5
                  + "], region="
                  + var6
                  + ". Pausing Chunky immediately to prevent error flooding and further world damage."
            );
         queuePause("invalid-region-" + var6);
      }
   }

   static String regionFileName(int var0, int var1) {
      return "r." + Math.floorDiv(var0, 32) + "." + Math.floorDiv(var1, 32) + ".mca";
   }

   static int clampNoPlayerForTest(int var0, int var1, int var2) {
      return var2 == 0 ? Math.min(var0, Math.max(1, var1)) : var0;
   }

   static int clampPlayerOnlineForTest(int var0, int var1, int var2) {
      return var1 > 0 ? Math.min(var0, Math.max(1, var2 - 2)) : var0;
   }

   static boolean tryAcquireForTest(Semaphore var0, long var1) throws InterruptedException {
      return var0.tryAcquire(var1, TimeUnit.MILLISECONDS);
   }

   static void applyAutomaticTeleportStateForTest(boolean var0) {
      applyAutomaticTeleportState(var0, System.nanoTime(), "self-test");
   }

   static void pollAutomaticTeleportSourcesForTest() {
      resetTwilightBridgeCache();
      syncAutomaticTeleportAdmission();
   }

   private static void syncAutomaticTeleportAdmission() {
      long var0 = System.nanoTime();
      boolean var2 = readTwilightPrewarmActive(var0);
      applyAutomaticTeleportState(var2, var0, var2 ? "foreground-active" : "foreground-inactive");
   }

   private static boolean readTwilightPrewarmActive(long var0) {
      if (var0 - twilightRefreshAfterNanos < 0L) {
         return cachedTwilightPrewarmActive;
      } else {
         synchronized (AUTOMATIC_TELEPORT_BRIDGE_MONITOR) {
            if (var0 - twilightRefreshAfterNanos < 0L) {
               return cachedTwilightPrewarmActive;
            } else {
               boolean var3 = invokeBoolean(TWILIGHT_PREWARM_ACTIVE);
               cachedTwilightPrewarmActive = var3;
               twilightRefreshAfterNanos = var0 + TWILIGHT_ACTIVE_REFRESH_NANOS;
               return var3;
            }
         }
      }
   }

   private static void applyAutomaticTeleportState(boolean var0, long var1, String var3) {
      synchronized (AUTOMATIC_TELEPORT_BRIDGE_MONITOR) {
         if (var0) {
            if (automaticTeleportAdmissionToken == 0L) {
               automaticTeleportAdmissionToken = acquireTeleportAdmissionPause("teleport-foreground-auto-bridge");
               automaticTeleportRenewAfterNanos = var1 + TELEPORT_TOKEN_RENEW_NANOS;
               System.out.println("[PlainCraft Chunky AutoGen] Automatic teleport foreground admission bridge engaged; reason=" + var3 + ".");
            } else if (var1 - automaticTeleportRenewAfterNanos >= 0L) {
               long var9 = automaticTeleportAdmissionToken;
               automaticTeleportAdmissionToken = acquireTeleportAdmissionPause("teleport-foreground-auto-bridge-renewal");
               automaticTeleportRenewAfterNanos = var1 + TELEPORT_TOKEN_RENEW_NANOS;
               releaseTeleportAdmissionPause(var9);
            }
         } else {
            long var5 = automaticTeleportAdmissionToken;
            automaticTeleportAdmissionToken = 0L;
            automaticTeleportRenewAfterNanos = 0L;
            if (var5 != 0L) {
               releaseTeleportAdmissionPause(var5);
               System.out.println("[PlainCraft Chunky AutoGen] Automatic teleport foreground admission bridge released; reason=" + var3 + ".");
            }
         }
      }
   }

   private static void resetTwilightBridgeCache() {
      synchronized (AUTOMATIC_TELEPORT_BRIDGE_MONITOR) {
         cachedTwilightPrewarmActive = false;
         twilightRefreshAfterNanos = 0L;
      }
   }

   private static void registerStopLifecycleIfAvailable() {
      if (STOP_LIFECYCLE_REGISTRATION_ATTEMPTED.compareAndSet(false, true)) {
         try {
            ClassLoader var0 = ChunkyRuntimeSafety.class.getClassLoader();
            Class var1 = Class.forName("net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents", false, var0);
            Class var2 = Class.forName("net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents$ServerStopping", false, var0);
            Field var3 = var1.getField("SERVER_STOPPING");
            Object var4 = var3.get(null);
            Object var5 = Proxy.newProxyInstance(
               var0,
               new Class[]{var2},
               (var0x, var1x, var2x) -> {
                  // 2026-10-31 重建：Vineflower 对这个 lambda 直接放弃（$VF: Couldn't be decompiled），
                  // 下面的实现是按其输出里保留的完整字节码 1:1 还原的：
                  //   method.getDeclaringClass() == Object.class → 按 toString/hashCode/equals 分派
                  //   toString   → "PlainCraftChunkyTeleportStopCallback"
                  //   hashCode   → System.identityHashCode(proxy)
                  //   equals     → proxy == args[0]
                  //   其余方法    → observeServer(null); return null
                  if (var1x.getDeclaringClass() == Object.class) {
                     String var3x = var1x.getName();
                     if ("toString".equals(var3x)) {
                        return "PlainCraftChunkyTeleportStopCallback";
                     }
                     if ("hashCode".equals(var3x)) {
                        return System.identityHashCode(var0x);
                     }
                     if ("equals".equals(var3x)) {
                        return var0x == var2x[0];
                     }
                     return null;
                  }
                  observeServer(null);
                  return null;
               }
            );
            invokePublicEventRegister(var4, var3.getType(), var5);
            stopLifecycleCallback = var5;
         } catch (LinkageError | RuntimeException | ReflectiveOperationException var6) {
            System.err
               .println(
                  "[PlainCraft Chunky AutoGen] Server-stopping lifecycle bridge unavailable; automatic teleport tokens still retain their five-minute lease: "
                     + var6
                     + "."
               );
         }
      }
   }

   static void invokePublicEventRegisterForTest(Object var0, Class<?> var1, Object var2) throws ReflectiveOperationException {
      invokePublicEventRegister(var0, var1, var2);
   }

   private static void invokePublicEventRegister(Object var0, Class<?> var1, Object var2) throws ReflectiveOperationException {
      Method var3 = null;

      for (Method var7 : var1.getMethods()) {
         if ("register".equals(var7.getName()) && var7.getParameterCount() == 1 && Modifier.isPublic(var7.getDeclaringClass().getModifiers())) {
            var3 = var7;
            break;
         }
      }

      if (var3 == null) {
         throw new NoSuchMethodException(var1.getName() + ".register");
      } else {
         var3.invoke(var0, var2);
      }
   }

   private static boolean awaitTeleportAdmissionWindow() throws InterruptedException {
      boolean var0 = false;
      synchronized (TELEPORT_ADMISSION_MONITOR) {
         purgeExpiredTeleportTokens(System.nanoTime());

         while (!TELEPORT_ADMISSION_TOKENS.isEmpty()) {
            var0 = true;
            TELEPORT_ADMISSION_MONITOR.wait(250L);
            purgeExpiredTeleportTokens(System.nanoTime());
         }

         return var0;
      }
   }

   private static void purgeExpiredTeleportTokens(long var0) {
      boolean var2 = TELEPORT_ADMISSION_TOKENS.entrySet()
         .removeIf(
            var2x -> {
               if (var0 - var2x.getValue().expiresAtNanos < 0L) {
                  return false;
               } else {
                  System.err
                     .println(
                        "[PlainCraft Chunky AutoGen] Expired leaked teleport foreground token="
                           + var2x.getKey()
                           + ", owner="
                           + var2x.getValue().owner
                           + "; Chunky admissions may resume if no other token remains."
                     );
                  return true;
               }
            }
         );
      if (var2) {
         refreshTeleportTokenSnapshot();
         TELEPORT_ADMISSION_MONITOR.notifyAll();
      }
   }

   private static void refreshTeleportTokenSnapshot() {
      int var0 = TELEPORT_ADMISSION_TOKENS.size();
      long var1 = 0L;

      for (ChunkyRuntimeSafety.TeleportAdmissionToken var4 : TELEPORT_ADMISSION_TOKENS.values()) {
         if (var4.expiresAtNanos - var1 > 0L) {
            var1 = var4.expiresAtNanos;
         }
      }

      teleportLatestExpiryNanos = var1;
      teleportAdmissionTokenCount = var0;
   }

   private static int clampPlayerOnline(int var0, int var1, int var2, String var3) {
      if (var1 <= 0) {
         return var0;
      } else {
         int var4 = Math.max(1, var2 - 2);
         if (var0 > var4 && PLAYER_CLAMP_LOGGED.compareAndSet(false, true)) {
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Player-online foreground guard: "
                     + var3
                     + " workingCount capped at "
                     + var4
                     + " instead of "
                     + var0
                     + "; C2ME parallelism="
                     + var2
                     + ", reserved=2, onlinePlayers="
                     + var1
                     + "."
               );
         }

         return Math.min(var0, var4);
      }
   }

   private static int inspectOnlinePlayers(Object var0) {
      if (var0 == null) {
         return -1;
      } else {
         try {
            Method var1 = var0.getClass().getMethod("method_3760");
            Object var2 = var1.invoke(var0);
            Method var3 = var2.getClass().getMethod("method_14571");
            return var3.invoke(var2) instanceof List var5 ? var5.size() : -1;
         } catch (RuntimeException | ReflectiveOperationException var6) {
            return -1;
         }
      }
   }

   private static Method findBooleanMethod(String var0, String var1) {
      try {
         Class var2 = Class.forName(var0, false, ChunkyRuntimeSafety.class.getClassLoader());
         Method var3 = var2.getMethod(var1);
         return var3.getReturnType() == boolean.class && Modifier.isStatic(var3.getModifiers()) ? var3 : null;
      } catch (LinkageError | RuntimeException | ReflectiveOperationException var4) {
         return null;
      }
   }

   private static boolean invokeBoolean(Method var0) {
      if (var0 == null) {
         return false;
      } else {
         try {
            boolean var1 = Boolean.TRUE.equals(var0.invoke(null));
            TWILIGHT_BRIDGE_FAILURE_LOGGED.set(false);
            return var1;
         } catch (LinkageError | RuntimeException | ReflectiveOperationException var2) {
            if (TWILIGHT_BRIDGE_FAILURE_LOGGED.compareAndSet(false, true)) {
               System.err
                  .println("[PlainCraft Chunky AutoGen] Teleport foreground active probe failed; releasing only the automatic admission token: " + var2 + ".");
            }

            return false;
         }
      }
   }

   private static int loadC2meParallelism() {
      Properties var0 = new Properties();
      Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
      if (Files.isRegularFile(var1)) {
         try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
            var0.load(var2);
         } catch (IOException var8) {
         }
      }

      String var9 = var0.getProperty("performanceC2meParallelism", "6").trim();

      try {
         return Math.max(2, Math.min(128, Integer.parseInt(var9)));
      } catch (NumberFormatException var5) {
         return 6;
      }
   }

   private static int coordinate(Object var0, String var1) {
      if (var0 == null) {
         return Integer.MIN_VALUE;
      } else {
         try {
            Field var2 = var0.getClass().getField(var1);
            return var2.getInt(var0);
         } catch (RuntimeException | ReflectiveOperationException var3) {
            return Integer.MIN_VALUE;
         }
      }
   }

   private static void queuePause(String var0) {
      Object var1 = server;
      if (var1 instanceof Executor var2 && PAUSE_QUEUED.compareAndSet(false, true)) {
         var2.execute(() -> runPauseCommand(var1, var0));
         return;
      }

      if (var1 == null) {
         System.err
            .println("[PlainCraft Chunky AutoGen] SAFETY FUSE could not queue 'chunky pause': MinecraftServer reference is unavailable; context=" + var0 + ".");
      }
   }

   private static void runPauseCommand(Object var0, String var1) {
      try {
         Method var2 = var0.getClass().getMethod("method_3734");
         Method var3 = var0.getClass().getMethod("method_3739");
         Object var4 = var2.invoke(var0);
         Object var5 = var3.invoke(var0);
         Method var6 = null;

         for (Method var10 : var4.getClass().getMethods()) {
            if ("method_44252".equals(var10.getName()) && var10.getParameterCount() == 2 && var10.getParameterTypes()[1] == String.class) {
               var6 = var10;
               break;
            }
         }

         if (var6 == null) {
            throw new NoSuchMethodException("CommandManager.method_44252");
         }

         var6.invoke(var4, var5, "chunky pause");
         System.err.println("[PlainCraft Chunky AutoGen] SAFETY FUSE executed 'chunky pause' on the server thread; context=" + var1 + ".");
      } catch (RuntimeException | ReflectiveOperationException var11) {
         System.err.println("[PlainCraft Chunky AutoGen] SAFETY FUSE failed to execute 'chunky pause'; context=" + var1 + ", error=" + var11 + ".");
      }
   }

   private static record TeleportAdmissionToken(String owner, long expiresAtNanos) {
   }
}
