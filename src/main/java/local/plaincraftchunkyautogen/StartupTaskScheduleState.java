package local.plaincraftchunkyautogen;

import java.util.IdentityHashMap;
import java.util.Map;

public final class StartupTaskScheduleState {
   private static final Map<Object, Boolean> DEFERRED_STARTUPS = new IdentityHashMap<>();

   private StartupTaskScheduleState() {
   }

   public static synchronized void deferStartup(Object var0) {
      DEFERRED_STARTUPS.put(var0, Boolean.TRUE);
   }

   public static synchronized boolean isStartupDeferred(Object var0) {
      return DEFERRED_STARTUPS.containsKey(var0);
   }

   public static synchronized boolean consumeStartupDeferred(Object var0) {
      return DEFERRED_STARTUPS.remove(var0) != null;
   }
}
