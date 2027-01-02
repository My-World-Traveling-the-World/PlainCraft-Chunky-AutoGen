package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicReference;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.shiroha233.roadweaver.api.RoadWeaverApi;
import net.shiroha233.roadweaver.api.incoming.CorridorPlanning;
import net.shiroha233.roadweaver.api.incoming.PlanningReadinessApi;
import net.shiroha233.roadweaver.api.incoming.ReadinessState;

public final class ChunkyRoadAwareCoordinator {
   private static final int REGION_CHUNKS = 32;
   private static final long START_CONFIRM_GRACE_MILLIS = 2000L;
   private static final Object LOCK = new Object();
   private static final AtomicReference<ChunkyRoadAwareCoordinator.Reflection> REFLECTION = new AtomicReference<>();
   // 每个存档的主世界同名。服务器实例决定队列归属，磁盘只在本次开档恢复时探测。
   private static Object currentServer;
   private static boolean restorePending;
   private static String requestedContinuation;
   private static long nextRestoreAttemptMillis;
   private static ChunkyRoadAwareCoordinator.Plan plan;
   private static long nextPlanId;
   private static MenuTask lastResult = MenuTask.IDLE;
   // Chunky 在 run 返回前就移除世界索引。保留本次派发的实例，才能识别取消后晚到的结束通知。
   private static Object activeChunkyTask;
   private static boolean awaitingTaskRegistration;
   private static boolean cancelRequested;
   private static long nextStartAttemptMillis;
   private static long lastProgressLogMillis;
   private static long lastPreflightActionBarMillis;
   private static long lastFailureLogMillis;
   private static long lastStartFailureLogMillis;

   private ChunkyRoadAwareCoordinator() {
   }

   static void onServerStarted(Object server) {
      synchronized (LOCK) {
         if (currentServer == server) return;
         releaseSessionLocked();
         currentServer = server;
         restorePending = true;
      }
   }

   static void onServerStopping(Object server) {
      synchronized (LOCK) {
         if (currentServer == server) releaseSessionLocked();
      }
   }

   private static void releaseSessionLocked() {
      // 停服只解绑，未完成的选区留给原存档续接。用户已取消时才丢弃磁盘队列。
      if (plan != null && cancelRequested) deletePlan(plan.statePath);
      clearPlanLocked();
      lastResult = MenuTask.IDLE;
      currentServer = null;
      restorePending = false;
      requestedContinuation = null;
      nextRestoreAttemptMillis = 0L;
      lastPreflightActionBarMillis = 0L;
      lastProgressLogMillis = 0L;
   }

   public static boolean intercept(Object scheduler, Object server, Object level, String worldId,
                                   double centerX, double centerZ, String phase, int radius, int workers) {
      synchronized (LOCK) {
         // 预检时原生任务还没登记。自动开局任务稍后重试，不能借用这次手动选区的完成回调。
         if (server == currentServer && plan != null && (plan.listType != null || activeChunkyTask != null
               || awaitingTaskRegistration || ("manual".equals(plan.phase) && !"manual".equals(phase)))) {
            if ("startup".equals(phase)) StartupTaskScheduleState.deferStartup(scheduler);
            return true;
         }
         if (!isOverworld(worldId) || !roadWeaverAvailable(level)) return false;
         if (server != currentServer) return true;
         if (plan != null) {
            if (!cancelRequested && sameSelection(plan, worldId, centerX, centerZ, radius, phase)) return true;
            cancelPreflightLocked(server);
         }

         plan = Plan.create(server, level, worldId, centerX, centerZ, radius, phase, workers);
         restorePending = false;
         cancelRequested = false;
         savePlan(plan);
         log("Chunky selection queued behind RoadWeaver readiness: " + plan.regions.size() + " regions.");
         setRoadWeaverPreflight(true);
         startWholeSelectionWhenReadyLocked(server, level);
         return true;
      }
   }

   /** 只申请走廊实际命中的 32×32 区域。外接范围仅用于 Chunky 的边界裁剪。 */
   static String queueList(Object server, Object level, ChunkListType type, long[] chunks) throws IOException {
      synchronized (LOCK) {
         if (server != currentServer || restorePending) throw new IllegalStateException("请等待存档恢复完成。");
         if (plan != null || !reflection().tasks().isEmpty()) throw new IllegalStateException("已有 Chunky 任务。");
         if (chunks.length == 0) throw new IllegalStateException(type.label + "没有可预生成的区块。");
         Path path = planPath(server);
         if (path == null) throw new IOException("无法读取存档目录。");
         var list = ChunkList.of(chunks.clone());
         String name = ChunkListTask.write(path, type, list.chunks);
         var queued = new Plan("minecraft:overworld", list.x, list.z, list.radius, type.phase, 0, "square",
               name, server, path, level, new ArrayDeque<>(list.regions));
         queued.listChunks = chunks.length;
         queued.listDigest = list.digest;
         queued.list = CompletableFuture.completedFuture(list);
         if (!savePlan(queued)) throw new IOException("无法保存选区和坐标摘要。");
         plan = queued;
         cancelRequested = false;
         setRoadWeaverPreflight(true);
         if (level instanceof ServerLevel world) {
            try {
               plan.advancePreflight(world);
            } catch (RuntimeException failure) {
               cancelPreflightLocked(server);
               throw new IllegalStateException(type.label + "预检失败，已撤销本次选区。", failure);
            }
         }
         return type.label + "选区共 " + chunks.length + " 个区块，正在预检 " + list.regions.size() + " 个区域，完整区块将跳过。";
      }
   }

   static String wallStatus(Object server, boolean cancel) {
      synchronized (LOCK) {
         if (currentServer != server || plan == null || plan.listType != ChunkListType.WALL) return "当前没有长城预生成任务。";
         return listStatusLocked(cancel);
      }
   }

   static String lineStatus(Object server, boolean cancel) {
      synchronized (LOCK) {
         if (currentServer != server || plan == null || plan.listType == null || plan.listType == ChunkListType.WALL) {
            return "当前没有巨构直线预生成任务。";
         }
         return listStatusLocked(cancel);
      }
   }

   /** 只在打开菜单时读取已有状态，不为显示进度重复申请道路或河流规划。 */
   static MenuTask menuTask(Object server) {
      synchronized (LOCK) {
         if (currentServer != server) return MenuTask.IDLE;
         if (plan == null) {
            var tasks = reflection().tasks();
            if (tasks.isEmpty()) return lastResult;
            Object task = tasks.get("minecraft:overworld");
            if (task == null) task = tasks.values().stream().findFirst().orElse(null);
            if (task == null) return lastResult;
            return ChunkListTask.progress(task, nativeId(task), "native");
         }
         if (activeChunkyTask != null) return ChunkListTask.progress(activeChunkyTask, plan.id, plan.phase);
         if (plan.listProblem != null) return lastResult;
         return plan.preflightTask();
      }
   }

   private static long nativeId(Object task) {
      return -1L - Integer.toUnsignedLong(System.identityHashCode(task));
   }

   static void cancelFromMenu(Object server, long expectedId) {
      synchronized (LOCK) {
         if (server != currentServer || expectedId == 0) return;
         if (plan != null) {
            if (plan.id != expectedId) return;
            requestPlanCancellationLocked();
            return;
         }
         // 原生命令启动的任务也允许单独取消，不能把其他维度的任务一并停掉。
         for (Object task : reflection().tasks().values()) {
            if (nativeId(task) == expectedId) {
               ChunkListTask.stop(task);
               return;
            }
         }
      }
   }

   /** 菜单和选区命令共用。预检直接撤回，原生任务交给 run 结束回调释放独占。 */
   private static void requestPlanCancellationLocked() {
      if (cancelRequested) return;
      Object registered = reflection().tasks().get(plan.worldId);
      if (activeChunkyTask == null) {
         if (!awaitingTaskRegistration) {
            cancelPreflightLocked(plan.server);
            return;
         }
         // 已执行 start，但登记可能晚于本刻。保留本次身份直到登记或原有宽限期结束。
         cancelRequested = true;
         if (registered != null) confirmTaskLocked(registered);
      } else {
         if (registered == activeChunkyTask) ChunkListTask.stop(activeChunkyTask);
         cancelRequested = true;
      }
   }

   private static String listStatusLocked(boolean cancel) {
      String label = plan.listType.label;
      if (cancel) {
         requestPlanCancellationLocked();
         if (plan == null) return "已取消" + label + "预生成。";
      }
      if (cancelRequested) return label + "预生成正在停止，等待在途区块完成。";
      if (plan.listProblem != null) return label + "预生成暂停，" + plan.listProblem + " 请恢复原表后重新进档。";
      if (activeChunkyTask == null) return label + "选区共 " + plan.listChunks + " 个区块，" + plan.preflightTask().preflightStatus() + "。";
      return label + "已检查 " + ChunkListTask.checked(activeChunkyTask) + "/" + plan.listChunks + " 个区块。";
   }

   public static void onServerTick(Object server) {
      try {
         synchronized (LOCK) {
            if (server != currentServer) return;
            if (restorePending) restorePlanLocked(server);
            if (plan == null || plan.listProblem != null) return;
            if (cancelRequested) {
               if (awaitingTaskRegistration) {
                  Object task = reflection().tasks().get(plan.worldId);
                  if (task != null) confirmTaskLocked(task);
                  else if (System.currentTimeMillis() >= nextStartAttemptMillis) cancelPreflightLocked(server);
               }
               return;
            }
            if (activeChunkyTask == null) startWholeSelectionWhenReadyLocked(server, plan.level);
            if (plan != null) logProgressIfDue(plan.level);
         }
      } catch (Throwable var7) {
         long var2 = System.currentTimeMillis();
         if (var2 - lastFailureLogMillis >= 30000L) {
            lastFailureLogMillis = var2;
            log("RoadWeaver coordinator tick failed and will retry: " + var7);
         }
      }
   }

   private static void restorePlanLocked(Object server) throws IOException {
      long now = System.currentTimeMillis();
      if (now < nextRestoreAttemptMillis) return;
      Object level = reflection().overworld(server);
      if (level == null) return;
      // 路径尚不可用或读取失败时低频重试，不能把暂时读不到当成空档。
      nextRestoreAttemptMillis = now + 2000L;
      Path path = planPath(server);
      if (path == null) return;
      plan = loadPlan(server, level, path);
      restorePending = false;
      if (plan != null && plan.paused && !plan.pattern.equals(requestedContinuation)) plan = null;
      requestedContinuation = null;
      if (plan == null) return;
      plan.paused = false;
      Object task = plan.wholeTaskDispatched && plan.listType == null ? reflection().tasks().get(plan.worldId) : null;
      if (task == null) {
         plan.wholeTaskDispatched = false;
         setRoadWeaverExclusive(false);
         setRoadWeaverPreflight(true);
      } else {
         confirmTaskLocked(task);
      }
      log("Restored Chunky RoadWeaver queue: remaining=" + plan.regions.size() + ", activeTask=" + (task != null) + ".");
   }

   /** 小选区可能在两次服务器刻之间注册并结束，任务线程进入 run 时也核对一次。 */
   public static void onTaskStarted(Object task) {
      synchronized (LOCK) {
         if (plan != null && awaitingTaskRegistration && task != null && reflection().tasks().get(plan.worldId) == task) {
            confirmTaskLocked(task);
         }
      }
   }

   /** 原生续跑可能早于首个服务端刻。已有协调记录的 CSV 统一从预检入口恢复。 */
   public static boolean allowListStart(Object task) {
      synchronized (LOCK) {
         if (task == activeChunkyTask) return true;
         Path path = currentServer == null ? null : planPath(currentServer);
         if (path == null) return false;
         for (var type : ChunkListType.values()) {
            String name = type.fileName(path);
            if (!ChunkListTask.matches(task, name)) continue;
            // 旧版手动暂停只留下原生任务，沿用原生游标，仍必须是本档非空 CSV。
            if (plan == null && Files.notExists(path)) return ChunkListTask.canContinueLegacy(task);
            if (plan != null && plan.listProblem != null && plan.pattern.equals(name)) clearPlanLocked();
            if (plan == null) {
               requestedContinuation = name;
               restorePending = true;
               nextRestoreAttemptMillis = 0;
            }
            return false;
         }
         return false;
      }
   }

   private static void confirmTaskLocked(Object task) {
      activeChunkyTask = task;
      plan.list = null;
      awaitingTaskRegistration = false;
      nextStartAttemptMillis = 0L;
      setRoadWeaverPreflight(false);
      setRoadWeaverExclusive(true);
      if (cancelRequested) {
         ChunkListTask.stop(task);
         return;
      }
      markAllRegionsDispatchedLocked(plan.level, plan);
      log("Chunky started one RoadWeaver-ready whole selection: regions=" + plan.regions.size() + ", radiusChunks=" + plan.radiusChunks + ".");
   }

   public static void onTaskFinished(Object task, int callbacks) {
      synchronized (LOCK) {
         if (plan == null || task == null || task != activeChunkyTask) return;
         Plan finished = plan;
         boolean stopped = reflection().taskStopped(task);
         boolean cancelled = cancelRequested;
         MenuTask progress = ChunkListTask.progress(task, finished.id, finished.phase);
         lastResult = new MenuTask(finished.id, finished.phase,
               stopped || cancelled ? MenuTask.State.STOPPED : MenuTask.State.DONE, progress.done(), progress.total());
         clearPlanLocked();
         // Chunky 的停服回调可能早于本模组执行，保留原档可恢复的派发记录。
         if (stopped && !cancelled && finished.server instanceof MinecraftServer server
               && (!server.isRunning() || server.isShutdown())) return;
         if (stopped && !cancelled && finished.listType != null && ChunkListTask.paused(task)) {
            finished.paused = true;
            savePlan(finished);
            log(finished.listType.label + "选区已暂停，保留坐标摘要与恢复队列。");
            return;
         }
         deletePlan(finished.statePath);
         if (stopped || cancelled) {
            AdaptiveChunkController.allowCoordinatedContinuation(false);
            log("Chunky whole-selection task stopped; readiness queue cancelled.");
            return;
         }
         log("Chunky RoadWeaver whole selection completed: regions=" + finished.regions.size() + ".");
         if (finished.isStartup()) {
            StartupCompletionCoordinator.completeCoordinatedStartup(finished.server, finished.worldId);
         }
      }
   }

   public static void cancel(Object server, Object level) {
      cancelPending(server);
   }

   public static void cancelPending(Object server) {
      requestCancellation(server);
   }

   /** 返回是否已经由协调器处理，防止命令继续取消其他维度或确认无关操作。 */
   static boolean requestCancellation(Object server) {
      synchronized (LOCK) {
         if (server != currentServer) return true;
         if (plan == null) {
            if (restorePending) cancelPreflightLocked(server);
            return false;
         }
         requestPlanCancellationLocked();
         return true;
      }
   }

   public static boolean hasPendingStartupQueue(String var0) {
      synchronized (LOCK) {
         return plan != null && plan.isStartup() && (var0 == null || plan.worldId.equals(var0));
      }
   }

   public static boolean hasPendingStartupQueue(Object var0, String var1) {
      synchronized (LOCK) {
         if (var0 != currentServer || restorePending) return persistedPlanMatches(var0, var1, true);
         return plan != null && plan.isStartup() && (var1 == null || plan.worldId.equals(var1));
      }
   }

   public static boolean hasPendingQueue(Object var0) {
      synchronized (LOCK) {
         if (var0 != currentServer || restorePending) return persistedPlanMatches(var0, null, false);
         return plan != null;
      }
   }

   private static void startWholeSelectionWhenReadyLocked(Object var0, Object var1) {
      if (plan != null && activeChunkyTask == null && !cancelRequested) {
         long var2 = System.currentTimeMillis();
         var tasks = reflection().tasks();
         if (!tasks.isEmpty()) {
            Object task = tasks.get(plan.worldId);
            if (awaitingTaskRegistration && task != null) confirmTaskLocked(task);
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
               if (!(var1 instanceof ServerLevel level)) return;
               boolean ready;
               try {
                  ready = plan.advancePreflight(level);
               } catch (InvalidChunkList failure) {
                  holdListLocked(failure);
                  return;
               } catch (RuntimeException failure) {
                  Plan failed = plan;
                  log("选区预检失败，任务已停止 " + failed.phase + " " + failed.preflightTask().preflightStatus() + " " + failure);
                  cancelPreflightLocked(var0);
                  lastResult = new MenuTask(failed.id, failed.phase, MenuTask.State.FAILED, 0, failed.regions.size());
                  return;
               }
               if (!ready) {
                  showPreflightActionBar(var0);
               } else {
                  if (plan.unavailable > 0) {
                     log("RoadWeaver readiness unavailable for " + plan.unavailable
                           + " regions after recheck. Continuing without marking them ready.");
                  }
                  if (plan.listType != null) {
                     Object task;
                     try {
                        task = ChunkListTask.start(plan.pattern, plan.centerX, plan.centerZ, plan.radiusChunks, plan.list.join().chunks);
                     } catch (InvalidChunkList failure) {
                        holdListLocked(failure);
                        return;
                     } catch (RuntimeException failure) {
                        log(plan.listType.label + "预生成启动失败：" + failure);
                        Plan failed = plan;
                        cancelPreflightLocked(var0);
                        lastResult = new MenuTask(failed.id, failed.phase, MenuTask.State.FAILED, 0, failed.listChunks);
                        return;
                     }
                     plan.wholeTaskDispatched = true;
                     savePlan(plan);
                     confirmTaskLocked(task);
                     return;
                  }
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
                  Object task = reflection().tasks().get(plan.worldId);
                  if (task == null) {
                     execute(var0, var1, "chunky confirm");
                     task = reflection().tasks().get(plan.worldId);
                  }

                  if (task == null) {
                     setRoadWeaverExclusive(false);
                     setRoadWeaverPreflight(true);
                     awaitingTaskRegistration = true;
                     nextStartAttemptMillis = var2 + START_CONFIRM_GRACE_MILLIS;
                     if (var2 - lastStartFailureLogMillis >= 30000L) {
                        lastStartFailureLogMillis = var2;
                        log("Chunky did not register the confirmed RoadWeaver-ready whole selection; waiting 2000ms before retrying.");
                     }
                  } else {
                     confirmTaskLocked(task);
                  }
               }
            }
         }
      }
   }

   private static void holdListLocked(InvalidChunkList failure) {
      plan.current = false;
      plan.listProblem = failure.getMessage();
      plan.list = null;
      lastResult = new MenuTask(plan.id, plan.phase, MenuTask.State.FAILED, 0, plan.listChunks);
      setRoadWeaverPreflight(false);
      setRoadWeaverExclusive(false);
      log(plan.listType.label + "坐标表校验失败，已保留队列和游标 " + plan.pattern + " " + failure);
   }

   private static void markAllRegionsDispatchedLocked(Object var0, ChunkyRoadAwareCoordinator.Plan var1) {
      for (ChunkyRoadAwareCoordinator.Region var3 : var1.regions) {
         markReadinessRegionDispatched(var0, var3.x, var3.z);
      }
   }

   private static void markReadinessRegionDispatched(Object var0, int var1, int var2) {
      if (var0 instanceof ServerLevel var3) {
         PlanningReadinessApi.markRegionDispatched(var3, var1, var2);
      }
   }

   private static void setRoadWeaverPreflight(boolean var0) {
      AdaptiveChunkController.setRoadReadinessPreflightActive(var0);
      PlanningReadinessApi.setChunkyPreflightActive(var0);
   }

   private static void setRoadWeaverExclusive(boolean var0) {
      PlanningReadinessApi.setChunkyExclusiveActive(var0);
   }

   private static boolean roadWeaverAvailable(Object var0) {
      return var0 instanceof ServerLevel && RoadWeaverApi.isAvailable();
   }

   private static void execute(Object var0, Object var1, String var2) {
      try {
         reflection().execute.invoke(null, var0, var1, var2);
      } catch (Throwable var4) {
         log("Could not execute coordinated Chunky command '" + var2 + "': " + var4);
      }
   }

   private static void cancelPreflightLocked(Object server) {
      Path path = plan == null ? planPath(server) : plan.statePath;
      if (plan != null) lastResult = new MenuTask(plan.id, plan.phase, MenuTask.State.STOPPED, 0, 0);
      clearPlanLocked();
      restorePending = false;
      deletePlan(path);
   }

   private static void clearPlanLocked() {
      activeChunkyTask = null;
      awaitingTaskRegistration = false;
      nextStartAttemptMillis = 0L;
      cancelRequested = false;
      if (plan != null) {
         plan.current = false;
         plan = null;
         setRoadWeaverPreflight(false);
         setRoadWeaverExclusive(false);
      }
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
         String var3 = var0 instanceof ServerLevel var4 ? PlanningReadinessApi.progressSummary(var4) : null;
         if (var3 != null && plan != null) {
            log(
               "RoadWeaver readiness progress: "
                  + var3
                  + "; Chunky selection="
                  + plan.regions.size()
                  + ", completed="
                  + plan.completed
                  + ", waiting="
                  + plan.waiting
                  + ", unavailable="
                  + plan.unavailable
                  + ", active="
                  + (activeChunkyTask != null)
                  + (activeChunkyTask == null ? ", stage=" + plan.preflightTask().preflightStatus() : "")
                  + "."
            );
         }
      }
   }

   private static void showPreflightActionBar(Object server) {
      long now = System.currentTimeMillis();
      if (now - lastPreflightActionBarMillis < 1000L || !(server instanceof MinecraftServer minecraft)) return;
      lastPreflightActionBarMillis = now;
      Component message = Component.nullToEmpty("Chunky " + plan.preflightTask().preflightStatus());
      for (ServerPlayer player : minecraft.getPlayerList().getPlayers()) {
         player.displayClientMessage(message, true);
      }
   }

   private static boolean savePlan(ChunkyRoadAwareCoordinator.Plan var0) {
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
         if (var0.listType != null) var1.setProperty(var0.countKey(), Integer.toString(var0.listChunks));
         if (var0.listDigest != null) var1.setProperty("chunkListSha256", var0.listDigest);
         if (var0.paused) var1.setProperty("listPaused", "true");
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
            return true;
         } catch (Exception var10) {
            log("Could not persist Chunky RoadWeaver queue: " + var10);
         }
      }
      return false;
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

   private static Plan loadPlan(Object server, Object level, Path path) throws IOException {
      Properties stored = new Properties();
      try {
         try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            stored.load(reader);
         }
         if (!"whole-selection".equals(stored.getProperty("dispatchMode"))) {
            log("Discarding legacy region-by-region Chunky queue; submit the selection again for whole-selection mode.");
            deletePlan(path);
            return null;
         }
         var regions = new LinkedHashSet<Region>();
         for (String value : stored.getProperty("regions", "").split(";")) {
            Region region = parseRegion(value);
            if (region != null) regions.add(region);
         }
         if (regions.isEmpty() && ChunkListType.forPhase(stored.getProperty("phase")) == null) return null;
         Plan restored = new Plan(
            stored.getProperty("worldId", "minecraft:overworld"),
            Double.parseDouble(stored.getProperty("centerX", "0")),
            Double.parseDouble(stored.getProperty("centerZ", "0")),
            Integer.parseInt(stored.getProperty("radiusChunks", "1")),
            stored.getProperty("phase", "manual"),
            Integer.parseInt(stored.getProperty("workingCount", "0")),
            stored.getProperty("shape", "circle"),
            stored.getProperty("pattern", "region"),
            server, path, level, new ArrayDeque<>(regions)
         );
         restored.completed = Integer.parseInt(stored.getProperty("completed", "0"));
         if (restored.listType != null) {
            restored.listChunks = Integer.parseInt(stored.getProperty(restored.countKey(), "0"));
            restored.listDigest = stored.getProperty("chunkListSha256");
            restored.paused = Boolean.parseBoolean(stored.getProperty("listPaused"));
         }
         restored.wholeTaskDispatched = Boolean.parseBoolean(stored.getProperty("wholeTaskDispatched", "false"));
         return restored;
      } catch (NoSuchFileException absent) {
         return null;
      } catch (IllegalArgumentException malformed) {
         if (ChunkListType.forPhase(stored.getProperty("phase")) != null) {
            throw new IOException("选区记录格式错误，已保留原队列。", malformed);
         }
         log("Could not restore Chunky RoadWeaver queue; discarding stale state: " + malformed);
         deletePlan(path);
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

   /** 新建与恢复共用相同几何和有序坐标摘要。按 64 位原版区块键计算，换行格式不影响恢复。 */
   private record ChunkList(long[] chunks, double x, double z, int radius, List<Region> regions, String digest) {
      static ChunkList of(long[] chunks) {
         if (chunks.length == 0) throw new InvalidChunkList("坐标表为空。");
         MessageDigest digest;
         try {
            digest = MessageDigest.getInstance("SHA-256");
         } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
         }
         var bytes = ByteBuffer.allocate(Long.BYTES);
         var unique = new LongOpenHashSet(chunks.length);
         var regions = new LinkedHashSet<Region>();
         int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
         int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
         for (long key : chunks) {
            if (!unique.add(key)) throw new InvalidChunkList("坐标表存在重复区块。");
            digest.update(bytes.putLong(0, key).array());
            int x = (int) key;
            int z = (int) (key >> 32);
            minX = Math.min(x, minX);
            maxX = Math.max(x, maxX);
            minZ = Math.min(z, minZ);
            maxZ = Math.max(z, maxZ);
            regions.add(new Region(Math.floorDiv(x, REGION_CHUNKS), Math.floorDiv(z, REGION_CHUNKS)));
         }
         int radius = Math.max(maxX - minX, maxZ - minZ) / 2 + 2;
         return new ChunkList(chunks, (minX + maxX + 1) * 8.0, (minZ + maxZ + 1) * 8.0, radius,
            List.copyOf(regions), HexFormat.of().formatHex(digest.digest()));
      }
   }

   // CorridorPlanning 的存活检查同时接收当前阶段的百分比，旧后端只调用 getAsBoolean。
   private static final class Plan implements java.util.function.BooleanSupplier, java.util.function.IntConsumer {
      private final long id = ++nextPlanId;
      private final String worldId;
      private final double centerX;
      private final double centerZ;
      private final int radiusChunks;
      private final String phase;
      private final ChunkListType listType;
      private final int workingCount;
      private final String shape;
      private final String pattern;
      private final Object server;
      private final Path statePath;
      private final Object level;
      private final Deque<ChunkyRoadAwareCoordinator.Region> regions;
      private final Deque<Region> pending;
      private boolean firstCheck = true;
      private int completed;
      private int listChunks;
      private int waiting;
      private int unavailable;
      private boolean wholeTaskDispatched;
      private volatile boolean current = true;
      private final java.util.concurrent.atomic.AtomicInteger stagePercent = new java.util.concurrent.atomic.AtomicInteger(-1);
      private long stageStarted = System.nanoTime();
      private CompletableFuture<ChunkList> list;
      private String listDigest;
      private String listProblem;
      private boolean paused;
      private boolean verified;
      private CorridorPlanning corridor;
      private CompletableFuture<Void> rivers;
      private CompletableFuture<Void> villages;
      private boolean confirmedUnavailable;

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
         this.listType = ChunkListType.forPhase(var7);
         this.workingCount = var8;
         this.shape = var9;
         this.pattern = var10;
         this.server = var11;
         this.statePath = var12;
         this.level = var13;
         this.regions = var14;
         this.pending = new ArrayDeque<>(regions);
      }

      @Override public boolean getAsBoolean() {
         return current;
      }

      @Override public void accept(int percent) {
         if (current) stagePercent.accumulateAndGet(percent, Math::max);
      }

      private MenuTask preflightTask() {
         int seconds = (int) ((System.nanoTime() - stageStarted) / 1_000_000_000L);
         if (list != null && !verified) return new MenuTask(id, phase, MenuTask.State.READING, 0, 0, seconds);
         var stage = villages != null ? villages : rivers;
         if (stage != null && stage.state() != java.util.concurrent.Future.State.SUCCESS) {
            var state = villages != null ? MenuTask.State.VILLAGES : MenuTask.State.RIVERS;
            int percent = stagePercent.get();
            return new MenuTask(id, phase, state, Math.max(0, percent), percent < 0 ? 0 : 100, seconds);
         }
         int total = regions.size();
         return new MenuTask(id, phase, MenuTask.State.CHECKING, total - pending.size(), total);
      }

      private boolean verifyList() {
         if (verified) return true;
         if (list == null) {
            if (listChunks <= 0 || !listType.fileName(statePath).equals(pattern)
                  || !isOverworld(worldId) || !"square".equals(shape)) {
               throw new InvalidChunkList("选区与当前存档或类型不符。");
            }
            list = ChunkListTask.restoreChunks(pattern, listChunks).thenApply(ChunkList::of);
         }
         if (!list.isDone()) return false;
         ChunkList data;
         try {
            data = list.join();
         } catch (CompletionException failure) {
            throw new InvalidChunkList("无法读取完整的坐标表 " + failure.getCause(), failure);
         }
         if (data.x != centerX || data.z != centerZ || data.radius != radiusChunks
               || !data.regions.equals(List.copyOf(regions)) || (listDigest != null && !listDigest.equals(data.digest))) {
            throw new InvalidChunkList("坐标顺序、边界或区域与保存的选区不符。");
         }
         if (listDigest == null) {
            listDigest = data.digest;
            if (!savePlan(this)) throw new InvalidChunkList("无法为旧选区保存坐标摘要。");
         }
         verified = true;
         return true;
      }

      /** 按实际清单先补河网，再查道路区域，最后给两侧孤村补接。服务器刻只收取已结束的任务。 */
      private boolean advancePreflight(ServerLevel level) {
         if (listType != null) {
            if (!verifyList()) return false;
            var backend = RoadWeaverApi.backend();
            if (corridor != null && backend != corridor) {
               throw new IllegalStateException("走廊规划后端已更换，请重新提交选区。");
            }
            if (backend instanceof CorridorPlanning provider) corridor = provider;
         }
         if (corridor != null) {
            if (rivers == null) {
               stageStarted = System.nanoTime();
               rivers = corridor.prewarmCorridor(level, list.join().chunks, this);
            }
            if (!rivers.isDone()) return false;
            rivers.join();
         }
         if (villages == null) {
            checkReadiness(level);
            if (waiting > 0) {
               confirmedUnavailable = false;
               return false;
            }
            // 接口一次瞬时异常应跨刻复查。确实不可用时遵循 UNKNOWN 的非阻塞约定。
            if (unavailable > 0 && !confirmedUnavailable && roadWeaverAvailable(level)) {
               confirmedUnavailable = true;
               return false;
            }
            if (corridor == null) return true;
            stagePercent.set(-1);
            stageStarted = System.nanoTime();
            villages = corridor.connectCorridorVillages(level, list.join().chunks, listType == ChunkListType.WALL, this);
         }
         if (!villages.isDone()) return false;
         villages.join();
         return true;
      }

      // READY 已持久化，本次选区只复查尚未就绪的区域。完整清单仍用于停服恢复和派发登记。
      private void checkReadiness(ServerLevel level) {
         unavailable = 0;
         pending.removeIf(region -> {
            if (firstCheck) {
               ReadinessState requested = PlanningReadinessApi.requestRegion(level, region.x, region.z);
               if (requested != ReadinessState.UNKNOWN) return requested.canStart();
            }
            ReadinessState state = PlanningReadinessApi.regionState(level, region.x, region.z);
            // NOT_STARTED 也可能是队列满时尚未认领的请求。查询异常时同样需要向提供方确认。
            if (state == ReadinessState.NOT_STARTED || state == ReadinessState.UNKNOWN) {
               state = PlanningReadinessApi.requestRegion(level, region.x, region.z);
            }
            if (state == ReadinessState.UNKNOWN) unavailable++;
            return state.canStart();
         });
         firstCheck = false;
         waiting = pending.size() - unavailable;
      }

      static ChunkyRoadAwareCoordinator.Plan create(Object var0, Object var1, String var2, double var3, double var5, int var7, String var8, int var9) {
         // Chunky 1.4.23 的 Selection 先将中心截成整数，再右移四位。
         int var10 = (int) var3 >> 4;
         int var11 = (int) var5 >> 4;
         int var12 = var10 - Math.max(1, var7);
         int var13 = var10 + Math.max(1, var7);
         int var14 = var11 - Math.max(1, var7);
         int var15 = var11 + Math.max(1, var7);
         Properties var16 = loadSettings();
         String var17 = "manual".equals(var8) ? "circle" : var16.getProperty("shape", "circle").trim().toLowerCase(Locale.ROOT);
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

      private String countKey() {
         return listType == ChunkListType.WALL ? "wallChunks" : "lineChunks";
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
            // 原生圆形按直径 2r+1 的一半判定区块中心。保留最外围半格。
            long diameter = 2 * var16 + 1;
            return 4 * (var12 * var12 + var14 * var14) <= diameter * diameter;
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

   }

   private static final class Reflection {
      private final Method execute;
      private final Field taskStopped;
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
         Class var4 = Class.forName("net.minecraft.server.MinecraftServer");
         this.serverOverworld = firstMethod(var4, new String[]{"overworld", "getOverworld", "method_30002"}, 0);
         Class var5 = Class.forName("org.popcraft.chunky.ChunkyProvider");
         this.chunkyProviderGet = method(var5, "get", 0);
         Class var6 = Class.forName("org.popcraft.chunky.Chunky");
         this.generationTasks = method(var6, "getGenerationTasks", 0);
         this.startupStatePath = method(var1, "startupStatePath", 1);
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

      private Map<?, ?> tasks() {
         try {
            Object var1 = this.chunkyProviderGet.invoke(null);
            return this.generationTasks.invoke(var1) instanceof Map<?, ?> tasks ? tasks : Map.of();
         } catch (Throwable var4) {
            return Map.of();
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
