package local.plaincraftchunkyautogen;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class PlainCraftChunkyAutoGenClient implements ClientModInitializer {
   private static KeyMapping openScreenKey;

   @Override
   public void onInitializeClient() {
      ClientPlayNetworking.registerGlobalReceiver(ChunkyMenuProtocol.Reply.TYPE, (reply, context) -> {
         if (context.client().screen instanceof PlainCraftChunkyManualScreen menu) menu.receive(reply);
      });
      openScreenKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.plaincraft-chunky-autogen.open_manual_screen", 80, "key.categories.plaincraft"));
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)var0 -> {
         while (openScreenKey.consumeClick()) {
            if (var0.player != null && var0.screen == null) {
               var0.setScreen(new PlainCraftChunkyManualScreen());
            }
         }
      });
   }

   static void sendCommand(String var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1 != null && var1.player != null && var1.player.connection != null) {
         var1.player.connection.sendCommand(var0);
      }
   }
}
