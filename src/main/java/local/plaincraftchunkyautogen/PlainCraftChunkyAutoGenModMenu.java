package local.plaincraftchunkyautogen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PlainCraftChunkyAutoGenModMenu implements ModMenuApi {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

   public ConfigScreenFactory<?> getModConfigScreenFactory() {
      return PlainCraftChunkyAutoGenModMenu::createConfigScreen;
   }

   public Map<String, ConfigScreenFactory<?>> getProvidedConfigScreenFactories() {
      return Map.of("chunky", PlainCraftChunkyAutoGenModMenu::createConfigScreen);
   }

   public static Screen createConfigScreen(Screen var0) {
      PlainCraftChunkyAutoGenModMenu.Settings var1 = PlainCraftChunkyAutoGenModMenu.Settings.load();
      boolean[] var2 = new boolean[]{var1.enabled()};
      PlainCraftChunkyAutoGenModMenu.Preset[] var3 = new PlainCraftChunkyAutoGenModMenu.Preset[]{var1.preset()};
      int[] var4 = new int[]{var1.radiusChunks()};
      boolean[] var5 = new boolean[]{var1.startupAggressive()};
      int[] var6 = new int[]{var1.startupRadiusChunks()};
      int[] var7 = new int[]{var1.startupWorkingCount()};
      int[] var8 = new int[]{var1.steadyWorkingCount()};
      int[] var9 = new int[]{var1.intervalMinutes()};
      int[] var10 = new int[]{var1.startupDelaySeconds()};
      int[] var11 = new int[]{var1.movementThresholdChunks()};
      boolean[] var12 = new boolean[]{var1.teleportAutoTaskEnabled()};
      int[] var13 = new int[]{var1.teleportRadiusChunks()};
      int[] var14 = new int[]{var1.teleportWorkingCount()};
      int[] var15 = new int[]{var1.teleportCooldownMinutes()};
      int[] var16 = new int[]{var1.teleportDistanceThresholdChunks()};
      boolean[] var17 = new boolean[]{var1.forceLoadExistingChunks()};
      PlainCraftChunkyAutoGenModMenu.BossBarMode[] var18 = new PlainCraftChunkyAutoGenModMenu.BossBarMode[]{var1.bossBarDisplayMode()};
      int[] var19 = new int[]{var1.escPausedFpsLimit()};
      int[] var20 = new int[]{var1.nbtCompressionLevel()};
      ConfigBuilder var21 = ConfigBuilder.create()
         .setParentScreen(var0)
         .setTitle(text("区块预生成配置"))
         .setSavingRunnable(
            () -> {
               PlainCraftChunkyAutoGenModMenu.Settings var19x = new PlainCraftChunkyAutoGenModMenu.Settings(
                  var2[0],
                  var3[0],
                  clamp(var4[0], 1, 8192),
                  var5[0],
                  clamp(var6[0], 1, 8192),
                  clamp(var7[0], 0, 2048),
                  clamp(var8[0], 0, 2048),
                  clamp(var9[0], 1, 1440),
                  clamp(var10[0], 1, 3600),
                  clamp(var11[0], 0, 8192),
                  var12[0],
                  clamp(var13[0], 1, 8192),
                  clamp(var14[0], 0, 2048),
                  clamp(var15[0], 0, 1440),
                  clamp(var16[0], 1, 8192),
                  var17[0],
                  var18[0],
                  clamp(var19[0], 0, 260),
                  clamp(var20[0], 0, 9)
               );
               var19x.save();
               PlainCraftChunkyAutoGen.reloadConfigFromDisk();
               AdaptiveChunkController.reloadEscPausedFpsLimit();
            }
         );
      ConfigEntryBuilder var22 = var21.entryBuilder();
      ConfigCategory var23 = var21.getOrCreateCategory(text("区块预生成"));
      var23.addEntry(var22.startTextDescription(text("这里只保存 Chunky 自动预生成的参数。AutoTune 如果存在，会同步这几项，防止下次启动被覆盖。")).build());
      var23.addEntry(
         var22.startBooleanToggle(text("启用自动 Chunky"), var2[0])
            .setDefaultValue(true)
            .setTooltip(new Component[]{text("关闭后不再根据玩家位置定时创建预生成任务。")})
            .setSaveConsumer(var1x -> var2[0] = var1x)
            .build()
      );
      var23.addEntry(
         var22.startEnumSelector(text("生成模式"), PlainCraftChunkyAutoGenModMenu.Preset.class, var3[0])
            .setDefaultValue(PlainCraftChunkyAutoGenModMenu.Preset.PLAYABLE)
            .setTooltipSupplier(var0x -> Optional.of(new Component[]{text(var0x.summary), text(var0x.details())}))
            .setSaveConsumer(var1x -> var3[0] = var1x)
            .build()
      );
      addInt(var23, var22, "半径（区块）", var4, 64, 1, 8192, "常规任务的 Chunky 半径：64 区块约等于 1024 方块。");
      addInt(var23, var22, "间隔（分钟）", var9, 30, 1, 1440, "每次检查是否需要重新建立预生成任务的间隔。");
      addInt(var23, var22, "移动阈值（区块）", var11, 32, 0, 8192, "玩家没有离开这个区块距离时，不创建新任务。");
      var23.addEntry(
         var22.startEnumSelector(text("Chunky 进度条显示"), PlainCraftChunkyAutoGenModMenu.BossBarMode.class, var18[0])
            .setDefaultValue(PlainCraftChunkyAutoGenModMenu.BossBarMode.ALWAYS)
            .setTooltipSupplier(var0x -> Optional.of(new Component[]{text(var0x.summary)}))
            .setSaveConsumer(var1x -> var18[0] = var1x)
            .build()
      );
      var23.addEntry(
         var22.startBooleanToggle(text("补齐玩家视距与远景接缝"), var17[0])
            .setDefaultValue(true)
            .setTooltip(new Component[]{text("让 Chunky 也处理已生成区块，避免真实视距边缘和 Voxy 远景之间留空带。")})
            .setSaveConsumer(var1x -> var2[0] = var1x)
            .build()
      );
      addInt(var23, var22, "ESC 暂停帧率上限", var19, 1, 0, 260, "仅 Chunky 运行且打开 ESC 菜单时生效；0 表示完全不限制，1 保持极速模式。");
      addInt(var23, var22, "区块压缩级别", var20, 1, 0, 9, "写盘时 zlib 压缩级别。1=速度优先（默认，比原版快约 3.8 倍），0=不压缩（最快，但存档体积约 3.75 倍），6=MC 原版默认。");
      SubCategoryBuilder var24 = var22.startSubCategory(text("开局任务")).setExpanded(false);
      addBoolean(var24, var22, "每个世界首次启动任务", var5, true, "同一个存档只会跑一次。需要重跑时删除存档里的 plaincraft-chunky-autogen-startup.properties。");
      addInt(var24, var22, "开局半径（区块）", var6, 64, 1, 8192, "新世界首次进入时使用的半径。");
      addInt(var24, var22, "开局工作数", var7, var3[0].startupWorkingCount, 0, 2048, "0 表示使用 Chunky 默认并发。值越大越快，CPU 抢占也越明显。");
      addInt(var24, var22, "常规工作数", var8, var3[0].steadyWorkingCount, 0, 2048, "开局后续任务使用的工作数。");
      addInt(var24, var22, "开局延迟（秒）", var10, var3[0].startupDelaySeconds, 1, 3600, "进入存档后延迟多久开始首次预生成。");
      var23.addEntry(var24.build());
      SubCategoryBuilder var25 = var22.startSubCategory(text("传送和维度切换")).setExpanded(false);
      addBoolean(var25, var22, "跨维度/远距离传送后自动预生成", var12, true, "适合 Immersive Gateways 这类跨地点传送。普通近距离移动不触发。");
      addInt(var25, var22, "传送半径（区块）", var13, 64, 1, 8192, "传送或切维度后以玩家为中心预生成的半径。");
      addInt(var25, var22, "传送工作数", var14, 64, 0, 2048, "0 表示使用常规工作数。");
      addInt(var25, var22, "远距离判定（区块）", var16, 48, 1, 8192, "同一维度内单次位移超过这个距离时才当成远距离传送。");
      addInt(var25, var22, "传送冷却（分钟）", var15, 0, 0, 1440, "0 表示无冷却，每次符合条件的传送都能立即创建任务。");
      var23.addEntry(var25.build());
      return var21.build();
   }

   private static void addBoolean(SubCategoryBuilder var0, ConfigEntryBuilder var1, String var2, boolean[] var3, boolean var4, String var5) {
      var0.add(
         var1.startBooleanToggle(text(var2), var3[0])
            .setDefaultValue(var4)
            .setTooltip(new Component[]{text(var5)})
            .setSaveConsumer(var1x -> var3[0] = var1x)
            .build()
      );
   }

   private static void addInt(ConfigCategory var0, ConfigEntryBuilder var1, String var2, int[] var3, int var4, int var5, int var6, String var7) {
      var0.addEntry(
         var1.startIntField(text(var2), var3[0])
            .setDefaultValue(var4)
            .setMin(var5)
            .setMax(var6)
            .setTooltip(new Component[]{text(var7)})
            .setSaveConsumer(var1x -> var3[0] = var1x)
            .build()
      );
   }

   private static void addInt(SubCategoryBuilder var0, ConfigEntryBuilder var1, String var2, int[] var3, int var4, int var5, int var6, String var7) {
      var0.add(
         var1.startIntField(text(var2), var3[0])
            .setDefaultValue(var4)
            .setMin(var5)
            .setMax(var6)
            .setTooltip(new Component[]{text(var7)})
            .setSaveConsumer(var1x -> var3[0] = var1x)
            .build()
      );
   }

   private static Component text(String var0) {
      return Component.literal(var0);
   }

   private static int clamp(int var0, int var1, int var2) {
      return Math.max(var1, Math.min(var2, var0));
   }

   private static enum BossBarMode {
      ALWAYS("always", "总是显示", "游玩界面顶部一直显示 Chunky 进度条。"),
      INVENTORY("inventory", "打开背包时显示", "平时隐藏，打开背包时显示进度。"),
      HIDDEN("hidden", "隐藏", "隐藏 Chunky 顶部进度条。");

      final String key;
      final String label;
      final String summary;

      private BossBarMode(String nullxx, String nullxxx, String nullxxxx) {
         this.key = nullxx;
         this.label = nullxxx;
         this.summary = nullxxxx;
      }

      static PlainCraftChunkyAutoGenModMenu.BossBarMode fromKey(String var0) {
         if (var0 != null) {
            for (PlainCraftChunkyAutoGenModMenu.BossBarMode var4 : values()) {
               if (var4.key.equalsIgnoreCase(var0) || var4.name().equalsIgnoreCase(var0)) {
                  return var4;
               }
            }
         }

         return ALWAYS;
      }

      @Override
      public String toString() {
         return this.label;
      }
   }

   private static enum Preset {
      PLAYABLE("playable", "温和", "低占用，适合边玩边慢慢预生成。", 96, 64, 45),
      BALANCED("balanced", "稍快", "速度更高，跑图时仍尽量留出操作余量。", 128, 96, 30),
      AGGRESSIVE("aggressive", "激进", "优先生成速度，创建飞行或高 CPU 占用时可能卡顿。", 192, 128, 20);

      final String key;
      final String label;
      final String summary;
      final int startupWorkingCount;
      final int steadyWorkingCount;
      final int startupDelaySeconds;

      private Preset(String nullxx, String nullxxx, String nullxxxx, int nullxxxxx, int nullxxxxxx, int nullxxxxxxx) {
         this.key = nullxx;
         this.label = nullxxx;
         this.summary = nullxxxx;
         this.startupWorkingCount = nullxxxxx;
         this.steadyWorkingCount = nullxxxxxx;
         this.startupDelaySeconds = nullxxxxxxx;
      }

      String details() {
         return "开局工作数 " + this.startupWorkingCount + "，常规工作数 " + this.steadyWorkingCount + "，延迟 " + this.startupDelaySeconds + "秒。";
      }

      static PlainCraftChunkyAutoGenModMenu.Preset fromKey(String var0) {
         if (var0 != null) {
            for (PlainCraftChunkyAutoGenModMenu.Preset var4 : values()) {
               if (var4.key.equalsIgnoreCase(var0) || var4.name().equalsIgnoreCase(var0)) {
                  return var4;
               }
            }
         }

         return PLAYABLE;
      }

      @Override
      public String toString() {
         return this.label;
      }
   }

   private static record Settings(
      boolean enabled,
      PlainCraftChunkyAutoGenModMenu.Preset preset,
      int radiusChunks,
      boolean startupAggressive,
      int startupRadiusChunks,
      int startupWorkingCount,
      int steadyWorkingCount,
      int intervalMinutes,
      int startupDelaySeconds,
      int movementThresholdChunks,
      boolean teleportAutoTaskEnabled,
      int teleportRadiusChunks,
      int teleportWorkingCount,
      int teleportCooldownMinutes,
      int teleportDistanceThresholdChunks,
      boolean forceLoadExistingChunks,
      PlainCraftChunkyAutoGenModMenu.BossBarMode bossBarDisplayMode,
      int escPausedFpsLimit,
      int nbtCompressionLevel
   ) {
      private static final String FILE_NAME = "plaincraft-chunky-autogen.properties";

      static PlainCraftChunkyAutoGenModMenu.Settings load() {
         Path var0 = FabricLoader.getInstance().getConfigDir();
         Properties var1 = readProperties(var0.resolve("plaincraft-chunky-autogen.properties"));
         JsonObject var2 = readJson(var0.resolve("plaincraft-autotune.json"));
         PlainCraftChunkyAutoGenModMenu.Preset var3 = PlainCraftChunkyAutoGenModMenu.Preset.fromKey(
            var1.getProperty("profile", getString(var2, "chunkyAutoGenMode", "playable"))
         );
         int var4 = getInt(var2, "lastChunkyAutoGenStartupWorkingCount", var3.startupWorkingCount);
         int var5 = getInt(var2, "lastChunkyAutoGenSteadyWorkingCount", var3.steadyWorkingCount);
         return new PlainCraftChunkyAutoGenModMenu.Settings(
            getBoolean(var1, "enabled", true),
            var3,
            getInt(var1, "radiusChunks", getInt(var2, "chunkyAutoGenRadiusChunks", 64)),
            getBoolean(var1, "startupAggressive", true),
            getInt(var1, "startupRadiusChunks", getInt(var2, "lastChunkyAutoGenStartupRadiusChunks", getInt(var2, "chunkyAutoGenRadiusChunks", 64))),
            getInt(var1, "startupWorkingCount", var4),
            getInt(var1, "steadyWorkingCount", var5),
            getInt(var1, "intervalMinutes", getInt(var2, "chunkyAutoGenIntervalMinutes", 30)),
            getInt(var1, "startupDelaySeconds", var3.startupDelaySeconds),
            getInt(var1, "movementThresholdChunks", getInt(var2, "chunkyAutoGenMovementThresholdChunks", 32)),
            getBoolean(var1, "teleportAutoTaskEnabled", getBoolean(var2, "chunkyAutoGenTeleportAutoTaskEnabled", true)),
            getInt(var1, "teleportRadiusChunks", getInt(var2, "chunkyAutoGenTeleportRadiusChunks", 64)),
            getInt(var1, "teleportWorkingCount", getInt(var2, "chunkyAutoGenTeleportWorkingCount", var5)),
            getInt(var1, "teleportCooldownMinutes", getInt(var2, "chunkyAutoGenTeleportCooldownMinutes", 0)),
            getInt(var1, "teleportDistanceThresholdChunks", getInt(var2, "chunkyAutoGenTeleportDistanceThresholdChunks", 48)),
            getBoolean(var1, "forceLoadExistingChunks", getBoolean(var2, "chunkyAutoGenForceLoadExistingChunks", true)),
            PlainCraftChunkyAutoGenModMenu.BossBarMode.fromKey(var1.getProperty("bossBarDisplayMode", getString(var2, "chunkyBossBarDisplayMode", "always"))),
            PlainCraftChunkyAutoGenModMenu.clamp(getInt(var1, "chunkyEscPausedFpsLimit", 1), 0, 260),
            PlainCraftChunkyAutoGenModMenu.clamp(getInt(var1, "chunkyNbtCompressionLevel", 1), 0, 9)
         );
      }

      void save() {
         Path var1 = FabricLoader.getInstance().getConfigDir();

         try {
            Files.createDirectories(var1);
            this.saveProperties(var1.resolve("plaincraft-chunky-autogen.properties"));
            this.mirrorAutoTune(var1.resolve("plaincraft-autotune.json"));
         } catch (IOException var3) {
            throw new IllegalStateException("Failed to save PlainCraft Chunky AutoGen config", var3);
         }
      }

      private void saveProperties(Path var1) throws IOException {
         Properties var2 = readProperties(var1);
         var2.setProperty("enabled", Boolean.toString(this.enabled));
         var2.setProperty("profile", this.preset.key);
         var2.setProperty("radiusChunks", Integer.toString(this.radiusChunks));
         var2.setProperty("startupAggressive", Boolean.toString(this.startupAggressive));
         var2.setProperty("startupRadiusChunks", Integer.toString(this.startupRadiusChunks));
         var2.setProperty("startupWorkingCount", Integer.toString(this.startupWorkingCount));
         var2.setProperty("steadyWorkingCount", Integer.toString(this.steadyWorkingCount));
         var2.setProperty("intervalMinutes", Integer.toString(this.intervalMinutes));
         var2.setProperty("startupDelaySeconds", Integer.toString(this.startupDelaySeconds));
         var2.setProperty("emptyPlayerRetrySeconds", var2.getProperty("emptyPlayerRetrySeconds", "2"));
         var2.setProperty("movementThresholdChunks", Integer.toString(this.movementThresholdChunks));
         var2.setProperty("teleportAutoTaskEnabled", Boolean.toString(this.teleportAutoTaskEnabled));
         var2.setProperty("teleportRadiusChunks", Integer.toString(this.teleportRadiusChunks));
         var2.setProperty("teleportWorkingCount", Integer.toString(this.teleportWorkingCount));
         var2.setProperty("teleportCooldownMinutes", Integer.toString(this.teleportCooldownMinutes));
         var2.setProperty("teleportDistanceThresholdChunks", Integer.toString(this.teleportDistanceThresholdChunks));
         var2.setProperty("bossBarDisplayMode", this.bossBarDisplayMode.key);
         var2.setProperty("chunkyNbtCompressionLevel", Integer.toString(this.nbtCompressionLevel));
         var2.setProperty("shape", var2.getProperty("shape", "circle"));
         var2.setProperty("pattern", var2.getProperty("pattern", "concentric"));
         var2.setProperty("cancelBeforeStart", var2.getProperty("cancelBeforeStart", "true"));
         var2.setProperty("forceLoadExistingChunks", Boolean.toString(this.forceLoadExistingChunks));
         var2.setProperty("chunkyEscPausedFpsLimit", Integer.toString(this.escPausedFpsLimit));

         try (BufferedWriter var3 = Files.newBufferedWriter(var1, StandardCharsets.UTF_8)) {
            var3.write("# PlainCraft Chunky AutoGen\n");
            var3.write("# This file is owned by the Chunky AutoGen menu.\n");
            var2.store(var3, null);
         }
      }

      private void mirrorAutoTune(Path var1) throws IOException {
         JsonObject var2 = readJson(var1);
         var2.addProperty("chunkyAutoGenMode", this.preset.key);
         var2.addProperty("chunkyAutoGenRadiusChunks", this.radiusChunks);
         var2.addProperty("chunkyAutoGenIntervalMinutes", this.intervalMinutes);
         var2.addProperty("chunkyAutoGenMovementThresholdChunks", this.movementThresholdChunks);
         var2.addProperty("chunkyAutoGenTeleportAutoTaskEnabled", this.teleportAutoTaskEnabled);
         var2.addProperty("chunkyAutoGenTeleportRadiusChunks", this.teleportRadiusChunks);
         var2.addProperty("chunkyAutoGenTeleportWorkingCount", this.teleportWorkingCount);
         var2.addProperty("chunkyAutoGenTeleportDistanceThresholdChunks", this.teleportDistanceThresholdChunks);
         var2.addProperty("chunkyAutoGenTeleportCooldownMinutes", this.teleportCooldownMinutes);
         var2.addProperty("chunkyAutoGenForceLoadExistingChunks", this.forceLoadExistingChunks);
         var2.addProperty("chunkyBossBarDisplayMode", this.bossBarDisplayMode.key);
         var2.addProperty("lastChunkyAutoGenMode", this.preset.key);
         var2.addProperty("lastChunkyAutoGenStartupWorkingCount", this.startupWorkingCount);
         var2.addProperty("lastChunkyAutoGenSteadyWorkingCount", this.steadyWorkingCount);
         var2.addProperty("lastChunkyAutoGenStartupRadiusChunks", this.startupRadiusChunks);

         try (BufferedWriter var3 = Files.newBufferedWriter(var1, StandardCharsets.UTF_8)) {
            PlainCraftChunkyAutoGenModMenu.GSON.toJson((JsonElement)var2, var3);
         }
      }

      private static Properties readProperties(Path var0) {
         Properties var1 = new Properties();
         if (!Files.exists(var0)) {
            return var1;
         } else {
            try (BufferedReader var2 = Files.newBufferedReader(var0, StandardCharsets.UTF_8)) {
               var1.load(var2);
            } catch (IOException var7) {
            }

            return var1;
         }
      }

      private static JsonObject readJson(Path var0) {
         if (!Files.exists(var0)) {
            return new JsonObject();
         } else {
            try {
               JsonObject var3;
               try (BufferedReader var1 = Files.newBufferedReader(var0, StandardCharsets.UTF_8)) {
                  JsonElement var2 = JsonParser.parseReader(var1);
                  var3 = var2 != null && var2.isJsonObject() ? var2.getAsJsonObject() : new JsonObject();
               }

               return var3;
            } catch (RuntimeException | IOException var6) {
               return new JsonObject();
            }
         }
      }

      private static boolean getBoolean(Properties var0, String var1, boolean var2) {
         String var3 = var0.getProperty(var1);
         return var3 == null ? var2 : Boolean.parseBoolean(var3.trim());
      }

      private static int getInt(Properties var0, String var1, int var2) {
         String var3 = var0.getProperty(var1);
         if (var3 == null) {
            return var2;
         } else {
            try {
               return Integer.parseInt(var3.trim());
            } catch (NumberFormatException var5) {
               return var2;
            }
         }
      }

      private static boolean getBoolean(JsonObject var0, String var1, boolean var2) {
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

      private static int getInt(JsonObject var0, String var1, int var2) {
         JsonElement var3 = var0.get(var1);
         if (var3 != null && var3.isJsonPrimitive()) {
            try {
               return var3.getAsInt();
            } catch (Throwable var5) {
               return var2;
            }
         } else {
            return var2;
         }
      }

      private static String getString(JsonObject var0, String var1, String var2) {
         JsonElement var3 = var0.get(var1);
         if (var3 != null && var3.isJsonPrimitive()) {
            try {
               return var3.getAsString();
            } catch (Throwable var5) {
               return var2;
            }
         } else {
            return var2;
         }
      }
   }
}
