package local.plaincraftchunkyautogen;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** 读取本存档巨构已发布的位置。提交后玩家移动不会改变选区。 */
final class LandmarkLineCommand {
    private LandmarkLineCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var line = Commands.literal("line")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("erdtree").executes(context -> start(context.getSource(), ChunkListType.ERDTREE)))
                .then(Commands.literal("city").executes(context -> start(context.getSource(), ChunkListType.CITY)))
                .then(Commands.literal("status").executes(context -> manage(context.getSource(), false)))
                .then(Commands.literal("cancel").executes(context -> manage(context.getSource(), true)))
                .build();
        PlainCraftChunkyAutoGen.registerChunkySubcommand(dispatcher, line);
    }

    static int[] bounds(ChunkListType type, ServerLevel level) {
        String key = switch (type) {
            case ERDTREE -> "plaincraft_erdtree_sanctuary:bounds_v1";
            case CITY -> "ac_nailong_1:bounds_v1";
            case WALL -> throw new IllegalArgumentException("长城使用群系选区");
        };
        return publishedBounds(FabricLoader.getInstance().getObjectShare().get(key), level);
    }

    private static int start(CommandSourceStack source, ChunkListType type) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var level = player.serverLevel();
        if (level != source.getServer().overworld() || source.getLevel() != level) {
            source.sendFailure(Component.literal("请在主世界执行直线预生成。"));
            return 0;
        }
        try {
            int[] bounds = bounds(type, level);
            if (bounds == null) {
                source.sendFailure(Component.literal("当前存档未发布" + type.label + "的位置，请确认模组已启用并完成初始化。"));
                return 0;
            }
            var start = player.chunkPosition();
            int endX = Math.floorDiv(bounds[0], 16);
            int endZ = Math.floorDiv(bounds[1], 16);
            if (start.x == endX && start.z == endZ) {
                source.sendFailure(Component.literal("你已在" + type.label + "中心区块。"));
                return 0;
            }
            String message = ChunkyRoadAwareCoordinator.queueList(source.getServer(), level, type,
                    ChunkCorridor.between(start.x, start.z, endX, endZ));
            source.sendSuccess(() -> Component.literal("区块 (" + start.x + ", " + start.z + ") → ("
                    + endX + ", " + endZ + ")，左右各 " + ChunkCorridor.SIDE + " 块。" + message), false);
            return 1;
        } catch (IOException | RuntimeException failure) {
            source.sendFailure(Component.literal(type.label + "直线预生成未启动，" + failure.getMessage()));
            return 0;
        }
    }

    @SuppressWarnings("unchecked")
    static int[] publishedBounds(Object provider, ServerLevel level) {
        if (!(provider instanceof Function<?, ?> function)) return null;
        Object result = ((Function<ServerLevel, ?>) function).apply(level);
        return result instanceof int[] bounds && bounds.length >= 3 && bounds[2] > 0 ? bounds : null;
    }

    private static int manage(CommandSourceStack source, boolean cancel) {
        String message = ChunkyRoadAwareCoordinator.lineStatus(source.getServer(), cancel);
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }
}
