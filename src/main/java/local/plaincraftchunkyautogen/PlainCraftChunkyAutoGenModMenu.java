/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.Gson
 *  com.google.gson.GsonBuilder
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 *  com.terraformersmc.modmenu.api.ConfigScreenFactory
 *  com.terraformersmc.modmenu.api.ModMenuApi
 *  me.shedaniel.clothconfig2.api.AbstractConfigListEntry
 *  me.shedaniel.clothconfig2.api.ConfigBuilder
 *  me.shedaniel.clothconfig2.api.ConfigCategory
 *  me.shedaniel.clothconfig2.api.ConfigEntryBuilder
 *  me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder
 *  net.fabricmc.loader.api.FabricLoader
 *  net.minecraft.client.gui.screens.Screen
 *  net.minecraft.network.chat.Component
 */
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
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PlainCraftChunkyAutoGenModMenu
implements ModMenuApi {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return PlainCraftChunkyAutoGenModMenu::createConfigScreen;
    }

    public Map<String, ConfigScreenFactory<?>> getProvidedConfigScreenFactories() {
        return Map.of("chunky", PlainCraftChunkyAutoGenModMenu::createConfigScreen);
    }

    public static Screen createConfigScreen(Screen screen) {
        Settings settings = Settings.load();
        boolean[] blArray = new boolean[]{settings.enabled()};
        Preset[] presetArray = new Preset[]{settings.preset()};
        int[] nArray = new int[]{settings.radiusChunks()};
        boolean[] blArray2 = new boolean[]{settings.startupAggressive()};
        int[] nArray2 = new int[]{settings.startupRadiusChunks()};
        int[] nArray3 = new int[]{settings.startupWorkingCount()};
        int[] nArray4 = new int[]{settings.steadyWorkingCount()};
        int[] nArray5 = new int[]{settings.intervalMinutes()};
        int[] nArray6 = new int[]{settings.startupDelaySeconds()};
        int[] nArray7 = new int[]{settings.movementThresholdChunks()};
        boolean[] blArray3 = new boolean[]{settings.teleportAutoTaskEnabled()};
        int[] nArray8 = new int[]{settings.teleportRadiusChunks()};
        int[] nArray9 = new int[]{settings.teleportWorkingCount()};
        int[] nArray10 = new int[]{settings.teleportCooldownMinutes()};
        int[] nArray11 = new int[]{settings.teleportDistanceThresholdChunks()};
        boolean[] blArray4 = new boolean[]{settings.forceLoadExistingChunks()};
        BossBarMode[] bossBarModeArray = new BossBarMode[]{settings.bossBarDisplayMode()};
        int[] nArray12 = new int[]{settings.escPausedFpsLimit()};
        ConfigBuilder configBuilder = ConfigBuilder.create().setParentScreen(screen).setTitle(PlainCraftChunkyAutoGenModMenu.text("\u533a\u5757\u9884\u751f\u6210\u914d\u7f6e")).setSavingRunnable(() -> {
            Settings settings = new Settings(blArray[0], presetArray[0], PlainCraftChunkyAutoGenModMenu.clamp(nArray[0], 1, 8192), blArray2[0], PlainCraftChunkyAutoGenModMenu.clamp(nArray2[0], 1, 8192), PlainCraftChunkyAutoGenModMenu.clamp(nArray3[0], 0, 2048), PlainCraftChunkyAutoGenModMenu.clamp(nArray4[0], 0, 2048), PlainCraftChunkyAutoGenModMenu.clamp(nArray5[0], 1, 1440), PlainCraftChunkyAutoGenModMenu.clamp(nArray6[0], 1, 3600), PlainCraftChunkyAutoGenModMenu.clamp(nArray7[0], 0, 8192), blArray3[0], PlainCraftChunkyAutoGenModMenu.clamp(nArray8[0], 1, 8192), PlainCraftChunkyAutoGenModMenu.clamp(nArray9[0], 0, 2048), PlainCraftChunkyAutoGenModMenu.clamp(nArray10[0], 0, 1440), PlainCraftChunkyAutoGenModMenu.clamp(nArray11[0], 1, 8192), blArray4[0], bossBarModeArray[0], PlainCraftChunkyAutoGenModMenu.clamp(nArray12[0], 0, 260));
            settings.save();
            PlainCraftChunkyAutoGen.reloadConfigFromDisk();
            AdaptiveChunkController.reloadEscPausedFpsLimit();
        });
        ConfigEntryBuilder configEntryBuilder = configBuilder.entryBuilder();
        ConfigCategory configCategory = configBuilder.getOrCreateCategory(PlainCraftChunkyAutoGenModMenu.text("\u533a\u5757\u9884\u751f\u6210"));
        configCategory.addEntry((AbstractConfigListEntry)configEntryBuilder.startTextDescription(PlainCraftChunkyAutoGenModMenu.text("\u8fd9\u91cc\u53ea\u4fdd\u5b58 Chunky \u81ea\u52a8\u9884\u751f\u6210\u7684\u53c2\u6570\u3002AutoTune \u5982\u679c\u5b58\u5728\uff0c\u4f1a\u540c\u6b65\u8fd9\u51e0\u9879\uff0c\u9632\u6b62\u4e0b\u6b21\u542f\u52a8\u88ab\u8986\u76d6\u3002")).build());
        configCategory.addEntry((AbstractConfigListEntry)configEntryBuilder.startBooleanToggle(PlainCraftChunkyAutoGenModMenu.text("\u542f\u7528\u81ea\u52a8 Chunky"), blArray[0]).setDefaultValue(true).setTooltip(new Component[]{PlainCraftChunkyAutoGenModMenu.text("\u5173\u95ed\u540e\u4e0d\u518d\u6839\u636e\u73a9\u5bb6\u4f4d\u7f6e\u5b9a\u65f6\u521b\u5efa\u9884\u751f\u6210\u4efb\u52a1\u3002")}).setSaveConsumer(bl -> {
            blArray[0] = bl;
        }).build());
        configCategory.addEntry((AbstractConfigListEntry)configEntryBuilder.startEnumSelector(PlainCraftChunkyAutoGenModMenu.text("\u751f\u6210\u6a21\u5f0f"), Preset.class, (Enum)presetArray[0]).setDefaultValue((Enum)Preset.PLAYABLE).setTooltipSupplier(preset -> Optional.of(new Component[]{PlainCraftChunkyAutoGenModMenu.text(preset.summary), PlainCraftChunkyAutoGenModMenu.text(preset.details())})).setSaveConsumer(preset -> {
            presetArray[0] = preset;
        }).build());
        PlainCraftChunkyAutoGenModMenu.addInt(configCategory, configEntryBuilder, "\u534a\u5f84\uff08\u533a\u5757\uff09", nArray, 64, 1, 8192, "\u5e38\u89c4\u4efb\u52a1\u7684 Chunky \u534a\u5f84\uff1a64 \u533a\u5757\u7ea6\u7b49\u4e8e 1024 \u65b9\u5757\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(configCategory, configEntryBuilder, "\u95f4\u9694\uff08\u5206\u949f\uff09", nArray5, 30, 1, 1440, "\u6bcf\u6b21\u68c0\u67e5\u662f\u5426\u9700\u8981\u91cd\u65b0\u5efa\u7acb\u9884\u751f\u6210\u4efb\u52a1\u7684\u95f4\u9694\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(configCategory, configEntryBuilder, "\u79fb\u52a8\u9608\u503c\uff08\u533a\u5757\uff09", nArray7, 32, 0, 8192, "\u73a9\u5bb6\u6ca1\u6709\u79bb\u5f00\u8fd9\u4e2a\u533a\u5757\u8ddd\u79bb\u65f6\uff0c\u4e0d\u521b\u5efa\u65b0\u4efb\u52a1\u3002");
        configCategory.addEntry((AbstractConfigListEntry)configEntryBuilder.startEnumSelector(PlainCraftChunkyAutoGenModMenu.text("Chunky \u8fdb\u5ea6\u6761\u663e\u793a"), BossBarMode.class, (Enum)bossBarModeArray[0]).setDefaultValue((Enum)BossBarMode.ALWAYS).setTooltipSupplier(bossBarMode -> Optional.of(new Component[]{PlainCraftChunkyAutoGenModMenu.text(bossBarMode.summary)})).setSaveConsumer(bossBarMode -> {
            bossBarModeArray[0] = bossBarMode;
        }).build());
        configCategory.addEntry((AbstractConfigListEntry)configEntryBuilder.startBooleanToggle(PlainCraftChunkyAutoGenModMenu.text("\u8865\u9f50\u73a9\u5bb6\u89c6\u8ddd\u4e0e\u8fdc\u666f\u63a5\u7f1d"), blArray4[0]).setDefaultValue(true).setTooltip(new Component[]{PlainCraftChunkyAutoGenModMenu.text("\u8ba9 Chunky \u4e5f\u5904\u7406\u5df2\u751f\u6210\u533a\u5757\uff0c\u907f\u514d\u771f\u5b9e\u89c6\u8ddd\u8fb9\u7f18\u548c Voxy \u8fdc\u666f\u4e4b\u95f4\u7559\u7a7a\u5e26\u3002")}).setSaveConsumer(bl -> {
            blArray[0] = bl;
        }).build());
        PlainCraftChunkyAutoGenModMenu.addInt(configCategory, configEntryBuilder, "ESC \u6682\u505c\u5e27\u7387\u4e0a\u9650", nArray12, 1, 0, 260, "\u4ec5 Chunky \u8fd0\u884c\u4e14\u6253\u5f00 ESC \u83dc\u5355\u65f6\u751f\u6548\uff1b0 \u8868\u793a\u5b8c\u5168\u4e0d\u9650\u5236\uff0c1 \u4fdd\u6301\u6781\u901f\u6a21\u5f0f\u3002");
        SubCategoryBuilder subCategoryBuilder = configEntryBuilder.startSubCategory(PlainCraftChunkyAutoGenModMenu.text("\u5f00\u5c40\u4efb\u52a1")).setExpanded(false);
        PlainCraftChunkyAutoGenModMenu.addBoolean(subCategoryBuilder, configEntryBuilder, "\u6bcf\u4e2a\u4e16\u754c\u9996\u6b21\u542f\u52a8\u4efb\u52a1", blArray2, true, "\u540c\u4e00\u4e2a\u5b58\u6863\u53ea\u4f1a\u8dd1\u4e00\u6b21\u3002\u9700\u8981\u91cd\u8dd1\u65f6\u5220\u9664\u5b58\u6863\u91cc\u7684 plaincraft-chunky-autogen-startup.properties\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(subCategoryBuilder, configEntryBuilder, "\u5f00\u5c40\u534a\u5f84\uff08\u533a\u5757\uff09", nArray2, 64, 1, 8192, "\u65b0\u4e16\u754c\u9996\u6b21\u8fdb\u5165\u65f6\u4f7f\u7528\u7684\u534a\u5f84\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(subCategoryBuilder, configEntryBuilder, "\u5f00\u5c40\u5de5\u4f5c\u6570", nArray3, presetArray[0].startupWorkingCount, 0, 2048, "0 \u8868\u793a\u4f7f\u7528 Chunky \u9ed8\u8ba4\u5e76\u53d1\u3002\u503c\u8d8a\u5927\u8d8a\u5feb\uff0cCPU \u62a2\u5360\u4e5f\u8d8a\u660e\u663e\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(subCategoryBuilder, configEntryBuilder, "\u5e38\u89c4\u5de5\u4f5c\u6570", nArray4, presetArray[0].steadyWorkingCount, 0, 2048, "\u5f00\u5c40\u540e\u7eed\u4efb\u52a1\u4f7f\u7528\u7684\u5de5\u4f5c\u6570\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(subCategoryBuilder, configEntryBuilder, "\u5f00\u5c40\u5ef6\u8fdf\uff08\u79d2\uff09", nArray6, presetArray[0].startupDelaySeconds, 1, 3600, "\u8fdb\u5165\u5b58\u6863\u540e\u5ef6\u8fdf\u591a\u4e45\u5f00\u59cb\u9996\u6b21\u9884\u751f\u6210\u3002");
        configCategory.addEntry((AbstractConfigListEntry)subCategoryBuilder.build());
        SubCategoryBuilder subCategoryBuilder2 = configEntryBuilder.startSubCategory(PlainCraftChunkyAutoGenModMenu.text("\u4f20\u9001\u548c\u7ef4\u5ea6\u5207\u6362")).setExpanded(false);
        PlainCraftChunkyAutoGenModMenu.addBoolean(subCategoryBuilder2, configEntryBuilder, "\u8de8\u7ef4\u5ea6/\u8fdc\u8ddd\u79bb\u4f20\u9001\u540e\u81ea\u52a8\u9884\u751f\u6210", blArray3, true, "\u9002\u5408 Immersive Gateways \u8fd9\u7c7b\u8de8\u5730\u70b9\u4f20\u9001\u3002\u666e\u901a\u8fd1\u8ddd\u79bb\u79fb\u52a8\u4e0d\u89e6\u53d1\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(subCategoryBuilder2, configEntryBuilder, "\u4f20\u9001\u534a\u5f84\uff08\u533a\u5757\uff09", nArray8, 64, 1, 8192, "\u4f20\u9001\u6216\u5207\u7ef4\u5ea6\u540e\u4ee5\u73a9\u5bb6\u4e3a\u4e2d\u5fc3\u9884\u751f\u6210\u7684\u534a\u5f84\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(subCategoryBuilder2, configEntryBuilder, "\u4f20\u9001\u5de5\u4f5c\u6570", nArray9, 64, 0, 2048, "0 \u8868\u793a\u4f7f\u7528\u5e38\u89c4\u5de5\u4f5c\u6570\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(subCategoryBuilder2, configEntryBuilder, "\u8fdc\u8ddd\u79bb\u5224\u5b9a\uff08\u533a\u5757\uff09", nArray11, 48, 1, 8192, "\u540c\u4e00\u7ef4\u5ea6\u5185\u5355\u6b21\u4f4d\u79fb\u8d85\u8fc7\u8fd9\u4e2a\u8ddd\u79bb\u65f6\u624d\u5f53\u6210\u8fdc\u8ddd\u79bb\u4f20\u9001\u3002");
        PlainCraftChunkyAutoGenModMenu.addInt(subCategoryBuilder2, configEntryBuilder, "\u4f20\u9001\u51b7\u5374\uff08\u5206\u949f\uff09", nArray10, 0, 0, 1440, "0 \u8868\u793a\u65e0\u51b7\u5374\uff0c\u6bcf\u6b21\u7b26\u5408\u6761\u4ef6\u7684\u4f20\u9001\u90fd\u80fd\u7acb\u5373\u521b\u5efa\u4efb\u52a1\u3002");
        configCategory.addEntry((AbstractConfigListEntry)subCategoryBuilder2.build());
        return configBuilder.build();
    }

    private static void addBoolean(SubCategoryBuilder subCategoryBuilder, ConfigEntryBuilder configEntryBuilder, String string, boolean[] blArray, boolean bl2, String string2) {
        subCategoryBuilder.add((AbstractConfigListEntry)configEntryBuilder.startBooleanToggle(PlainCraftChunkyAutoGenModMenu.text(string), blArray[0]).setDefaultValue(bl2).setTooltip(new Component[]{PlainCraftChunkyAutoGenModMenu.text(string2)}).setSaveConsumer(bl -> {
            blArray[0] = bl;
        }).build());
    }

    private static void addInt(ConfigCategory configCategory, ConfigEntryBuilder configEntryBuilder, String string, int[] nArray, int n2, int n3, int n4, String string2) {
        configCategory.addEntry((AbstractConfigListEntry)configEntryBuilder.startIntField(PlainCraftChunkyAutoGenModMenu.text(string), nArray[0]).setDefaultValue(n2).setMin(n3).setMax(n4).setTooltip(new Component[]{PlainCraftChunkyAutoGenModMenu.text(string2)}).setSaveConsumer(n -> {
            nArray[0] = n;
        }).build());
    }

    private static void addInt(SubCategoryBuilder subCategoryBuilder, ConfigEntryBuilder configEntryBuilder, String string, int[] nArray, int n2, int n3, int n4, String string2) {
        subCategoryBuilder.add((AbstractConfigListEntry)configEntryBuilder.startIntField(PlainCraftChunkyAutoGenModMenu.text(string), nArray[0]).setDefaultValue(n2).setMin(n3).setMax(n4).setTooltip(new Component[]{PlainCraftChunkyAutoGenModMenu.text(string2)}).setSaveConsumer(n -> {
            nArray[0] = n;
        }).build());
    }

    private static Component text(String string) {
        return Component.method_43470((String)string);
    }

    private static int clamp(int n, int n2, int n3) {
        return Math.max(n2, Math.min(n3, n));
    }

    private record Settings(boolean enabled, Preset preset, int radiusChunks, boolean startupAggressive, int startupRadiusChunks, int startupWorkingCount, int steadyWorkingCount, int intervalMinutes, int startupDelaySeconds, int movementThresholdChunks, boolean teleportAutoTaskEnabled, int teleportRadiusChunks, int teleportWorkingCount, int teleportCooldownMinutes, int teleportDistanceThresholdChunks, boolean forceLoadExistingChunks, BossBarMode bossBarDisplayMode, int escPausedFpsLimit) {
        private static final String FILE_NAME = "plaincraft-chunky-autogen.properties";

        static Settings load() {
            Path path = FabricLoader.getInstance().getConfigDir();
            Properties properties = Settings.readProperties(path.resolve(FILE_NAME));
            JsonObject jsonObject = Settings.readJson(path.resolve("plaincraft-autotune.json"));
            Preset preset = Preset.fromKey(properties.getProperty("profile", Settings.getString(jsonObject, "chunkyAutoGenMode", "playable")));
            int n = Settings.getInt(jsonObject, "lastChunkyAutoGenStartupWorkingCount", preset.startupWorkingCount);
            int n2 = Settings.getInt(jsonObject, "lastChunkyAutoGenSteadyWorkingCount", preset.steadyWorkingCount);
            return new Settings(Settings.getBoolean(properties, "enabled", true), preset, Settings.getInt(properties, "radiusChunks", Settings.getInt(jsonObject, "chunkyAutoGenRadiusChunks", 64)), Settings.getBoolean(properties, "startupAggressive", true), Settings.getInt(properties, "startupRadiusChunks", Settings.getInt(jsonObject, "lastChunkyAutoGenStartupRadiusChunks", Settings.getInt(jsonObject, "chunkyAutoGenRadiusChunks", 64))), Settings.getInt(properties, "startupWorkingCount", n), Settings.getInt(properties, "steadyWorkingCount", n2), Settings.getInt(properties, "intervalMinutes", Settings.getInt(jsonObject, "chunkyAutoGenIntervalMinutes", 30)), Settings.getInt(properties, "startupDelaySeconds", preset.startupDelaySeconds), Settings.getInt(properties, "movementThresholdChunks", Settings.getInt(jsonObject, "chunkyAutoGenMovementThresholdChunks", 32)), Settings.getBoolean(properties, "teleportAutoTaskEnabled", Settings.getBoolean(jsonObject, "chunkyAutoGenTeleportAutoTaskEnabled", true)), Settings.getInt(properties, "teleportRadiusChunks", Settings.getInt(jsonObject, "chunkyAutoGenTeleportRadiusChunks", 64)), Settings.getInt(properties, "teleportWorkingCount", Settings.getInt(jsonObject, "chunkyAutoGenTeleportWorkingCount", n2)), Settings.getInt(properties, "teleportCooldownMinutes", Settings.getInt(jsonObject, "chunkyAutoGenTeleportCooldownMinutes", 0)), Settings.getInt(properties, "teleportDistanceThresholdChunks", Settings.getInt(jsonObject, "chunkyAutoGenTeleportDistanceThresholdChunks", 48)), Settings.getBoolean(properties, "forceLoadExistingChunks", Settings.getBoolean(jsonObject, "chunkyAutoGenForceLoadExistingChunks", true)), BossBarMode.fromKey(properties.getProperty("bossBarDisplayMode", Settings.getString(jsonObject, "chunkyBossBarDisplayMode", "always"))), PlainCraftChunkyAutoGenModMenu.clamp(Settings.getInt(properties, "chunkyEscPausedFpsLimit", 1), 0, 260));
        }

        void save() {
            Path path = FabricLoader.getInstance().getConfigDir();
            try {
                Files.createDirectories(path, new FileAttribute[0]);
                this.saveProperties(path.resolve(FILE_NAME));
                this.mirrorAutoTune(path.resolve("plaincraft-autotune.json"));
            }
            catch (IOException iOException) {
                throw new IllegalStateException("Failed to save PlainCraft Chunky AutoGen config", iOException);
            }
        }

        private void saveProperties(Path path) throws IOException {
            Properties properties = Settings.readProperties(path);
            properties.setProperty("enabled", Boolean.toString(this.enabled));
            properties.setProperty("profile", this.preset.key);
            properties.setProperty("radiusChunks", Integer.toString(this.radiusChunks));
            properties.setProperty("startupAggressive", Boolean.toString(this.startupAggressive));
            properties.setProperty("startupRadiusChunks", Integer.toString(this.startupRadiusChunks));
            properties.setProperty("startupWorkingCount", Integer.toString(this.startupWorkingCount));
            properties.setProperty("steadyWorkingCount", Integer.toString(this.steadyWorkingCount));
            properties.setProperty("intervalMinutes", Integer.toString(this.intervalMinutes));
            properties.setProperty("startupDelaySeconds", Integer.toString(this.startupDelaySeconds));
            properties.setProperty("emptyPlayerRetrySeconds", properties.getProperty("emptyPlayerRetrySeconds", "2"));
            properties.setProperty("movementThresholdChunks", Integer.toString(this.movementThresholdChunks));
            properties.setProperty("teleportAutoTaskEnabled", Boolean.toString(this.teleportAutoTaskEnabled));
            properties.setProperty("teleportRadiusChunks", Integer.toString(this.teleportRadiusChunks));
            properties.setProperty("teleportWorkingCount", Integer.toString(this.teleportWorkingCount));
            properties.setProperty("teleportCooldownMinutes", Integer.toString(this.teleportCooldownMinutes));
            properties.setProperty("teleportDistanceThresholdChunks", Integer.toString(this.teleportDistanceThresholdChunks));
            properties.setProperty("bossBarDisplayMode", this.bossBarDisplayMode.key);
            properties.setProperty("shape", properties.getProperty("shape", "circle"));
            properties.setProperty("pattern", properties.getProperty("pattern", "concentric"));
            properties.setProperty("cancelBeforeStart", properties.getProperty("cancelBeforeStart", "true"));
            properties.setProperty("forceLoadExistingChunks", Boolean.toString(this.forceLoadExistingChunks));
            properties.setProperty("chunkyEscPausedFpsLimit", Integer.toString(this.escPausedFpsLimit));
            try (BufferedWriter bufferedWriter = Files.newBufferedWriter(path, StandardCharsets.UTF_8, new OpenOption[0]);){
                bufferedWriter.write("# PlainCraft Chunky AutoGen\n");
                bufferedWriter.write("# This file is owned by the Chunky AutoGen menu.\n");
                properties.store(bufferedWriter, null);
            }
        }

        private void mirrorAutoTune(Path path) throws IOException {
            JsonObject jsonObject = Settings.readJson(path);
            jsonObject.addProperty("chunkyAutoGenMode", this.preset.key);
            jsonObject.addProperty("chunkyAutoGenRadiusChunks", (Number)this.radiusChunks);
            jsonObject.addProperty("chunkyAutoGenIntervalMinutes", (Number)this.intervalMinutes);
            jsonObject.addProperty("chunkyAutoGenMovementThresholdChunks", (Number)this.movementThresholdChunks);
            jsonObject.addProperty("chunkyAutoGenTeleportAutoTaskEnabled", Boolean.valueOf(this.teleportAutoTaskEnabled));
            jsonObject.addProperty("chunkyAutoGenTeleportRadiusChunks", (Number)this.teleportRadiusChunks);
            jsonObject.addProperty("chunkyAutoGenTeleportWorkingCount", (Number)this.teleportWorkingCount);
            jsonObject.addProperty("chunkyAutoGenTeleportDistanceThresholdChunks", (Number)this.teleportDistanceThresholdChunks);
            jsonObject.addProperty("chunkyAutoGenTeleportCooldownMinutes", (Number)this.teleportCooldownMinutes);
            jsonObject.addProperty("chunkyAutoGenForceLoadExistingChunks", Boolean.valueOf(this.forceLoadExistingChunks));
            jsonObject.addProperty("chunkyBossBarDisplayMode", this.bossBarDisplayMode.key);
            jsonObject.addProperty("lastChunkyAutoGenMode", this.preset.key);
            jsonObject.addProperty("lastChunkyAutoGenStartupWorkingCount", (Number)this.startupWorkingCount);
            jsonObject.addProperty("lastChunkyAutoGenSteadyWorkingCount", (Number)this.steadyWorkingCount);
            jsonObject.addProperty("lastChunkyAutoGenStartupRadiusChunks", (Number)this.startupRadiusChunks);
            try (BufferedWriter bufferedWriter = Files.newBufferedWriter(path, StandardCharsets.UTF_8, new OpenOption[0]);){
                GSON.toJson((JsonElement)jsonObject, (Appendable)bufferedWriter);
            }
        }

        private static Properties readProperties(Path path) {
            Properties properties = new Properties();
            if (!Files.exists(path, new LinkOption[0])) {
                return properties;
            }
            try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
                properties.load(bufferedReader);
            }
            catch (IOException iOException) {
                // empty catch block
            }
            return properties;
        }

        private static JsonObject readJson(Path path) {
            JsonObject jsonObject;
            block9: {
                if (!Files.exists(path, new LinkOption[0])) {
                    return new JsonObject();
                }
                BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
                try {
                    JsonElement jsonElement = JsonParser.parseReader((Reader)bufferedReader);
                    JsonObject jsonObject2 = jsonObject = jsonElement != null && jsonElement.isJsonObject() ? jsonElement.getAsJsonObject() : new JsonObject();
                    if (bufferedReader == null) break block9;
                }
                catch (Throwable throwable) {
                    try {
                        if (bufferedReader != null) {
                            try {
                                bufferedReader.close();
                            }
                            catch (Throwable throwable2) {
                                throwable.addSuppressed(throwable2);
                            }
                        }
                        throw throwable;
                    }
                    catch (Throwable throwable3) {
                        return new JsonObject();
                    }
                }
                bufferedReader.close();
            }
            return jsonObject;
        }

        private static boolean getBoolean(Properties properties, String string, boolean bl) {
            String string2 = properties.getProperty(string);
            return string2 == null ? bl : Boolean.parseBoolean(string2.trim());
        }

        private static int getInt(Properties properties, String string, int n) {
            String string2 = properties.getProperty(string);
            if (string2 == null) {
                return n;
            }
            try {
                return Integer.parseInt(string2.trim());
            }
            catch (NumberFormatException numberFormatException) {
                return n;
            }
        }

        private static boolean getBoolean(JsonObject jsonObject, String string, boolean bl) {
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

        private static int getInt(JsonObject jsonObject, String string, int n) {
            JsonElement jsonElement = jsonObject.get(string);
            if (jsonElement == null || !jsonElement.isJsonPrimitive()) {
                return n;
            }
            try {
                return jsonElement.getAsInt();
            }
            catch (Throwable throwable) {
                return n;
            }
        }

        private static String getString(JsonObject jsonObject, String string, String string2) {
            JsonElement jsonElement = jsonObject.get(string);
            if (jsonElement == null || !jsonElement.isJsonPrimitive()) {
                return string2;
            }
            try {
                return jsonElement.getAsString();
            }
            catch (Throwable throwable) {
                return string2;
            }
        }
    }

    private static enum Preset {
        PLAYABLE("playable", "\u6e29\u548c", "\u4f4e\u5360\u7528\uff0c\u9002\u5408\u8fb9\u73a9\u8fb9\u6162\u6162\u9884\u751f\u6210\u3002", 96, 64, 45),
        BALANCED("balanced", "\u7a0d\u5feb", "\u901f\u5ea6\u66f4\u9ad8\uff0c\u8dd1\u56fe\u65f6\u4ecd\u5c3d\u91cf\u7559\u51fa\u64cd\u4f5c\u4f59\u91cf\u3002", 128, 96, 30),
        AGGRESSIVE("aggressive", "\u6fc0\u8fdb", "\u4f18\u5148\u751f\u6210\u901f\u5ea6\uff0c\u521b\u5efa\u98de\u884c\u6216\u9ad8 CPU \u5360\u7528\u65f6\u53ef\u80fd\u5361\u987f\u3002", 192, 128, 20);

        final String key;
        final String label;
        final String summary;
        final int startupWorkingCount;
        final int steadyWorkingCount;
        final int startupDelaySeconds;

        private Preset(String string2, String string3, String string4, int n2, int n3, int n4) {
            this.key = string2;
            this.label = string3;
            this.summary = string4;
            this.startupWorkingCount = n2;
            this.steadyWorkingCount = n3;
            this.startupDelaySeconds = n4;
        }

        String details() {
            return "\u5f00\u5c40\u5de5\u4f5c\u6570 " + this.startupWorkingCount + "\uff0c\u5e38\u89c4\u5de5\u4f5c\u6570 " + this.steadyWorkingCount + "\uff0c\u5ef6\u8fdf " + this.startupDelaySeconds + "\u79d2\u3002";
        }

        static Preset fromKey(String string) {
            if (string != null) {
                for (Preset preset : Preset.values()) {
                    if (!preset.key.equalsIgnoreCase(string) && !preset.name().equalsIgnoreCase(string)) continue;
                    return preset;
                }
            }
            return PLAYABLE;
        }

        public String toString() {
            return this.label;
        }
    }

    private static enum BossBarMode {
        ALWAYS("always", "\u603b\u662f\u663e\u793a", "\u6e38\u73a9\u754c\u9762\u9876\u90e8\u4e00\u76f4\u663e\u793a Chunky \u8fdb\u5ea6\u6761\u3002"),
        INVENTORY("inventory", "\u6253\u5f00\u80cc\u5305\u65f6\u663e\u793a", "\u5e73\u65f6\u9690\u85cf\uff0c\u6253\u5f00\u80cc\u5305\u65f6\u663e\u793a\u8fdb\u5ea6\u3002"),
        HIDDEN("hidden", "\u9690\u85cf", "\u9690\u85cf Chunky \u9876\u90e8\u8fdb\u5ea6\u6761\u3002");

        final String key;
        final String label;
        final String summary;

        private BossBarMode(String string2, String string3, String string4) {
            this.key = string2;
            this.label = string3;
            this.summary = string4;
        }

        static BossBarMode fromKey(String string) {
            if (string != null) {
                for (BossBarMode bossBarMode : BossBarMode.values()) {
                    if (!bossBarMode.key.equalsIgnoreCase(string) && !bossBarMode.name().equalsIgnoreCase(string)) continue;
                    return bossBarMode;
                }
            }
            return ALWAYS;
        }

        public String toString() {
            return this.label;
        }
    }
}

