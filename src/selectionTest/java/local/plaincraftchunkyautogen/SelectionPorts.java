package local.plaincraftchunkyautogen;

import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

final class PlainCraftChunkyAutoGen {
    static Path startupStatePath(MinecraftServer server) {
        server.pathLookups++;
        return server.save.resolve("startup.properties");
    }
    static void execute(MinecraftServer server, ServerLevel level, String command) {
        if (server.level != level) throw new AssertionError("跨存档派发");
        if (command.equals("chunky start")) server.starts++;
    }
}

final class AdaptiveChunkController {
    static void allowCoordinatedContinuation(boolean active) {}
    static void setRoadReadinessPreflightActive(boolean active) {}
}

final class ChunkyConcurrencyBudget {
    static void prepareNextTask(String phase, int workers, long timeout) {}
}

final class StartupCompletionCoordinator {
    static void completeCoordinatedStartup(Object server, String world) {}
}
