package local.plaincraftchunkyautogen.mixin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import local.plaincraftchunkyautogen.PlainCraftChunkyBossBarConfig;
import local.plaincraftchunkyautogen.PlainCraftChunkyProgress;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({BossHealthOverlay.class})
public abstract class ChunkyBossBarHudMixin {
   @Redirect(
      method = {"method_1796"},
      at = @At(
         value = "INVOKE",
         target = "Ljava/util/Map;values()Ljava/util/Collection;"
      )
   )
   private Collection<LerpingBossEvent> plaincraft$filterChunkyBossBars(Map<?, LerpingBossEvent> var1) {
      Collection var2 = var1.values();
      PlainCraftChunkyProgress.updateFromBossBars(var2);
      if (PlainCraftChunkyBossBarConfig.shouldRenderChunkyBossBars()) {
         return var2;
      } else {
         ArrayList var3 = new ArrayList(var2.size());

         for (LerpingBossEvent var5 : (Iterable<LerpingBossEvent>)(Object)var2) {
            if (!PlainCraftChunkyBossBarConfig.isChunkyBossBar(var5)) {
               var3.add(var5);
            }
         }

         return var3;
      }
   }
}
