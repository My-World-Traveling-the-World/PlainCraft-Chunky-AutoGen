package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class ChunkyRoadAwareCoordinator {
   private static final String ROADWEAVER = "net.shiroha233.roadweaver.planning.RoadPlanningReadinessIndex";
   private static final int REGION_CHUNKS = 32;
   private static final long START_CONFIRM_GRACE_MILLIS = 2000L;
   private static final Object LOCK = new Object();
   private static final AtomicReference<ChunkyRoadAwareCoordinator.Reflection> REFLECTION = new AtomicReference<>();
   private static ChunkyRoadAwareCoordinator.Plan plan;
   private static boolean activeChunkyTask;
   private static boolean awaitingTaskRegistration;
   private static boolean cancelRequested;
   private static long nextStartAttemptMillis;
   private static long lastProgressLogMillis;
   private static long lastPreflightActionBarMillis;
   private static long lastFailureLogMillis;
   private static long lastStartFailureLogMillis;

   private ChunkyRoadAwareCoordinator() {
   }

   public static boolean intercept(Object var0, Object var1, Object var2, String var3, double var4, double var6, String var8, int var9, int var10) {
      if (isOverworld(var3) && roadWeaverAvailable(var2)) {
         synchronized (LOCK) {
            if (plan != null && !sameSelection(plan, var3, var4, var6, var9, var8)) {
               cancelLocked(var1, var2);
            }

            if (plan == null) {
               plan = ChunkyRoadAwareCoordinator.Plan.create(var1, var2, var3, var4, var6, var9, var8, var10);
               cancelRequested = false;
               savePlan(plan);
               requestRegions(var2, plan);
               log("Chunky selection queued behind RoadWeaver readiness: " + plan.regions.size() + " regions.");
            }

            setRoadWeaverPreflight(true);
            startWholeSelectionWhenReadyLocked(var1, var2);
            return true;
         }
      } else {
         return false;
      }
   }

   public static void onServerTick(Object var0) {
      try {
         synchronized (LOCK) {
            if (plan == null) {
               Object var8 = reflection().overworld(var0);
               ChunkyRoadAwareCoordinator.Plan var3 = loadPlan(var0, var8);
               if (var3 != null) {
                  plan = var3;
                  boolean var4 = plan.wholeTaskDispatched && reflection().hasActiveChunkyTask();
                  if (!var4) {
                     plan.wholeTaskDispatched = false;
                  }

                  requestRegions(var8, plan);
                  activeChunkyTask = var4;
                  awaitingTaskRegistration = false;
                  nextStartAttemptMillis = 0L;
                  setRoadWeaverPreflight(!activeChunkyTask);
                  setRoadWeaverExclusive(activeChunkyTask);
                  log("Restored Chunky RoadWeaver queue: remaining=" + plan.regions.size() + ", activeTask=" + activeChunkyTask + ".");
               }
            }

            if (plan == null || cancelRequested) {
               return;
            }

            Object var9 = plan.level;
            if (var9 == null) {
               return;
            }

            logProgressIfDue(var9);
            if (activeChunkyTask) {
               return;
            }

            startWholeSelectionWhenReadyLocked(var0, var9);
         }
      } catch (Throwable var7) {
         long var2 = System.currentTimeMillis();
         if (var2 - lastFailureLogMillis >= 30000L) {
            lastFailureLogMillis = var2;
            log("RoadWeaver coordinator tick failed and will retry: " + var7);
         }
      }
   }

   public static void onTaskFinished(Object var0, int var1) {
      synchronized (LOCK) {
         if (plan != null && activeChunkyTask) {
            activeChunkyTask = false;
            awaitingTaskRegistration = false;
            nextStartAttemptMillis = 0L;
            setRoadWeaverPreflight(false);
            setRoadWeaverExclusive(false);
            boolean var3 = reflection().taskStopped(var0);
            if (!var3 && !cancelRequested) {
               markAllRegionsDispatchedLocked(plan.level, plan);
               plan.completed = plan.regions.size();
               log("Chunky RoadWeaver whole selection completed: regions=" + plan.completed + ".");
               boolean var10 = plan.isStartup();
               String var5 = plan.worldId;
               Object var6 = plan.server;
               Path var7 = plan.statePath;
               plan = null;
               deletePlan(var7);
               if (var10) {
                  StartupCompletionCoordinator.completeCoordinatedStartup(var6, var5);
               }
            } else {
               AdaptiveChunkController.allowCoordinatedContinuation(false);
               cancelRequested = false;
               Path var4 = plan.statePath;
               plan = null;
               deletePlan(var4);
               log("Chunky whole-selection task stopped; readiness queue cancelled.");
            }
         } else {
            AdaptiveChunkController.allowCoordinatedContinuation(false);
         }
      }
   }

   public static void cancel(Object var0, Object var1) {
      synchronized (LOCK) {
         cancelRequested = true;
         cancelLocked(var0, var1);
      }
   }

   public static void cancelPending() {
      synchronized (LOCK) {
         cancelRequested = true;
         if (!activeChunkyTask) {
            Path var1 = plan == null ? null : plan.statePath;
            plan = null;
            cancelRequested = false;
            setRoadWeaverPreflight(false);
            setRoadWeaverExclusive(false);
            deletePlan(var1);
         }
      }
   }

   public static boolean hasPendingStartupQueue(String var0) {
      synchronized (LOCK) {
         return plan != null && plan.isStartup() && (var0 == null || plan.worldId.equals(var0));
      }
   }

   public static boolean hasPendingStartupQueue(Object var0, String var1) {
      synchronized (LOCK) {
         return plan == null ? persistedPlanMatches(var0, var1, true) : plan.isStartup() && (var1 == null || plan.worldId.equals(var1));
      }
   }

   public static boolean hasPendingQueue(Object var0) {
      synchronized (LOCK) {
         return plan != null || persistedPlanMatches(var0, null, false);
      }
   }

   private static void startWholeSelectionWhenReadyLocked(Object var0, Object var1) {
      if (plan != null && !activeChunkyTask && !plan.regions.isEmpty() && !cancelRequested) {
         long var2 = System.currentTimeMillis();
         if (reflection().hasActiveChunkyTask()) {
            if (awaitingTaskRegistration) {
               awaitingTaskRegistration = false;
               nextStartAttemptMillis = 0L;
               activeChunkyTask = true;
               plan.wholeTaskDispatched = true;
               savePlan(plan);
               markAllRegionsDispatchedLocked(var1, plan);
               log("Chunky registered the confirmed RoadWeaver-ready whole selection after a delayed start.");
            }
         } else {
            if (awaitingTaskRegistration) {
               if (var2 < nextStartAttemptMillis) {
                  return;
               }

               awaitingTaskRegistration = false;
               plan.wholeTaskDispatched = false;
               savePlan(plan);
            }

            if (var2 >= nextStartAttemptMillis) {
               int var4 = 0;

               for (ChunkyRoadAwareCoordinator.Region var6 : plan.regions) {
                  String var7 = regionState(var1, var6.x, var6.z);
                  if (!"READY".equals(var7)) {
                     var4++;
                     invokeRoadWeaver("requestRegion", var1, var6.x, var6.z);
                  }
               }

               if (var4 > 0) {
                  showPreflightActionBar(var0, plan.regions.size() - var4, plan.regions.size());
               } else {
                  int var8 = Math.max(8, plan.radiusChunks * 16);
                  execute(var0, var1, "chunky world " + plan.worldId);
                  execute(var0, var1, "chunky center " + plan.centerX + " " + plan.centerZ);
                  execute(var0, var1, "chunky shape " + plan.shape);
                  execute(var0, var1, "chunky radius " + var8 + " " + var8);
                  execute(var0, var1, "chunky pattern " + plan.pattern);
                  setRoadWeaverPreflight(false);
                  setRoadWeaverExclusive(true);
                  ChunkyConcurrencyBudget.prepareNextTask(plan.phase + "-whole", plan.workingCount, 30000L);
                  plan.wholeTaskDispatched = true;
                  savePlan(plan);
                  execute(var0, var1, "chunky start");
                  if (!reflection().hasActiveChunkyTask()) {
                     execute(var0, var1, "chunky confirm");
                  }

                  if (!reflection().hasActiveChunkyTask()) {
                     setRoadWeaverExclusive(false);
                     activeChunkyTask = false;
                     awaitingTaskRegistration = true;
                     nextStartAttemptMillis = var2 + 2000L;
                     savePlan(plan);
                     if (var2 - lastStartFailureLogMillis >= 30000L) {
                        lastStartFailureLogMillis = var2;
                        log("Chunky did not register the confirmed RoadWeaver-ready whole selection; waiting 2000ms before retrying.");
                     }
                  } else {
                     awaitingTaskRegistration = false;
                     nextStartAttemptMillis = 0L;
                     activeChunkyTask = true;
                     plan.wholeTaskDispatched = true;
                     savePlan(plan);
                     markAllRegionsDispatchedLocked(var1, plan);
                     log("Chunky started one RoadWeaver-ready whole selection: regions=" + plan.regions.size() + ", radiusChunks=" + plan.radiusChunks + ".");
                  }
               }
            }
         }
      }
   }

   private static void markAllRegionsDispatchedLocked(Object var0, ChunkyRoadAwareCoordinator.Plan var1) {
      for (ChunkyRoadAwareCoordinator.Region var3 : var1.regions) {
         invokeRoadWeaver("markRegionDispatched", var0, var3.x, var3.z);
      }
   }

   private static void requestRegions(Object var0, ChunkyRoadAwareCoordinator.Plan var1) {
      for (ChunkyRoadAwareCoordinator.Region var3 : var1.regions) {
         invokeRoadWeaver("requestRegion", var0, var3.x, var3.z);
      }
   }

   private static String regionState(Object var0, int var1, int var2) {
      Object var3 = invokeRoadWeaver("regionState", var0, var1, var2);
      return var3 == null ? "UNSUPPORTED" : String.valueOf(var3);
   }

   private static Object invokeRoadWeaver(String var0, Object var1, int var2, int var3) {
      try {
         Method var4 = reflection().roadWeaverMethod(var0);
         return var4.getParameterCount() == 1 ? var4.invoke(null, var1) : var4.invoke(null, var1, var2, var3);
      } catch (Throwable var5) {
         return null;
      }
   }

   private static void setRoadWeaverPreflight(boolean var0) {
      AdaptiveChunkController.setRoadReadinessPreflightActive(var0);

      try {
         reflection().roadWeaverSetChunkyPreflightActive.invoke(null, var0);
      } catch (Throwable var2) {
         log("Could not set RoadWeaver Chunky preflight mode=" + var0 + ": " + var2);
      }
   }

   private static void setRoadWeaverExclusive(boolean var0) {
      try {
         Method var1 = reflection().roadWeaverSetChunkyExclusiveActive;
         if (var1 != null) {
            var1.invoke(null, var0);
         }
      } catch (Throwable var2) {
         log("Could not set RoadWeaver Chunky exclusive mode=" + var0 + ": " + var2);
      }
   }

   private static boolean roadWeaverAvailable(Object var0) {
      try {
         return invokeRoadWeaver("regionState", var0, 0, 0) != null;
      } catch (Throwable var2) {
         return false;
      }
   }

   private static void execute(Object var0, Object var1, String var2) {
      try {
         reflection().execute.invoke(null, var0, var1, var2);
      } catch (Throwable var4) {
         log("Could not execute coordinated Chunky command '" + var2 + "': " + var4);
      }
   }

   private static void cancelLocked(Object var0, Object var1) {
      Path var2 = plan == null ? planPath(var0) : plan.statePath;
      if (activeChunkyTask) {
         execute(var0, var1, "chunky cancel");
         execute(var0, var1, "chunky confirm");
      }

      activeChunkyTask = false;
      awaitingTaskRegistration = false;
      nextStartAttemptMillis = 0L;
      setRoadWeaverPreflight(false);
      plan = null;
      deletePlan(var2);
   }

   private static boolean sameSelection(ChunkyRoadAwareCoordinator.Plan var0, String var1, double var2, double var4, int var6, String var7) {
      return var0.worldId.equals(var1) && var0.centerX == var2 && var0.centerZ == var4 && var0.radiusChunks == var6 && var0.phase.equals(var7);
   }

   private static boolean isOverworld(String var0) {
      return "minecraft:overworld".equals(var0);
   }

   private static ChunkyRoadAwareCoordinator.Reflection reflection() {
      ChunkyRoadAwareCoordinator.Reflection var0 = REFLECTION.get();
      if (var0 != null) {
         return var0;
      } else {
         synchronized (REFLECTION) {
            var0 = REFLECTION.get();
            if (var0 == null) {
               try {
                  var0 = new ChunkyRoadAwareCoordinator.Reflection();
                  REFLECTION.set(var0);
               } catch (ReflectiveOperationException var4) {
                  throw new IllegalStateException("Chunky coordinator reflection unavailable", var4);
               }
            }

            return var0;
         }
      }
   }

   private static void log(String var0) {
      System.out.println("[PlainCraft Chunky AutoGen] " + var0);
   }

   private static void logProgressIfDue(Object var0) {
      long var1 = System.currentTimeMillis();
      if (var1 - lastProgressLogMillis >= 10000L) {
         lastProgressLogMillis = var1;
         Object var3 = invokeRoadWeaver("progressSummary", var0, 0, 0);
         if (var3 != null && plan != null) {
            log(
               "RoadWeaver readiness progress: "
                  + var3
                  + "; Chunky completed="
                  + plan.completed
                  + ", waiting="
                  + plan.regions.size()
                  + ", active="
                  + activeChunkyTask
                  + "."
            );
         }
      }
   }

   private static void showPreflightActionBar(Object var0, int var1, int var2) {
      long var3 = System.currentTimeMillis();
      if (var3 - lastPreflightActionBarMillis >= 1000L) {
         lastPreflightActionBarMillis = var3;
         int var5 = Math.max(0, Math.min(var1, var2));
         if (var0 instanceof MinecraftServer var6) {
            Component var7 = Component.nullToEmpty("Chunky 等待道路/河流规划：" + var5 + "/" + var2);

            for (ServerPlayer var9 : var6.getPlayerList().getPlayers()) {
               var9.displayClientMessage(var7, true);
            }
         }
      }
   }

   private static void savePlan(ChunkyRoadAwareCoordinator.Plan var0) {
      if (var0 != null) {
         Properties var1 = new Properties();
         var1.setProperty("worldId", var0.worldId);
         var1.setProperty("centerX", Double.toString(var0.centerX));
         var1.setProperty("centerZ", Double.toString(var0.centerZ));
         var1.setProperty("radiusChunks", Integer.toString(var0.radiusChunks));
         var1.setProperty("phase", var0.phase);
         var1.setProperty("workingCount", Integer.toString(var0.workingCount));
         var1.setProperty("shape", var0.shape);
         var1.setProperty("pattern", var0.pattern);
         var1.setProperty("dispatchMode", "whole-selection");
         var1.setProperty("completed", Integer.toString(var0.completed));
         var1.setProperty("wholeTaskDispatched", Boolean.toString(var0.wholeTaskDispatched));
         StringBuilder var2 = new StringBuilder();

         for (ChunkyRoadAwareCoordinator.Region var4 : var0.regions) {
            if (!var2.isEmpty()) {
               var2.append(';');
            }

            var2.append(var4.x).append(',').append(var4.z);
         }

         var1.setProperty("regions", var2.toString());

         try {
            Files.createDirectories(var0.statePath.getParent());
            Path var11 = Files.createTempFile(var0.statePath.getParent(), "plaincraft-chunky-road-", ".tmp");

            try (BufferedWriter var12 = Files.newBufferedWriter(var11, StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING)) {
               var1.store(var12, "PlainCraft Chunky RoadWeaver coordinator");
            }

            try {
               Files.move(var11, var0.statePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception var8) {
               Files.move(var11, var0.statePath, StandardCopyOption.REPLACE_EXISTING);
            }
         } catch (Exception var10) {
            log("Could not persist Chunky RoadWeaver queue: " + var10);
         }
      }
   }

   private static void deletePlan(Path var0) {
      if (var0 != null) {
         try {
            Files.deleteIfExists(var0);
         } catch (Exception var2) {
            log("Could not delete completed Chunky RoadWeaver queue: " + var2);
         }
      }
   }

   private static ChunkyRoadAwareCoordinator.Plan loadPlan(Object var0, Object var1) {
      Path var2 = planPath(var0);
      if (var1 != null && var2 != null && Files.isRegularFile(var2)) {
         Properties var3 = new Properties();

         try {
            ChunkyRoadAwareCoordinator.Plan var17;
            try (BufferedReader var4 = Files.newBufferedReader(var2, StandardCharsets.UTF_8)) {
               var3.load(var4);
               if (!"whole-selection".equals(var3.getProperty("dispatchMode", ""))) {
                  log("Discarding legacy region-by-region Chunky queue; submit the selection again for whole-selection mode.");
                  deletePlan(var2);
                  return null;
               }

               ArrayDeque var5 = new ArrayDeque();
               String var6 = var3.getProperty("regions", "");
               if (!var6.isBlank()) {
                  for (String var10 : var6.split(";")) {
                     ChunkyRoadAwareCoordinator.Region var11 = parseRegion(var10);
                     if (var11 != null) {
                        var5.addLast(var11);
                     }
                  }
               }

               ChunkyRoadAwareCoordinator.Plan var16 = new ChunkyRoadAwareCoordinator.Plan(
                  var3.getProperty("worldId", "minecraft:overworld"),
                  Double.parseDouble(var3.getProperty("centerX", "0")),
                  Double.parseDouble(var3.getProperty("centerZ", "0")),
                  Integer.parseInt(var3.getProperty("radiusChunks", "1")),
                  var3.getProperty("phase", "manual"),
                  Integer.parseInt(var3.getProperty("workingCount", "0")),
                  var3.getProperty("shape", "circle"),
                  var3.getProperty("pattern", "region"),
                  var0,
                  var2,
                  var1,
                  var5
               );
               var16.completed = Integer.parseInt(var3.getProperty("completed", "0"));
               var16.wholeTaskDispatched = Boolean.parseBoolean(var3.getProperty("wholeTaskDispatched", "false"));
               var17 = var16.regions.isEmpty() ? null : var16;
            }

            return var17;
         } catch (Exception var14) {
            log("Could not restore Chunky RoadWeaver queue; discarding stale state: " + var14);
            deletePlan(var2);
            return null;
         }
      } else {
         return null;
      }
   }

   private static Path planPath(Object var0) {
      try {
         Path var1 = reflection().startupStatePath(var0);
         if (var1 != null) {
            return var1.getParent().resolve("plaincraft-chunky-road-coordinator-v2.properties");
         }
      } catch (Throwable var2) {
      }

      return null;
   }

   private static boolean persistedPlanMatches(Object var0, String var1, boolean var2) {
      Path var3 = planPath(var0);
      if (var3 != null && Files.isRegularFile(var3)) {
         Properties var4 = new Properties();

         try {
            boolean var8;
            try (BufferedReader var5 = Files.newBufferedReader(var3, StandardCharsets.UTF_8)) {
               var4.load(var5);
               String var6 = var4.getProperty("phase", "manual");
               String var7 = var4.getProperty("worldId", "minecraft:overworld");
               var8 = (!var2 || "startup".equalsIgnoreCase(var6)) && (var1 == null || var1.equals(var7));
            }

            return var8;
         } catch (Exception var11) {
            log("Could not inspect persisted Chunky RoadWeaver queue: " + var11);
            return false;
         }
      } else {
         return false;
      }
   }

   private static ChunkyRoadAwareCoordinator.Region parseRegion(String var0) {
      if (var0 != null && !var0.isBlank()) {
         String[] var1 = var0.split(",", 2);
         if (var1.length != 2) {
            return null;
         } else {
            try {
               return new ChunkyRoadAwareCoordinator.Region(Integer.parseInt(var1[0].trim()), Integer.parseInt(var1[1].trim()));
            } catch (NumberFormatException var3) {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private static final class Plan {
      private final String worldId;
      private final double centerX;
      private final double centerZ;
      private final int radiusChunks;
      private final String phase;
      private final int workingCount;
      private final String shape;
      private final String pattern;
      private final Object server;
      private final Path statePath;
      private final Object level;
      private final Deque<ChunkyRoadAwareCoordinator.Region> regions;
      private int completed;
      private boolean wholeTaskDispatched;

      private Plan(
         String var1,
         double var2,
         double var4,
         int var6,
         String var7,
         int var8,
         String var9,
         String var10,
         Object var11,
         Path var12,
         Object var13,
         Deque<ChunkyRoadAwareCoordinator.Region> var14
      ) {
         this.worldId = var1;
         this.centerX = var2;
         this.centerZ = var4;
         this.radiusChunks = var6;
         this.phase = var7;
         this.workingCount = var8;
         this.shape = var9;
         this.pattern = var10;
         this.server = var11;
         this.statePath = var12;
         this.level = var13;
         this.regions = var14;
      }

      static ChunkyRoadAwareCoordinator.Plan create(Object var0, Object var1, String var2, double var3, double var5, int var7, String var8, int var9) {
         int var10 = floorChunk(var3);
         int var11 = floorChunk(var5);
         int var12 = var10 - Math.max(1, var7);
         int var13 = var10 + Math.max(1, var7);
         int var14 = var11 - Math.max(1, var7);
         int var15 = var11 + Math.max(1, var7);
         Properties var16 = loadSettings();
         String var17 = var16.getProperty("shape", "circle").trim().toLowerCase(Locale.ROOT);
         String var18 = var16.getProperty("pattern", "region").trim().toLowerCase(Locale.ROOT);
         ArrayList var19 = new ArrayList();

         for (int var20 = Math.floorDiv(var12, 32); var20 <= Math.floorDiv(var13, 32); var20++) {
            for (int var21 = Math.floorDiv(var14, 32); var21 <= Math.floorDiv(var15, 32); var21++) {
               if (intersectsSelection(var20, var21, var10, var11, var7, var17)) {
                  var19.add(new ChunkyRoadAwareCoordinator.Region(var20, var21));
               }
            }
         }

         var19.sort(Comparator.comparingLong((ChunkyRoadAwareCoordinator.Region var2x) -> {
            long var3x = (long)var2x.x * 32L + 16L - (long)var10;
            long var5x = (long)var2x.z * 32L + 16L - (long)var11;
            return var3x * var3x + var5x * var5x;
         }));
         return new ChunkyRoadAwareCoordinator.Plan(
            var2,
            var3,
            var5,
            Math.max(1, var7),
            var8 == null ? "manual" : var8.toLowerCase(Locale.ROOT),
            var9,
            var17,
            var18.isBlank() ? "region" : var18,
            var0,
            ChunkyRoadAwareCoordinator.planPath(var0),
            var1,
            new ArrayDeque<>(var19)
         );
      }

      private boolean isStartup() {
         return "startup".equalsIgnoreCase(this.phase);
      }

      private static boolean intersectsSelection(int var0, int var1, int var2, int var3, int var4, String var5) {
         if (!"circle".equals(var5) && !"ellipse".equals(var5) && !"oval".equals(var5)) {
            return true;
         } else {
            int var6 = var0 * 32;
            int var7 = var6 + 32 - 1;
            int var8 = var1 * 32;
            int var9 = var8 + 32 - 1;
            int var10 = Math.max(var6, Math.min(var2, var7));
            int var11 = Math.max(var8, Math.min(var3, var9));
            long var12 = (long)var10 - (long)var2;
            long var14 = (long)var11 - (long)var3;
            long var16 = (long)Math.max(1, var4);
            return var12 * var12 + var14 * var14 <= var16 * var16;
         }
      }

      private static Properties loadSettings() {
         Properties var0 = new Properties();
         Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");

         try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
            var0.load(var2);
         } catch (Exception var7) {
         }

         return var0;
      }

      private static int floorChunk(double var0) {
         return (int)Math.floor(var0 / 16.0);
      }
   }

   private static final class Reflection {
      private final Method execute;
      private final Field taskStopped;
      private final Method roadWeaverRegionState;
      private final Method roadWeaverRequestRegion;
      private final Method roadWeaverMarkRegionDispatched;
      private final Method roadWeaverProgressSummary;
      private final Method roadWeaverSetChunkyPreflightActive;
      private final Method roadWeaverSetChunkyExclusiveActive;
      private final Method serverOverworld;
      private final Method chunkyProviderGet;
      private final Method generationTasks;
      private final Method startupStatePath;

      private Reflection() throws ReflectiveOperationException {
         Class var1 = Class.forName("local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen");
         this.execute = method(var1, "execute", 3);
         Class var2 = Class.forName("org.popcraft.chunky.GenerationTask");
         this.taskStopped = var2.getDeclaredField("stopped");
         this.taskStopped.setAccessible(true);
         Class var3 = Class.forName("net.shiroha233.roadweaver.planning.RoadPlanningReadinessIndex");
         this.roadWeaverRegionState = var3.getMethod("regionState", Object.class, int.class, int.class);
         this.roadWeaverRequestRegion = var3.getMethod("requestRegion", Object.class, int.class, int.class);
         this.roadWeaverMarkRegionDispatched = var3.getMethod("markRegionDispatched", Object.class, int.class, int.class);
         this.roadWeaverProgressSummary = var3.getMethod("progressSummary", Object.class);
         this.roadWeaverSetChunkyPreflightActive = var3.getMethod("setChunkyPreflightActive", boolean.class);
         this.roadWeaverSetChunkyExclusiveActive = optionalMethod(var3, "setChunkyExclusiveActive", boolean.class);
         Class var4 = Class.forName("net.minecraft.server.MinecraftServer");
         this.serverOverworld = firstMethod(var4, new String[]{"overworld", "getOverworld", "method_30002"}, 0);
         Class var5 = Class.forName("org.popcraft.chunky.ChunkyProvider");
         this.chunkyProviderGet = method(var5, "get", 0);
         Class var6 = Class.forName("org.popcraft.chunky.Chunky");
         this.generationTasks = method(var6, "getGenerationTasks", 0);
         this.startupStatePath = method(var1, "startupStatePath", 1);
      }

      private Method roadWeaverMethod(String var1) {
         if ("requestRegion".equals(var1)) {
            return this.roadWeaverRequestRegion;
         } else if ("markRegionDispatched".equals(var1)) {
            return this.roadWeaverMarkRegionDispatched;
         } else {
            return "progressSummary".equals(var1) ? this.roadWeaverProgressSummary : this.roadWeaverRegionState;
         }
      }

      private Path startupStatePath(Object var1) {
         if (this.startupStatePath != null && var1 != null) {
            try {
               return (Path)this.startupStatePath.invoke(null, var1);
            } catch (Throwable var3) {
               return null;
            }
         } else {
            return null;
         }
      }

      private boolean taskStopped(Object var1) {
         try {
            return this.taskStopped.getBoolean(var1);
         } catch (Throwable var3) {
            return false;
         }
      }

      private Object overworld(Object var1) {
         if (var1 != null && this.serverOverworld != null) {
            try {
               return this.serverOverworld.invoke(var1);
            } catch (Throwable var3) {
               return null;
            }
         } else {
            return null;
         }
      }

      private boolean hasActiveChunkyTask() {
         try {
            Object var1 = this.chunkyProviderGet.invoke(null);
            if (this.generationTasks.invoke(var1) instanceof Map var3 && !var3.isEmpty()) {
               return true;
            }

            return false;
         } catch (Throwable var4) {
            return false;
         }
      }

      private static Method method(Class<?> var0, String var1, int var2) {
         for (Method var6 : var0.getDeclaredMethods()) {
            if (var6.getName().equals(var1) && var6.getParameterCount() == var2) {
               var6.setAccessible(true);
               return var6;
            }
         }

         return null;
      }

      private static Method firstMethod(Class<?> var0, String[] var1, int var2) {
         for (String var6 : var1) {
            Method var7 = method(var0, var6, var2);
            if (var7 != null) {
               return var7;
            }
         }

         return null;
      }

      private static Method optionalMethod(Class<?> var0, String var1, Class<?>... var2) {
         try {
            Method var3 = var0.getMethod(var1, var2);
            var3.setAccessible(true);
            return var3;
         } catch (NoSuchMethodException var4) {
            return null;
         }
      }
   }

   private static record Region(int x, int z) {
   }
}
