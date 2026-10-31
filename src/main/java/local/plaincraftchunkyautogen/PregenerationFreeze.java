package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class PregenerationFreeze {
   private static final AtomicBoolean DELAYED_SAVE = new AtomicBoolean();
   private static volatile Object server;
   private static volatile Class<?> playerClass;
   private static volatile Method isOnThreadMethod;
   private static volatile Method executeMethod;
   private static volatile Method saveMethod;

   private PregenerationFreeze() {
   }

   public static void observeServer(Object var0) {
      if (var0 != null) {
         server = var0;
      }
   }

   public static boolean active() {
      return AdaptiveChunkController.turboModeActive();
   }

   public static boolean shouldFreezeServerWorld(Object var0) {
      if (active() && var0 != null) {
         for (Class var1 = var0.getClass(); var1 != null; var1 = var1.getSuperclass()) {
            if (var1.getName().equals("net.minecraft.class_3218")) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean shouldTickEntity(Object var0) {
      if (active() && var0 != null) {
         try {
            Class var1 = playerClass;
            if (var1 == null) {
               var1 = Class.forName("net.minecraft.class_1657");
               playerClass = var1;
            }

            return var1.isInstance(var0);
         } catch (ClassNotFoundException var2) {
            return var0.getClass().getName().contains("Player");
         }
      } else {
         return true;
      }
   }

   public static boolean delayRoutineSave(boolean var0, boolean var1) {
      if (active() && !var0 && !var1) {
         DELAYED_SAVE.set(true);
         return true;
      } else {
         return false;
      }
   }

   public static void forceSaveAfterDrain() {
      Object var0 = server;
      if (var0 != null && (DELAYED_SAVE.getAndSet(false) || active())) {
         CompletableFuture var1 = new CompletableFuture();
         Runnable var2 = () -> {
            try {
               saveMethod(var0).invoke(var0, false, true, true);
               var1.complete(null);
               System.out.println("[PlainCraft Chunky AutoGen] Pregeneration data fully saved after Chunky/Voxy drain.");
            } catch (Throwable var3) {
               var1.completeExceptionally(var3);
            }
         };

         try {
            if ((Boolean)isOnThreadMethod(var0).invoke(var0)) {
               var2.run();
            } else {
               executeMethod(var0).invoke(var0, var2);
            }

            var1.get(180L, TimeUnit.SECONDS);
         } catch (Throwable var4) {
            DELAYED_SAVE.set(true);
            System.err.println("[PlainCraft Chunky AutoGen] Forced post-generation save failed or timed out: " + var4);
         }
      }
   }

   private static Method isOnThreadMethod(Object var0) throws ReflectiveOperationException {
      Method var1 = isOnThreadMethod;
      if (var1 == null) {
         var1 = var0.getClass().getMethod("method_18854");
         var1.setAccessible(true);
         isOnThreadMethod = var1;
      }

      return var1;
   }

   private static Method executeMethod(Object var0) throws ReflectiveOperationException {
      Method var1 = executeMethod;
      if (var1 == null) {
         var1 = var0.getClass().getMethod("execute", Runnable.class);
         var1.setAccessible(true);
         executeMethod = var1;
      }

      return var1;
   }

   private static Method saveMethod(Object var0) throws ReflectiveOperationException {
      Method var1 = saveMethod;
      if (var1 == null) {
         var1 = findMethod(var0.getClass(), "method_39218", boolean.class, boolean.class, boolean.class);
         saveMethod = var1;
      }

      return var1;
   }

   private static Method findMethod(Class<?> var0, String var1, Class<?>... var2) throws NoSuchMethodException {
      for (Class var3 = var0; var3 != null; var3 = var3.getSuperclass()) {
         try {
            Method var4 = var3.getDeclaredMethod(var1, var2);
            var4.setAccessible(true);
            return var4;
         } catch (NoSuchMethodException var5) {
         }
      }

      throw new NoSuchMethodException(var0.getName() + "." + var1);
   }
}
