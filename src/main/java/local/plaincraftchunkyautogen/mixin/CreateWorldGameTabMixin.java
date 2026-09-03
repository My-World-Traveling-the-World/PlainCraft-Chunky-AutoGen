/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.SharedConstants
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.gui.components.Button
 *  net.minecraft.client.gui.components.tabs.GridLayoutTab
 *  net.minecraft.client.gui.layouts.LayoutElement
 *  net.minecraft.client.gui.layouts.LayoutSettings
 *  net.minecraft.client.gui.screens.Screen
 *  net.minecraft.network.chat.Component
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.PlainCraftChunkyAutoGenModMenu;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets={"net.minecraft.class_525$class_8093"})
public abstract class CreateWorldGameTabMixin
extends GridLayoutTab {
    protected CreateWorldGameTabMixin(Component component) {
        super(component);
    }

    @Inject(method={"<init>"}, at={@At(value="TAIL")}, require=0)
    private void plaincraft$addChunkyAutoGenButton(CallbackInfo callbackInfo) {
        Button button2 = Button.method_46430((Component)Component.method_43470((String)"\u533a\u5757\u9884\u751f\u6210\u914d\u7f6e"), button -> CreateWorldGameTabMixin.plaincraft$openChunkyAutoGenConfigScreen()).method_46432(210).method_46431();
        int n = SharedConstants.method_16673().method_48022() ? 5 : 6;
        LayoutSettings layoutSettings = this.field_42139.method_46457().method_46467();
        this.field_42139.method_46455((LayoutElement)button2, n, 0, layoutSettings);
    }

    private static void plaincraft$openChunkyAutoGenConfigScreen() {
        Minecraft minecraft = Minecraft.method_1551();
        if (minecraft == null) {
            return;
        }
        Screen screen = minecraft.field_1755;
        if (screen != null) {
            minecraft.method_1507(PlainCraftChunkyAutoGenModMenu.createConfigScreen(screen));
        }
    }
}

