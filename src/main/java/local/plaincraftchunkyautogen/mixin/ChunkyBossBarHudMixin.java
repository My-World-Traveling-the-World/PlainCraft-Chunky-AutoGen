/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.gui.components.BossHealthOverlay
 *  net.minecraft.client.gui.components.LerpingBossEvent
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Redirect
 */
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

@Mixin(value={BossHealthOverlay.class})
public abstract class ChunkyBossBarHudMixin {
    @Redirect(method={"method_1796"}, at=@At(value="INVOKE", target="Ljava/util/Map;values()Ljava/util/Collection;"))
    private Collection<LerpingBossEvent> plaincraft$filterChunkyBossBars(Map<?, LerpingBossEvent> map) {
        Collection<LerpingBossEvent> collection = map.values();
        PlainCraftChunkyProgress.updateFromBossBars(collection);
        if (PlainCraftChunkyBossBarConfig.shouldRenderChunkyBossBars()) {
            return collection;
        }
        ArrayList<LerpingBossEvent> arrayList = new ArrayList<LerpingBossEvent>(collection.size());
        for (LerpingBossEvent lerpingBossEvent : collection) {
            if (PlainCraftChunkyBossBarConfig.isChunkyBossBar(lerpingBossEvent)) continue;
            arrayList.add(lerpingBossEvent);
        }
        return arrayList;
    }
}

