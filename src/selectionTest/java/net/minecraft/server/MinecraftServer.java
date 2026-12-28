package net.minecraft.server;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** 同一个存档重新进入也会创建新的服务端和主世界实例。 */
public final class MinecraftServer {
    public final Path save;
    public ServerLevel level = new ServerLevel();
    public int pathLookups;
    public int starts;
    public boolean running = true;

    public MinecraftServer(Path save) { this.save = save; }
    public ServerLevel overworld() { return level; }
    public boolean isRunning() { return running; }
    public boolean isShutdown() { return !running; }
    public MinecraftServer getPlayerList() { return this; }
    public List<ServerPlayer> getPlayers() { return List.of(); }
}
