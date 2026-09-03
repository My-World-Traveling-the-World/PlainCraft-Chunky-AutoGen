/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicLong;

public final class VoxyNodeRequestDeduplicator {
    private static final AtomicLong DEDUPLICATED = new AtomicLong();
    private static volatile Reflection reflection;

    private VoxyNodeRequestDeduplicator() {
    }

    public static boolean shouldProcess(Object object, long l) {
        try {
            Reflection reflection = VoxyNodeRequestDeduplicator.reflection(object);
            Object object2 = reflection.activeSectionMap.get(object);
            int n = ((Number)reflection.activeMapGet.invoke(object2, l)).intValue();
            if (n == -1 || (n & 0xC0000000) != 0) {
                return true;
            }
            int n2 = n & 0xFFFFFF;
            Object object3 = reflection.nodeData.get(object);
            boolean bl = (Boolean)reflection.isRequestInFlight.invoke(object3, n2);
            if (!bl) {
                return true;
            }
            long l2 = DEDUPLICATED.incrementAndGet();
            if ((l2 & 0xFL) == 0L) {
                System.out.println("[PlainCraft Chunky AutoGen] Voxy duplicate node requests suppressed=" + l2 + ".");
            }
            return false;
        }
        catch (Throwable throwable) {
            return true;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection(Object object) throws ReflectiveOperationException {
        Reflection reflection = VoxyNodeRequestDeduplicator.reflection;
        if (reflection != null && reflection.ownerClass.isInstance(object)) {
            return reflection;
        }
        Class<VoxyNodeRequestDeduplicator> clazz = VoxyNodeRequestDeduplicator.class;
        synchronized (VoxyNodeRequestDeduplicator.class) {
            reflection = VoxyNodeRequestDeduplicator.reflection;
            if (reflection == null || !reflection.ownerClass.isInstance(object)) {
                VoxyNodeRequestDeduplicator.reflection = reflection = new Reflection(object.getClass());
            }
            // ** MonitorExit[var2_2] (shouldn't be in output)
            return reflection;
        }
    }

    private static final class Reflection {
        private final Class<?> ownerClass;
        private final Field activeSectionMap;
        private final Field nodeData;
        private final Method activeMapGet;
        private final Method isRequestInFlight;

        private Reflection(Class<?> clazz) throws ReflectiveOperationException {
            this.ownerClass = clazz;
            this.activeSectionMap = clazz.getDeclaredField("activeSectionMap");
            this.nodeData = clazz.getDeclaredField("nodeData");
            this.activeSectionMap.setAccessible(true);
            this.nodeData.setAccessible(true);
            Class<?> clazz2 = this.activeSectionMap.getType();
            this.activeMapGet = clazz2.getMethod("get", Long.TYPE);
            this.activeMapGet.setAccessible(true);
            this.isRequestInFlight = this.nodeData.getType().getDeclaredMethod("isNodeRequestInFlight", Integer.TYPE);
            this.isRequestInFlight.setAccessible(true);
        }
    }
}

