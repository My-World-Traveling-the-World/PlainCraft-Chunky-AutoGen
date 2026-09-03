/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;
import local.plaincraftchunkyautogen.DiagnosticLog;

final class WorldGenHeightResolver {
    private static final ConcurrentHashMap<String, Object> HEIGHT_TYPES = new ConcurrentHashMap();
    private static volatile Access access;
    private static volatile boolean unavailable;

    private WorldGenHeightResolver() {
    }

    static Integer tryHeight(Object object, Object object2, Object object3, int n, int n2, String string, String string2) {
        if (unavailable || object == null || object2 == null || object3 == null) {
            return null;
        }
        try {
            Access access = WorldGenHeightResolver.access;
            if (access == null) {
                access = WorldGenHeightResolver.resolve(object, object2, object3);
            }
            Object object4 = WorldGenHeightResolver.heightType(string, access);
            int n3 = n >> 4;
            int n4 = n2 >> 4;
            if (access.isChunkLoaded.invokeExact(object, n3, n4)) {
                Object object5;
                Object object6 = access.getChunk.invokeExact(object, n3, n4);
                if (access.protoChunkClass.isInstance(object6) && access.statusAtLeast.invokeExact(object5 = access.getChunkStatus.invokeExact(object6), access.carversStatus)) {
                    return access.sampleHeightmap.invokeExact(object6, object4, n & 0xF, n2 & 0xF) + 1;
                }
                return access.worldHeight.invokeExact(object, object4, n, n2);
            }
            Object object7 = WorldGenHeightResolver.heightType(string2, access);
            Object object8 = access.getChunkManager.invokeExact(object2);
            Object object9 = access.getNoiseConfig.invokeExact(object8);
            return access.generatorHeight.invokeExact(object3, n, n2, object7, object, object9);
        }
        catch (Throwable throwable) {
            unavailable = true;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Direct worldgen height resolver disabled; preserving original lookup: %s.%n", throwable.toString());
            return null;
        }
    }

    static void resetForTest() {
        access = null;
        unavailable = false;
        HEIGHT_TYPES.clear();
    }

    private static Object heightType(String string, Access access) throws Throwable {
        Object object = HEIGHT_TYPES.get(string);
        if (object != null) {
            return object;
        }
        Object object2 = access.heightTypeValueOf.invokeExact(string);
        Object object3 = HEIGHT_TYPES.putIfAbsent(string, object2);
        return object3 == null ? object2 : object3;
    }

    private static synchronized Access resolve(Object object, Object object2, Object object3) throws ReflectiveOperationException {
        Object object4;
        if (access != null) {
            return access;
        }
        ClassLoader classLoader = object.getClass().getClassLoader();
        Class<?> clazz = Class.forName("net.minecraft.class_2902$class_2903", false, classLoader);
        Class<?> clazz2 = Class.forName("net.minecraft.class_2791", false, classLoader);
        Class<?> clazz3 = Class.forName("net.minecraft.class_2839", false, classLoader);
        Class<?> clazz4 = Class.forName("net.minecraft.class_2806", false, classLoader);
        MethodHandle methodHandle = WorldGenHeightResolver.handle(clazz.getMethod("valueOf", String.class), MethodType.methodType(Object.class, String.class));
        MethodHandle methodHandle2 = WorldGenHeightResolver.handle(clazz4.getMethod("method_12168", String.class), MethodType.methodType(Object.class, String.class));
        try {
            object4 = methodHandle2.invokeExact("carvers");
        }
        catch (Throwable throwable) {
            throw new ReflectiveOperationException("Unable to resolve carvers status", throwable);
        }
        access = new Access(clazz3, object4, WorldGenHeightResolver.handle(WorldGenHeightResolver.find(object.getClass(), "method_8393", 2), MethodType.methodType(Boolean.TYPE, Object.class, Integer.TYPE, Integer.TYPE)), WorldGenHeightResolver.handle(WorldGenHeightResolver.find(object.getClass(), "method_8392", 2), MethodType.methodType(Object.class, Object.class, Integer.TYPE, Integer.TYPE)), WorldGenHeightResolver.handle(WorldGenHeightResolver.find(clazz2, "method_51526", 0), MethodType.methodType(Object.class, Object.class)), WorldGenHeightResolver.handle(WorldGenHeightResolver.find(clazz4, "method_12165", 1), MethodType.methodType(Boolean.TYPE, Object.class, Object.class)), WorldGenHeightResolver.handle(WorldGenHeightResolver.find(clazz2, "method_12005", 3), MethodType.methodType(Integer.TYPE, Object.class, Object.class, Integer.TYPE, Integer.TYPE)), WorldGenHeightResolver.handle(WorldGenHeightResolver.find(object.getClass(), "method_8624", 3), MethodType.methodType(Integer.TYPE, Object.class, Object.class, Integer.TYPE, Integer.TYPE)), WorldGenHeightResolver.handle(WorldGenHeightResolver.find(object2.getClass(), "method_14178", 0), MethodType.methodType(Object.class, Object.class)), WorldGenHeightResolver.handle(WorldGenHeightResolver.findReturnMethod(object2.getClass(), "method_14178", "method_41248", 0), MethodType.methodType(Object.class, Object.class)), WorldGenHeightResolver.handle(WorldGenHeightResolver.find(object3.getClass(), "method_16397", 5), MethodType.methodType(Integer.TYPE, Object.class, Integer.TYPE, Integer.TYPE, Object.class, Object.class, Object.class)), methodHandle);
        return access;
    }

    private static Method findReturnMethod(Class<?> clazz, String string, String string2, int n) throws ReflectiveOperationException {
        return WorldGenHeightResolver.find(WorldGenHeightResolver.find(clazz, string, 0).getReturnType(), string2, n);
    }

    private static Method find(Class<?> clazz, String string, int n) throws ReflectiveOperationException {
        for (Method method : clazz.getMethods()) {
            if (!method.getName().equals(string) || method.getParameterCount() != n) continue;
            method.setAccessible(true);
            return method;
        }
        throw new NoSuchMethodException(clazz.getName() + "." + string);
    }

    private static MethodHandle handle(Method method, MethodType methodType) throws IllegalAccessException {
        return MethodHandles.lookup().unreflect(method).asType(methodType);
    }

    private record Access(Class<?> protoChunkClass, Object carversStatus, MethodHandle isChunkLoaded, MethodHandle getChunk, MethodHandle getChunkStatus, MethodHandle statusAtLeast, MethodHandle sampleHeightmap, MethodHandle worldHeight, MethodHandle getChunkManager, MethodHandle getNoiseConfig, MethodHandle generatorHeight, MethodHandle heightTypeValueOf) {
    }
}

