/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public final class PlayerChunkPriorityGuard {
    private static volatile Settings settings = Settings.disabled();
    private static volatile Snapshot snapshot = Snapshot.inactive();
    private static final IdentityHashMap<Object, PlayerPosition> players = new IdentityHashMap();
    private static final AtomicLong interactionUntilNanos = new AtomicLong();
    private static volatile Method playerManagerMethod;
    private static volatile Method playerListMethod;
    private static volatile Method playerXMethod;
    private static volatile Method playerZMethod;
    private static long lastSampleNanos;
    private static volatile boolean observationFailureLogged;

    private PlayerChunkPriorityGuard() {
    }

    static synchronized void configure(boolean bl, int n, int n2, long l, long l2, long l3) {
        int n3 = Math.max(1, n);
        int n4 = PlayerChunkPriorityGuard.clamp(n2, 1, n3);
        settings = new Settings(bl, n3, n4, Math.max(100L, l) * 1000000L, Math.max(250L, l2) * 1000000L, Math.max(500L, l3) * 1000000L);
        PlayerChunkPriorityGuard.reset();
    }

    public static void observeServer(Object object) {
        block9: {
            Settings settings = PlayerChunkPriorityGuard.settings;
            if (!settings.enabled || object == null) {
                if (PlayerChunkPriorityGuard.snapshot.players > 0 || PlayerChunkPriorityGuard.snapshot.active) {
                    PlayerChunkPriorityGuard.reset();
                }
                return;
            }
            long l = System.nanoTime();
            if (l - lastSampleNanos < settings.sampleNanos) {
                return;
            }
            lastSampleNanos = l;
            try {
                Collection<?> collection = PlayerChunkPriorityGuard.playerList(object);
                int n = 0;
                int n2 = 0;
                IdentityHashMap identityHashMap = new IdentityHashMap();
                for (Object obj : collection) {
                    long l2;
                    Position position;
                    if (obj == null || (position = PlayerChunkPriorityGuard.position(obj)) == null) continue;
                    ++n;
                    identityHashMap.put(obj, Boolean.TRUE);
                    PlayerPosition playerPosition = players.get(obj);
                    long l3 = l2 = playerPosition == null ? 0L : playerPosition.lastMovedNanos;
                    if (playerPosition != null && (Math.abs(playerPosition.x - position.x) >= 1.0 || Math.abs(playerPosition.z - position.z) >= 1.0)) {
                        l2 = l;
                    }
                    players.put(obj, new PlayerPosition(position.chunkX, position.chunkZ, position.x, position.z, l2));
                    if (l - l2 > settings.settleNanos) continue;
                    ++n2;
                }
                Iterator<Object> iterator = players.keySet().iterator();
                while (iterator.hasNext()) {
                    if (identityHashMap.containsKey(iterator.next())) continue;
                    iterator.remove();
                }
                if (n == 0) {
                    interactionUntilNanos.set(0L);
                }
                boolean bl = PlayerChunkPriorityGuard.isInteractionActive(l);
                boolean bl2 = n2 > 0 || bl;
                int n3 = bl2 ? settings.movingCap : settings.maximumWorkingCount;
                snapshot = new Snapshot(n, n2, bl, bl2, n3);
            }
            catch (Throwable throwable) {
                snapshot = Snapshot.inactive();
                players.clear();
                if (observationFailureLogged) break block9;
                observationFailureLogged = true;
                System.err.println("[PlainCraft Chunky AutoGen] Player chunk priority observation failed; leaving normal Chunky admission active: " + String.valueOf(throwable) + ".");
            }
        }
    }

    public static void markInteraction() {
        Settings settings = PlayerChunkPriorityGuard.settings;
        if (!settings.enabled) {
            return;
        }
        long l = System.nanoTime() + settings.interactionGraceNanos;
        interactionUntilNanos.accumulateAndGet(l, Math::max);
    }

    public static boolean isForegroundActivityActive() {
        Snapshot snapshot = PlayerChunkPriorityGuard.snapshot;
        return snapshot.movingPlayers > 0 || PlayerChunkPriorityGuard.isInteractionActive(System.nanoTime());
    }

    public static boolean isInteractionActive() {
        return PlayerChunkPriorityGuard.isInteractionActive(System.nanoTime());
    }

    static int limitWorkingCount(int n) {
        Snapshot snapshot = PlayerChunkPriorityGuard.snapshot;
        if (PlayerChunkPriorityGuard.isInteractionActive(System.nanoTime())) {
            return Math.max(1, Math.min(n, PlayerChunkPriorityGuard.settings.movingCap));
        }
        return Math.max(1, Math.min(n, snapshot.cap));
    }

    static boolean shouldHoldNewAdmissions(int n) {
        if (PlayerChunkPriorityGuard.isInteractionActive(System.nanoTime())) {
            return true;
        }
        Snapshot snapshot = PlayerChunkPriorityGuard.snapshot;
        return snapshot.active && n > snapshot.cap;
    }

    static Snapshot snapshot() {
        Snapshot snapshot = PlayerChunkPriorityGuard.snapshot;
        boolean bl = PlayerChunkPriorityGuard.isInteractionActive(System.nanoTime());
        if (bl && !snapshot.interacting) {
            return new Snapshot(snapshot.players, snapshot.movingPlayers, true, true, Math.min(snapshot.cap, PlayerChunkPriorityGuard.settings.movingCap));
        }
        return snapshot;
    }

    static synchronized void reset() {
        players.clear();
        interactionUntilNanos.set(0L);
        lastSampleNanos = 0L;
        observationFailureLogged = false;
        snapshot = Snapshot.inactive();
    }

    private static Collection<?> playerList(Object object) throws ReflectiveOperationException {
        Object object2;
        Object object3;
        Method method = playerManagerMethod;
        if (method == null) {
            playerManagerMethod = method = PlayerChunkPriorityGuard.findMethod(object.getClass(), "method_3760");
        }
        if ((object3 = method.invoke(object, new Object[0])) == null) {
            return List.of();
        }
        Method method2 = playerListMethod;
        if (method2 == null || !method2.getDeclaringClass().isInstance(object3)) {
            playerListMethod = method2 = PlayerChunkPriorityGuard.findMethod(object3.getClass(), "method_14571");
        }
        if ((object2 = method2.invoke(object3, new Object[0])) instanceof Collection) {
            Collection collection = (Collection)object2;
            return collection;
        }
        return List.of();
    }

    private static Position position(Object object) throws ReflectiveOperationException {
        Number number;
        Object object2;
        block5: {
            block4: {
                Object object3;
                Method method = playerXMethod;
                Method method2 = playerZMethod;
                if (method == null || method2 == null || !method.getDeclaringClass().isInstance(object) || !method2.getDeclaringClass().isInstance(object)) {
                    object3 = object.getClass();
                    method = PlayerChunkPriorityGuard.findMethod(object3, "method_23317");
                    method2 = PlayerChunkPriorityGuard.findMethod(object3, "method_23321");
                    playerXMethod = method;
                    playerZMethod = method2;
                }
                object3 = method.invoke(object, new Object[0]);
                object2 = method2.invoke(object, new Object[0]);
                if (!(object3 instanceof Number)) break block4;
                number = (Number)object3;
                if (object2 instanceof Number) break block5;
            }
            return null;
        }
        Number number2 = (Number)object2;
        double d = number.doubleValue();
        double d2 = number2.doubleValue();
        return new Position(PlayerChunkPriorityGuard.floorChunk(d), PlayerChunkPriorityGuard.floorChunk(d2), d, d2);
    }

    private static Method findMethod(Class<?> clazz, String string) throws NoSuchMethodException {
        for (Class<?> clazz2 = clazz; clazz2 != null; clazz2 = clazz2.getSuperclass()) {
            try {
                Method method = clazz2.getDeclaredMethod(string, new Class[0]);
                method.setAccessible(true);
                return method;
            }
            catch (NoSuchMethodException noSuchMethodException) {
                continue;
            }
        }
        throw new NoSuchMethodException(clazz.getName() + "." + string + "()");
    }

    private static int floorChunk(double d) {
        return (int)Math.floor(d / 16.0);
    }

    private static int clamp(int n, int n2, int n3) {
        return Math.max(n2, Math.min(n3, n));
    }

    private static boolean isInteractionActive(long l) {
        return l < interactionUntilNanos.get();
    }

    private record Settings(boolean enabled, int maximumWorkingCount, int movingCap, long sampleNanos, long settleNanos, long interactionGraceNanos) {
        private static Settings disabled() {
            return new Settings(false, Integer.MAX_VALUE, Integer.MAX_VALUE, 1000000000L, 1000000000L, 1000000000L);
        }
    }

    record Snapshot(int players, int movingPlayers, boolean interacting, boolean active, int cap) {
        private static Snapshot inactive() {
            return new Snapshot(0, 0, false, false, Integer.MAX_VALUE);
        }
    }

    private record Position(int chunkX, int chunkZ, double x, double z) {
    }

    private record PlayerPosition(int chunkX, int chunkZ, double x, double z, long lastMovedNanos) {
    }
}

