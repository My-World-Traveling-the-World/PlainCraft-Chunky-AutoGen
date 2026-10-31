package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public final class PlayerChunkPriorityGuard {
   private static volatile PlayerChunkPriorityGuard.Settings settings = PlayerChunkPriorityGuard.Settings.disabled();
   private static volatile PlayerChunkPriorityGuard.Snapshot snapshot = PlayerChunkPriorityGuard.Snapshot.inactive();
   private static final IdentityHashMap<Object, PlayerChunkPriorityGuard.PlayerPosition> players = new IdentityHashMap<>();
   private static final AtomicLong interactionUntilNanos = new AtomicLong();
   private static volatile Method playerManagerMethod;
   private static volatile Method playerListMethod;
   private static volatile Method playerXMethod;
   private static volatile Method playerZMethod;
   private static long lastSampleNanos;
   private static volatile boolean observationFailureLogged;

   private PlayerChunkPriorityGuard() {
   }

   static synchronized void configure(boolean var0, int var1, int var2, long var3, long var5, long var7) {
      int var9 = Math.max(1, var1);
      int var10 = clamp(var2, 1, var9);
      settings = new PlayerChunkPriorityGuard.Settings(
         var0, var9, var10, Math.max(100L, var3) * 1000000L, Math.max(250L, var5) * 1000000L, Math.max(500L, var7) * 1000000L
      );
      reset();
   }

   public static void observeServer(Object var0) {
      PlayerChunkPriorityGuard.Settings var1 = settings;
      if (var1.enabled && var0 != null) {
         long var2 = System.nanoTime();
         if (var2 - lastSampleNanos >= var1.sampleNanos) {
            lastSampleNanos = var2;

            try {
               Collection var4 = playerList(var0);
               int var5 = 0;
               int var6 = 0;
               IdentityHashMap var7 = new IdentityHashMap();

               for (Object var9 : var4) {
                  if (var9 != null) {
                     PlayerChunkPriorityGuard.Position var10 = position(var9);
                     if (var10 != null) {
                        var5++;
                        var7.put(var9, Boolean.TRUE);
                        PlayerChunkPriorityGuard.PlayerPosition var11 = players.get(var9);
                        long var12 = var11 == null ? 0L : var11.lastMovedNanos;
                        if (var11 != null && (Math.abs(var11.x - var10.x) >= 1.0 || Math.abs(var11.z - var10.z) >= 1.0)) {
                           var12 = var2;
                        }

                        players.put(var9, new PlayerChunkPriorityGuard.PlayerPosition(var10.chunkX, var10.chunkZ, var10.x, var10.z, var12));
                        if (var2 - var12 <= var1.settleNanos) {
                           var6++;
                        }
                     }
                  }
               }

               Iterator var15 = players.keySet().iterator();

               while (var15.hasNext()) {
                  if (!var7.containsKey(var15.next())) {
                     var15.remove();
                  }
               }

               if (var5 == 0) {
                  interactionUntilNanos.set(0L);
               }

               boolean var16 = isInteractionActive(var2);
               boolean var17 = var6 > 0 || var16;
               int var18 = var17 ? var1.movingCap : var1.maximumWorkingCount;
               snapshot = new PlayerChunkPriorityGuard.Snapshot(var5, var6, var16, var17, var18);
            } catch (Throwable var14) {
               snapshot = PlayerChunkPriorityGuard.Snapshot.inactive();
               players.clear();
               if (!observationFailureLogged) {
                  observationFailureLogged = true;
                  System.err
                     .println("[PlainCraft Chunky AutoGen] Player chunk priority observation failed; leaving normal Chunky admission active: " + var14 + ".");
               }
            }
         }
      } else {
         if (snapshot.players > 0 || snapshot.active) {
            reset();
         }
      }
   }

   public static void markInteraction() {
      PlayerChunkPriorityGuard.Settings var0 = settings;
      if (var0.enabled) {
         long var1 = System.nanoTime() + var0.interactionGraceNanos;
         interactionUntilNanos.accumulateAndGet(var1, Math::max);
      }
   }

   public static boolean isForegroundActivityActive() {
      PlayerChunkPriorityGuard.Snapshot var0 = snapshot;
      return var0.movingPlayers > 0 || isInteractionActive(System.nanoTime());
   }

   public static boolean isInteractionActive() {
      return isInteractionActive(System.nanoTime());
   }

   static int limitWorkingCount(int var0) {
      PlayerChunkPriorityGuard.Snapshot var1 = snapshot;
      return isInteractionActive(System.nanoTime()) ? Math.max(1, Math.min(var0, settings.movingCap)) : Math.max(1, Math.min(var0, var1.cap));
   }

   static boolean shouldHoldNewAdmissions(int var0) {
      if (isInteractionActive(System.nanoTime())) {
         return true;
      } else {
         PlayerChunkPriorityGuard.Snapshot var1 = snapshot;
         return var1.active && var0 > var1.cap;
      }
   }

   static PlayerChunkPriorityGuard.Snapshot snapshot() {
      PlayerChunkPriorityGuard.Snapshot var0 = snapshot;
      boolean var1 = isInteractionActive(System.nanoTime());
      return var1 && !var0.interacting
         ? new PlayerChunkPriorityGuard.Snapshot(var0.players, var0.movingPlayers, true, true, Math.min(var0.cap, settings.movingCap))
         : var0;
   }

   static synchronized void reset() {
      players.clear();
      interactionUntilNanos.set(0L);
      lastSampleNanos = 0L;
      observationFailureLogged = false;
      snapshot = PlayerChunkPriorityGuard.Snapshot.inactive();
   }

   private static Collection<?> playerList(Object var0) throws ReflectiveOperationException {
      Method var1 = playerManagerMethod;
      if (var1 == null) {
         var1 = findMethod(var0.getClass(), "method_3760");
         playerManagerMethod = var1;
      }

      Object var2 = var1.invoke(var0);
      if (var2 == null) {
         return List.of();
      } else {
         Method var3 = playerListMethod;
         if (var3 == null || !var3.getDeclaringClass().isInstance(var2)) {
            var3 = findMethod(var2.getClass(), "method_14571");
            playerListMethod = var3;
         }

         Object var4 = var3.invoke(var2);
         return (Collection<?>)(var4 instanceof Collection ? (Collection)var4 : List.of());
      }
   }

   private static PlayerChunkPriorityGuard.Position position(Object var0) throws ReflectiveOperationException {
      Method var1 = playerXMethod;
      Method var2 = playerZMethod;
      if (var1 == null || var2 == null || !var1.getDeclaringClass().isInstance(var0) || !var2.getDeclaringClass().isInstance(var0)) {
         Class var3 = var0.getClass();
         var1 = findMethod(var3, "method_23317");
         var2 = findMethod(var3, "method_23321");
         playerXMethod = var1;
         playerZMethod = var2;
      }

      Object var11 = var1.invoke(var0);
      Object var4 = var2.invoke(var0);
      if (var11 instanceof Number var5 && var4 instanceof Number var6) {
         double var7 = var5.doubleValue();
         double var9 = var6.doubleValue();
         return new PlayerChunkPriorityGuard.Position(floorChunk(var7), floorChunk(var9), var7, var9);
      }

      return null;
   }

   private static Method findMethod(Class<?> var0, String var1) throws NoSuchMethodException {
      for (Class var2 = var0; var2 != null; var2 = var2.getSuperclass()) {
         try {
            Method var3 = var2.getDeclaredMethod(var1);
            var3.setAccessible(true);
            return var3;
         } catch (NoSuchMethodException var4) {
         }
      }

      throw new NoSuchMethodException(var0.getName() + "." + var1 + "()");
   }

   private static int floorChunk(double var0) {
      return (int)Math.floor(var0 / 16.0);
   }

   private static int clamp(int var0, int var1, int var2) {
      return Math.max(var1, Math.min(var2, var0));
   }

   private static boolean isInteractionActive(long var0) {
      return var0 < interactionUntilNanos.get();
   }

   private static record PlayerPosition(int chunkX, int chunkZ, double x, double z, long lastMovedNanos) {
   }

   private static record Position(int chunkX, int chunkZ, double x, double z) {
   }

   private static record Settings(boolean enabled, int maximumWorkingCount, int movingCap, long sampleNanos, long settleNanos, long interactionGraceNanos) {
      private static PlayerChunkPriorityGuard.Settings disabled() {
         return new PlayerChunkPriorityGuard.Settings(false, Integer.MAX_VALUE, Integer.MAX_VALUE, 1000000000L, 1000000000L, 1000000000L);
      }
   }

   static record Snapshot(int players, int movingPlayers, boolean interacting, boolean active, int cap) {
      private static PlayerChunkPriorityGuard.Snapshot inactive() {
         return new PlayerChunkPriorityGuard.Snapshot(0, 0, false, false, Integer.MAX_VALUE);
      }
   }
}
