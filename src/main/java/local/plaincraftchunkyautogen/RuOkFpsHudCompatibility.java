/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class RuOkFpsHudCompatibility {
    private static final long REFRESH_INTERVAL_NANOS = 1000000000L;
    private static boolean resolved;
    private static boolean available;
    private static boolean forced;
    private static boolean activationLogged;
    private static long lastRefreshNanos;
    private static int displayedFps;
    private static Object savedFpsCache;
    private static Field fpsCacheField;
    private static Method colorTextMethod;
    private static Method translatableTextMethod;
    private static Method textManagerRefreshMethod;

    private RuOkFpsHudCompatibility() {
    }

    public static synchronized void update(boolean bl, int n, long l) {
        if (!bl || n <= 0) {
            RuOkFpsHudCompatibility.restore();
            return;
        }
        if (!RuOkFpsHudCompatibility.resolve()) {
            return;
        }
        try {
            if (!forced) {
                savedFpsCache = fpsCacheField.get(null);
                forced = true;
                lastRefreshNanos = 0L;
            }
            if (displayedFps != n) {
                displayedFps = n;
                lastRefreshNanos = 0L;
            }
            if (lastRefreshNanos == 0L || l - lastRefreshNanos >= 1000000000L) {
                fpsCacheField.set(null, RuOkFpsHudCompatibility.createFpsText(n));
                textManagerRefreshMethod.invoke(null, new Object[0]);
                lastRefreshNanos = l;
                if (!activationLogged) {
                    activationLogged = true;
                    System.out.println("[PlainCraft Chunky AutoGen] RuOK FPS HUD compatibility active: ESC turbo display follows the configured FPS limit.");
                }
            }
        }
        catch (ReflectiveOperationException | RuntimeException exception) {
            RuOkFpsHudCompatibility.disable(exception);
        }
    }

    private static boolean resolve() {
        if (resolved) {
            return available;
        }
        resolved = true;
        try {
            ClassLoader classLoader = RuOkFpsHudCompatibility.class.getClassLoader();
            Class<?> clazz = Class.forName("team.teampotato.ruok.util.render.text.TextInfoUtil", true, classLoader);
            Class<?> clazz2 = Class.forName("team.teampotato.ruok.util.render.text.TextUtil", true, classLoader);
            Class<?> clazz3 = Class.forName("team.teampotato.ruok.util.render.text.TextManager", true, classLoader);
            Class<?> clazz4 = Class.forName("net.minecraft.class_2561", true, classLoader);
            fpsCacheField = clazz.getField("FPS_CACHE");
            colorTextMethod = clazz2.getMethod("getColorText", Integer.TYPE, Integer.TYPE, Integer.TYPE, Boolean.TYPE);
            translatableTextMethod = clazz4.getMethod("method_43469", String.class, Object[].class);
            textManagerRefreshMethod = clazz3.getMethod("refresh", new Class[0]);
            available = true;
        }
        catch (ClassNotFoundException classNotFoundException) {
            available = false;
        }
        catch (ReflectiveOperationException | RuntimeException exception) {
            RuOkFpsHudCompatibility.disable(exception);
        }
        return available;
    }

    private static Object createFpsText(int n) throws ReflectiveOperationException {
        Object object = colorTextMethod.invoke(null, n, 0, 120, false);
        Object object2 = colorTextMethod.invoke(null, n, 0, 120, false);
        Object object3 = colorTextMethod.invoke(null, n, 0, 120, false);
        return translatableTextMethod.invoke(null, "ruok.options.gui.fps", new Object[]{object, object2, object3});
    }

    private static void restore() {
        if (!forced) {
            return;
        }
        try {
            if (available && savedFpsCache != null) {
                fpsCacheField.set(null, savedFpsCache);
                textManagerRefreshMethod.invoke(null, new Object[0]);
            }
        }
        catch (ReflectiveOperationException | RuntimeException exception) {
            RuOkFpsHudCompatibility.disable(exception);
            return;
        }
        forced = false;
        savedFpsCache = null;
        lastRefreshNanos = 0L;
        displayedFps = -1;
    }

    private static void disable(Exception exception) {
        if (forced && fpsCacheField != null && savedFpsCache != null) {
            try {
                fpsCacheField.set(null, savedFpsCache);
                if (textManagerRefreshMethod != null) {
                    textManagerRefreshMethod.invoke(null, new Object[0]);
                }
            }
            catch (ReflectiveOperationException | RuntimeException exception2) {
                // empty catch block
            }
        }
        available = false;
        forced = false;
        savedFpsCache = null;
        lastRefreshNanos = 0L;
        displayedFps = -1;
        System.out.println("[PlainCraft Chunky AutoGen] RuOK FPS HUD compatibility disabled: " + exception.getClass().getSimpleName() + ": " + exception.getMessage());
    }

    static {
        displayedFps = -1;
    }
}

