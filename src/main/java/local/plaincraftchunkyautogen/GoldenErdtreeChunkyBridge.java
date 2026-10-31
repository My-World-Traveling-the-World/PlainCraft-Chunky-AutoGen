package local.plaincraftchunkyautogen;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicLong;

public final class GoldenErdtreeChunkyBridge {
   private static final AtomicLong NOTIFICATIONS = new AtomicLong();
   private static final AtomicLong MATCHES = new AtomicLong();
   private static final AtomicLong EXISTING_CHUNKS = new AtomicLong();
   private static final AtomicLong FAILURES = new AtomicLong();
   private static volatile GoldenErdtreeChunkyBridge.Reflection reflection;
   private static volatile boolean unavailable;
   private static volatile boolean enabledLogged;

   private GoldenErdtreeChunkyBridge() {
   }

   public static Object chain(Object var0, Object var1, Boolean var2, Object var3) {
      if (var3 instanceof CompletionStage var4 && !unavailable) {
         GoldenErdtreeChunkyBridge.Target var5;
         try {
            var5 = target(var0, var1);
            if (!Boolean.TRUE.equals(var5.access.isChunkyTreeChunk.invoke(null, var5.serverLevel, var5.chunkX, var5.chunkZ))) {
               return var3;
            }
         } catch (ClassNotFoundException var7) {
            unavailable = true;
            System.out.println("[PlainCraft Chunky AutoGen] Golden Erdtree bridge inactive: sapling mod is not installed.");
            return var3;
         } catch (Throwable var8) {
            FAILURES.incrementAndGet();
            System.err.println("[PlainCraft Chunky AutoGen] Golden Erdtree target check failed: " + unwrap(var8));
            return var3;
         }

         if (Boolean.TRUE.equals(var2)) {
            EXISTING_CHUNKS.incrementAndGet();
         }

         return var4.thenCompose(var1x -> request(var5));
      }

      return var3;
   }

   public static void reset() {
      NOTIFICATIONS.set(0L);
      MATCHES.set(0L);
      EXISTING_CHUNKS.set(0L);
      FAILURES.set(0L);
   }

   public static void logSummary() {
      if (enabledLogged || !unavailable) {
         System.out
            .printf(
               "[PlainCraft Chunky AutoGen] Golden Erdtree bridge: notifications=%d, matches=%d, existingChunks=%d, failures=%d.%n",
               NOTIFICATIONS.get(),
               MATCHES.get(),
               EXISTING_CHUNKS.get(),
               FAILURES.get()
            );
      }
   }

   private static CompletionStage<Void> request(GoldenErdtreeChunkyBridge.Target var0) {
      CompletableFuture var1 = new CompletableFuture();

      try {
         var0.execute.invoke(var0.server, (Runnable)() -> invokeManager(var0.access, var0.serverLevel, var0.chunkX, var0.chunkZ, var1));
      } catch (Throwable var3) {
         FAILURES.incrementAndGet();
         System.err.println("[PlainCraft Chunky AutoGen] Golden Erdtree bridge request failed: " + unwrap(var3));
         var1.completeExceptionally(unwrap(var3));
      }

      return var1;
   }

   private static GoldenErdtreeChunkyBridge.Target target(Object var0, Object var1) throws ReflectiveOperationException {
      GoldenErdtreeChunkyBridge.Reflection var2 = reflection(var0, var1);
      Object var3 = var2.getSelection.invoke(var0);
      Object var4 = var2.selectionWorld.invoke(var3);
      GoldenErdtreeChunkyBridge.WorldAccess var5 = var2.worldAccess(var4);
      Object var6 = var5.getWorld.invoke(var4);
      Object var7 = var5.getServer.invoke(var6);
      int var8 = ((Number)var2.coordinateX.invoke(var1)).intValue();
      int var9 = ((Number)var2.coordinateZ.invoke(var1)).intValue();
      return new GoldenErdtreeChunkyBridge.Target(var2, var5.execute, var6, var7, var8, var9);
   }

   private static void invokeManager(GoldenErdtreeChunkyBridge.Reflection var0, Object var1, int var2, int var3, CompletableFuture<Void> var4) {
      NOTIFICATIONS.incrementAndGet();

      try {
         if (!(var0.onChunkyChunkAvailable.invoke(null, var1, var2, var3) instanceof CompletionStage var6)) {
            throw new IllegalStateException("Golden Erdtree Chunky API did not return CompletionStage");
         }

         var6.whenComplete((var1x, var2x) -> {
            if (var2x != null) {
               FAILURES.incrementAndGet();
               var4.completeExceptionally(unwrap((Throwable)(Object)var2x));
            } else {
               if (Boolean.TRUE.equals(var1x)) {
                  MATCHES.incrementAndGet();
               }

               var4.complete(null);
            }
         });
      } catch (Throwable var7) {
         FAILURES.incrementAndGet();
         var4.completeExceptionally(unwrap(var7));
      }
   }

   private static GoldenErdtreeChunkyBridge.Reflection reflection(Object var0, Object var1) throws ReflectiveOperationException {
      GoldenErdtreeChunkyBridge.Reflection var2 = reflection;
      if (var2 != null && var2.taskClass.isInstance(var0) && var2.coordinateClass.isInstance(var1)) {
         return var2;
      } else {
         synchronized (GoldenErdtreeChunkyBridge.class) {
            var2 = reflection;
            if (var2 == null || !var2.taskClass.isInstance(var0) || !var2.coordinateClass.isInstance(var1)) {
               var2 = new GoldenErdtreeChunkyBridge.Reflection(var0.getClass(), var1.getClass());
               reflection = var2;
               if (!enabledLogged) {
                  enabledLogged = true;
                  System.out
                     .println("[PlainCraft Chunky AutoGen] Golden Erdtree Chunky bridge active: tree slices now participate in each Chunky chunk future.");
               }
            }

            return var2;
         }
      }
   }

   private static Throwable unwrap(Throwable var0) {
      Throwable var1 = var0;

      while ((var1 instanceof InvocationTargetException || var1 instanceof CompletionException) && var1.getCause() != null) {
         var1 = var1.getCause();
      }

      return var1;
   }

   private static Method method(Class<?> var0, String var1, int var2) throws NoSuchMethodException {
      for (Class var3 = var0; var3 != null; var3 = var3.getSuperclass()) {
         for (Method var7 : var3.getDeclaredMethods()) {
            if (var7.getName().equals(var1) && var7.getParameterCount() == var2) {
               var7.setAccessible(true);
               return var7;
            }
         }
      }

      throw new NoSuchMethodException(var0.getName() + "." + var1);
   }

   private static Method serverGetter(Class<?> var0) throws NoSuchMethodException {
      for (Class var1 = var0; var1 != null; var1 = var1.getSuperclass()) {
         for (Method var5 : var1.getDeclaredMethods()) {
            if (var5.getParameterCount() == 0 && var5.getReturnType().getName().equals("net.minecraft.server.MinecraftServer")) {
               var5.setAccessible(true);
               return var5;
            }
         }
      }

      throw new NoSuchMethodException(var0.getName() + " server getter");
   }

   private static Method chunkyApi(Class<?> var0) throws NoSuchMethodException {
      for (Method var4 : var0.getDeclaredMethods()) {
         if (var4.getName().equals("onChunkyChunkAvailable") && var4.getParameterCount() == 3 && Modifier.isStatic(var4.getModifiers())) {
            var4.setAccessible(true);
            return var4;
         }
      }

      throw new NoSuchMethodException(var0.getName() + ".onChunkyChunkAvailable");
   }

   private static Method targetApi(Class<?> var0) throws NoSuchMethodException {
      for (Method var4 : var0.getDeclaredMethods()) {
         if (var4.getName().equals("isChunkyTreeChunk") && var4.getParameterCount() == 3 && Modifier.isStatic(var4.getModifiers())) {
            var4.setAccessible(true);
            return var4;
         }
      }

      throw new NoSuchMethodException(var0.getName() + ".isChunkyTreeChunk");
   }

   private static final class Reflection {
      private final Class<?> taskClass;
      private final Class<?> coordinateClass;
      private final Method getSelection;
      private final Method selectionWorld;
      private final Method coordinateX;
      private final Method coordinateZ;
      private final Method onChunkyChunkAvailable;
      private final Method isChunkyTreeChunk;
      private volatile GoldenErdtreeChunkyBridge.WorldAccess worldAccess;

      private Reflection(Class<?> var1, Class<?> var2) throws ReflectiveOperationException {
         this.taskClass = var1;
         this.coordinateClass = var2;
         this.getSelection = GoldenErdtreeChunkyBridge.method(var1, "getSelection", 0);
         Class var3 = this.getSelection.getReturnType();
         this.selectionWorld = GoldenErdtreeChunkyBridge.method(var3, "world", 0);
         this.coordinateX = GoldenErdtreeChunkyBridge.method(var2, "x", 0);
         this.coordinateZ = GoldenErdtreeChunkyBridge.method(var2, "z", 0);
         Class var4 = Class.forName("local.plaincraft.erdtreesapling.ErdtreeGenerationManager", false, var1.getClassLoader());
         this.onChunkyChunkAvailable = GoldenErdtreeChunkyBridge.chunkyApi(var4);
         this.isChunkyTreeChunk = GoldenErdtreeChunkyBridge.targetApi(var4);
      }

      private GoldenErdtreeChunkyBridge.WorldAccess worldAccess(Object var1) throws ReflectiveOperationException {
         GoldenErdtreeChunkyBridge.WorldAccess var2 = this.worldAccess;
         if (var2 != null && var2.platformWorldClass.isInstance(var1)) {
            return var2;
         } else {
            synchronized (this) {
               var2 = this.worldAccess;
               if (var2 == null || !var2.platformWorldClass.isInstance(var1)) {
                  Class var4 = var1.getClass();
                  Method var5 = GoldenErdtreeChunkyBridge.method(var4, "getWorld", 0);
                  Class var6 = var5.getReturnType();
                  Method var7 = GoldenErdtreeChunkyBridge.serverGetter(var6);
                  Class var8 = var7.getReturnType();
                  Method var9 = var8.getMethod("execute", Runnable.class);
                  var9.setAccessible(true);
                  var2 = new GoldenErdtreeChunkyBridge.WorldAccess(var4, var5, var7, var9);
                  this.worldAccess = var2;
               }

               return var2;
            }
         }
      }
   }

   private static record Target(GoldenErdtreeChunkyBridge.Reflection access, Method execute, Object serverLevel, Object server, int chunkX, int chunkZ) {
   }

   private static record WorldAccess(Class<?> platformWorldClass, Method getWorld, Method getServer, Method execute) {
   }
}
