/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicLong;

public final class BlockAttachedEntityRepair {
    private static final AtomicLong REPAIRED = new AtomicLong();
    private static volatile Reflection reflection;

    private BlockAttachedEntityRepair() {
    }

    public static void repair(Object object, Object object2) {
        try {
            Reflection reflection = BlockAttachedEntityRepair.reflection(object, object2);
            Object object3 = reflection.entityBlockPos.invoke(object, new Object[0]);
            int n = ((Number)reflection.blockX.invoke(object3, new Object[0])).intValue();
            int n2 = ((Number)reflection.blockY.invoke(object3, new Object[0])).intValue();
            int n3 = ((Number)reflection.blockZ.invoke(object3, new Object[0])).intValue();
            int n4 = ((Number)reflection.nbtGetInt.invoke(object2, "TileX")).intValue();
            int n5 = ((Number)reflection.nbtGetInt.invoke(object2, "TileY")).intValue();
            int n6 = ((Number)reflection.nbtGetInt.invoke(object2, "TileZ")).intValue();
            if (Math.abs(n4 - n) <= 16 && Math.abs(n5 - n2) <= 16 && Math.abs(n6 - n3) <= 16) {
                return;
            }
            reflection.nbtPutInt.invoke(object2, "TileX", n);
            reflection.nbtPutInt.invoke(object2, "TileY", n2);
            reflection.nbtPutInt.invoke(object2, "TileZ", n3);
            long l = REPAIRED.incrementAndGet();
            if (l <= 8L || (l & 0x1FL) == 0L) {
                System.out.println("[PlainCraft Chunky AutoGen] Repaired invalid block-attached entity anchor: old=" + n4 + "," + n5 + "," + n6 + ", new=" + n + "," + n2 + "," + n3 + ", total=" + l + ".");
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection(Object object, Object object2) throws ReflectiveOperationException {
        Reflection reflection = BlockAttachedEntityRepair.reflection;
        if (reflection != null && reflection.entityClass.isInstance(object) && reflection.nbtClass.isInstance(object2)) {
            return reflection;
        }
        Class<BlockAttachedEntityRepair> clazz = BlockAttachedEntityRepair.class;
        synchronized (BlockAttachedEntityRepair.class) {
            reflection = BlockAttachedEntityRepair.reflection;
            if (reflection == null || !reflection.entityClass.isInstance(object) || !reflection.nbtClass.isInstance(object2)) {
                BlockAttachedEntityRepair.reflection = reflection = new Reflection(object.getClass(), object2.getClass());
            }
            // ** MonitorExit[var3_3] (shouldn't be in output)
            return reflection;
        }
    }

    private static Method findMethod(Class<?> clazz, String string, Class<?> ... classArray) throws ReflectiveOperationException {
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

    private static final class Reflection {
        private final Class<?> entityClass;
        private final Class<?> nbtClass;
        private final Method entityBlockPos;
        private final Method blockX;
        private final Method blockY;
        private final Method blockZ;
        private final Method nbtGetInt;
        private final Method nbtPutInt;

        private Reflection(Class<?> clazz, Class<?> clazz2) throws ReflectiveOperationException {
            this.entityClass = clazz;
            this.nbtClass = clazz2;
            this.entityBlockPos = BlockAttachedEntityRepair.findMethod(clazz, "method_24515", new Class[0]);
            Class<?> clazz3 = this.entityBlockPos.getReturnType();
            this.blockX = clazz3.getMethod("method_10263", new Class[0]);
            this.blockY = clazz3.getMethod("method_10264", new Class[0]);
            this.blockZ = clazz3.getMethod("method_10260", new Class[0]);
            this.nbtGetInt = clazz2.getMethod("method_10550", String.class);
            this.nbtPutInt = clazz2.getMethod("method_10569", String.class, Integer.TYPE);
            this.entityBlockPos.setAccessible(true);
            this.blockX.setAccessible(true);
            this.blockY.setAccessible(true);
            this.blockZ.setAccessible(true);
            this.nbtGetInt.setAccessible(true);
            this.nbtPutInt.setAccessible(true);
        }
    }
}

