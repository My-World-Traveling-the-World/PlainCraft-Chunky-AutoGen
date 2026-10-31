package local.plaincraftchunkyautogen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class VssGroundDiag {
   private static final String TAG = "[PlainCraft VSS Ground Diag]";
   private static int calls;
   private static boolean disabled;

   private VssGroundDiag() {
   }

   public static void log() {
      if (!disabled) {
         try {
            calls++;
            ClassLoader var0 = VssGroundDiag.class.getClassLoader();
            Class var1 = Class.forName("dev.micr.vss.networking.client.VSSClientNetworking", false, var0);
            boolean var2 = bool(var1, "isServerEnabled", null);
            Object var3 = call(var1, "getRequestManager", null);
            int var4 = integer(var1, "getQueuedColumnCount", null);
            StringBuilder var5 = new StringBuilder(512);
            var5.append("[PlainCraft VSS Ground Diag]").append(" #").append(calls);
            var5.append(" vssEnabled=").append(var2);
            var5.append(" columnQueue=").append(var4).append("/8000");
            if (var3 == null) {
               var5.append(" manager=null（未握手/未连接）");
               System.out.println(var5);
               return;
            }

            Class var6 = var3.getClass();
            var5.append(" lodDist=").append(integer(var6, "getEffectiveLodDistanceChunks", var3));
            var5.append(" BUDGET missingVanilla=").append(integer(var6, "getMissingVanillaChunks", var3));
            var5.append(" lastBudget=").append(integer(var6, "getLastBudget", var3));
            var5.append(" lastSyncQueued=").append(integer(var6, "getLastSyncQueued", var3));
            var5.append(" lastGenQueued=").append(integer(var6, "getLastGenQueued", var3));
            var5.append(" | ring=").append(integer(var6, "getConfirmedRing", var3)).append("/").append(integer(var6, "getScanRing", var3));
            var5.append(" | cache=")
               .append(integer(var6, "getReceivedColumnCount", var3))
               .append(" empty(ts=0)=")
               .append(integer(var6, "getEmptyColumnCount", var3))
               .append(" pending=")
               .append(integer(var6, "getPendingCount", var3))
               .append(" reqQueue=")
               .append(integer(var6, "getQueueRemaining", var3));
            var5.append(" | cols=")
               .append(number(var6, "getTotalColumnsReceived", var3))
               .append(" upToDate=")
               .append(number(var6, "getTotalUpToDate", var3))
               .append(" notGen=")
               .append(number(var6, "getTotalNotGenerated", var3))
               .append(" rateLimited=")
               .append(number(var6, "getTotalRateLimited", var3));
            var5.append(" | recv=").append(decimal(var6, "getReceiveRate", var3)).append("/s req=").append(decimal(var6, "getRequestRate", var3)).append("/s");
            var5.append(" cycles=")
               .append(number(var6, "getTotalSendCycles", var3))
               .append(" positions=")
               .append(number(var6, "getTotalPositionsRequested", var3));
            appendPacing(var5, var0);
            System.out.println(var5);
         } catch (ClassNotFoundException var7) {
            disabled = true;
            System.out.println("[PlainCraft VSS Ground Diag] VSS 不存在，诊断自动关闭：" + var7.getMessage());
         } catch (Throwable var8) {
            System.out.println("[PlainCraft VSS Ground Diag] 诊断异常（已忽略）：" + var8);
         }
      }
   }

   private static void appendPacing(StringBuilder var0, ClassLoader var1) {
      try {
         Class var2 = Class.forName("dev.baimiao.vsspatch.client.VssPacingState", false, var1);
         var0.append(" | pacing stage=")
            .append(string(var2, "foregroundStageName", null))
            .append(" req/tick=")
            .append(integer(var2, "getEffectiveRequestLimit", null))
            .append(" gen=")
            .append(integer(var2, "getEffectiveGenerationConcurrency", null))
            .append(" sync=")
            .append(integer(var2, "getEffectiveSyncConcurrency", null))
            .append(" fps=")
            .append(integer(var2, "getSmoothedFps", null));
      } catch (ClassNotFoundException var6) {
         var0.append(" | pacing=<无 vss-performance-patch>");
      }

      try {
         Class var7 = Class.forName("dev.baimiao.vsspatch.config.VssPatchConfig", false, var1);
         Field var3 = var7.getDeclaredField("INSTANCE");
         var3.setAccessible(true);
         Object var4 = var3.get(null);
         var0.append(" cfg[minReq/tick=")
            .append(intField(var4, "minimumRequestsPerTick"))
            .append(" maxReq/tick=")
            .append(intField(var4, "maximumRequestsPerTick"))
            .append(" targetFps=")
            .append(intField(var4, "targetFps"))
            .append(" minFps=")
            .append(intField(var4, "minimumFps"))
            .append(" minGen=")
            .append(intField(var4, "minimumGenerationConcurrency"))
            .append(" minSync=")
            .append(intField(var4, "minimumSyncConcurrency"))
            .append("]");
      } catch (Throwable var5) {
      }
   }

   private static int intField(Object var0, String var1) {
      try {
         Field var2 = var0.getClass().getField(var1);
         return var2.getInt(var0);
      } catch (Throwable var3) {
         return -1;
      }
   }

   private static Object call(Class<?> var0, String var1, Object var2) {
      try {
         Method var3 = var0.getMethod(var1);
         return var3.invoke(var2);
      } catch (Throwable var4) {
         return null;
      }
   }

   private static int integer(Class<?> var0, String var1, Object var2) {
      Object var3 = call(var0, var1, var2);
      return var3 instanceof Number ? ((Number)var3).intValue() : -1;
   }

   private static long number(Class<?> var0, String var1, Object var2) {
      Object var3 = call(var0, var1, var2);
      return var3 instanceof Number ? ((Number)var3).longValue() : -1L;
   }

   private static double decimal(Class<?> var0, String var1, Object var2) {
      Object var3 = call(var0, var1, var2);
      return var3 instanceof Number ? ((Number)var3).doubleValue() : -1.0;
   }

   private static boolean bool(Class<?> var0, String var1, Object var2) {
      Object var3 = call(var0, var1, var2);
      return var3 instanceof Boolean && (Boolean)var3;
   }

   private static String string(Class<?> var0, String var1, Object var2) {
      Object var3 = call(var0, var1, var2);
      return var3 == null ? "?" : String.valueOf(var3);
   }
}
