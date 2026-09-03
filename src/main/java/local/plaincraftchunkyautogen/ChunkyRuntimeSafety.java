/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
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
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.ChunkyStallWatchdog;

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
    private static final Map<Long, TeleportAdmissionToken> TELEPORT_ADMISSION_TOKENS = new HashMap<Long, TeleportAdmissionToken>();
    private static final int FOREGROUND_C2ME_RESERVE = 2;
    private static final long ACQUIRE_POLL_MILLIS = 250L;
    private static final long PLAYER_ACQUIRE_TIMEOUT_MILLIS = 20000L;
    private static final long BACKGROUND_ACQUIRE_TIMEOUT_MILLIS = 45000L;
    private static final long TELEPORT_TOKEN_LIFETIME_NANOS = TimeUnit.MINUTES.toNanos(5L);
    private static final long TELEPORT_TOKEN_RENEW_NANOS = TimeUnit.MINUTES.toNanos(4L);
    private static final long TWILIGHT_ACTIVE_REFRESH_NANOS = TimeUnit.MILLISECONDS.toNanos(25L);
    private static final Method TWILIGHT_PREWARM_ACTIVE = ChunkyRuntimeSafety.findBooleanMethod("local.plaincraft.twilightteleportintent.TeleportDestinationPrewarmer", "active");
    private static final Method GATEWAY_PREWARM_ACTIVE = ChunkyRuntimeSafety.findBooleanMethod("local.plaincraft.immersivegatewaysstability.GatewayPrewarmManager", "active");
    private static volatile Object server;
    private static volatile int onlinePlayers;
    private static volatile int configuredC2meParallelism;
    private static volatile int teleportAdmissionTokenCount;
    private static volatile long teleportLatestExpiryNanos;
    private static volatile long twilightRefreshAfterNanos;
    private static volatile boolean cachedTwilightPrewarmActive;
    private static long automaticTeleportAdmissionToken;
    private static long automaticTeleportRenewAfterNanos;
    private static Object stopLifecycleCallback;

    private ChunkyRuntimeSafety() {
    }

    public static void observeServer(Object object) {
        ChunkyRuntimeSafety.registerStopLifecycleIfAvailable();
        Object object2 = server;
        if (object2 != null && object2 != object) {
            ChunkyRuntimeSafety.resetTwilightBridgeCache();
            ChunkyRuntimeSafety.applyAutomaticTeleportState(false, System.nanoTime(), "server-changed");
        }
        server = object;
        if (object == null) {
            ChunkyRuntimeSafety.resetTwilightBridgeCache();
            ChunkyRuntimeSafety.applyAutomaticTeleportState(false, System.nanoTime(), "server-stopped");
            onlinePlayers = -1;
            return;
        }
        ChunkyRuntimeSafety.syncAutomaticTeleportAdmission();
        onlinePlayers = ChunkyRuntimeSafety.inspectOnlinePlayers(object);
        if (!AdaptiveChunkController.hasActiveTasks()) {
            CORRUPTION_FUSE.set(false);
            PAUSE_QUEUED.set(false);
            NO_PLAYER_CLAMP_LOGGED.set(false);
            PLAYER_CLAMP_LOGGED.set(false);
            ADMISSION_TIMEOUT_LOGGED.set(false);
            configuredC2meParallelism = ChunkyRuntimeSafety.loadC2meParallelism();
        }
    }

    public static int clampInitialWorkingCount(int n) {
        return n;
    }

    public static int clampAdaptiveWorkingCount(int n, int n2) {
        return n;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void acquireChunkyPermit(Semaphore semaphore) throws InterruptedException {
        long l;
        long l2;
        long l3 = System.nanoTime();
        long l4 = l2 = onlinePlayers > 0 ? 20000L : 45000L;
        while (true) {
            if (ChunkyRuntimeSafety.awaitTeleportAdmissionWindow()) {
                l3 = System.nanoTime();
            }
            if (semaphore.tryAcquire(250L, TimeUnit.MILLISECONDS)) {
                Object object = TELEPORT_ADMISSION_MONITOR;
                synchronized (object) {
                    ChunkyRuntimeSafety.purgeExpiredTeleportTokens(System.nanoTime());
                    if (TELEPORT_ADMISSION_TOKENS.isEmpty()) {
                        return;
                    }
                }
                semaphore.release();
                continue;
            }
            l = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - l3);
            if (l >= l2) break;
        }
        String string = "admission-timeout-online-players-" + Math.max(0, onlinePlayers);
        if (ADMISSION_TIMEOUT_LOGGED.compareAndSet(false, true)) {
            System.err.println("[PlainCraft Chunky AutoGen] ADMISSION FUSE: no Chunky semaphore permit for " + l + "ms, onlinePlayers=" + onlinePlayers + ", availablePermits=" + semaphore.availablePermits() + ", inFlight=" + ChunkyStallWatchdog.currentInFlight() + ". Aborting this scheduler admission and requesting 'chunky pause' before the 60s server Watchdog limit.");
        }
        ChunkyRuntimeSafety.queuePause(string);
        throw new InterruptedException("PlainCraft Chunky admission timed out after " + l + "ms");
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static long acquireTeleportAdmissionPause(String string) {
        String string2 = string == null || string.isBlank() ? "unknown" : string.trim();
        long l = System.nanoTime();
        long l2 = NEXT_TELEPORT_TOKEN.getAndIncrement();
        Object object = TELEPORT_ADMISSION_MONITOR;
        synchronized (object) {
            ChunkyRuntimeSafety.purgeExpiredTeleportTokens(l);
            boolean bl = TELEPORT_ADMISSION_TOKENS.isEmpty();
            TELEPORT_ADMISSION_TOKENS.put(l2, new TeleportAdmissionToken(string2, l + TELEPORT_TOKEN_LIFETIME_NANOS));
            ChunkyRuntimeSafety.refreshTeleportTokenSnapshot();
            TELEPORT_ADMISSION_MONITOR.notifyAll();
            if (bl) {
                System.out.println("[PlainCraft Chunky AutoGen] Teleport foreground window active; new Chunky admissions are paused without cancelling in-flight or save tasks. token=" + l2 + ", owner=" + string2 + ".");
            }
        }
        return l2;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean releaseTeleportAdmissionPause(long l) {
        Object object = TELEPORT_ADMISSION_MONITOR;
        synchronized (object) {
            ChunkyRuntimeSafety.purgeExpiredTeleportTokens(System.nanoTime());
            TeleportAdmissionToken teleportAdmissionToken = TELEPORT_ADMISSION_TOKENS.remove(l);
            if (teleportAdmissionToken == null) {
                return false;
            }
            ChunkyRuntimeSafety.refreshTeleportTokenSnapshot();
            TELEPORT_ADMISSION_MONITOR.notifyAll();
            System.out.println("[PlainCraft Chunky AutoGen] Teleport foreground token released: token=" + l + ", owner=" + teleportAdmissionToken.owner + ", remaining=" + TELEPORT_ADMISSION_TOKENS.size() + ". Existing manual Chunky pause state was not changed.");
            return true;
        }
    }

    public static boolean teleportAdmissionPauseActive() {
        return teleportAdmissionTokenCount > 0 && System.nanoTime() - teleportLatestExpiryNanos < 0L;
    }

    public static int teleportAdmissionPauseCount() {
        return ChunkyRuntimeSafety.teleportAdmissionPauseActive() ? teleportAdmissionTokenCount : 0;
    }

    public static void onInvalidChunkPosition(Object object, Object object2) {
        if (!AdaptiveChunkController.hasActiveTasks() || !CORRUPTION_FUSE.compareAndSet(false, true)) {
            return;
        }
        int n = ChunkyRuntimeSafety.coordinate(object, "field_9181");
        int n2 = ChunkyRuntimeSafety.coordinate(object, "field_9180");
        int n3 = ChunkyRuntimeSafety.coordinate(object2, "field_9181");
        int n4 = ChunkyRuntimeSafety.coordinate(object2, "field_9180");
        String string = ChunkyRuntimeSafety.regionFileName(n3, n4);
        System.err.println("[PlainCraft Chunky AutoGen] SAFETY FUSE: Chunk found in invalid location; stored=[" + n + "," + n2 + "], requested=[" + n3 + "," + n4 + "], region=" + string + ". Pausing Chunky immediately to prevent error flooding and further world damage.");
        ChunkyRuntimeSafety.queuePause("invalid-region-" + string);
    }

    static String regionFileName(int n, int n2) {
        return "r." + Math.floorDiv(n, 32) + "." + Math.floorDiv(n2, 32) + ".mca";
    }

    static int clampNoPlayerForTest(int n, int n2, int n3) {
        return n3 == 0 ? Math.min(n, Math.max(1, n2)) : n;
    }

    static int clampPlayerOnlineForTest(int n, int n2, int n3) {
        return n2 > 0 ? Math.min(n, Math.max(1, n3 - 2)) : n;
    }

    static boolean tryAcquireForTest(Semaphore semaphore, long l) throws InterruptedException {
        return semaphore.tryAcquire(l, TimeUnit.MILLISECONDS);
    }

    static void applyAutomaticTeleportStateForTest(boolean bl) {
        ChunkyRuntimeSafety.applyAutomaticTeleportState(bl, System.nanoTime(), "self-test");
    }

    static void pollAutomaticTeleportSourcesForTest() {
        ChunkyRuntimeSafety.resetTwilightBridgeCache();
        ChunkyRuntimeSafety.syncAutomaticTeleportAdmission();
    }

    private static void syncAutomaticTeleportAdmission() {
        long l;
        boolean bl;
        ChunkyRuntimeSafety.applyAutomaticTeleportState(bl, l, (bl = ChunkyRuntimeSafety.readTwilightPrewarmActive(l = System.nanoTime())) ? "foreground-active" : "foreground-inactive");
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static boolean readTwilightPrewarmActive(long l) {
        if (l - twilightRefreshAfterNanos < 0L) {
            return cachedTwilightPrewarmActive;
        }
        Object object = AUTOMATIC_TELEPORT_BRIDGE_MONITOR;
        synchronized (object) {
            boolean bl;
            if (l - twilightRefreshAfterNanos < 0L) {
                return cachedTwilightPrewarmActive;
            }
            cachedTwilightPrewarmActive = bl = ChunkyRuntimeSafety.invokeBoolean(TWILIGHT_PREWARM_ACTIVE);
            twilightRefreshAfterNanos = l + TWILIGHT_ACTIVE_REFRESH_NANOS;
            return bl;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void applyAutomaticTeleportState(boolean bl, long l, String string) {
        Object object = AUTOMATIC_TELEPORT_BRIDGE_MONITOR;
        synchronized (object) {
            if (bl) {
                if (automaticTeleportAdmissionToken == 0L) {
                    automaticTeleportAdmissionToken = ChunkyRuntimeSafety.acquireTeleportAdmissionPause("teleport-foreground-auto-bridge");
                    automaticTeleportRenewAfterNanos = l + TELEPORT_TOKEN_RENEW_NANOS;
                    System.out.println("[PlainCraft Chunky AutoGen] Automatic teleport foreground admission bridge engaged; reason=" + string + ".");
                } else if (l - automaticTeleportRenewAfterNanos >= 0L) {
                    long l2 = automaticTeleportAdmissionToken;
                    automaticTeleportAdmissionToken = ChunkyRuntimeSafety.acquireTeleportAdmissionPause("teleport-foreground-auto-bridge-renewal");
                    automaticTeleportRenewAfterNanos = l + TELEPORT_TOKEN_RENEW_NANOS;
                    ChunkyRuntimeSafety.releaseTeleportAdmissionPause(l2);
                }
                return;
            }
            long l3 = automaticTeleportAdmissionToken;
            automaticTeleportAdmissionToken = 0L;
            automaticTeleportRenewAfterNanos = 0L;
            if (l3 != 0L) {
                ChunkyRuntimeSafety.releaseTeleportAdmissionPause(l3);
                System.out.println("[PlainCraft Chunky AutoGen] Automatic teleport foreground admission bridge released; reason=" + string + ".");
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void resetTwilightBridgeCache() {
        Object object = AUTOMATIC_TELEPORT_BRIDGE_MONITOR;
        synchronized (object) {
            cachedTwilightPrewarmActive = false;
            twilightRefreshAfterNanos = 0L;
        }
    }

    private static void registerStopLifecycleIfAvailable() {
        if (!STOP_LIFECYCLE_REGISTRATION_ATTEMPTED.compareAndSet(false, true)) {
            return;
        }
        try {
            ClassLoader classLoader = ChunkyRuntimeSafety.class.getClassLoader();
            Class<?> clazz = Class.forName("net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents", false, classLoader);
            Class<?> clazz2 = Class.forName("net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents$ServerStopping", false, classLoader);
            Field field = clazz.getField("SERVER_STOPPING");
            Object object2 = field.get(null);
            Object object3 = Proxy.newProxyInstance(classLoader, new Class[]{clazz2}, (object, method, objectArray) -> {
                if (method.getDeclaringClass() == Object.class) {
                    return switch (method.getName()) {
                        case "toString" -> "PlainCraftChunkyTeleportStopCallback";
                        case "hashCode" -> System.identityHashCode(object);
                        case "equals" -> object == objectArray[0];
                        default -> null;
                    };
                }
                ChunkyRuntimeSafety.observeServer(null);
                return null;
            });
            ChunkyRuntimeSafety.invokePublicEventRegister(object2, field.getType(), object3);
            stopLifecycleCallback = object3;
        }
        catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Server-stopping lifecycle bridge unavailable; automatic teleport tokens still retain their five-minute lease: " + String.valueOf(throwable) + ".");
        }
    }

    static void invokePublicEventRegisterForTest(Object object, Class<?> clazz, Object object2) throws ReflectiveOperationException {
        ChunkyRuntimeSafety.invokePublicEventRegister(object, clazz, object2);
    }

    private static void invokePublicEventRegister(Object object, Class<?> clazz, Object object2) throws ReflectiveOperationException {
        Method method = null;
        for (Method method2 : clazz.getMethods()) {
            if (!"register".equals(method2.getName()) || method2.getParameterCount() != 1 || !Modifier.isPublic(method2.getDeclaringClass().getModifiers())) continue;
            method = method2;
            break;
        }
        if (method == null) {
            throw new NoSuchMethodException(clazz.getName() + ".register");
        }
        method.invoke(object, object2);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static boolean awaitTeleportAdmissionWindow() throws InterruptedException {
        boolean bl = false;
        Object object = TELEPORT_ADMISSION_MONITOR;
        synchronized (object) {
            ChunkyRuntimeSafety.purgeExpiredTeleportTokens(System.nanoTime());
            while (!TELEPORT_ADMISSION_TOKENS.isEmpty()) {
                bl = true;
                TELEPORT_ADMISSION_MONITOR.wait(250L);
                ChunkyRuntimeSafety.purgeExpiredTeleportTokens(System.nanoTime());
            }
        }
        return bl;
    }

    private static void purgeExpiredTeleportTokens(long l) {
        boolean bl = TELEPORT_ADMISSION_TOKENS.entrySet().removeIf(entry -> {
            if (l - ((TeleportAdmissionToken)entry.getValue()).expiresAtNanos < 0L) {
                return false;
            }
            System.err.println("[PlainCraft Chunky AutoGen] Expired leaked teleport foreground token=" + String.valueOf(entry.getKey()) + ", owner=" + ((TeleportAdmissionToken)entry.getValue()).owner + "; Chunky admissions may resume if no other token remains.");
            return true;
        });
        if (bl) {
            ChunkyRuntimeSafety.refreshTeleportTokenSnapshot();
            TELEPORT_ADMISSION_MONITOR.notifyAll();
        }
    }

    private static void refreshTeleportTokenSnapshot() {
        int n = TELEPORT_ADMISSION_TOKENS.size();
        long l = 0L;
        for (TeleportAdmissionToken teleportAdmissionToken : TELEPORT_ADMISSION_TOKENS.values()) {
            if (teleportAdmissionToken.expiresAtNanos - l <= 0L) continue;
            l = teleportAdmissionToken.expiresAtNanos;
        }
        teleportLatestExpiryNanos = l;
        teleportAdmissionTokenCount = n;
    }

    private static int clampPlayerOnline(int n, int n2, int n3, String string) {
        if (n2 <= 0) {
            return n;
        }
        int n4 = Math.max(1, n3 - 2);
        if (n > n4 && PLAYER_CLAMP_LOGGED.compareAndSet(false, true)) {
            System.out.println("[PlainCraft Chunky AutoGen] Player-online foreground guard: " + string + " workingCount capped at " + n4 + " instead of " + n + "; C2ME parallelism=" + n3 + ", reserved=2, onlinePlayers=" + n2 + ".");
        }
        return Math.min(n, n4);
    }

    private static int inspectOnlinePlayers(Object object) {
        if (object == null) {
            return -1;
        }
        try {
            int n;
            Method method = object.getClass().getMethod("method_3760", new Class[0]);
            Object object2 = method.invoke(object, new Object[0]);
            Method method2 = object2.getClass().getMethod("method_14571", new Class[0]);
            Object object3 = method2.invoke(object2, new Object[0]);
            if (object3 instanceof List) {
                List list = (List)object3;
                n = list.size();
            } else {
                n = -1;
            }
            return n;
        }
        catch (ReflectiveOperationException | RuntimeException exception) {
            return -1;
        }
    }

    private static Method findBooleanMethod(String string, String string2) {
        try {
            Class<?> clazz = Class.forName(string, false, ChunkyRuntimeSafety.class.getClassLoader());
            Method method = clazz.getMethod(string2, new Class[0]);
            return method.getReturnType() == Boolean.TYPE && Modifier.isStatic(method.getModifiers()) ? method : null;
        }
        catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
            return null;
        }
    }

    private static boolean invokeBoolean(Method method) {
        if (method == null) {
            return false;
        }
        try {
            boolean bl = Boolean.TRUE.equals(method.invoke(null, new Object[0]));
            TWILIGHT_BRIDGE_FAILURE_LOGGED.set(false);
            return bl;
        }
        catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
            if (TWILIGHT_BRIDGE_FAILURE_LOGGED.compareAndSet(false, true)) {
                System.err.println("[PlainCraft Chunky AutoGen] Teleport foreground active probe failed; releasing only the automatic admission token: " + String.valueOf(throwable) + ".");
            }
            return false;
        }
    }

    private static int loadC2meParallelism() {
        Object object;
        Properties properties = new Properties();
        Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
        if (Files.isRegularFile(path, new LinkOption[0])) {
            try {
                object = Files.newBufferedReader(path, StandardCharsets.UTF_8);
                try {
                    properties.load((Reader)object);
                }
                finally {
                    if (object != null) {
                        ((Reader)object).close();
                    }
                }
            }
            catch (IOException iOException) {
                // empty catch block
            }
        }
        object = properties.getProperty("performanceC2meParallelism", "6").trim();
        try {
            return Math.max(2, Math.min(128, Integer.parseInt((String)object)));
        }
        catch (NumberFormatException numberFormatException) {
            return 6;
        }
    }

    private static int coordinate(Object object, String string) {
        if (object == null) {
            return Integer.MIN_VALUE;
        }
        try {
            Field field = object.getClass().getField(string);
            return field.getInt(object);
        }
        catch (ReflectiveOperationException | RuntimeException exception) {
            return Integer.MIN_VALUE;
        }
    }

    private static void queuePause(String string) {
        Executor executor;
        Object object;
        block5: {
            block4: {
                object = server;
                if (!(object instanceof Executor)) break block4;
                executor = (Executor)object;
                if (PAUSE_QUEUED.compareAndSet(false, true)) break block5;
            }
            if (object == null) {
                System.err.println("[PlainCraft Chunky AutoGen] SAFETY FUSE could not queue 'chunky pause': MinecraftServer reference is unavailable; context=" + string + ".");
            }
            return;
        }
        executor.execute(() -> ChunkyRuntimeSafety.runPauseCommand(object, string));
    }

    private static void runPauseCommand(Object object, String string) {
        try {
            Method method = object.getClass().getMethod("method_3734", new Class[0]);
            Method method2 = object.getClass().getMethod("method_3739", new Class[0]);
            Object object2 = method.invoke(object, new Object[0]);
            Object object3 = method2.invoke(object, new Object[0]);
            Method method3 = null;
            for (Method method4 : object2.getClass().getMethods()) {
                if (!"method_44252".equals(method4.getName()) || method4.getParameterCount() != 2 || method4.getParameterTypes()[1] != String.class) continue;
                method3 = method4;
                break;
            }
            if (method3 == null) {
                throw new NoSuchMethodException("CommandManager.method_44252");
            }
            method3.invoke(object2, object3, "chunky pause");
            System.err.println("[PlainCraft Chunky AutoGen] SAFETY FUSE executed 'chunky pause' on the server thread; context=" + string + ".");
        }
        catch (ReflectiveOperationException | RuntimeException exception) {
            System.err.println("[PlainCraft Chunky AutoGen] SAFETY FUSE failed to execute 'chunky pause'; context=" + string + ", error=" + String.valueOf(exception) + ".");
        }
    }

    static {
        onlinePlayers = -1;
        configuredC2meParallelism = ChunkyRuntimeSafety.loadC2meParallelism();
    }

    private record TeleportAdmissionToken(String owner, long expiresAtNanos) {
    }
}

