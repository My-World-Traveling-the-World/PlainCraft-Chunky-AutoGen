/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicLong;

public final class GoldenErdtreeChunkyBridge {
    private static final AtomicLong NOTIFICATIONS = new AtomicLong();
    private static final AtomicLong MATCHES = new AtomicLong();
    private static final AtomicLong EXISTING_CHUNKS = new AtomicLong();
    private static final AtomicLong FAILURES = new AtomicLong();
    private static volatile Reflection reflection;
    private static volatile boolean unavailable;
    private static volatile boolean enabledLogged;

    private GoldenErdtreeChunkyBridge() {
    }

    public static Object chain(Object object2, Object object3, Boolean bl, Object object4) {
        Target target;
        CompletionStage completionStage;
        block10: {
            block9: {
                if (!(object4 instanceof CompletionStage)) break block9;
                completionStage = (CompletionStage)object4;
                if (!unavailable) break block10;
            }
            return object4;
        }
        try {
            target = GoldenErdtreeChunkyBridge.target(object2, object3);
            if (!Boolean.TRUE.equals(target.access.isChunkyTreeChunk.invoke(null, target.serverLevel, target.chunkX, target.chunkZ))) {
                return object4;
            }
        }
        catch (ClassNotFoundException classNotFoundException) {
            unavailable = true;
            System.out.println("[PlainCraft Chunky AutoGen] Golden Erdtree bridge inactive: sapling mod is not installed.");
            return object4;
        }
        catch (Throwable throwable) {
            FAILURES.incrementAndGet();
            System.err.println("[PlainCraft Chunky AutoGen] Golden Erdtree target check failed: " + String.valueOf(GoldenErdtreeChunkyBridge.unwrap(throwable)));
            return object4;
        }
        if (Boolean.TRUE.equals(bl)) {
            EXISTING_CHUNKS.incrementAndGet();
        }
        return completionStage.thenCompose(object -> GoldenErdtreeChunkyBridge.request(target));
    }

    public static void reset() {
        NOTIFICATIONS.set(0L);
        MATCHES.set(0L);
        EXISTING_CHUNKS.set(0L);
        FAILURES.set(0L);
    }

    public static void logSummary() {
        if (!enabledLogged && unavailable) {
            return;
        }
        System.out.printf("[PlainCraft Chunky AutoGen] Golden Erdtree bridge: notifications=%d, matches=%d, existingChunks=%d, failures=%d.%n", NOTIFICATIONS.get(), MATCHES.get(), EXISTING_CHUNKS.get(), FAILURES.get());
    }

    private static CompletionStage<Void> request(Target target) {
        CompletableFuture<Void> completableFuture = new CompletableFuture<Void>();
        try {
            target.execute.invoke(target.server, () -> GoldenErdtreeChunkyBridge.invokeManager(target.access, target.serverLevel, target.chunkX, target.chunkZ, completableFuture));
        }
        catch (Throwable throwable) {
            FAILURES.incrementAndGet();
            System.err.println("[PlainCraft Chunky AutoGen] Golden Erdtree bridge request failed: " + String.valueOf(GoldenErdtreeChunkyBridge.unwrap(throwable)));
            completableFuture.completeExceptionally(GoldenErdtreeChunkyBridge.unwrap(throwable));
        }
        return completableFuture;
    }

    private static Target target(Object object, Object object2) throws ReflectiveOperationException {
        Reflection reflection = GoldenErdtreeChunkyBridge.reflection(object, object2);
        Object object3 = reflection.getSelection.invoke(object, new Object[0]);
        Object object4 = reflection.selectionWorld.invoke(object3, new Object[0]);
        WorldAccess worldAccess = reflection.worldAccess(object4);
        Object object5 = worldAccess.getWorld.invoke(object4, new Object[0]);
        Object object6 = worldAccess.getServer.invoke(object5, new Object[0]);
        int n = ((Number)reflection.coordinateX.invoke(object2, new Object[0])).intValue();
        int n2 = ((Number)reflection.coordinateZ.invoke(object2, new Object[0])).intValue();
        return new Target(reflection, worldAccess.execute, object5, object6, n, n2);
    }

    private static void invokeManager(Reflection reflection, Object object2, int n, int n2, CompletableFuture<Void> completableFuture) {
        NOTIFICATIONS.incrementAndGet();
        try {
            Object object3 = reflection.onChunkyChunkAvailable.invoke(null, object2, n, n2);
            if (!(object3 instanceof CompletionStage)) {
                throw new IllegalStateException("Golden Erdtree Chunky API did not return CompletionStage");
            }
            CompletionStage completionStage = (CompletionStage)object3;
            completionStage.whenComplete((object, throwable) -> {
                if (throwable != null) {
                    FAILURES.incrementAndGet();
                    completableFuture.completeExceptionally(GoldenErdtreeChunkyBridge.unwrap(throwable));
                    return;
                }
                if (Boolean.TRUE.equals(object)) {
                    MATCHES.incrementAndGet();
                }
                completableFuture.complete(null);
            });
        }
        catch (Throwable throwable2) {
            FAILURES.incrementAndGet();
            completableFuture.completeExceptionally(GoldenErdtreeChunkyBridge.unwrap(throwable2));
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection(Object object, Object object2) throws ReflectiveOperationException {
        Reflection reflection = GoldenErdtreeChunkyBridge.reflection;
        if (reflection != null && reflection.taskClass.isInstance(object) && reflection.coordinateClass.isInstance(object2)) {
            return reflection;
        }
        Class<GoldenErdtreeChunkyBridge> clazz = GoldenErdtreeChunkyBridge.class;
        synchronized (GoldenErdtreeChunkyBridge.class) {
            reflection = GoldenErdtreeChunkyBridge.reflection;
            if (reflection == null || !reflection.taskClass.isInstance(object) || !reflection.coordinateClass.isInstance(object2)) {
                GoldenErdtreeChunkyBridge.reflection = reflection = new Reflection(object.getClass(), object2.getClass());
                if (!enabledLogged) {
                    enabledLogged = true;
                    System.out.println("[PlainCraft Chunky AutoGen] Golden Erdtree Chunky bridge active: tree slices now participate in each Chunky chunk future.");
                }
            }
            // ** MonitorExit[var3_3] (shouldn't be in output)
            return reflection;
        }
    }

    private static Throwable unwrap(Throwable throwable) {
        Throwable throwable2 = throwable;
        while ((throwable2 instanceof InvocationTargetException || throwable2 instanceof CompletionException) && throwable2.getCause() != null) {
            throwable2 = throwable2.getCause();
        }
        return throwable2;
    }

    private static Method method(Class<?> clazz, String string, int n) throws NoSuchMethodException {
        for (Class<?> clazz2 = clazz; clazz2 != null; clazz2 = clazz2.getSuperclass()) {
            for (Method method : clazz2.getDeclaredMethods()) {
                if (!method.getName().equals(string) || method.getParameterCount() != n) continue;
                method.setAccessible(true);
                return method;
            }
        }
        throw new NoSuchMethodException(clazz.getName() + "." + string);
    }

    private static Method serverGetter(Class<?> clazz) throws NoSuchMethodException {
        for (Class<?> clazz2 = clazz; clazz2 != null; clazz2 = clazz2.getSuperclass()) {
            for (Method method : clazz2.getDeclaredMethods()) {
                if (method.getParameterCount() != 0 || !method.getReturnType().getName().equals("net.minecraft.server.MinecraftServer")) continue;
                method.setAccessible(true);
                return method;
            }
        }
        throw new NoSuchMethodException(clazz.getName() + " server getter");
    }

    private static Method chunkyApi(Class<?> clazz) throws NoSuchMethodException {
        for (Method method : clazz.getDeclaredMethods()) {
            if (!method.getName().equals("onChunkyChunkAvailable") || method.getParameterCount() != 3 || !Modifier.isStatic(method.getModifiers())) continue;
            method.setAccessible(true);
            return method;
        }
        throw new NoSuchMethodException(clazz.getName() + ".onChunkyChunkAvailable");
    }

    private static Method targetApi(Class<?> clazz) throws NoSuchMethodException {
        for (Method method : clazz.getDeclaredMethods()) {
            if (!method.getName().equals("isChunkyTreeChunk") || method.getParameterCount() != 3 || !Modifier.isStatic(method.getModifiers())) continue;
            method.setAccessible(true);
            return method;
        }
        throw new NoSuchMethodException(clazz.getName() + ".isChunkyTreeChunk");
    }

    private record Target(Reflection access, Method execute, Object serverLevel, Object server, int chunkX, int chunkZ) {
    }

    private static final class Reflection {
        private final Class<?> taskClass;
        private final Class<?> coordinateClass;
        private final Method getSelection;
        private final Method selectionWorld;
        private final Method coordinateX;
        private final Method coordinateZ;
        private final Method onChunkyChunkAvailable;
        private final Method isChunkyTreeChunk;
        private volatile WorldAccess worldAccess;

        private Reflection(Class<?> clazz, Class<?> clazz2) throws ReflectiveOperationException {
            this.taskClass = clazz;
            this.coordinateClass = clazz2;
            this.getSelection = GoldenErdtreeChunkyBridge.method(clazz, "getSelection", 0);
            Class<?> clazz3 = this.getSelection.getReturnType();
            this.selectionWorld = GoldenErdtreeChunkyBridge.method(clazz3, "world", 0);
            this.coordinateX = GoldenErdtreeChunkyBridge.method(clazz2, "x", 0);
            this.coordinateZ = GoldenErdtreeChunkyBridge.method(clazz2, "z", 0);
            Class<?> clazz4 = Class.forName("local.plaincraft.erdtreesapling.ErdtreeGenerationManager", false, clazz.getClassLoader());
            this.onChunkyChunkAvailable = GoldenErdtreeChunkyBridge.chunkyApi(clazz4);
            this.isChunkyTreeChunk = GoldenErdtreeChunkyBridge.targetApi(clazz4);
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        private WorldAccess worldAccess(Object object) throws ReflectiveOperationException {
            WorldAccess worldAccess = this.worldAccess;
            if (worldAccess != null && worldAccess.platformWorldClass.isInstance(object)) {
                return worldAccess;
            }
            Reflection reflection = this;
            synchronized (reflection) {
                worldAccess = this.worldAccess;
                if (worldAccess == null || !worldAccess.platformWorldClass.isInstance(object)) {
                    Class<?> clazz = object.getClass();
                    Method method = GoldenErdtreeChunkyBridge.method(clazz, "getWorld", 0);
                    Class<?> clazz2 = method.getReturnType();
                    Method method2 = GoldenErdtreeChunkyBridge.serverGetter(clazz2);
                    Class<?> clazz3 = method2.getReturnType();
                    Method method3 = clazz3.getMethod("execute", Runnable.class);
                    method3.setAccessible(true);
                    this.worldAccess = worldAccess = new WorldAccess(clazz, method, method2, method3);
                }
                return worldAccess;
            }
        }
    }

    private record WorldAccess(Class<?> platformWorldClass, Method getWorld, Method getServer, Method execute) {
    }
}

