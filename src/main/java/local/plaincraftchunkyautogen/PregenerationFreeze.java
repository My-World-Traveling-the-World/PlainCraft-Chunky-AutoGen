/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import local.plaincraftchunkyautogen.AdaptiveChunkController;

public final class PregenerationFreeze {
    private static final AtomicBoolean DELAYED_SAVE = new AtomicBoolean();
    private static volatile Object server;
    private static volatile Class<?> playerClass;
    private static volatile Method isOnThreadMethod;
    private static volatile Method executeMethod;
    private static volatile Method saveMethod;

    private PregenerationFreeze() {
    }

    public static void observeServer(Object object) {
        if (object != null) {
            server = object;
        }
    }

    public static boolean active() {
        return AdaptiveChunkController.turboModeActive();
    }

    public static boolean shouldFreezeServerWorld(Object object) {
        if (!PregenerationFreeze.active() || object == null) {
            return false;
        }
        for (Class<?> clazz = object.getClass(); clazz != null; clazz = clazz.getSuperclass()) {
            if (!clazz.getName().equals("net.minecraft.class_3218")) continue;
            return true;
        }
        return false;
    }

    public static boolean shouldTickEntity(Object object) {
        if (!PregenerationFreeze.active() || object == null) {
            return true;
        }
        try {
            Class<?> clazz = playerClass;
            if (clazz == null) {
                clazz = Class.forName("net.minecraft.class_1657");
                playerClass = clazz;
            }
            return clazz.isInstance(object);
        }
        catch (ClassNotFoundException classNotFoundException) {
            return object.getClass().getName().contains("Player");
        }
    }

    public static boolean delayRoutineSave(boolean bl, boolean bl2) {
        if (!PregenerationFreeze.active() || bl || bl2) {
            return false;
        }
        DELAYED_SAVE.set(true);
        return true;
    }

    public static void forceSaveAfterDrain() {
        Object object = server;
        if (object == null || !DELAYED_SAVE.getAndSet(false) && !PregenerationFreeze.active()) {
            return;
        }
        CompletableFuture completableFuture = new CompletableFuture();
        Runnable runnable = () -> {
            try {
                PregenerationFreeze.saveMethod(object).invoke(object, false, true, true);
                completableFuture.complete(null);
                System.out.println("[PlainCraft Chunky AutoGen] Pregeneration data fully saved after Chunky/Voxy drain.");
            }
            catch (Throwable throwable) {
                completableFuture.completeExceptionally(throwable);
            }
        };
        try {
            if (((Boolean)PregenerationFreeze.isOnThreadMethod(object).invoke(object, new Object[0])).booleanValue()) {
                runnable.run();
            } else {
                PregenerationFreeze.executeMethod(object).invoke(object, runnable);
            }
            completableFuture.get(180L, TimeUnit.SECONDS);
        }
        catch (Throwable throwable) {
            DELAYED_SAVE.set(true);
            System.err.println("[PlainCraft Chunky AutoGen] Forced post-generation save failed or timed out: " + String.valueOf(throwable));
        }
    }

    private static Method isOnThreadMethod(Object object) throws ReflectiveOperationException {
        Method method = isOnThreadMethod;
        if (method == null) {
            method = object.getClass().getMethod("method_18854", new Class[0]);
            method.setAccessible(true);
            isOnThreadMethod = method;
        }
        return method;
    }

    private static Method executeMethod(Object object) throws ReflectiveOperationException {
        Method method = executeMethod;
        if (method == null) {
            method = object.getClass().getMethod("execute", Runnable.class);
            method.setAccessible(true);
            executeMethod = method;
        }
        return method;
    }

    private static Method saveMethod(Object object) throws ReflectiveOperationException {
        Method method = saveMethod;
        if (method == null) {
            saveMethod = method = PregenerationFreeze.findMethod(object.getClass(), "method_39218", Boolean.TYPE, Boolean.TYPE, Boolean.TYPE);
        }
        return method;
    }

    private static Method findMethod(Class<?> clazz, String string, Class<?> ... classArray) throws NoSuchMethodException {
        for (Class<?> clazz2 = clazz; clazz2 != null; clazz2 = clazz2.getSuperclass()) {
            try {
                Method method = clazz2.getDeclaredMethod(string, classArray);
                method.setAccessible(true);
                return method;
            }
            catch (NoSuchMethodException noSuchMethodException) {
                continue;
            }
        }
        throw new NoSuchMethodException(clazz.getName() + "." + string);
    }
}

