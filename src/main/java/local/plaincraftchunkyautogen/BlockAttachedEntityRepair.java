package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicLong;

public final class BlockAttachedEntityRepair {
   private static final AtomicLong REPAIRED = new AtomicLong();
   private static volatile BlockAttachedEntityRepair.Reflection reflection;

   private BlockAttachedEntityRepair() {
   }

   public static void repair(Object var0, Object var1) {
      try {
         BlockAttachedEntityRepair.Reflection var2 = reflection(var0, var1);
         Object var3 = var2.entityBlockPos.invoke(var0);
         int var4 = ((Number)var2.blockX.invoke(var3)).intValue();
         int var5 = ((Number)var2.blockY.invoke(var3)).intValue();
         int var6 = ((Number)var2.blockZ.invoke(var3)).intValue();
         int var7 = ((Number)var2.nbtGetInt.invoke(var1, "TileX")).intValue();
         int var8 = ((Number)var2.nbtGetInt.invoke(var1, "TileY")).intValue();
         int var9 = ((Number)var2.nbtGetInt.invoke(var1, "TileZ")).intValue();
         if (Math.abs(var7 - var4) <= 16 && Math.abs(var8 - var5) <= 16 && Math.abs(var9 - var6) <= 16) {
            return;
         }

         var2.nbtPutInt.invoke(var1, "TileX", var4);
         var2.nbtPutInt.invoke(var1, "TileY", var5);
         var2.nbtPutInt.invoke(var1, "TileZ", var6);
         long var10 = REPAIRED.incrementAndGet();
         if (var10 <= 8L || (var10 & 31L) == 0L) {
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Repaired invalid block-attached entity anchor: old="
                     + var7
                     + ","
                     + var8
                     + ","
                     + var9
                     + ", new="
                     + var4
                     + ","
                     + var5
                     + ","
                     + var6
                     + ", total="
                     + var10
                     + "."
               );
         }
      } catch (Throwable var12) {
      }
   }

   private static BlockAttachedEntityRepair.Reflection reflection(Object var0, Object var1) throws ReflectiveOperationException {
      BlockAttachedEntityRepair.Reflection var2 = reflection;
      if (var2 != null && var2.entityClass.isInstance(var0) && var2.nbtClass.isInstance(var1)) {
         return var2;
      } else {
         synchronized (BlockAttachedEntityRepair.class) {
            var2 = reflection;
            if (var2 == null || !var2.entityClass.isInstance(var0) || !var2.nbtClass.isInstance(var1)) {
               var2 = new BlockAttachedEntityRepair.Reflection(var0.getClass(), var1.getClass());
               reflection = var2;
            }

            return var2;
         }
      }
   }

   private static Method findMethod(Class<?> var0, String var1, Class<?>... var2) throws ReflectiveOperationException {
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

   private static final class Reflection {
      private final Class<?> entityClass;
      private final Class<?> nbtClass;
      private final Method entityBlockPos;
      private final Method blockX;
      private final Method blockY;
      private final Method blockZ;
      private final Method nbtGetInt;
      private final Method nbtPutInt;

      private Reflection(Class<?> var1, Class<?> var2) throws ReflectiveOperationException {
         this.entityClass = var1;
         this.nbtClass = var2;
         this.entityBlockPos = BlockAttachedEntityRepair.findMethod(var1, "method_24515");
         Class var3 = this.entityBlockPos.getReturnType();
         this.blockX = var3.getMethod("method_10263");
         this.blockY = var3.getMethod("method_10264");
         this.blockZ = var3.getMethod("method_10260");
         this.nbtGetInt = var2.getMethod("method_10550", String.class);
         this.nbtPutInt = var2.getMethod("method_10569", String.class, int.class);
         this.entityBlockPos.setAccessible(true);
         this.blockX.setAccessible(true);
         this.blockY.setAccessible(true);
         this.blockZ.setAccessible(true);
         this.nbtGetInt.setAccessible(true);
         this.nbtPutInt.setAccessible(true);
      }
   }
}
