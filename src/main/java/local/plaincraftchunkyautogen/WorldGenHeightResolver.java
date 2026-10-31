package local.plaincraftchunkyautogen;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

final class WorldGenHeightResolver {
   private static final ConcurrentHashMap<String, Object> HEIGHT_TYPES = new ConcurrentHashMap<>();
   private static volatile WorldGenHeightResolver.Access access;
   private static volatile boolean unavailable;

   private WorldGenHeightResolver() {
   }

   static Integer tryHeight(Object var0, Object var1, Object var2, int var3, int var4, String var5, String var6) {
      if (!unavailable && var0 != null && var1 != null && var2 != null) {
         try {
            WorldGenHeightResolver.Access var7 = access;
            if (var7 == null) {
               var7 = resolve(var0, var1, var2);
            }

            Object var8 = heightType(var5, var7);
            int var9 = var3 >> 4;
            int var10 = var4 >> 4;
            if ((boolean)var7.isChunkLoaded.invokeExact((Object)var0, (int)var9, (int)var10)) {
               Object var15 = (Object)var7.getChunk.invokeExact((Object)var0, (int)var9, (int)var10);
               if (var7.protoChunkClass.isInstance(var15)) {
                  Object var16 = (Object)var7.getChunkStatus.invokeExact((Object)var15);
                  if ((boolean)var7.statusAtLeast.invokeExact((Object)var16, (Object)var7.carversStatus)) {
                     return (int)var7.sampleHeightmap.invokeExact((Object)var15, (Object)var8, (int)(var3 & 15), (int)(var4 & 15)) + 1;
                  }
               }

               return (int)var7.worldHeight.invokeExact((Object)var0, (Object)var8, (int)var3, (int)var4);
            } else {
               Object var11 = heightType(var6, var7);
               Object var12 = (Object)var7.getChunkManager.invokeExact((Object)var1);
               Object var13 = (Object)var7.getNoiseConfig.invokeExact((Object)var12);
               return (int)var7.generatorHeight.invokeExact((Object)var2, (int)var3, (int)var4, (Object)var11, (Object)var0, (Object)var13);
            }
         } catch (Throwable var14) {
            unavailable = true;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Direct worldgen height resolver disabled; preserving original lookup: %s.%n", var14.toString());
            return null;
         }
      } else {
         return null;
      }
   }

   static void resetForTest() {
      access = null;
      unavailable = false;
      HEIGHT_TYPES.clear();
   }

   private static Object heightType(String var0, WorldGenHeightResolver.Access var1) throws Throwable {
      Object var2 = HEIGHT_TYPES.get(var0);
      if (var2 != null) {
         return var2;
      } else {
         Object var3 = (Object)var1.heightTypeValueOf.invokeExact((String)var0);
         Object var4 = HEIGHT_TYPES.putIfAbsent(var0, var3);
         return var4 == null ? var3 : var4;
      }
   }

   private static synchronized WorldGenHeightResolver.Access resolve(Object var0, Object var1, Object var2) throws ReflectiveOperationException {
      if (access != null) {
         return access;
      } else {
         ClassLoader var3 = var0.getClass().getClassLoader();
         Class var4 = Class.forName("net.minecraft.class_2902$class_2903", false, var3);
         Class var5 = Class.forName("net.minecraft.class_2791", false, var3);
         Class var6 = Class.forName("net.minecraft.class_2839", false, var3);
         Class var7 = Class.forName("net.minecraft.class_2806", false, var3);
         MethodHandle var8 = handle(var4.getMethod("valueOf", String.class), MethodType.methodType(Object.class, String.class));
         MethodHandle var9 = handle(var7.getMethod("method_12168", String.class), MethodType.methodType(Object.class, String.class));

         Object var10;
         try {
            var10 = (Object)var9.invokeExact((String)"carvers");
         } catch (Throwable var12) {
            throw new ReflectiveOperationException("Unable to resolve carvers status", var12);
         }

         access = new WorldGenHeightResolver.Access(
            var6,
            var10,
            handle(find(var0.getClass(), "method_8393", 2), MethodType.methodType(boolean.class, Object.class, int.class, int.class)),
            handle(find(var0.getClass(), "method_8392", 2), MethodType.methodType(Object.class, Object.class, int.class, int.class)),
            handle(find(var5, "method_51526", 0), MethodType.methodType(Object.class, Object.class)),
            handle(find(var7, "method_12165", 1), MethodType.methodType(boolean.class, Object.class, Object.class)),
            handle(find(var5, "method_12005", 3), MethodType.methodType(int.class, Object.class, Object.class, int.class, int.class)),
            handle(find(var0.getClass(), "method_8624", 3), MethodType.methodType(int.class, Object.class, Object.class, int.class, int.class)),
            handle(find(var1.getClass(), "method_14178", 0), MethodType.methodType(Object.class, Object.class)),
            handle(findReturnMethod(var1.getClass(), "method_14178", "method_41248", 0), MethodType.methodType(Object.class, Object.class)),
            handle(
               find(var2.getClass(), "method_16397", 5),
               MethodType.methodType(int.class, Object.class, int.class, int.class, Object.class, Object.class, Object.class)
            ),
            var8
         );
         return access;
      }
   }

   private static Method findReturnMethod(Class<?> var0, String var1, String var2, int var3) throws ReflectiveOperationException {
      return find(find(var0, var1, 0).getReturnType(), var2, var3);
   }

   private static Method find(Class<?> var0, String var1, int var2) throws ReflectiveOperationException {
      for (Method var6 : var0.getMethods()) {
         if (var6.getName().equals(var1) && var6.getParameterCount() == var2) {
            var6.setAccessible(true);
            return var6;
         }
      }

      throw new NoSuchMethodException(var0.getName() + "." + var1);
   }

   private static MethodHandle handle(Method var0, MethodType var1) throws IllegalAccessException {
      return MethodHandles.lookup().unreflect(var0).asType(var1);
   }

   private static record Access(
      Class<?> protoChunkClass,
      Object carversStatus,
      MethodHandle isChunkLoaded,
      MethodHandle getChunk,
      MethodHandle getChunkStatus,
      MethodHandle statusAtLeast,
      MethodHandle sampleHeightmap,
      MethodHandle worldHeight,
      MethodHandle getChunkManager,
      MethodHandle getNoiseConfig,
      MethodHandle generatorHeight,
      MethodHandle heightTypeValueOf
   ) {
   }
}
