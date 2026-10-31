package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicBoolean;

public final class IntegratedServerPauseBridge {
   private static final AtomicBoolean ACTIVE = new AtomicBoolean();

   private IntegratedServerPauseBridge() {
   }

   public static boolean resolveServerPaused(boolean var0) {
      boolean var1 = AdaptiveChunkController.hasActiveTasks();
      boolean var2 = shouldBypassForTest(var0, var1);
      updateState(var2);
      return var2 ? false : var0;
   }

   public static boolean active() {
      return ACTIVE.get();
   }

   static boolean shouldBypassForTest(boolean var0, boolean var1) {
      return var0 && var1;
   }

   private static void updateState(boolean var0) {
      boolean var1 = ACTIVE.getAndSet(var0);
      if (var1 != var0) {
         if (var0) {
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] ESC menu keepalive active: integrated server ticks, ticket release and chunk unloading continue while Chunky runs."
               );
         } else {
            System.out.println("[PlainCraft Chunky AutoGen] ESC menu keepalive released: vanilla integrated-server pause behavior restored.");
         }
      }
   }
}
