/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.level.biome.Climate$TargetPoint
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import net.minecraft.world.level.biome.Climate;
import sun.misc.Unsafe;

public final class ReusableOpenCLBiomePoint {
    private static final Unsafe UNSAFE;
    private static final long OFFSET_112;
    private static final long OFFSET_113;
    private static final long OFFSET_114;
    private static final long OFFSET_115;
    private static final long OFFSET_116;
    private static final long OFFSET_117;
    private static final String MODE;
    private static final ThreadLocal<State> LOCAL;

    private ReusableOpenCLBiomePoint() {
    }

    public static Climate.TargetPoint acquire(long l, long l2, long l3, long l4, long l5, long l6) {
        Unsafe unsafe = UNSAFE;
        if (unsafe == null) {
            return new Climate.TargetPoint(l, l2, l3, l4, l5, l6);
        }
        Climate.TargetPoint targetPoint = ReusableOpenCLBiomePoint.LOCAL.get().point;
        unsafe.putLong(targetPoint, OFFSET_112, l);
        unsafe.putLong(targetPoint, OFFSET_113, l2);
        unsafe.putLong(targetPoint, OFFSET_114, l3);
        unsafe.putLong(targetPoint, OFFSET_115, l4);
        unsafe.putLong(targetPoint, OFFSET_116, l5);
        unsafe.putLong(targetPoint, OFFSET_117, l6);
        return targetPoint;
    }

    public static boolean available() {
        return UNSAFE != null;
    }

    public static String mode() {
        return MODE;
    }

    static {
        Object object;
        LOCAL = ThreadLocal.withInitial(State::new);
        Unsafe unsafe = null;
        long l = 0L;
        long l2 = 0L;
        long l3 = 0L;
        long l4 = 0L;
        long l5 = 0L;
        long l6 = 0L;
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            unsafe = (Unsafe)field.get(null);
            Class<LayoutProbe> clazz = LayoutProbe.class;
            l = unsafe.objectFieldOffset(clazz.getDeclaredField("value112"));
            l2 = unsafe.objectFieldOffset(clazz.getDeclaredField("value113"));
            l3 = unsafe.objectFieldOffset(clazz.getDeclaredField("value114"));
            l4 = unsafe.objectFieldOffset(clazz.getDeclaredField("value115"));
            l5 = unsafe.objectFieldOffset(clazz.getDeclaredField("value116"));
            l6 = unsafe.objectFieldOffset(clazz.getDeclaredField("value117"));
            Climate.TargetPoint targetPoint = new Climate.TargetPoint(0L, 0L, 0L, 0L, 0L, 0L);
            unsafe.putLong(targetPoint, l, 11L);
            unsafe.putLong(targetPoint, l2, 12L);
            unsafe.putLong(targetPoint, l3, 13L);
            unsafe.putLong(targetPoint, l4, 14L);
            unsafe.putLong(targetPoint, l5, 15L);
            unsafe.putLong(targetPoint, l6, 16L);
            if (targetPoint.comp_112() != 11L || targetPoint.comp_113() != 12L || targetPoint.comp_114() != 13L || targetPoint.comp_115() != 14L || targetPoint.comp_116() != 15L || targetPoint.comp_117() != 16L) {
                throw new UnsupportedOperationException("record layout mismatch");
            }
            object = "thread-local-unsafe";
        }
        catch (Throwable throwable) {
            unsafe = null;
            object = "allocation-fallback:" + throwable.getClass().getSimpleName();
        }
        UNSAFE = unsafe;
        OFFSET_112 = l;
        OFFSET_113 = l2;
        OFFSET_114 = l3;
        OFFSET_115 = l4;
        OFFSET_116 = l5;
        OFFSET_117 = l6;
        MODE = object;
    }

    private static final class State {
        private final Climate.TargetPoint point = new Climate.TargetPoint(0L, 0L, 0L, 0L, 0L, 0L);

        private State() {
        }
    }

    private static final class LayoutProbe {
        private long value112;
        private long value113;
        private long value114;
        private long value115;
        private long value116;
        private long value117;

        private LayoutProbe() {
        }
    }
}

