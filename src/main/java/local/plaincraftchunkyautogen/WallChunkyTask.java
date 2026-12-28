package local.plaincraftchunkyautogen;

import com.mojang.brigadier.CommandDispatcher;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.popcraft.chunky.ChunkyProvider;
import org.popcraft.chunky.GenerationTask;
import org.popcraft.chunky.Selection;
import org.popcraft.chunky.iterator.CsvChunkIterator;
import org.popcraft.chunky.util.Parameter;

/** 使用 Chunky 原生坐标迭代器，保留玩家的中心、半径、图案和已有任务。 */
public final class WallChunkyTask {
    private static final String PREFIX = "plaincraft-wall-";
    private static final String WORLD = "minecraft:overworld";

    private WallChunkyTask() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("greatwall").then(Commands.literal("chunky")
                .requires(source -> source.hasPermission(2))
                .executes(context -> execute(context.getSource(), "start"))
                .then(Commands.literal("status").executes(context -> execute(context.getSource(), "status")))
                .then(Commands.literal("cancel").executes(context -> execute(context.getSource(), "cancel")))));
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
                var guard = Class.forName("local.plaincraft.greatwall.compat.road.WallRoadGuard");
                long[] chunks = (long[]) guard.getMethod("publishedBiomeChunks").invoke(null);
                message = ChunkyRoadAwareCoordinator.queueWall(server, source.getLevel(), chunks);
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

    /** 每份存档仅保留一张坐标表，Chunky 恢复已保存的游标时仍可读取整表。 */
    static String write(Path statePath, long[] chunks) throws IOException {
        var chunky = ChunkyProvider.get();
        var world = chunky.getServer().getWorld(WORLD).orElseThrow();
        if (chunky.getTaskLoader().loadTask(world).filter(task -> !task.isCancelled()).isPresent()) {
            throw new IllegalStateException("主世界已有暂停的 Chunky 任务，请先继续或取消。");
        }
        String key = statePath.toAbsolutePath().normalize().toString();
        String name = PREFIX + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
        var directory = Files.createDirectories(chunky.getConfig().getDirectory());
        var temporary = Files.createTempFile(directory, name, ".tmp");
        try {
            try (var output = Files.newBufferedWriter(temporary)) {
                for (long chunk : chunks) {
                    output.write((int) chunk + "," + (int) (chunk >> 32));
                    output.newLine();
                }
            }
            Files.move(temporary, directory.resolve(name + ".csv"), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
        return name;
    }

    static Object start(String name, double x, double z, int radiusChunks, int count) {
        var chunky = ChunkyProvider.get();
        var world = chunky.getServer().getWorld(WORLD).orElseThrow();
        var saved = chunky.getTaskLoader().loadTask(world).filter(task -> !task.isCancelled());
        if (saved.isPresent() && !matches(saved.get(), name)) {
            throw new IllegalStateException("请先处理另一项已暂停的 Chunky 任务。");
        }
        // 方形仅作 Chunky 边界裁剪，不能在读取坐标失败时退回整片方形。
        var selection = Selection.builder(chunky, world).center(x, z).radius(radiusChunks * 16.0)
                .shape("square").pattern(Parameter.of("csv", name)).build();
        var task = saved.orElseGet(() -> new GenerationTask(chunky, selection));
        if (!(task.getChunkIterator() instanceof CsvChunkIterator) || task.getChunkIterator().total() != count) {
            throw new IllegalStateException("长城坐标表缺失或数量不符，请重新生成选区。");
        }
        var tasks = chunky.getGenerationTasks();
        if (tasks.putIfAbsent(world.getName(), task) != null) {
            throw new IllegalStateException("主世界已有生成任务。");
        }
        try {
            chunky.getScheduler().runTask(task);
            return task;
        } catch (RuntimeException error) {
            tasks.remove(world.getName(), task);
            throw error;
        }
    }

    public static boolean isWall(Object task) {
        if (!(task instanceof GenerationTask generation)) return false;
        var pattern = generation.getSelection().pattern();
        return "csv".equals(pattern.getType()) && pattern.getValue().orElse("").startsWith(PREFIX);
    }

    static boolean matches(Object task, String name) {
        return isWall(task) && ((GenerationTask) task).getSelection().pattern().getValue().orElse("").equals(name);
    }

    static long checked(Object task) {
        return ((GenerationTask) task).getCount();
    }

    static void stop(Object task) {
        ((GenerationTask) task).stop(true);
    }
}
