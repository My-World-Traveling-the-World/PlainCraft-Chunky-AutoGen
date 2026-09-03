/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.loader.api.FabricLoader
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.gui.components.LerpingBossEvent
 *  net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import local.plaincraftchunkyautogen.PlainCraftChunkyManualScreen;
import local.plaincraftchunkyautogen.PlainCraftChunkyProgress;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public final class PlainCraftChunkyBossBarConfig {
    private static final String FILE_NAME = "plaincraft-chunky-autogen.properties";
    private static final long RELOAD_INTERVAL_MILLIS = 1000L;
    private static volatile DisplayMode cachedMode = DisplayMode.ALWAYS;
    private static volatile long lastLoadMillis;

    private PlainCraftChunkyBossBarConfig() {
    }

    public static boolean shouldRenderChunkyBossBars() {
        DisplayMode displayMode = PlainCraftChunkyBossBarConfig.currentMode();
        if (displayMode == DisplayMode.ALWAYS) {
            return true;
        }
        if (displayMode == DisplayMode.HIDDEN) {
            return false;
        }
        Minecraft minecraft = Minecraft.method_1551();
        return minecraft != null && (minecraft.field_1755 instanceof AbstractContainerScreen || minecraft.field_1755 instanceof PlainCraftChunkyManualScreen);
    }

    public static boolean isChunkyBossBar(LerpingBossEvent lerpingBossEvent) {
        return PlainCraftChunkyProgress.isChunkyBossBar(lerpingBossEvent);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    private static DisplayMode currentMode() {
        long l = System.currentTimeMillis();
        if (l - lastLoadMillis <= 1000L) return cachedMode;
        Class<PlainCraftChunkyBossBarConfig> clazz = PlainCraftChunkyBossBarConfig.class;
        synchronized (PlainCraftChunkyBossBarConfig.class) {
            if (l - lastLoadMillis <= 1000L) return cachedMode;
            cachedMode = PlainCraftChunkyBossBarConfig.loadMode();
            lastLoadMillis = l;
            // ** MonitorExit[var2_1] (shouldn't be in output)
            return cachedMode;
        }
    }

    private static DisplayMode loadMode() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        if (!Files.exists(path, new LinkOption[0])) {
            return DisplayMode.ALWAYS;
        }
        Properties properties = new Properties();
        try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
            properties.load(bufferedReader);
        }
        catch (IOException iOException) {
            return DisplayMode.ALWAYS;
        }
        return DisplayMode.fromKey(properties.getProperty("bossBarDisplayMode", "always"));
    }

    private static enum DisplayMode {
        ALWAYS,
        INVENTORY,
        HIDDEN;


        static DisplayMode fromKey(String string) {
            String string2;
            return switch (string2 = string == null ? "" : string.trim().toLowerCase(Locale.ROOT)) {
                case "always" -> ALWAYS;
                case "hidden", "never" -> HIDDEN;
                default -> INVENTORY;
            };
        }
    }
}

