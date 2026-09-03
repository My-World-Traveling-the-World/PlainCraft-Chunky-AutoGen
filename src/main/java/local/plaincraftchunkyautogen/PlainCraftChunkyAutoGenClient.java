/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.api.ClientModInitializer
 *  net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
 *  net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
 *  net.minecraft.client.KeyMapping
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.gui.screens.Screen
 */
package local.plaincraftchunkyautogen;

import local.plaincraftchunkyautogen.PlainCraftChunkyManualScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class PlainCraftChunkyAutoGenClient
implements ClientModInitializer {
    private static KeyMapping openScreenKey;

    public void onInitializeClient() {
        openScreenKey = KeyBindingHelper.registerKeyBinding((KeyMapping)new KeyMapping("key.plaincraft-chunky-autogen.open_manual_screen", 80, "key.categories.plaincraft"));
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            while (openScreenKey.method_1436()) {
                if (minecraft.field_1724 == null || minecraft.field_1755 != null) continue;
                minecraft.method_1507((Screen)new PlainCraftChunkyManualScreen());
            }
        });
    }

    static void sendCommand(String string) {
        Minecraft minecraft = Minecraft.method_1551();
        if (minecraft == null || minecraft.field_1724 == null || minecraft.field_1724.field_3944 == null) {
            return;
        }
        minecraft.field_1724.field_3944.method_45730(string);
    }
}

