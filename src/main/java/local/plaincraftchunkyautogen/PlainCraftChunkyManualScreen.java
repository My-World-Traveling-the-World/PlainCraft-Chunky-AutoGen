package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PlainCraftChunkyManualScreen extends Screen {
   private static final PlainCraftChunkyManualScreen.Preset[] PRESETS = PlainCraftChunkyManualScreen.Preset.values();
   private static final String[] LABELS = new String[]{"开启/关闭", "半径（区块）", "模式"};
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
   private int radiusChunks = loadDefaultRadius();
   private int presetIndex = 0;
   private boolean startAction = true;

   public PlainCraftChunkyManualScreen() {
      super(text("Chunky 预生成控制"));
   }

   @Override
   protected void init() {
      this.startAction = !PlainCraftChunkyProgress.current().active();
      int var1 = this.controlX();
      int var2 = this.controlsTop();
      int var3 = this.controlWidth();
      this.actionButton = Button.builder(text("开启"), var1x -> {
         this.startAction = !this.startAction;
         this.updateButtonLabels();
      }).bounds(var1, var2, var3, 20).build();
      this.addWidget(this.actionButton);
      this.radiusField = new EditBox(this.font, var1, var2 + 26, var3, 20, text("半径"));
      this.radiusField.setMaxLength(4);
      this.radiusField.setFilter(var0 -> var0.isEmpty() || var0.matches("\\d{0,4}"));
      this.radiusField.setValue(Integer.toString(this.radiusChunks));
      this.radiusField.setResponder(var1x -> this.radiusChunks = parseRadius(var1x, this.radiusChunks));
      this.addWidget(this.radiusField);
      this.modeButton = Button.builder(text(this.currentPreset().displayName), var1x -> {
         this.radiusChunks = parseRadius(this.radiusField.getValue(), this.radiusChunks);
         this.presetIndex = (this.presetIndex + 1) % PRESETS.length;
         this.updateButtonLabels();
      }).bounds(var1, var2 + 52, var3, 20).build();
      this.addWidget(this.modeButton);
      int var4 = this.height - 28;
      int var5 = (var3 - 10) / 2;
      this.backButton = Button.builder(text("返回"), var1x -> this.onClose()).bounds(var1, var4, var5, 20).build();
      this.addWidget(this.backButton);
      this.doneButton = Button.builder(text("完成"), var1x -> this.applySelectedAction()).bounds(var1 + var5 + 10, var4, var5, 20).build();
      this.addWidget(this.doneButton);
      this.updateButtonLabels();
   }

   @Override
   public void render(GuiGraphics var1, int var2, int var3, float var4) {
      this.renderBackground(var1, var2, var3, var4);
      String var5 = "Chunky 预生成控制";
      int var6 = this.font.width(var5);
      var1.drawCenteredString(this.font, text(var5), this.width / 2 - var6 / 2, 20, -1);
      int var7 = this.controlsTop();
      this.drawLabel(var1, LABELS[0], var7 + 6);
      this.drawLabel(var1, LABELS[1], var7 + 26 + 6);
      this.drawLabel(var1, LABELS[2], var7 + 52 + 6);
      this.drawCenteredText(var1, "返回不做任何修改，完成才会执行修改", this.height - 48, -4671304);
      this.renderControls(var1, var2, var3, var4);
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return true;
   }

   private void drawLabel(GuiGraphics var1, String var2, int var3) {
      var1.drawCenteredString(this.font, text(var2), this.layoutLeft(), var3, -2039584);
   }

   private void drawCenteredText(GuiGraphics var1, String var2, int var3, int var4) {
      int var5 = this.width / 2 - this.font.width(var2) / 2;
      var1.drawCenteredString(this.font, text(var2), var5, var3, var4);
   }

   private void renderControls(GuiGraphics var1, int var2, int var3, float var4) {
      if (this.actionButton != null) {
         this.actionButton.render(var1, var2, var3, var4);
      }

      if (this.radiusField != null) {
         this.radiusField.render(var1, var2, var3, var4);
      }

      if (this.modeButton != null) {
         this.modeButton.render(var1, var2, var3, var4);
      }

      if (this.backButton != null) {
         this.backButton.render(var1, var2, var3, var4);
      }

      if (this.doneButton != null) {
         this.doneButton.render(var1, var2, var3, var4);
      }
   }

   private void applySelectedAction() {
      if (!this.startAction) {
         PlainCraftChunkyAutoGenClient.sendCommand("plaincraftchunky cancel");
         PlainCraftChunkyProgress.markTaskCancelled();
         this.onClose();
      } else {
         int var1 = parseRadius(this.radiusField.getValue(), 64);
         this.radiusChunks = Math.max(1, Math.min(8192, var1));
         this.radiusField.setValue(Integer.toString(this.radiusChunks));
         int var2 = this.currentPreset().workingCount;
         PlainCraftChunkyProgress.markTaskSubmitted(this.radiusChunks, var2);
         PlainCraftChunkyAutoGenClient.sendCommand("plaincraftchunky start " + this.radiusChunks + " " + var2);
         this.onClose();
      }
   }

   private void updateButtonLabels() {
      if (this.modeButton != null) {
         this.modeButton.setMessage(text(this.currentPreset().displayName));
      }

      if (this.actionButton != null) {
         this.actionButton.setMessage(text(this.startAction ? "开启" : "关闭"));
      }
   }

   private int controlsTop() {
      return Math.max(58, this.height / 2 - 38);
   }

   private int layoutLeft() {
      int var1 = this.labelWidth() + 12 + this.controlWidth();
      return Math.max(24, this.width / 2 - var1 / 2);
   }

   private int controlX() {
      return this.layoutLeft() + this.labelWidth() + 12;
   }

   private int controlWidth() {
      int var1 = this.width - 48 - this.labelWidth() - 12;
      return Math.max(120, Math.min(140, var1));
   }

   private int labelWidth() {
      int var1 = 0;

      for (String var5 : LABELS) {
         var1 = Math.max(var1, this.font.width(var5));
      }

      return var1;
   }

   private PlainCraftChunkyManualScreen.Preset currentPreset() {
      return PRESETS[this.presetIndex];
   }

   private static int parseRadius(String var0, int var1) {
      try {
         return Math.max(1, Math.min(8192, Integer.parseInt(var0.trim())));
      } catch (RuntimeException var3) {
         return var1;
      }
   }

   private static int loadDefaultRadius() {
      Path var0 = FabricLoader.getInstance().getConfigDir().resolve("plaincraft-chunky-autogen.properties");
      if (!Files.exists(var0)) {
         return 64;
      } else {
         Properties var1 = new Properties();

         try {
            int var3;
            try (BufferedReader var2 = Files.newBufferedReader(var0, StandardCharsets.UTF_8)) {
               var1.load(var2);
               var3 = parseRadius(var1.getProperty("radiusChunks", "64"), 64);
            }

            return var3;
         } catch (IOException var7) {
            return 64;
         }
      }
   }

   private static Component text(String var0) {
      return Component.literal(var0);
   }

   private static enum Preset {
      PLAYABLE("温和", 64),
      FAST("极速", 128),
      AGGRESSIVE("激进", 192);

      final String displayName;
      final int workingCount;

      private Preset(String nullxx, int nullxxx) {
         this.displayName = nullxx;
         this.workingCount = nullxxx;
      }
   }
}
