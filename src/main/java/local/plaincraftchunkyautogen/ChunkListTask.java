package local.plaincraftchunkyautogen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.popcraft.chunky.ChunkyProvider;
import org.popcraft.chunky.GenerationTask;
import org.popcraft.chunky.Selection;
import org.popcraft.chunky.iterator.CsvChunkIterator;
import org.popcraft.chunky.util.Parameter;

/** 使用 Chunky 原生坐标迭代器，保留玩家的中心、半径、图案和已有任务。 */
public final class ChunkListTask {
    private static final String WORLD = "minecraft:overworld";

    private ChunkListTask() {}

    /** 每份存档的每种选区只保留一张坐标表，Chunky 恢复已保存的游标时仍可读取整表。 */
    static String write(Path statePath, ChunkListType type, long[] chunks) throws IOException {
        var chunky = ChunkyProvider.get();
        var world = chunky.getServer().getWorld(WORLD).orElseThrow();
        if (chunky.getTaskLoader().loadTask(world).filter(task -> !task.isCancelled()).isPresent()) {
            throw new IllegalStateException("主世界已有暂停的 Chunky 任务，请先继续或取消。");
        }
        String key = statePath.toAbsolutePath().normalize().toString();
        String name = type.prefix + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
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

    /** 只在存档恢复预检时读取已保存的实际选区。磁盘读取不占用服务器刻。 */
    static CompletableFuture<long[]> restoreChunks(String name, int count) {
        var file = ChunkyProvider.get().getConfig().getDirectory().resolve(name + ".csv");
        return CompletableFuture.supplyAsync(() -> {
            try (var input = Files.newBufferedReader(file)) {
                var chunks = java.util.stream.LongStream.builder();
                int rows = 0;
                for (String row; (row = input.readLine()) != null; ) {
                    int comma = row.indexOf(',');
                    if (comma < 1 || ++rows > count) throw new IOException("选区坐标表格式错误");
                    int x = Integer.parseInt(row, 0, comma, 10);
                    int z = Integer.parseInt(row, comma + 1, row.length(), 10);
                    chunks.accept(Integer.toUnsignedLong(x) | ((long) z << 32));
                }
                if (rows != count) throw new IOException("选区坐标数与保存值不符");
                return chunks.build().toArray();
            } catch (IOException error) {
                throw new java.io.UncheckedIOException(error);
            }
        });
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
            throw new IllegalStateException("区块坐标表缺失或数量不符，请重新生成选区。");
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

    public static boolean isManagedList(Object task) {
        if (!(task instanceof GenerationTask generation)) return false;
        var pattern = generation.getSelection().pattern();
        if (!"csv".equals(pattern.getType())) return false;
        String name = pattern.getValue().orElse("");
        for (var type : ChunkListType.values()) {
            if (name.startsWith(type.prefix)) return true;
        }
        return false;
    }

    static boolean matches(Object task, String name) {
        return isManagedList(task) && ((GenerationTask) task).getSelection().pattern().getValue().orElse("").equals(name);
    }

    static long checked(Object task) {
        return ((GenerationTask) task).getCount();
    }

    static MenuTask progress(Object task, long id, String phase) {
        GenerationTask generation = (GenerationTask) task;
        return new MenuTask(id, phase, MenuTask.State.RUNNING,
                generation.getCount(), generation.getChunkIterator().total());
    }

    static void stop(Object task) {
        ((GenerationTask) task).stop(true);
    }
}
