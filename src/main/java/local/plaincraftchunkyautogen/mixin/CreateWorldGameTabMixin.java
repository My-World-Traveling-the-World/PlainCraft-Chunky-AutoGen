package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PlainCraftChunkyAutoGenModMenu;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.minecraft.class_525$class_8093"}
)
public abstract class CreateWorldGameTabMixin extends GridLayoutTab {
   protected CreateWorldGameTabMixin(Component var1) {
      super(var1);
   }

   @Inject(
      method = {"<init>"},
      at = {@At("TAIL")},
      require = 0
   )
   private void plaincraft$addChunkyAutoGenButton(CallbackInfo var1) {
      Button var2 = Button.builder(Component.literal("区块预生成配置"), var0 -> plaincraft$openChunkyAutoGenConfigScreen()).width(210).build();
      int var3 = SharedConstants.getCurrentVersion().isStable() ? 5 : 6;
      LayoutSettings var4 = this.layout.newCellSettings().alignHorizontallyCenter();
      this.layout.addChild(var2, var3, 0, var4);
   }

   private static void plaincraft$openChunkyAutoGenConfigScreen() {
      Minecraft var0 = Minecraft.getInstance();
      if (var0 != null) {
         Screen var1 = var0.screen;
         if (var1 != null) {
            var0.setScreen(PlainCraftChunkyAutoGenModMenu.createConfigScreen(var1));
         }
      }
   }
}
