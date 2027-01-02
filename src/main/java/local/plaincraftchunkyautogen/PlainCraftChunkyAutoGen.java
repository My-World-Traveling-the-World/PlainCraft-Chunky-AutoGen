package local.plaincraftchunkyautogen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.ServerStarted;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

public final class PlainCraftChunkyAutoGen implements ModInitializer {
   private static final String MOD_NAME = "PlainCraft Chunky AutoGen";
   private static final String STARTUP_STATE_FILE = "plaincraft-chunky-autogen-startup.properties";
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private static final long TICKS_PER_SECOND = 20L;
   private static final long TICKS_PER_MINUTE = 1200L;
   private PlainCraftChunkyAutoGen.Config config;
   private long ticksSinceStart;
   private long nextRunTick;
   private PlainCraftChunkyAutoGen.TaskSignature lastTask;
   private boolean startupTaskPending = true;
   private long lastTeleportTaskTick = -1000000000L;
   private final Map<UUID, PlainCraftChunkyAutoGen.PlayerPosition> playerPositions = new HashMap<>();
   private static PlainCraftChunkyAutoGen activeInstance;
   private static volatile PlainCraftChunkyAutoGen.Status currentStatus = PlainCraftChunkyAutoGen.Status.idle("尚未建立 Chunky 任务");

   @Override
   public void onInitialize() {
      activeInstance = this;
      ChunkyMenuProtocol.register();
      // 以 RoadWeaver 标准 API 暴露本 mod 的负载状态（替代双向硬编码反射）。
      RoadWeaverLoadSignals.register();
      // 传送准入暂停是另一类语义（TELEPORT），单独注册一个 provider。
      ChunkyTeleportLoadSignals.register();
      // 入向：让 autotune（改完配置立刻生效）和 chunky-time-freeze（预生成期间冻结时间）
      // 通过标准契约查询，不再 Class.forName 反射进本 mod。
      ChunkyRuntimeProvider.register();
      this.config = PlainCraftChunkyAutoGen.Config.load();
      this.nextRunTick = secondsToTicks((long)this.config.startupDelaySeconds);
      ServerLifecycleEvents.SERVER_STARTING.register(server -> AdaptiveChunkController.worldStarting(true));
      net.fabricmc.loader.api.FabricLoader.getInstance().getObjectShare()
            .put("plaincraft-chunky-autogen:heap_bytes_v1", (LongSupplier) TaskMemoryCleanup::estimatedCacheBytes);
      ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
         AdaptiveChunkController.worldStarting(false);
         TaskMemoryCleanup.releaseWorld();
      });
      ServerLifecycleEvents.SERVER_STARTED.register((ServerStarted)var1 -> {
         AdaptiveChunkController.worldStarting(false);
         ChunkyRoadAwareCoordinator.onServerStarted(var1);
         this.ticksSinceStart = 0L;
         this.nextRunTick = secondsToTicks((long)this.config.startupDelaySeconds);
         this.lastTask = null;
         this.startupTaskPending = true;
         this.lastTeleportTaskTick = -1000000000L;
         this.playerPositions.clear();
      });
      ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
         ChunkyRoadAwareCoordinator.onServerStopping(server);
         StartupCompletionCoordinator.onServerStopping(server);
      });
      // 在 Chunky 注册完毕后给现有根节点添加子命令，沿用它自己的权限判断。
      var afterChunky = ResourceLocation.fromNamespaceAndPath("plaincraft-chunky-autogen", "after_chunky");
      CommandRegistrationCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, afterChunky);
      CommandRegistrationCallback.EVENT.register(afterChunky, (dispatcher, context, selection) -> {
         registerManualCommands(dispatcher);
         if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("plaincraft_great_wall")) {
            WallChunkyTask.register(dispatcher);
         }
      });
      ServerTickEvents.END_SERVER_TICK.register(this::onEndServerTick);
      System.out
         .println(
            "[PlainCraft Chunky AutoGen] Loaded. enabled="
               + this.config.enabled
               + ", profile="
               + this.config.profile
               + ", radiusChunks="
               + this.config.radiusChunks
               + ", startupAggressive="
               + this.config.startupAggressive
               + ", startupRadiusChunks="
               + this.config.startupRadiusChunks
               + ", startupWorkingCount="
               + this.config.startupWorkingCount
               + ", steadyWorkingCount="
               + this.config.steadyWorkingCount
               + ", intervalMinutes="
               + this.config.intervalMinutes
               + ", teleportAutoTaskEnabled="
               + this.config.teleportAutoTaskEnabled
               + ", teleportRadiusChunks="
               + this.config.teleportRadiusChunks
               + ", pattern="
               + this.config.pattern
               + ", shape="
               + this.config.shape
               + ", forceLoadExistingChunks="
               + this.config.forceLoadExistingChunks
               + ", emptyPlayerRetrySeconds="
               + this.config.emptyPlayerRetrySeconds
         );
   }

   /** 根命令统一检查权限，所有手动预生成操作都要经过该节点。 */
   void registerManualCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
      var start = Commands.literal("start")
         .then(Commands.argument("radiusChunks", IntegerArgumentType.integer(1, 8192))
            .then(Commands.argument("workingCount", IntegerArgumentType.integer(0, 2048))
               .executes(context -> scheduleManualTask(
                  context.getSource(),
                  IntegerArgumentType.getInteger(context, "radiusChunks"),
                  IntegerArgumentType.getInteger(context, "workingCount")
               ))));

      dispatcher.register(Commands.literal("plaincraftchunky")
         .requires(source -> source.hasPermission(2))
         .then(start)
         .then(Commands.literal("cancel").executes(context -> cancelManualTask(context.getSource())))
         .then(Commands.literal("enable").executes(context -> setEnabled(context.getSource(), true)))
         .then(Commands.literal("disable").executes(context -> setEnabled(context.getSource(), false)))
         .then(Commands.literal("status").executes(context -> sendStatus(context.getSource()))));
      LandmarkLineCommand.register(dispatcher);
   }

   static void registerChunkySubcommand(CommandDispatcher<CommandSourceStack> dispatcher,
                                         LiteralCommandNode<CommandSourceStack> command) {
      dispatcher.getRoot().getChild("plaincraftchunky").addChild(command);
      var chunky = dispatcher.getRoot().getChild("chunky");
      if (chunky != null && chunky.getChild(command.getName()) == null) chunky.addChild(command);
   }

   public static void reloadConfigFromDisk() {
      PlainCraftChunkyAutoGen var0 = activeInstance;
      if (var0 != null) {
         var0.config = PlainCraftChunkyAutoGen.Config.load();
         var0.nextRunTick = var0.ticksSinceStart + secondsToTicks((long)var0.config.startupDelaySeconds);
         var0.startupTaskPending = true;
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Reloaded config from Mod Menu. profile="
                  + var0.config.profile
                  + ", startupWorkingCount="
                  + var0.config.startupWorkingCount
                  + ", steadyWorkingCount="
                  + var0.config.steadyWorkingCount
            );
      }
   }

   public static PlainCraftChunkyAutoGen.Status currentStatus() {
      return currentStatus;
   }

   private void onEndServerTick(MinecraftServer var1) {
      if (this.config != null && this.config.enabled) {
         this.ticksSinceStart++;
         if (!this.trackTeleportTriggers(var1)) {
            if (this.ticksSinceStart >= this.nextRunTick) {
               List var2 = var1.getPlayerList().getPlayers();
               if (var2.isEmpty()) {
                  this.nextRunTick = this.ticksSinceStart + secondsToTicks((long)this.config.emptyPlayerRetrySeconds);
               } else {
                  ServerPlayer var3 = selectPlayer(var2);
                  ServerLevel var4 = var3.serverLevel();
                  String var5 = var4.dimension().location().toString();
                  double var6 = var3.getX();
                  double var8 = var3.getZ();
                  PlainCraftChunkyAutoGen.TaskSignature var10 = new PlainCraftChunkyAutoGen.TaskSignature(var5, var6, var8);
                  if (this.lastTask != null && !var10.movedAtLeast(this.lastTask, (double)this.config.movementThresholdChunks * 16.0)) {
                     System.out
                        .println(
                           "[PlainCraft Chunky AutoGen] Skipped Chunky rebuild; player moved less than "
                              + this.config.movementThresholdChunks
                              + " chunks since last auto task."
                        );
                     this.nextRunTick = this.ticksSinceStart + minutesToTicks((long)this.config.intervalMinutes);
                  } else {
                     try {
                        boolean var11 = this.config.startupAggressive && this.startupTaskPending;
                        if (var11 && isStartupCompletedForSave(var1)) {
                           var11 = false;
                           this.startupTaskPending = false;
                           System.out.println("[PlainCraft Chunky AutoGen] Startup Chunky task already completed for this save; using steady settings.");
                        }

                        this.scheduleChunkyTask(var1, var4, var5, var6, var8, var11);
                        if (var11) {
                           this.markStartupCompletedForSave(var1, var5);
                        }

                        this.lastTask = var10;
                        this.startupTaskPending = false;
                     } catch (Throwable var12) {
                        System.err.println("[PlainCraft Chunky AutoGen] Failed to schedule Chunky task; retrying later.");
                        var12.printStackTrace();
                        this.nextRunTick = this.ticksSinceStart + secondsToTicks(60L);
                        return;
                     }

                     this.nextRunTick = this.ticksSinceStart + minutesToTicks((long)this.config.intervalMinutes);
                  }
               }
            }
         }
      }
   }

   private int scheduleManualTask(CommandSourceStack var1, int var2, int var3) {
      PlainCraftChunkyAutoGen var4 = activeInstance;
      if (var4 == null) {
         var1.sendSuccess(() -> Component.literal("PlainCraft Chunky AutoGen 尚未初始化。"), false);
         return 0;
      } else {
         ServerPlayer var5;
         try {
            var5 = var1.getPlayerOrException();
         } catch (Exception var10) {
            var1.sendSuccess(() -> Component.literal("这个命令需要由玩家执行。"), false);
            return 0;
         }

         ServerLevel var6 = var5.serverLevel();
         if (ChunkyRoadAwareCoordinator.menuTask(var1.getServer()).active()) {
            var1.sendFailure(Component.literal("已有 Chunky 任务，请等待完成或先取消。"));
            return 0;
         }
         String var7 = var6.dimension().location().toString();
         int var8 = Math.max(1, Math.min(8192, var2));
         int var9 = Math.max(0, Math.min(2048, var3));
         var4.scheduleChunkyTask(var1.getServer(), var6, var7, var5.getX(), var5.getZ(), "manual", var8, var9);
         var4.lastTask = new PlainCraftChunkyAutoGen.TaskSignature(var7, var5.getX(), var5.getZ());
         var4.startupTaskPending = false;
         var4.nextRunTick = var4.ticksSinceStart + minutesToTicks((long)var4.config.intervalMinutes);
         var1.sendSuccess(() -> Component.literal("已按当前位置启动 Chunky：半径 " + var8 + " 区块，工作数 " + (var9 > 0 ? var9 : "Chunky默认")), false);
         return 1;
      }
   }

   private int cancelManualTask(CommandSourceStack var1) {
      if (!ChunkyRoadAwareCoordinator.requestCancellation(var1.getServer())) {
         execute(var1.getServer(), var1.getLevel(), "chunky cancel");
         execute(var1.getServer(), var1.getLevel(), "chunky confirm");
      }
      currentStatus = PlainCraftChunkyAutoGen.Status.idle("已请求取消 Chunky 任务");
      var1.sendSuccess(() -> Component.literal("已请求取消当前 Chunky 任务。"), false);
      return 1;
   }

   private int setEnabled(CommandSourceStack var1, boolean var2) {
      PlainCraftChunkyAutoGen var3 = activeInstance;
      if (var3 == null) {
         return 0;
      } else {
         var3.config = var3.config.withEnabled(var2);
         currentStatus = new PlainCraftChunkyAutoGen.Status(var2, "自动预生成已" + (var2 ? "开启" : "关闭"), "", 0, 0, false);
         var1.sendSuccess(() -> Component.literal("PlainCraft 自动 Chunky 已" + (var2 ? "开启" : "关闭") + "。"), false);
         return 1;
      }
   }

   private int sendStatus(CommandSourceStack var1) {
      PlainCraftChunkyAutoGen.Status var2 = currentStatus;
      var1.sendSuccess(() -> Component.literal(var2.summary()), false);
      return 1;
   }

   private static ServerPlayer selectPlayer(List<ServerPlayer> var0) {
      return (ServerPlayer)var0.get(0);
   }

   private boolean trackTeleportTriggers(MinecraftServer var1) {
      if (!this.config.teleportAutoTaskEnabled) {
         return false;
      } else {
         List var2 = var1.getPlayerList().getPlayers();
         if (var2.isEmpty()) {
            this.playerPositions.clear();
            return false;
         } else {
            HashSet var3 = new HashSet();
            boolean var4 = false;

            for (ServerPlayer var6 : (Iterable<ServerPlayer>)(Object)var2) {
               UUID var7 = var6.getUUID();
               var3.add(var7);
               ServerLevel var8 = var6.serverLevel();
               PlainCraftChunkyAutoGen.PlayerPosition var9 = new PlainCraftChunkyAutoGen.PlayerPosition(
                  var8.dimension().location().toString(), var6.getX(), var6.getZ()
               );
               PlainCraftChunkyAutoGen.PlayerPosition var10 = this.playerPositions.put(var7, var9);
               if (var10 != null
                  && !var4
                  && this.shouldTriggerTeleportTask(var10, var9)
                  && (
                     this.config.teleportCooldownMinutes <= 0
                        || this.ticksSinceStart - this.lastTeleportTaskTick >= minutesToTicks((long)this.config.teleportCooldownMinutes)
                  )) {
                  String var11 = var10.worldId.equals(var9.worldId) ? "long-teleport" : "dimension-change";

                  try {
                     this.scheduleTeleportChunkyTask(var1, var6, var8, var9.worldId, var9.x, var9.z, var11);
                     var4 = true;
                  } catch (Throwable var13) {
                     System.err.println("[PlainCraft Chunky AutoGen] Failed to schedule teleport Chunky task; continuing without crash.");
                     var13.printStackTrace();
                  }
               }
            }

            this.playerPositions.keySet().removeIf(var1x -> !var3.contains(var1x));
            return var4;
         }
      }
   }

   private boolean shouldTriggerTeleportTask(PlainCraftChunkyAutoGen.PlayerPosition var1, PlainCraftChunkyAutoGen.PlayerPosition var2) {
      return !var1.worldId.equals(var2.worldId) ? true : var2.movedAtLeast(var1, (double)this.config.teleportDistanceThresholdChunks * 16.0);
   }

   private void scheduleTeleportChunkyTask(MinecraftServer var1, ServerPlayer var2, ServerLevel var3, String var4, double var5, double var7, String var9) {
      int var10 = this.config.teleportWorkingCount > 0 ? this.config.teleportWorkingCount : this.config.steadyWorkingCount;
      this.scheduleChunkyTask(var1, var3, var4, var5, var7, "teleport-" + var9, this.config.teleportRadiusChunks, var10);
      this.lastTeleportTaskTick = this.ticksSinceStart;
      this.lastTask = new PlainCraftChunkyAutoGen.TaskSignature(var4, var5, var7);
      this.startupTaskPending = false;
      this.nextRunTick = this.ticksSinceStart + minutesToTicks((long)this.config.intervalMinutes);
      System.out.println("[PlainCraft Chunky AutoGen] Teleport Chunky task triggered for player=" + var2.getUUID() + ", reason=" + var9);
   }

   private void scheduleChunkyTask(MinecraftServer var1, ServerLevel var2, String var3, double var4, double var6, boolean var8) {
      String var9 = var8 ? "startup" : "steady";
      int var10 = var8 ? this.config.startupRadiusChunks : this.config.radiusChunks;
      int var11 = var8 ? this.config.startupWorkingCount : this.config.steadyWorkingCount;
      this.scheduleChunkyTask(var1, var2, var3, var4, var6, var9, var10, var11);
   }

   private void scheduleChunkyTask(MinecraftServer var1, ServerLevel var2, String var3, double var4, double var6, String var8, int var9, int var10) {
      String var11 = formatCoordinate(var4);
      String var12 = formatCoordinate(var6);
      int var13 = Math.max(1, var9) * 16;
      String shape = "manual".equals(var8) ? "circle" : this.config.shape;
      System.out
         .println(
            "[PlainCraft Chunky AutoGen] Scheduling Chunky task: world="
               + var3
               + ", phase="
               + var8
               + ", center="
               + var11
               + ","
               + var12
               + ", radiusBlocks="
               + var13
               + ", workingCount="
               + (var10 > 0 ? Integer.toString(var10) : "chunky-default")
               + ", shape="
               + shape
               + ", pattern="
               + this.config.pattern
         );
      currentStatus = new PlainCraftChunkyAutoGen.Status(this.config.enabled, "已建立 " + var8 + " Chunky 任务", var3, Math.max(1, var9), var10, true);
      if (this.config.cancelBeforeStart) {
         execute(var1, var2, "chunky cancel");
         execute(var1, var2, "chunky confirm");
      }

      if (this.config.forceLoadExistingChunks) {
         this.ensureChunkyForceLoadExistingChunks(var1, var2);
      }

      execute(var1, var2, "chunky world " + var3);
      execute(var1, var2, "chunky center " + var11 + " " + var12);
      execute(var1, var2, "chunky radius " + var13);
      execute(var1, var2, "chunky shape " + shape);
      execute(var1, var2, "chunky pattern " + this.config.pattern);
      ChunkyConcurrencyBudget.prepareNextTask(var8, var10, 30000L);
      execute(var1, var2, "chunky start");
   }

   private void ensureChunkyForceLoadExistingChunks(MinecraftServer var1, ServerLevel var2) {
      Path var3 = FabricLoader.getInstance().getConfigDir().resolve("chunky").resolve("config.json");
      boolean var4 = false;

      try {
         Files.createDirectories(var3.getParent());
         JsonObject var5 = new JsonObject();
         if (Files.exists(var3)) {
            try (BufferedReader var6 = Files.newBufferedReader(var3, StandardCharsets.UTF_8)) {
               JsonElement var7 = JsonParser.parseReader(var6);
               if (var7 != null && var7.isJsonObject()) {
                  var5 = var7.getAsJsonObject();
               }
            }
         }

         if (!jsonBoolean(var5, "forceLoadExistingChunks", false)) {
            if (!var5.has("version")) {
               var5.addProperty("version", 2);
            }

            if (!var5.has("language")) {
               var5.addProperty("language", "en");
            }

            if (!var5.has("continueOnRestart")) {
               var5.addProperty("continueOnRestart", false);
            }

            if (!var5.has("silent")) {
               var5.addProperty("silent", false);
            }

            if (!var5.has("updateInterval")) {
               var5.addProperty("updateInterval", 1);
            }

            var5.addProperty("forceLoadExistingChunks", true);

            try (BufferedWriter var14 = Files.newBufferedWriter(var3, StandardCharsets.UTF_8)) {
               GSON.toJson((JsonElement)var5, var14);
            }

            var4 = true;
         }

         execute(var1, var2, "chunky reload");
         System.out.println("[PlainCraft Chunky AutoGen] Chunky forceLoadExistingChunks is enabled" + (var4 ? " and config was updated." : "."));
      } catch (Throwable var13) {
         System.err.println("[PlainCraft Chunky AutoGen] Failed to enable Chunky forceLoadExistingChunks; continuing with Chunky defaults.");
         var13.printStackTrace();
      }
   }

   private static boolean jsonBoolean(JsonObject var0, String var1, boolean var2) {
      JsonElement var3 = var0.get(var1);
      if (var3 != null && var3.isJsonPrimitive()) {
         try {
            return var3.getAsBoolean();
         } catch (Throwable var5) {
            return var2;
         }
      } else {
         return var2;
      }
   }

   private static boolean isStartupCompletedForSave(MinecraftServer var0) {
      Path var1 = startupStatePath(var0);
      if (var1 != null && Files.exists(var1)) {
         Properties var2 = new Properties();

         try {
            boolean var4;
            try (BufferedReader var3 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
               var2.load(var3);
               var4 = Boolean.parseBoolean(var2.getProperty("startupDone", "false"));
            }

            return var4;
         } catch (IOException var8) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read startup state; allowing startup task.");
            var8.printStackTrace();
            return false;
         }
      } else {
         return false;
      }
   }

   private void markStartupCompletedForSave(MinecraftServer var1, String var2) {
      Path var3 = startupStatePath(var1);
      if (var3 != null) {
         Properties var4 = new Properties();
         var4.setProperty("startupDone", "true");
         var4.setProperty("completedAt", Instant.now().toString());
         var4.setProperty("worldId", var2);
         var4.setProperty("profile", this.config.profile);
         var4.setProperty("startupWorkingCount", Integer.toString(this.config.startupWorkingCount));
         var4.setProperty("steadyWorkingCount", Integer.toString(this.config.steadyWorkingCount));
         var4.setProperty("radiusChunks", Integer.toString(this.config.radiusChunks));
         var4.setProperty("startupRadiusChunks", Integer.toString(this.config.startupRadiusChunks));

         try {
            Files.createDirectories(var3.getParent());

            try (BufferedWriter var5 = Files.newBufferedWriter(var3, StandardCharsets.UTF_8)) {
               var5.write("# PlainCraft Chunky AutoGen startup marker\n");
               var5.write("# Delete this file if you want this save to run the startup Chunky task again.\n");
               var4.store(var5, null);
            }

            System.out.println("[PlainCraft Chunky AutoGen] Marked startup Chunky task completed for this save: " + var3);
         } catch (IOException var10) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to write startup state; startup task may run again next launch.");
            var10.printStackTrace();
         }
      }
   }

   private static Path startupStatePath(MinecraftServer var0) {
      try {
         return var0.getWorldPath(LevelResource.ROOT).resolve("plaincraft-chunky-autogen-startup.properties");
      } catch (RuntimeException var2) {
         System.err.println("[PlainCraft Chunky AutoGen] Failed to resolve save path for startup state.");
         var2.printStackTrace();
         return null;
      }
   }

   private static void execute(MinecraftServer var0, ServerLevel var1, String var2) {
      CommandSourceStack var3 = var0.createCommandSourceStack().withLevel(var1).withPermission(4);
      Commands var4 = var0.getCommands();
      var4.performPrefixedCommand(var3, "/" + var2);
   }

   private static String formatCoordinate(double var0) {
      return String.format(Locale.ROOT, "%.2f", var0);
   }

   private static long secondsToTicks(long var0) {
      return Math.max(1L, var0) * 20L;
   }

   private static long minutesToTicks(long var0) {
      return Math.max(1L, var0) * 1200L;
   }

   private static final class Config {
      private static final String FILE_NAME = "plaincraft-chunky-autogen.properties";
      final boolean enabled;
      final String profile;
      final int radiusChunks;
      final boolean startupAggressive;
      final int startupRadiusChunks;
      final int startupWorkingCount;
      final int steadyWorkingCount;
      final int intervalMinutes;
      final int startupDelaySeconds;
      final int emptyPlayerRetrySeconds;
      final int movementThresholdChunks;
      final boolean teleportAutoTaskEnabled;
      final int teleportRadiusChunks;
      final int teleportWorkingCount;
      final int teleportCooldownMinutes;
      final int teleportDistanceThresholdChunks;
      final String shape;
      final String pattern;
      final boolean cancelBeforeStart;
      final boolean forceLoadExistingChunks;

      private Config(Properties var1) {
         this.enabled = getBoolean(var1, "enabled", true);
         this.profile = sanitizeToken(var1.getProperty("profile", "playable"), "playable");
         this.radiusChunks = getInt(var1, "radiusChunks", 128, 1, 8192);
         this.startupAggressive = getBoolean(var1, "startupAggressive", true);
         this.startupRadiusChunks = getInt(var1, "startupRadiusChunks", this.radiusChunks, 1, 8192);
         this.startupWorkingCount = getInt(var1, "startupWorkingCount", 0, 0, 2048);
         this.steadyWorkingCount = getInt(var1, "steadyWorkingCount", 0, 0, 2048);
         this.intervalMinutes = getInt(var1, "intervalMinutes", 30, 1, 1440);
         this.startupDelaySeconds = getInt(var1, "startupDelaySeconds", 30, 1, 3600);
         this.emptyPlayerRetrySeconds = getInt(var1, "emptyPlayerRetrySeconds", 2, 1, 60);
         this.movementThresholdChunks = getInt(var1, "movementThresholdChunks", 32, 0, 8192);
         this.teleportAutoTaskEnabled = getBoolean(var1, "teleportAutoTaskEnabled", true);
         this.teleportRadiusChunks = getInt(var1, "teleportRadiusChunks", 64, 1, 8192);
         this.teleportWorkingCount = getInt(var1, "teleportWorkingCount", this.steadyWorkingCount, 0, 2048);
         this.teleportCooldownMinutes = getInt(var1, "teleportCooldownMinutes", 0, 0, 1440);
         this.teleportDistanceThresholdChunks = getInt(var1, "teleportDistanceThresholdChunks", 48, 1, 8192);
         this.shape = sanitizeToken(var1.getProperty("shape", "circle"), "circle");
         this.pattern = sanitizeToken(var1.getProperty("pattern", "concentric"), "concentric");
         this.cancelBeforeStart = getBoolean(var1, "cancelBeforeStart", true);
         this.forceLoadExistingChunks = getBoolean(var1, "forceLoadExistingChunks", true);
      }

      private Config(
         boolean var1,
         String var2,
         int var3,
         boolean var4,
         int var5,
         int var6,
         int var7,
         int var8,
         int var9,
         int var10,
         int var11,
         boolean var12,
         int var13,
         int var14,
         int var15,
         int var16,
         String var17,
         String var18,
         boolean var19,
         boolean var20
      ) {
         this.enabled = var1;
         this.profile = var2;
         this.radiusChunks = var3;
         this.startupAggressive = var4;
         this.startupRadiusChunks = var5;
         this.startupWorkingCount = var6;
         this.steadyWorkingCount = var7;
         this.intervalMinutes = var8;
         this.startupDelaySeconds = var9;
         this.emptyPlayerRetrySeconds = var10;
         this.movementThresholdChunks = var11;
         this.teleportAutoTaskEnabled = var12;
         this.teleportRadiusChunks = var13;
         this.teleportWorkingCount = var14;
         this.teleportCooldownMinutes = var15;
         this.teleportDistanceThresholdChunks = var16;
         this.shape = var17;
         this.pattern = var18;
         this.cancelBeforeStart = var19;
         this.forceLoadExistingChunks = var20;
      }

      PlainCraftChunkyAutoGen.Config withEnabled(boolean var1) {
         return new PlainCraftChunkyAutoGen.Config(
            var1,
            this.profile,
            this.radiusChunks,
            this.startupAggressive,
            this.startupRadiusChunks,
            this.startupWorkingCount,
            this.steadyWorkingCount,
            this.intervalMinutes,
            this.startupDelaySeconds,
            this.emptyPlayerRetrySeconds,
            this.movementThresholdChunks,
            this.teleportAutoTaskEnabled,
            this.teleportRadiusChunks,
            this.teleportWorkingCount,
            this.teleportCooldownMinutes,
            this.teleportDistanceThresholdChunks,
            this.shape,
            this.pattern,
            this.cancelBeforeStart,
            this.forceLoadExistingChunks
         );
      }

      static PlainCraftChunkyAutoGen.Config load() {
         Path var0 = FabricLoader.getInstance().getConfigDir().resolve("plaincraft-chunky-autogen.properties");
         Properties var1 = defaults();

         try {
            Files.createDirectories(var0.getParent());
            if (Files.exists(var0)) {
               try (BufferedReader var2 = Files.newBufferedReader(var0, StandardCharsets.UTF_8)) {
                  var1.load(var2);
               }
            } else {
               writeDefaults(var0, var1);
            }
         } catch (IOException var7) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to read config; using built-in defaults.");
            var7.printStackTrace();
         }

         return new PlainCraftChunkyAutoGen.Config(var1);
      }

      private static Properties defaults() {
         Properties var0 = new Properties();
         var0.setProperty("enabled", "true");
         var0.setProperty("profile", "playable");
         var0.setProperty("radiusChunks", "64");
         var0.setProperty("startupAggressive", "true");
         var0.setProperty("startupRadiusChunks", "64");
         var0.setProperty("startupWorkingCount", "96");
         var0.setProperty("steadyWorkingCount", "64");
         var0.setProperty("intervalMinutes", "30");
         var0.setProperty("startupDelaySeconds", "45");
         var0.setProperty("emptyPlayerRetrySeconds", "2");
         var0.setProperty("movementThresholdChunks", "32");
         var0.setProperty("teleportAutoTaskEnabled", "true");
         var0.setProperty("teleportRadiusChunks", "64");
         var0.setProperty("teleportWorkingCount", "64");
         var0.setProperty("teleportCooldownMinutes", "0");
         var0.setProperty("teleportDistanceThresholdChunks", "48");
         var0.setProperty("bossBarDisplayMode", "always");
         var0.setProperty("shape", "circle");
         var0.setProperty("pattern", "concentric");
         var0.setProperty("cancelBeforeStart", "true");
         var0.setProperty("forceLoadExistingChunks", "true");
         return var0;
      }

      private static void writeDefaults(Path var0, Properties var1) throws IOException {
         try (BufferedWriter var2 = Files.newBufferedWriter(var0, StandardCharsets.UTF_8)) {
            var2.write("# PlainCraft Chunky AutoGen\n");
            var2.write("# radiusChunks=64 means Chunky radius 1024 blocks.\n");
            var2.write(
               "# profile is written by PlainCraft AutoTune. playable defaults to startupWorkingCount=96 and steadyWorkingCount=64 on a 12-thread desktop.\n"
            );
            var2.write(
               "# startupWorkingCount/steadyWorkingCount override Chunky's per-task concurrency when the bundled mixin applies; lower values keep the game more playable.\n"
            );
            var2.write("# startupAggressive runs only once per save; delete the save's plaincraft-chunky-autogen-startup.properties to run it again.\n");
            var2.write(
               "# emptyPlayerRetrySeconds controls how quickly startup generation retries while the integrated server is waiting for the first player.\n"
            );
            var2.write("# pattern=concentric makes Chunky generate from the center outward.\n");
            var2.write("# forceLoadExistingChunks=true makes Chunky touch already generated chunks too, preventing Voxy/player-view seam gaps.\n");
            var2.write("# movementThresholdChunks prevents rebuilding the same task when the player barely moved.\n");
            var2.write("# teleportAutoTaskEnabled starts a radius task after dimension changes or same-world long teleports, useful for Immersive Gateways.\n");
            var2.write("# teleportCooldownMinutes=0 disables cooldown; each qualifying teleport can schedule immediately.\n");
            var2.write("# teleportDistanceThresholdChunks is a per-tick jump detector; normal travel should stay below it.\n");
            var2.write("# bossBarDisplayMode controls the Chunky top progress bar: always, inventory, or hidden.\n");
            var1.store(var2, null);
         }
      }

      private static boolean getBoolean(Properties var0, String var1, boolean var2) {
         String var3 = var0.getProperty(var1);
         return var3 == null ? var2 : Boolean.parseBoolean(var3.trim());
      }

      private static int getInt(Properties var0, String var1, int var2, int var3, int var4) {
         String var5 = var0.getProperty(var1);
         if (var5 == null) {
            return var2;
         } else {
            try {
               int var6 = Integer.parseInt(var5.trim());
               return Math.max(var3, Math.min(var4, var6));
            } catch (NumberFormatException var7) {
               return var2;
            }
         }
      }

      private static String sanitizeToken(String var0, String var1) {
         String var2 = var0 == null ? var1 : var0.trim().toLowerCase(Locale.ROOT);
         return var2.matches("[a-z0-9_\\-]+") ? var2 : var1;
      }
   }

   private static record PlayerPosition(String worldId, double x, double z) {
      boolean movedAtLeast(PlainCraftChunkyAutoGen.PlayerPosition var1, double var2) {
         double var4 = this.x - var1.x;
         double var6 = this.z - var1.z;
         return var4 * var4 + var6 * var6 >= var2 * var2;
      }
   }

   public static record Status(boolean autoEnabled, String message, String worldId, int radiusChunks, int workingCount, boolean taskRecentlyStarted) {
      static PlainCraftChunkyAutoGen.Status idle(String var0) {
         return new PlainCraftChunkyAutoGen.Status(false, var0, "", 0, 0, false);
      }

      public String summary() {
         StringBuilder var1 = new StringBuilder(this.message);
         if (!this.worldId.isBlank()) {
            var1.append(" / ").append(this.worldId);
         }

         if (this.radiusChunks > 0) {
            var1.append(" / 半径 ").append(this.radiusChunks).append(" 区块");
         }

         if (this.workingCount > 0) {
            var1.append(" / 工作数 ").append(this.workingCount);
         }

         var1.append(" / 自动预生成 ").append(this.autoEnabled ? "开" : "关");
         return var1.toString();
      }
   }

   private static record TaskSignature(String worldId, double x, double z) {
      boolean movedAtLeast(PlainCraftChunkyAutoGen.TaskSignature var1, double var2) {
         if (!this.worldId.equals(var1.worldId)) {
            return true;
         } else {
            double var4 = this.x - var1.x;
            double var6 = this.z - var1.z;
            return var4 * var4 + var6 * var6 >= var2 * var2;
         }
      }
   }
}
