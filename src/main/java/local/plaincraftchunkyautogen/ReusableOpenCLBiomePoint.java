package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import net.minecraft.world.level.biome.Climate.TargetPoint;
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
   private static final ThreadLocal<ReusableOpenCLBiomePoint.State> LOCAL = ThreadLocal.withInitial(ReusableOpenCLBiomePoint.State::new);

   private ReusableOpenCLBiomePoint() {
   }

   public static TargetPoint acquire(long var0, long var2, long var4, long var6, long var8, long var10) {
      Unsafe var12 = UNSAFE;
      if (var12 == null) {
         return new TargetPoint(var0, var2, var4, var6, var8, var10);
      } else {
         TargetPoint var13 = LOCAL.get().point;
         var12.putLong(var13, OFFSET_112, var0);
         var12.putLong(var13, OFFSET_113, var2);
         var12.putLong(var13, OFFSET_114, var4);
         var12.putLong(var13, OFFSET_115, var6);
         var12.putLong(var13, OFFSET_116, var8);
         var12.putLong(var13, OFFSET_117, var10);
         return var13;
      }
   }

   public static boolean available() {
      return UNSAFE != null;
   }

   public static String mode() {
      return MODE;
   }

   static {
      Unsafe var0 = null;
      long var1 = 0L;
      long var3 = 0L;
      long var5 = 0L;
      long var7 = 0L;
      long var9 = 0L;
      long var11 = 0L;

      String var13;
      try {
         Field var14 = Unsafe.class.getDeclaredField("theUnsafe");
         var14.setAccessible(true);
         var0 = (Unsafe)var14.get(null);
         Class<ReusableOpenCLBiomePoint.LayoutProbe> var15 = ReusableOpenCLBiomePoint.LayoutProbe.class;
         var1 = var0.objectFieldOffset(var15.getDeclaredField("value112"));
         var3 = var0.objectFieldOffset(var15.getDeclaredField("value113"));
         var5 = var0.objectFieldOffset(var15.getDeclaredField("value114"));
         var7 = var0.objectFieldOffset(var15.getDeclaredField("value115"));
         var9 = var0.objectFieldOffset(var15.getDeclaredField("value116"));
         var11 = var0.objectFieldOffset(var15.getDeclaredField("value117"));
         TargetPoint var16 = new TargetPoint(0L, 0L, 0L, 0L, 0L, 0L);
         var0.putLong(var16, var1, 11L);
         var0.putLong(var16, var3, 12L);
         var0.putLong(var16, var5, 13L);
         var0.putLong(var16, var7, 14L);
         var0.putLong(var16, var9, 15L);
         var0.putLong(var16, var11, 16L);
         if (var16.temperature() != 11L
            || var16.humidity() != 12L
            || var16.continentalness() != 13L
            || var16.erosion() != 14L
            || var16.depth() != 15L
            || var16.weirdness() != 16L) {
            throw new UnsupportedOperationException("record layout mismatch");
         }

         var13 = "thread-local-unsafe";
      } catch (Throwable var17) {
         var0 = null;
         var13 = "allocation-fallback:" + var17.getClass().getSimpleName();
      }

      UNSAFE = var0;
      OFFSET_112 = var1;
      OFFSET_113 = var3;
      OFFSET_114 = var5;
      OFFSET_115 = var7;
      OFFSET_116 = var9;
      OFFSET_117 = var11;
      MODE = var13;
   }

   private static final class LayoutProbe {
      private long value112;
      private long value113;
      private long value114;
      private long value115;
      private long value116;
      private long value117;
   }

   private static final class State {
      private final TargetPoint point = new TargetPoint(0L, 0L, 0L, 0L, 0L, 0L);
   }
}
