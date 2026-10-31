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
   private static int displayedFps = -1;
   private static Object savedFpsCache;
   private static Field fpsCacheField;
   private static Method colorTextMethod;
   private static Method translatableTextMethod;
   private static Method textManagerRefreshMethod;

   private RuOkFpsHudCompatibility() {
   }

   public static synchronized void update(boolean var0, int var1, long var2) {
      if (!var0 || var1 <= 0) {
         restore();
      } else if (resolve()) {
         try {
            if (!forced) {
               savedFpsCache = fpsCacheField.get(null);
               forced = true;
               lastRefreshNanos = 0L;
            }

            if (displayedFps != var1) {
               displayedFps = var1;
               lastRefreshNanos = 0L;
            }

            if (lastRefreshNanos == 0L || var2 - lastRefreshNanos >= 1000000000L) {
               fpsCacheField.set(null, createFpsText(var1));
               textManagerRefreshMethod.invoke(null);
               lastRefreshNanos = var2;
               if (!activationLogged) {
                  activationLogged = true;
                  System.out.println("[PlainCraft Chunky AutoGen] RuOK FPS HUD compatibility active: ESC turbo display follows the configured FPS limit.");
               }
            }
         } catch (RuntimeException | ReflectiveOperationException var5) {
            disable(var5);
         }
      }
   }

   private static boolean resolve() {
      if (resolved) {
         return available;
      } else {
         resolved = true;

         try {
            ClassLoader var0 = RuOkFpsHudCompatibility.class.getClassLoader();
            Class var1 = Class.forName("team.teampotato.ruok.util.render.text.TextInfoUtil", true, var0);
            Class var2 = Class.forName("team.teampotato.ruok.util.render.text.TextUtil", true, var0);
            Class var3 = Class.forName("team.teampotato.ruok.util.render.text.TextManager", true, var0);
            Class var4 = Class.forName("net.minecraft.class_2561", true, var0);
            fpsCacheField = var1.getField("FPS_CACHE");
            colorTextMethod = var2.getMethod("getColorText", int.class, int.class, int.class, boolean.class);
            translatableTextMethod = var4.getMethod("method_43469", String.class, Object[].class);
            textManagerRefreshMethod = var3.getMethod("refresh");
            available = true;
         } catch (ClassNotFoundException var5) {
            available = false;
         } catch (RuntimeException | ReflectiveOperationException var6) {
            disable(var6);
         }

         return available;
      }
   }

   private static Object createFpsText(int var0) throws ReflectiveOperationException {
      Object var1 = colorTextMethod.invoke(null, var0, 0, 120, false);
      Object var2 = colorTextMethod.invoke(null, var0, 0, 120, false);
      Object var3 = colorTextMethod.invoke(null, var0, 0, 120, false);
      return translatableTextMethod.invoke(null, "ruok.options.gui.fps", new Object[]{var1, var2, var3});
   }

   private static void restore() {
      if (forced) {
         try {
            if (available && savedFpsCache != null) {
               fpsCacheField.set(null, savedFpsCache);
               textManagerRefreshMethod.invoke(null);
            }
         } catch (RuntimeException | ReflectiveOperationException var1) {
            disable(var1);
            return;
         }

         forced = false;
         savedFpsCache = null;
         lastRefreshNanos = 0L;
         displayedFps = -1;
      }
   }

   private static void disable(Exception var0) {
      if (forced && fpsCacheField != null && savedFpsCache != null) {
         try {
            fpsCacheField.set(null, savedFpsCache);
            if (textManagerRefreshMethod != null) {
               textManagerRefreshMethod.invoke(null);
            }
         } catch (RuntimeException | ReflectiveOperationException var2) {
         }
      }

      available = false;
      forced = false;
      savedFpsCache = null;
      lastRefreshNanos = 0L;
      displayedFps = -1;
      System.out.println("[PlainCraft Chunky AutoGen] RuOK FPS HUD compatibility disabled: " + var0.getClass().getSimpleName() + ": " + var0.getMessage());
   }
}
