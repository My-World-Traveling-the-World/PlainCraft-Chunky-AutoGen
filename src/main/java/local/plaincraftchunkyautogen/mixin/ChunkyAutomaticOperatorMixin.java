/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.server.level.ServerPlayer
 *  net.minecraft.server.players.PlayerList
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Redirect
 */
package local.plaincraftchunkyautogen.mixin;

import java.util.List;
import local.plaincraftchunkyautogen.ChunkyOperatorPolicy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"}, remap=false)
public abstract class ChunkyAutomaticOperatorMixin {
    private static final int REQUIRED_PERMISSION_LEVEL = 2;

    @Redirect(method={"onEndServerTick"}, at=@At(value="INVOKE", target="Lnet/minecraft/class_3324;method_14571()Ljava/util/List;"), require=1)
    private List<ServerPlayer> plaincraft$startupAndMovementOperatorsOnly(PlayerList playerList) {
        return ChunkyOperatorPolicy.onlyOperators(playerList.method_14571(), serverPlayer -> serverPlayer.method_5687(2));
    }

    @Redirect(method={"trackTeleportTriggers"}, at=@At(value="INVOKE", target="Lnet/minecraft/class_3324;method_14571()Ljava/util/List;"), require=1)
    private List<ServerPlayer> plaincraft$teleportOperatorsOnly(PlayerList playerList) {
        return ChunkyOperatorPolicy.onlyOperators(playerList.method_14571(), serverPlayer -> serverPlayer.method_5687(2));
    }
}

