/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.loader.api.FabricLoader
 *  net.minecraft.client.gui.GuiGraphics
 *  net.minecraft.client.gui.components.Button
 *  net.minecraft.client.gui.components.EditBox
 *  net.minecraft.client.gui.components.events.GuiEventListener
 *  net.minecraft.client.gui.screens.Screen
 *  net.minecraft.network.chat.Component
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Properties;
import local.plaincraftchunkyautogen.PlainCraftChunkyAutoGenClient;
import local.plaincraftchunkyautogen.PlainCraftChunkyProgress;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PlainCraftChunkyManualScreen
extends Screen {
    private static final Preset[] PRESETS = Preset.values();
    private static final String[] LABELS = new String[]{"\u5f00\u542f/\u5173\u95ed", "\u534a\u5f84\uff08\u533a\u5757\uff09", "\u6a21\u5f0f"};
    private static final int CONTROL_WIDTH = 140;
    private static final int MIN_CONTROL_WIDTH = 120;
    private static final int BUTTON_HEIGHT = 20;
    private static final int ROW_GAP = 26;
    private static final int EDGE_MARGIN = 24;
    private static final int COLUMN_GAP = 12;
    private EditBox radiusField;
    private Button actionButton;
    private Button modeButton;
    private Button backButton;
    private Button doneButton;
    private int radiusChunks = PlainCraftChunkyManualScreen.loadDefaultRadius();
    private int presetIndex = 0;
    private boolean startAction = true;

    public PlainCraftChunkyManualScreen() {
        super(PlainCraftChunkyManualScreen.text("Chunky \u9884\u751f\u6210\u63a7\u5236"));
    }

    protected void method_25426() {
        this.startAction = !PlainCraftChunkyProgress.current().active();
        int n = this.controlX();
        int n2 = this.controlsTop();
        int n3 = this.controlWidth();
        this.actionButton = Button.method_46430((Component)PlainCraftChunkyManualScreen.text("\u5f00\u542f"), button -> {
            this.startAction = !this.startAction;
            this.updateButtonLabels();
        }).method_46434(n, n2, n3, 20).method_46431();
        this.method_25429((GuiEventListener)this.actionButton);
        this.radiusField = new EditBox(this.field_22793, n, n2 + 26, n3, 20, PlainCraftChunkyManualScreen.text("\u534a\u5f84"));
        this.radiusField.method_1880(4);
        this.radiusField.method_1890(string -> string.isEmpty() || string.matches("\\d{0,4}"));
        this.radiusField.method_1852(Integer.toString(this.radiusChunks));
        this.radiusField.method_1863(string -> {
            this.radiusChunks = PlainCraftChunkyManualScreen.parseRadius(string, this.radiusChunks);
        });
        this.method_25429((GuiEventListener)this.radiusField);
        this.modeButton = Button.method_46430((Component)PlainCraftChunkyManualScreen.text(this.currentPreset().displayName), button -> {
            this.radiusChunks = PlainCraftChunkyManualScreen.parseRadius(this.radiusField.method_1882(), this.radiusChunks);
            this.presetIndex = (this.presetIndex + 1) % PRESETS.length;
            this.updateButtonLabels();
        }).method_46434(n, n2 + 52, n3, 20).method_46431();
        this.method_25429((GuiEventListener)this.modeButton);
        int n4 = this.field_22790 - 28;
        int n5 = (n3 - 10) / 2;
        this.backButton = Button.method_46430((Component)PlainCraftChunkyManualScreen.text("\u8fd4\u56de"), button -> this.method_25419()).method_46434(n, n4, n5, 20).method_46431();
        this.method_25429((GuiEventListener)this.backButton);
        this.doneButton = Button.method_46430((Component)PlainCraftChunkyManualScreen.text("\u5b8c\u6210"), button -> this.applySelectedAction()).method_46434(n + n5 + 10, n4, n5, 20).method_46431();
        this.method_25429((GuiEventListener)this.doneButton);
        this.updateButtonLabels();
    }

    public void method_25394(GuiGraphics guiGraphics, int n, int n2, float f) {
        this.method_25420(guiGraphics, n, n2, f);
        String string = "Chunky \u9884\u751f\u6210\u63a7\u5236";
        int n3 = this.field_22793.method_1727(string);
        guiGraphics.method_27534(this.field_22793, PlainCraftChunkyManualScreen.text(string), this.field_22789 / 2 - n3 / 2, 20, -1);
        int n4 = this.controlsTop();
        this.drawLabel(guiGraphics, LABELS[0], n4 + 6);
        this.drawLabel(guiGraphics, LABELS[1], n4 + 26 + 6);
        this.drawLabel(guiGraphics, LABELS[2], n4 + 52 + 6);
        this.drawCenteredText(guiGraphics, "\u8fd4\u56de\u4e0d\u505a\u4efb\u4f55\u4fee\u6539\uff0c\u5b8c\u6210\u624d\u4f1a\u6267\u884c\u4fee\u6539", this.field_22790 - 48, -4671304);
        this.renderControls(guiGraphics, n, n2, f);
    }

    public boolean method_25422() {
        return true;
    }

    private void drawLabel(GuiGraphics guiGraphics, String string, int n) {
        guiGraphics.method_27534(this.field_22793, PlainCraftChunkyManualScreen.text(string), this.layoutLeft(), n, -2039584);
    }

    private void drawCenteredText(GuiGraphics guiGraphics, String string, int n, int n2) {
        int n3 = this.field_22789 / 2 - this.field_22793.method_1727(string) / 2;
        guiGraphics.method_27534(this.field_22793, PlainCraftChunkyManualScreen.text(string), n3, n, n2);
    }

    private void renderControls(GuiGraphics guiGraphics, int n, int n2, float f) {
        if (this.actionButton != null) {
            this.actionButton.method_25394(guiGraphics, n, n2, f);
        }
        if (this.radiusField != null) {
            this.radiusField.method_25394(guiGraphics, n, n2, f);
        }
        if (this.modeButton != null) {
            this.modeButton.method_25394(guiGraphics, n, n2, f);
        }
        if (this.backButton != null) {
            this.backButton.method_25394(guiGraphics, n, n2, f);
        }
        if (this.doneButton != null) {
            this.doneButton.method_25394(guiGraphics, n, n2, f);
        }
    }

    private void applySelectedAction() {
        if (!this.startAction) {
            PlainCraftChunkyAutoGenClient.sendCommand("plaincraftchunky cancel");
            PlainCraftChunkyProgress.markTaskCancelled();
            this.method_25419();
            return;
        }
        int n = PlainCraftChunkyManualScreen.parseRadius(this.radiusField.method_1882(), 64);
        this.radiusChunks = Math.max(1, Math.min(8192, n));
        this.radiusField.method_1852(Integer.toString(this.radiusChunks));
        int n2 = this.currentPreset().workingCount;
        PlainCraftChunkyProgress.markTaskSubmitted(this.radiusChunks, n2);
        PlainCraftChunkyAutoGenClient.sendCommand("plaincraftchunky start " + this.radiusChunks + " " + n2);
        this.method_25419();
    }

    private void updateButtonLabels() {
        if (this.modeButton != null) {
            this.modeButton.method_25355(PlainCraftChunkyManualScreen.text(this.currentPreset().displayName));
        }
        if (this.actionButton != null) {
            this.actionButton.method_25355(PlainCraftChunkyManualScreen.text(this.startAction ? "\u5f00\u542f" : "\u5173\u95ed"));
        }
    }

    private int controlsTop() {
        return Math.max(58, this.field_22790 / 2 - 38);
    }

    private int layoutLeft() {
        int n = this.labelWidth() + 12 + this.controlWidth();
        return Math.max(24, this.field_22789 / 2 - n / 2);
    }

    private int controlX() {
        return this.layoutLeft() + this.labelWidth() + 12;
    }

    private int controlWidth() {
        int n = this.field_22789 - 48 - this.labelWidth() - 12;
        return Math.max(120, Math.min(140, n));
    }

    private int labelWidth() {
        int n = 0;
        for (String string : LABELS) {
            n = Math.max(n, this.field_22793.method_1727(string));
        }
        return n;
    }

    private Preset currentPreset() {
        return PRESETS[this.presetIndex];
    }

    private static int parseRadius(String string, int n) {
        try {
            return Math.max(1, Math.min(8192, Integer.parseInt(string.trim())));
        }
        catch (RuntimeException runtimeException) {
            return n;
        }
    }

    private static int loadDefaultRadius() {
        int n;
        block9: {
            Path path = FabricLoader.getInstance().getConfigDir().resolve("plaincraft-chunky-autogen.properties");
            if (!Files.exists(path, new LinkOption[0])) {
                return 64;
            }
            Properties properties = new Properties();
            BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
            try {
                properties.load(bufferedReader);
                n = PlainCraftChunkyManualScreen.parseRadius(properties.getProperty("radiusChunks", "64"), 64);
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
                    return 64;
                }
            }
            ((Reader)bufferedReader).close();
        }
        return n;
    }

    private static Component text(String string) {
        return Component.method_43470((String)string);
    }

    private static enum Preset {
        PLAYABLE("\u6e29\u548c", 64),
        FAST("\u6781\u901f", 128),
        AGGRESSIVE("\u6fc0\u8fdb", 192);

        final String displayName;
        final int workingCount;

        private Preset(String string2, int n2) {
            this.displayName = string2;
            this.workingCount = n2;
        }
    }
}

