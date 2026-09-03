/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.Gson
 *  com.google.gson.GsonBuilder
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 *  com.mojang.brigadier.arguments.ArgumentType
 *  com.mojang.brigadier.arguments.IntegerArgumentType
 *  com.mojang.brigadier.builder.LiteralArgumentBuilder
 *  com.mojang.brigadier.context.CommandContext
 *  net.fabricmc.api.ModInitializer
 *  net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
 *  net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
 *  net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
 *  net.fabricmc.loader.api.FabricLoader
 *  net.minecraft.commands.CommandSourceStack
 *  net.minecraft.commands.Commands
 *  net.minecraft.network.chat.Component
 *  net.minecraft.server.MinecraftServer
 *  net.minecraft.server.level.ServerLevel
 *  net.minecraft.server.level.ServerPlayer
 *  net.minecraft.world.level.storage.LevelResource
 */
package local.plaincraftchunkyautogen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import local.plaincraftchunkyautogen.ChunkyConcurrencyBudget;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

public final class PlainCraftChunkyAutoGen
implements ModInitializer {
    private static final String MOD_NAME = "PlainCraft Chunky AutoGen";
    private static final String STARTUP_STATE_FILE = "plaincraft-chunky-autogen-startup.properties";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final long TICKS_PER_SECOND = 20L;
    private static final long TICKS_PER_MINUTE = 1200L;
    private Config config;
    private long ticksSinceStart;
    private long nextRunTick;
    private TaskSignature lastTask;
    private boolean startupTaskPending = true;
    private long lastTeleportTaskTick = -1000000000L;
    private final Map<UUID, PlayerPosition> playerPositions = new HashMap<UUID, PlayerPosition>();
    private static PlainCraftChunkyAutoGen activeInstance;
    private static volatile Status currentStatus;

    public void onInitialize() {
        activeInstance = this;
        this.config = Config.load();
        this.nextRunTick = PlainCraftChunkyAutoGen.secondsToTicks(this.config.startupDelaySeconds);
        ServerLifecycleEvents.SERVER_STARTED.register(minecraftServer -> {
            this.ticksSinceStart = 0L;
            this.nextRunTick = PlainCraftChunkyAutoGen.secondsToTicks(this.config.startupDelaySeconds);
            this.lastTask = null;
            this.startupTaskPending = true;
            this.lastTeleportTaskTick = -1000000000L;
            this.playerPositions.clear();
        });
        CommandRegistrationCallback.EVENT.register((commandDispatcher, commandBuildContext, commandSelection) -> commandDispatcher.register((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.method_9247((String)"plaincraftchunky").then(Commands.method_9247((String)"start").then(Commands.method_9244((String)"radiusChunks", (ArgumentType)IntegerArgumentType.integer((int)1, (int)8192)).then(Commands.method_9244((String)"workingCount", (ArgumentType)IntegerArgumentType.integer((int)0, (int)2048)).executes(commandContext -> this.scheduleManualTask((CommandSourceStack)commandContext.getSource(), IntegerArgumentType.getInteger((CommandContext)commandContext, (String)"radiusChunks"), IntegerArgumentType.getInteger((CommandContext)commandContext, (String)"workingCount"))))))).then(Commands.method_9247((String)"cancel").executes(commandContext -> this.cancelManualTask((CommandSourceStack)commandContext.getSource())))).then(Commands.method_9247((String)"enable").executes(commandContext -> this.setEnabled((CommandSourceStack)commandContext.getSource(), true)))).then(Commands.method_9247((String)"disable").executes(commandContext -> this.setEnabled((CommandSourceStack)commandContext.getSource(), false)))).then(Commands.method_9247((String)"status").executes(commandContext -> this.sendStatus((CommandSourceStack)commandContext.getSource())))));
        ServerTickEvents.END_SERVER_TICK.register(this::onEndServerTick);
        System.out.println("[PlainCraft Chunky AutoGen] Loaded. enabled=" + this.config.enabled + ", profile=" + this.config.profile + ", radiusChunks=" + this.config.radiusChunks + ", startupAggressive=" + this.config.startupAggressive + ", startupRadiusChunks=" + this.config.startupRadiusChunks + ", startupWorkingCount=" + this.config.startupWorkingCount + ", steadyWorkingCount=" + this.config.steadyWorkingCount + ", intervalMinutes=" + this.config.intervalMinutes + ", teleportAutoTaskEnabled=" + this.config.teleportAutoTaskEnabled + ", teleportRadiusChunks=" + this.config.teleportRadiusChunks + ", pattern=" + this.config.pattern + ", shape=" + this.config.shape + ", forceLoadExistingChunks=" + this.config.forceLoadExistingChunks + ", emptyPlayerRetrySeconds=" + this.config.emptyPlayerRetrySeconds);
    }

    public static void reloadConfigFromDisk() {
        PlainCraftChunkyAutoGen plainCraftChunkyAutoGen = activeInstance;
        if (plainCraftChunkyAutoGen == null) {
            return;
        }
        plainCraftChunkyAutoGen.config = Config.load();
        plainCraftChunkyAutoGen.nextRunTick = plainCraftChunkyAutoGen.ticksSinceStart + PlainCraftChunkyAutoGen.secondsToTicks(plainCraftChunkyAutoGen.config.startupDelaySeconds);
        plainCraftChunkyAutoGen.startupTaskPending = true;
        System.out.println("[PlainCraft Chunky AutoGen] Reloaded config from Mod Menu. profile=" + plainCraftChunkyAutoGen.config.profile + ", startupWorkingCount=" + plainCraftChunkyAutoGen.config.startupWorkingCount + ", steadyWorkingCount=" + plainCraftChunkyAutoGen.config.steadyWorkingCount);
    }

    public static Status currentStatus() {
        return currentStatus;
    }

    private void onEndServerTick(MinecraftServer minecraftServer) {
        if (this.config == null || !this.config.enabled) {
            return;
        }
        ++this.ticksSinceStart;
        if (this.trackTeleportTriggers(minecraftServer)) {
            return;
        }
        if (this.ticksSinceStart < this.nextRunTick) {
            return;
        }
        List list = minecraftServer.method_3760().method_14571();
        if (list.isEmpty()) {
            this.nextRunTick = this.ticksSinceStart + PlainCraftChunkyAutoGen.secondsToTicks(this.config.emptyPlayerRetrySeconds);
            return;
        }
        ServerPlayer serverPlayer = PlainCraftChunkyAutoGen.selectPlayer(list);
        ServerLevel serverLevel = serverPlayer.method_51469();
        String string = serverLevel.method_27983().method_29177().toString();
        double d = serverPlayer.method_23317();
        double d2 = serverPlayer.method_23321();
        TaskSignature taskSignature = new TaskSignature(string, d, d2);
        if (this.lastTask != null && !taskSignature.movedAtLeast(this.lastTask, (double)this.config.movementThresholdChunks * 16.0)) {
            System.out.println("[PlainCraft Chunky AutoGen] Skipped Chunky rebuild; player moved less than " + this.config.movementThresholdChunks + " chunks since last auto task.");
            this.nextRunTick = this.ticksSinceStart + PlainCraftChunkyAutoGen.minutesToTicks(this.config.intervalMinutes);
            return;
        }
        try {
            boolean bl;
            boolean bl2 = bl = this.config.startupAggressive && this.startupTaskPending;
            if (bl && PlainCraftChunkyAutoGen.isStartupCompletedForSave(minecraftServer)) {
                bl = false;
                this.startupTaskPending = false;
                System.out.println("[PlainCraft Chunky AutoGen] Startup Chunky task already completed for this save; using steady settings.");
            }
            this.scheduleChunkyTask(minecraftServer, serverLevel, string, d, d2, bl);
            if (bl) {
                this.markStartupCompletedForSave(minecraftServer, string);
            }
            this.lastTask = taskSignature;
            this.startupTaskPending = false;
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to schedule Chunky task; retrying later.");
            throwable.printStackTrace();
            this.nextRunTick = this.ticksSinceStart + PlainCraftChunkyAutoGen.secondsToTicks(60L);
            return;
        }
        this.nextRunTick = this.ticksSinceStart + PlainCraftChunkyAutoGen.minutesToTicks(this.config.intervalMinutes);
    }

    private int scheduleManualTask(CommandSourceStack commandSourceStack, int n, int n2) {
        ServerPlayer serverPlayer;
        PlainCraftChunkyAutoGen plainCraftChunkyAutoGen = activeInstance;
        if (plainCraftChunkyAutoGen == null) {
            commandSourceStack.method_9226(() -> Component.method_43470((String)"PlainCraft Chunky AutoGen \u5c1a\u672a\u521d\u59cb\u5316\u3002"), false);
            return 0;
        }
        try {
            serverPlayer = commandSourceStack.method_9207();
        }
        catch (Exception exception) {
            commandSourceStack.method_9226(() -> Component.method_43470((String)"\u8fd9\u4e2a\u547d\u4ee4\u9700\u8981\u7531\u73a9\u5bb6\u6267\u884c\u3002"), false);
            return 0;
        }
        ServerLevel serverLevel = serverPlayer.method_51469();
        String string = serverLevel.method_27983().method_29177().toString();
        int n3 = Math.max(1, Math.min(8192, n));
        int n4 = Math.max(0, Math.min(2048, n2));
        plainCraftChunkyAutoGen.scheduleChunkyTask(commandSourceStack.method_9211(), serverLevel, string, serverPlayer.method_23317(), serverPlayer.method_23321(), "manual", n3, n4);
        plainCraftChunkyAutoGen.lastTask = new TaskSignature(string, serverPlayer.method_23317(), serverPlayer.method_23321());
        plainCraftChunkyAutoGen.startupTaskPending = false;
        plainCraftChunkyAutoGen.nextRunTick = plainCraftChunkyAutoGen.ticksSinceStart + PlainCraftChunkyAutoGen.minutesToTicks(plainCraftChunkyAutoGen.config.intervalMinutes);
        commandSourceStack.method_9226(() -> Component.method_43470((String)("\u5df2\u6309\u5f53\u524d\u4f4d\u7f6e\u542f\u52a8 Chunky\uff1a\u534a\u5f84 " + n3 + " \u533a\u5757\uff0c\u5de5\u4f5c\u6570 " + String.valueOf(n4 > 0 ? Integer.valueOf(n4) : "Chunky\u9ed8\u8ba4"))), false);
        return 1;
    }

    private int cancelManualTask(CommandSourceStack commandSourceStack) {
        PlainCraftChunkyAutoGen.execute(commandSourceStack.method_9211(), commandSourceStack.method_9225(), "chunky cancel");
        PlainCraftChunkyAutoGen.execute(commandSourceStack.method_9211(), commandSourceStack.method_9225(), "chunky confirm");
        currentStatus = Status.idle("\u5df2\u8bf7\u6c42\u53d6\u6d88 Chunky \u4efb\u52a1");
        commandSourceStack.method_9226(() -> Component.method_43470((String)"\u5df2\u8bf7\u6c42\u53d6\u6d88\u5f53\u524d Chunky \u4efb\u52a1\u3002"), false);
        return 1;
    }

    private int setEnabled(CommandSourceStack commandSourceStack, boolean bl) {
        PlainCraftChunkyAutoGen plainCraftChunkyAutoGen = activeInstance;
        if (plainCraftChunkyAutoGen == null) {
            return 0;
        }
        plainCraftChunkyAutoGen.config = plainCraftChunkyAutoGen.config.withEnabled(bl);
        currentStatus = new Status(bl, "\u81ea\u52a8\u9884\u751f\u6210\u5df2" + (bl ? "\u5f00\u542f" : "\u5173\u95ed"), "", 0, 0, false);
        commandSourceStack.method_9226(() -> Component.method_43470((String)("PlainCraft \u81ea\u52a8 Chunky \u5df2" + (bl ? "\u5f00\u542f" : "\u5173\u95ed") + "\u3002")), false);
        return 1;
    }

    private int sendStatus(CommandSourceStack commandSourceStack) {
        Status status = currentStatus;
        commandSourceStack.method_9226(() -> Component.method_43470((String)status.summary()), false);
        return 1;
    }

    private static ServerPlayer selectPlayer(List<ServerPlayer> list) {
        return list.get(0);
    }

    private boolean trackTeleportTriggers(MinecraftServer minecraftServer) {
        if (!this.config.teleportAutoTaskEnabled) {
            return false;
        }
        List list = minecraftServer.method_3760().method_14571();
        if (list.isEmpty()) {
            this.playerPositions.clear();
            return false;
        }
        HashSet<UUID> hashSet = new HashSet<UUID>();
        boolean bl = false;
        for (ServerPlayer serverPlayer : list) {
            UUID uUID2 = serverPlayer.method_5667();
            hashSet.add(uUID2);
            ServerLevel serverLevel = serverPlayer.method_51469();
            PlayerPosition playerPosition = new PlayerPosition(serverLevel.method_27983().method_29177().toString(), serverPlayer.method_23317(), serverPlayer.method_23321());
            PlayerPosition playerPosition2 = this.playerPositions.put(uUID2, playerPosition);
            if (playerPosition2 == null || bl || !this.shouldTriggerTeleportTask(playerPosition2, playerPosition) || this.config.teleportCooldownMinutes > 0 && this.ticksSinceStart - this.lastTeleportTaskTick < PlainCraftChunkyAutoGen.minutesToTicks(this.config.teleportCooldownMinutes)) continue;
            String string = playerPosition2.worldId.equals(playerPosition.worldId) ? "long-teleport" : "dimension-change";
            try {
                this.scheduleTeleportChunkyTask(minecraftServer, serverPlayer, serverLevel, playerPosition.worldId, playerPosition.x, playerPosition.z, string);
                bl = true;
            }
            catch (Throwable throwable) {
                System.err.println("[PlainCraft Chunky AutoGen] Failed to schedule teleport Chunky task; continuing without crash.");
                throwable.printStackTrace();
            }
        }
        this.playerPositions.keySet().removeIf(uUID -> !hashSet.contains(uUID));
        return bl;
    }

    private boolean shouldTriggerTeleportTask(PlayerPosition playerPosition, PlayerPosition playerPosition2) {
        if (!playerPosition.worldId.equals(playerPosition2.worldId)) {
            return true;
        }
        return playerPosition2.movedAtLeast(playerPosition, (double)this.config.teleportDistanceThresholdChunks * 16.0);
    }

    private void scheduleTeleportChunkyTask(MinecraftServer minecraftServer, ServerPlayer serverPlayer, ServerLevel serverLevel, String string, double d, double d2, String string2) {
        int n = this.config.teleportWorkingCount > 0 ? this.config.teleportWorkingCount : this.config.steadyWorkingCount;
        this.scheduleChunkyTask(minecraftServer, serverLevel, string, d, d2, "teleport-" + string2, this.config.teleportRadiusChunks, n);
        this.lastTeleportTaskTick = this.ticksSinceStart;
        this.lastTask = new TaskSignature(string, d, d2);
        this.startupTaskPending = false;
        this.nextRunTick = this.ticksSinceStart + PlainCraftChunkyAutoGen.minutesToTicks(this.config.intervalMinutes);
        System.out.println("[PlainCraft Chunky AutoGen] Teleport Chunky task triggered for player=" + String.valueOf(serverPlayer.method_5667()) + ", reason=" + string2);
    }

    private void scheduleChunkyTask(MinecraftServer minecraftServer, ServerLevel serverLevel, String string, double d, double d2, boolean bl) {
        String string2 = bl ? "startup" : "steady";
        int n = bl ? this.config.startupRadiusChunks : this.config.radiusChunks;
        int n2 = bl ? this.config.startupWorkingCount : this.config.steadyWorkingCount;
        this.scheduleChunkyTask(minecraftServer, serverLevel, string, d, d2, string2, n, n2);
    }

    private void scheduleChunkyTask(MinecraftServer minecraftServer, ServerLevel serverLevel, String string, double d, double d2, String string2, int n, int n2) {
        String string3 = PlainCraftChunkyAutoGen.formatCoordinate(d);
        String string4 = PlainCraftChunkyAutoGen.formatCoordinate(d2);
        int n3 = Math.max(1, n) * 16;
        System.out.println("[PlainCraft Chunky AutoGen] Scheduling Chunky task: world=" + string + ", phase=" + string2 + ", center=" + string3 + "," + string4 + ", radiusBlocks=" + n3 + ", workingCount=" + (n2 > 0 ? Integer.toString(n2) : "chunky-default") + ", shape=" + this.config.shape + ", pattern=" + this.config.pattern);
        currentStatus = new Status(this.config.enabled, "\u5df2\u5efa\u7acb " + string2 + " Chunky \u4efb\u52a1", string, Math.max(1, n), n2, true);
        if (this.config.cancelBeforeStart) {
            PlainCraftChunkyAutoGen.execute(minecraftServer, serverLevel, "chunky cancel");
            PlainCraftChunkyAutoGen.execute(minecraftServer, serverLevel, "chunky confirm");
        }
        if (this.config.forceLoadExistingChunks) {
            this.ensureChunkyForceLoadExistingChunks(minecraftServer, serverLevel);
        }
        PlainCraftChunkyAutoGen.execute(minecraftServer, serverLevel, "chunky world " + string);
        PlainCraftChunkyAutoGen.execute(minecraftServer, serverLevel, "chunky center " + string3 + " " + string4);
        PlainCraftChunkyAutoGen.execute(minecraftServer, serverLevel, "chunky radius " + n3);
        PlainCraftChunkyAutoGen.execute(minecraftServer, serverLevel, "chunky shape " + this.config.shape);
        PlainCraftChunkyAutoGen.execute(minecraftServer, serverLevel, "chunky pattern " + this.config.pattern);
        ChunkyConcurrencyBudget.prepareNextTask(string2, n2, 30000L);
        PlainCraftChunkyAutoGen.execute(minecraftServer, serverLevel, "chunky start");
    }

    private void ensureChunkyForceLoadExistingChunks(MinecraftServer minecraftServer, ServerLevel serverLevel) {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("chunky").resolve("config.json");
        boolean bl = false;
        try {
            Closeable closeable;
            Files.createDirectories(path.getParent(), new FileAttribute[0]);
            JsonObject jsonObject = new JsonObject();
            if (Files.exists(path, new LinkOption[0])) {
                closeable = Files.newBufferedReader(path, StandardCharsets.UTF_8);
                try {
                    JsonElement jsonElement = JsonParser.parseReader((Reader)closeable);
                    if (jsonElement != null && jsonElement.isJsonObject()) {
                        jsonObject = jsonElement.getAsJsonObject();
                    }
                }
                finally {
                    if (closeable != null) {
                        ((Reader)closeable).close();
                    }
                }
            }
            if (!PlainCraftChunkyAutoGen.jsonBoolean(jsonObject, "forceLoadExistingChunks", false)) {
                if (!jsonObject.has("version")) {
                    jsonObject.addProperty("version", (Number)2);
                }
                if (!jsonObject.has("language")) {
                    jsonObject.addProperty("language", "en");
                }
                if (!jsonObject.has("continueOnRestart")) {
                    jsonObject.addProperty("continueOnRestart", Boolean.valueOf(false));
                }
                if (!jsonObject.has("silent")) {
                    jsonObject.addProperty("silent", Boolean.valueOf(false));
                }
                if (!jsonObject.has("updateInterval")) {
                    jsonObject.addProperty("updateInterval", (Number)1);
                }
                jsonObject.addProperty("forceLoadExistingChunks", Boolean.valueOf(true));
                closeable = Files.newBufferedWriter(path, StandardCharsets.UTF_8, new OpenOption[0]);
                try {
                    GSON.toJson((JsonElement)jsonObject, (Appendable)((Object)closeable));
                }
                finally {
                    if (closeable != null) {
                        ((Writer)closeable).close();
                    }
                }
                bl = true;
            }
            PlainCraftChunkyAutoGen.execute(minecraftServer, serverLevel, "chunky reload");
            System.out.println("[PlainCraft Chunky AutoGen] Chunky forceLoadExistingChunks is enabled" + (bl ? " and config was updated." : "."));
        }
        catch (Throwable throwable) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to enable Chunky forceLoadExistingChunks; continuing with Chunky defaults.");
            throwable.printStackTrace();
        }
    }

    private static boolean jsonBoolean(JsonObject jsonObject, String string, boolean bl) {
        JsonElement jsonElement = jsonObject.get(string);
        if (jsonElement == null || !jsonElement.isJsonPrimitive()) {
            return bl;
        }
        try {
            return jsonElement.getAsBoolean();
        }
        catch (Throwable throwable) {
            return bl;
        }
    }

    private static boolean isStartupCompletedForSave(MinecraftServer minecraftServer) {
        boolean bl;
        block9: {
            Path path = PlainCraftChunkyAutoGen.startupStatePath(minecraftServer);
            if (path == null || !Files.exists(path, new LinkOption[0])) {
                return false;
            }
            Properties properties = new Properties();
            BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
            try {
                properties.load(bufferedReader);
                bl = Boolean.parseBoolean(properties.getProperty("startupDone", "false"));
                if (bufferedReader == null) break block9;
            }
            catch (Throwable throwable) {
                try {
                    if (bufferedReader != null) {
                        try {
                            ((Reader)bufferedReader).close();
                        }
                        catch (Throwable throwable2) {
                            throwable.addSuppressed(throwable2);
                        }
                    }
                    throw throwable;
                }
                catch (IOException iOException) {
                    System.err.println("[PlainCraft Chunky AutoGen] Failed to read startup state; allowing startup task.");
                    iOException.printStackTrace();
                    return false;
                }
            }
            ((Reader)bufferedReader).close();
        }
        return bl;
    }

    private void markStartupCompletedForSave(MinecraftServer minecraftServer, String string) {
        Path path = PlainCraftChunkyAutoGen.startupStatePath(minecraftServer);
        if (path == null) {
            return;
        }
        Properties properties = new Properties();
        properties.setProperty("startupDone", "true");
        properties.setProperty("completedAt", Instant.now().toString());
        properties.setProperty("worldId", string);
        properties.setProperty("profile", this.config.profile);
        properties.setProperty("startupWorkingCount", Integer.toString(this.config.startupWorkingCount));
        properties.setProperty("steadyWorkingCount", Integer.toString(this.config.steadyWorkingCount));
        properties.setProperty("radiusChunks", Integer.toString(this.config.radiusChunks));
        properties.setProperty("startupRadiusChunks", Integer.toString(this.config.startupRadiusChunks));
        try {
            Files.createDirectories(path.getParent(), new FileAttribute[0]);
            try (BufferedWriter bufferedWriter = Files.newBufferedWriter(path, StandardCharsets.UTF_8, new OpenOption[0]);){
                bufferedWriter.write("# PlainCraft Chunky AutoGen startup marker\n");
                bufferedWriter.write("# Delete this file if you want this save to run the startup Chunky task again.\n");
                properties.store(bufferedWriter, null);
            }
            System.out.println("[PlainCraft Chunky AutoGen] Marked startup Chunky task completed for this save: " + String.valueOf(path));
        }
        catch (IOException iOException) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to write startup state; startup task may run again next launch.");
            iOException.printStackTrace();
        }
    }

    private static Path startupStatePath(MinecraftServer minecraftServer) {
        try {
            return minecraftServer.method_27050(LevelResource.field_24188).resolve(STARTUP_STATE_FILE);
        }
        catch (RuntimeException runtimeException) {
            System.err.println("[PlainCraft Chunky AutoGen] Failed to resolve save path for startup state.");
            runtimeException.printStackTrace();
            return null;
        }
    }

    private static void execute(MinecraftServer minecraftServer, ServerLevel serverLevel, String string) {
        CommandSourceStack commandSourceStack = minecraftServer.method_3739().method_9227(serverLevel).method_9206(4);
        Commands commands = minecraftServer.method_3734();
        commands.method_44252(commandSourceStack, "/" + string);
    }

    private static String formatCoordinate(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }

    private static long secondsToTicks(long l) {
        return Math.max(1L, l) * 20L;
    }

    private static long minutesToTicks(long l) {
        return Math.max(1L, l) * 1200L;
    }

    static {
        currentStatus = Status.idle("\u5c1a\u672a\u5efa\u7acb Chunky \u4efb\u52a1");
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

        private Config(Properties properties) {
            this.enabled = Config.getBoolean(properties, "enabled", true);
            this.profile = Config.sanitizeToken(properties.getProperty("profile", "playable"), "playable");
            this.radiusChunks = Config.getInt(properties, "radiusChunks", 128, 1, 8192);
            this.startupAggressive = Config.getBoolean(properties, "startupAggressive", true);
            this.startupRadiusChunks = Config.getInt(properties, "startupRadiusChunks", this.radiusChunks, 1, 8192);
            this.startupWorkingCount = Config.getInt(properties, "startupWorkingCount", 0, 0, 2048);
            this.steadyWorkingCount = Config.getInt(properties, "steadyWorkingCount", 0, 0, 2048);
            this.intervalMinutes = Config.getInt(properties, "intervalMinutes", 30, 1, 1440);
            this.startupDelaySeconds = Config.getInt(properties, "startupDelaySeconds", 30, 1, 3600);
            this.emptyPlayerRetrySeconds = Config.getInt(properties, "emptyPlayerRetrySeconds", 2, 1, 60);
            this.movementThresholdChunks = Config.getInt(properties, "movementThresholdChunks", 32, 0, 8192);
            this.teleportAutoTaskEnabled = Config.getBoolean(properties, "teleportAutoTaskEnabled", true);
            this.teleportRadiusChunks = Config.getInt(properties, "teleportRadiusChunks", 64, 1, 8192);
            this.teleportWorkingCount = Config.getInt(properties, "teleportWorkingCount", this.steadyWorkingCount, 0, 2048);
            this.teleportCooldownMinutes = Config.getInt(properties, "teleportCooldownMinutes", 0, 0, 1440);
            this.teleportDistanceThresholdChunks = Config.getInt(properties, "teleportDistanceThresholdChunks", 48, 1, 8192);
            this.shape = Config.sanitizeToken(properties.getProperty("shape", "circle"), "circle");
            this.pattern = Config.sanitizeToken(properties.getProperty("pattern", "concentric"), "concentric");
            this.cancelBeforeStart = Config.getBoolean(properties, "cancelBeforeStart", true);
            this.forceLoadExistingChunks = Config.getBoolean(properties, "forceLoadExistingChunks", true);
        }

        private Config(boolean bl, String string, int n, boolean bl2, int n2, int n3, int n4, int n5, int n6, int n7, int n8, boolean bl3, int n9, int n10, int n11, int n12, String string2, String string3, boolean bl4, boolean bl5) {
            this.enabled = bl;
            this.profile = string;
            this.radiusChunks = n;
            this.startupAggressive = bl2;
            this.startupRadiusChunks = n2;
            this.startupWorkingCount = n3;
            this.steadyWorkingCount = n4;
            this.intervalMinutes = n5;
            this.startupDelaySeconds = n6;
            this.emptyPlayerRetrySeconds = n7;
            this.movementThresholdChunks = n8;
            this.teleportAutoTaskEnabled = bl3;
            this.teleportRadiusChunks = n9;
            this.teleportWorkingCount = n10;
            this.teleportCooldownMinutes = n11;
            this.teleportDistanceThresholdChunks = n12;
            this.shape = string2;
            this.pattern = string3;
            this.cancelBeforeStart = bl4;
            this.forceLoadExistingChunks = bl5;
        }

        Config withEnabled(boolean bl) {
            return new Config(bl, this.profile, this.radiusChunks, this.startupAggressive, this.startupRadiusChunks, this.startupWorkingCount, this.steadyWorkingCount, this.intervalMinutes, this.startupDelaySeconds, this.emptyPlayerRetrySeconds, this.movementThresholdChunks, this.teleportAutoTaskEnabled, this.teleportRadiusChunks, this.teleportWorkingCount, this.teleportCooldownMinutes, this.teleportDistanceThresholdChunks, this.shape, this.pattern, this.cancelBeforeStart, this.forceLoadExistingChunks);
        }

        static Config load() {
            Properties properties;
            block9: {
                Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
                properties = Config.defaults();
                try {
                    Files.createDirectories(path.getParent(), new FileAttribute[0]);
                    if (Files.exists(path, new LinkOption[0])) {
                        try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
                            properties.load(bufferedReader);
                            break block9;
                        }
                    }
                    Config.writeDefaults(path, properties);
                }
                catch (IOException iOException) {
                    System.err.println("[PlainCraft Chunky AutoGen] Failed to read config; using built-in defaults.");
                    iOException.printStackTrace();
                }
            }
            return new Config(properties);
        }

        private static Properties defaults() {
            Properties properties = new Properties();
            properties.setProperty("enabled", "true");
            properties.setProperty("profile", "playable");
            properties.setProperty("radiusChunks", "64");
            properties.setProperty("startupAggressive", "true");
            properties.setProperty("startupRadiusChunks", "64");
            properties.setProperty("startupWorkingCount", "96");
            properties.setProperty("steadyWorkingCount", "64");
            properties.setProperty("intervalMinutes", "30");
            properties.setProperty("startupDelaySeconds", "45");
            properties.setProperty("emptyPlayerRetrySeconds", "2");
            properties.setProperty("movementThresholdChunks", "32");
            properties.setProperty("teleportAutoTaskEnabled", "true");
            properties.setProperty("teleportRadiusChunks", "64");
            properties.setProperty("teleportWorkingCount", "64");
            properties.setProperty("teleportCooldownMinutes", "0");
            properties.setProperty("teleportDistanceThresholdChunks", "48");
            properties.setProperty("bossBarDisplayMode", "always");
            properties.setProperty("shape", "circle");
            properties.setProperty("pattern", "concentric");
            properties.setProperty("cancelBeforeStart", "true");
            properties.setProperty("forceLoadExistingChunks", "true");
            return properties;
        }

        private static void writeDefaults(Path path, Properties properties) throws IOException {
            try (BufferedWriter bufferedWriter = Files.newBufferedWriter(path, StandardCharsets.UTF_8, new OpenOption[0]);){
                bufferedWriter.write("# PlainCraft Chunky AutoGen\n");
                bufferedWriter.write("# radiusChunks=64 means Chunky radius 1024 blocks.\n");
                bufferedWriter.write("# profile is written by PlainCraft AutoTune. playable defaults to startupWorkingCount=96 and steadyWorkingCount=64 on a 12-thread desktop.\n");
                bufferedWriter.write("# startupWorkingCount/steadyWorkingCount override Chunky's per-task concurrency when the bundled mixin applies; lower values keep the game more playable.\n");
                bufferedWriter.write("# startupAggressive runs only once per save; delete the save's plaincraft-chunky-autogen-startup.properties to run it again.\n");
                bufferedWriter.write("# emptyPlayerRetrySeconds controls how quickly startup generation retries while the integrated server is waiting for the first player.\n");
                bufferedWriter.write("# pattern=concentric makes Chunky generate from the center outward.\n");
                bufferedWriter.write("# forceLoadExistingChunks=true makes Chunky touch already generated chunks too, preventing Voxy/player-view seam gaps.\n");
                bufferedWriter.write("# movementThresholdChunks prevents rebuilding the same task when the player barely moved.\n");
                bufferedWriter.write("# teleportAutoTaskEnabled starts a radius task after dimension changes or same-world long teleports, useful for Immersive Gateways.\n");
                bufferedWriter.write("# teleportCooldownMinutes=0 disables cooldown; each qualifying teleport can schedule immediately.\n");
                bufferedWriter.write("# teleportDistanceThresholdChunks is a per-tick jump detector; normal travel should stay below it.\n");
                bufferedWriter.write("# bossBarDisplayMode controls the Chunky top progress bar: always, inventory, or hidden.\n");
                properties.store(bufferedWriter, null);
            }
        }

        private static boolean getBoolean(Properties properties, String string, boolean bl) {
            String string2 = properties.getProperty(string);
            if (string2 == null) {
                return bl;
            }
            return Boolean.parseBoolean(string2.trim());
        }

        private static int getInt(Properties properties, String string, int n, int n2, int n3) {
            String string2 = properties.getProperty(string);
            if (string2 == null) {
                return n;
            }
            try {
                int n4 = Integer.parseInt(string2.trim());
                return Math.max(n2, Math.min(n3, n4));
            }
            catch (NumberFormatException numberFormatException) {
                return n;
            }
        }

        private static String sanitizeToken(String string, String string2) {
            String string3;
            String string4 = string3 = string == null ? string2 : string.trim().toLowerCase(Locale.ROOT);
            if (string3.matches("[a-z0-9_\\-]+")) {
                return string3;
            }
            return string2;
        }
    }

    public record Status(boolean autoEnabled, String message, String worldId, int radiusChunks, int workingCount, boolean taskRecentlyStarted) {
        static Status idle(String string) {
            return new Status(false, string, "", 0, 0, false);
        }

        public String summary() {
            StringBuilder stringBuilder = new StringBuilder(this.message);
            if (!this.worldId.isBlank()) {
                stringBuilder.append(" / ").append(this.worldId);
            }
            if (this.radiusChunks > 0) {
                stringBuilder.append(" / \u534a\u5f84 ").append(this.radiusChunks).append(" \u533a\u5757");
            }
            if (this.workingCount > 0) {
                stringBuilder.append(" / \u5de5\u4f5c\u6570 ").append(this.workingCount);
            }
            stringBuilder.append(" / \u81ea\u52a8\u9884\u751f\u6210 ").append(this.autoEnabled ? "\u5f00" : "\u5173");
            return stringBuilder.toString();
        }
    }

    private record TaskSignature(String worldId, double x, double z) {
        boolean movedAtLeast(TaskSignature taskSignature, double d) {
            if (!this.worldId.equals(taskSignature.worldId)) {
                return true;
            }
            double d2 = this.x - taskSignature.x;
            double d3 = this.z - taskSignature.z;
            return d2 * d2 + d3 * d3 >= d * d;
        }
    }

    private record PlayerPosition(String worldId, double x, double z) {
        boolean movedAtLeast(PlayerPosition playerPosition, double d) {
            double d2 = this.x - playerPosition.x;
            double d3 = this.z - playerPosition.z;
            return d2 * d2 + d3 * d3 >= d * d;
        }
    }
}

