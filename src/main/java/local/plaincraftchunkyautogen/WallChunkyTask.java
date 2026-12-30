package local.plaincraftchunkyautogen;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** 只预生成长城已发布的群系范围。 */
final class WallChunkyTask {
    private WallChunkyTask() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        PlainCraftChunkyAutoGen.registerChunkySubcommand(dispatcher, commands("wall").build());
        dispatcher.register(Commands.literal("greatwall").then(commands("chunky")));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> commands(String name) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(2))
                .executes(context -> execute(context.getSource(), "start"))
                .then(Commands.literal("status").executes(context -> execute(context.getSource(), "status")))
                .then(Commands.literal("cancel").executes(context -> execute(context.getSource(), "cancel")));
    }

    static long[] publishedChunks() throws ReflectiveOperationException {
        var guard = Class.forName("local.plaincraft.greatwall.compat.road.WallRoadGuard");
        return (long[]) guard.getMethod("publishedBiomeChunks").invoke(null);
    }

    private static int execute(CommandSourceStack source, String action) {
        var server = source.getServer();
        if (source.getLevel() != server.overworld()) {
            source.sendFailure(Component.literal("请在主世界操作长城预生成。"));
            return 0;
        }
        try {
            String message;
            if ("start".equals(action)) {
                // 长城是可选依赖，仅读取本次已发布走廊，不主动扩展无限墙。
                message = ChunkyRoadAwareCoordinator.queueList(server, source.getLevel(), ChunkListType.WALL, publishedChunks());
            } else {
                message = ChunkyRoadAwareCoordinator.wallStatus(server, "cancel".equals(action));
            }
            source.sendSuccess(() -> Component.literal(message), false);
            return 1;
        } catch (ReflectiveOperationException | LinkageError failure) {
            source.sendFailure(Component.literal("未能读取长城群系，请核对长城和 Chunky 版本。"));
        } catch (IOException | RuntimeException failure) {
            source.sendFailure(Component.literal("长城预生成未启动，" + failure.getMessage()));
        }
        return 0;
    }
}
