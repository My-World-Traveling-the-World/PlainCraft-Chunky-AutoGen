package local.plaincraftchunkyautogen;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.shiroha233.roadweaver.api.RoadWeaverApi;
import net.shiroha233.roadweaver.api.incoming.CorridorPlanning;
import net.shiroha233.roadweaver.api.incoming.ReadinessState;
import org.popcraft.chunky.Chunky;
import org.popcraft.chunky.GenerationTask;
import org.popcraft.chunky.Selection;
import org.popcraft.chunky.platform.Config;
import org.popcraft.chunky.platform.Sender;
import org.popcraft.chunky.platform.Server;
import org.popcraft.chunky.platform.World;
import org.popcraft.chunky.util.Parameter;
import static local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator.*;
import static net.shiroha233.roadweaver.api.incoming.PlanningReadinessApi.*;

/** 真实协调器 + Chunky 的 TaskLoader 和 CsvChunkIterator。游戏世界只记录区块请求。 */
public final class ChunkListRestoreCheck {
    private static final long[] CHUNKS = {0, 1, 2, 64};
    private static final String QUEUE = "plaincraft-chunky-road-coordinator-v2.properties";
    private static final String WORLD = "minecraft:overworld";
    private static final List<Integer> reads = new ArrayList<>();
    private static int rivers;
    private static int villages;

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory(Path.of("."), "csv-");
        var server = new MinecraftServer(Files.createDirectory(directory.resolve("save-a")));
        var id = UUID.randomUUID();
        var world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class[]{World.class},
                (proxy, method, params) -> switch (method.getName()) {
                    case "getName", "getKey" -> WORLD;
                    case "getUUID" -> id;
                    case "isChunkGenerated" -> {
                        check((int) params[1] == 0, "访问了选区外的 Z");
                        reads.add((int) params[0]);
                        yield CompletableFuture.completedFuture(true);
                    }
                    default -> method.getReturnType() == Optional.class ? Optional.empty() : null;
                });
        var config = stub(Config.class, name -> switch (name) {
            case "getDirectory" -> directory;
            case "getLanguage" -> "en";
            default -> null;
        });
        var console = stub(Sender.class, name -> null);
        var platform = stub(Server.class, name -> switch (name) {
            case "getWorld" -> Optional.of(world);
            case "getWorlds" -> List.of(world);
            case "getIntegrations" -> Map.of();
            case "getConsole" -> console;
            case "getConfig" -> config;
            case "getMaxWorldSize" -> 29_999_984;
            default -> null;
        });
        var chunky = new Chunky(platform, config);
        try {
            onServerStarted(server);
            onServerTick(server);
            for (var type : ChunkListType.values()) checkResume(directory, server, chunky, world, type);
            checkChangedDuringPreflight(directory, server);
            checkLegacyAndCrossSave(directory, server);
            checkDuplicateInput(server);
            for (var type : ChunkListType.values()) checkSlowPreflight(server, type);
        } finally {
            onServerStopping(server);
            chunky.disable();
        }
    }

    private static void checkResume(Path directory, MinecraftServer server, Chunky chunky, World world,
                                    ChunkListType type) throws Exception {
        chunky.getRegionCache().clear(WORLD);
        Path path = server.save.resolve(QUEUE);
        state = ReadinessState.BLOCKED;
        RoadWeaverApi.provider = null;
        queueList(server, server.level, type, CHUNKS);
        onServerStopping(server);
        String name = type.fileName(path);
        Path csv = directory.resolve(name + ".csv");
        String original = Files.readString(csv);
        String queue = Files.readString(path);
        check(queue.contains("chunkListSha256="), "新任务没有保存摘要");
        var selection = Selection.builder(chunky, world).center(520, 8).radius(34 * 16)
                .shape("square").pattern(Parameter.of("csv", name)).build();
        var saved = new GenerationTask(chunky, selection, 1, 2000, false);
        chunky.getTaskLoader().saveTask(saved);
        chunky.getTaskLoader().reload();
        state = ReadinessState.READY;
        RoadWeaverApi.provider = new CheckCorridor();
        int before = rivers;
        int requests = server.level.requests;
        for (String replacement : List.of("0,0\n32,0\n2,0\n64,0\n", "0,0\n3,0\n2,0\n64,0\n",
                "1,0\n0,0\n2,0\n64,0\n", "0,0\n2,0\n2,0\n64,0\n", "0,0\n2,0\n64,0\n", "0,0\n1,0\nx,0\n64,0\n")) {
            Files.writeString(csv, replacement);
            restart(server);
            assertHeld(server);
            check(server.level.requests == requests && rivers == before && villages == before, "异表进入沿线规划");
            check(Files.readString(path).equals(queue), "异表覆盖原队列");
            check(chunky.getTaskLoader().loadTask(world).orElseThrow().getCount() == 1, "暂停游标丢失");
        }
        Files.writeString(csv, original.replace("\r\n", "\n"));
        if (type == ChunkListType.CITY) {
            // 旧档没有坐标摘要，需要保留原生游标。
            Files.writeString(path, queue.replaceFirst("(?m)^chunkListSha256=.*\\R", ""));
        }
        if (type == ChunkListType.WALL) {
            onServerStopping(server);
            Files.writeString(path, queue + "\nlistPaused=true\n");
            onServerStarted(server);
            onServerTick(server);
            check(!hasPendingQueue(server) && !preflight && !exclusive, "手动暂停被开档自动覆盖");
            check(!allowListStart(saved), "原生继续绕过了预检");
            awaitRestore(server);
        } else {
            restart(server);
        }
        check(Files.readString(path).contains("chunkListSha256="), "旧表派发前未补摘要");
        check(rivers == before + 1 && villages == rivers && server.level.requests == requests + 2, "预检顺序错误");
        check(exclusive && !preflight, "原表未能恢复");
        long end = System.nanoTime() + 3_000_000_000L;
        while (!chunky.getGenerationTasks().isEmpty() && System.nanoTime() < end) Thread.sleep(1);
        check(reads.equals(List.of(1, 2, 64)), "未按游标续读 " + reads);
        reads.clear();
        onServerStopping(server);
        // 无 Mixin 的原生运行在结束时只通知 Chunky，清除本测试已完成的协调文件。
        Files.delete(path);
        onServerStarted(server);
        onServerTick(server);
        System.out.println("PASS " + type + " real CSV: 6 invalid tables held, original resumed at 1, reads=[1,2,64]");
    }

    private static void checkChangedDuringPreflight(Path directory, MinecraftServer server) throws Exception {
        state = ReadinessState.BLOCKED;
        RoadWeaverApi.provider = null;
        var chunks = CHUNKS.clone();
        queueList(server, server.level, ChunkListType.WALL, chunks);
        chunks[1] = 3;
        Files.writeString(directory.resolve(ChunkListType.WALL.fileName(server.save.resolve(QUEUE)) + ".csv"),
                "0,0\n3,0\n2,0\n64,0\n");
        state = ReadinessState.READY;
        onServerTick(server);
        assertHeld(server);
        wallStatus(server, true);
        check(!hasPendingQueue(server), "撤销待修正选区失败");
        System.out.println("PASS changed after preflight, caller array mutation, no corridor backend, explicit cancel");
    }

    private static void checkLegacyAndCrossSave(Path directory, MinecraftServer server) throws Exception {
        Path path = server.save.resolve(QUEUE);
        state = ReadinessState.BLOCKED;
        queueList(server, server.level, ChunkListType.CITY, CHUNKS);
        onServerStopping(server);
        String legacy = Files.readString(path).replaceFirst("(?m)^chunkListSha256=.*\\R", "");
        check(!legacy.contains("chunkListSha256"), "旧档样例包含摘要");
        var other = new MinecraftServer(Files.createDirectory(directory.resolve("save-b")));
        Files.writeString(other.save.resolve(QUEUE), legacy);
        restart(other);
        assertHeld(other);
        check(other.level.requests == 0, "异档申请了区域");
        onServerStopping(other);
        Files.writeString(path, legacy.replace("regions=0,0;2,0", "regions=0,0;1,0"));
        restart(server);
        assertHeld(server);
        onServerStopping(server);
        Files.writeString(path, legacy);
        int requests = server.level.requests;
        onServerStarted(server);
        for (int i = 0; server.level.requests == requests && i < 1000; i++) {
            onServerTick(server);
            Thread.sleep(1);
        }
        check(server.level.requests == requests + 2 && Files.readString(path).contains("chunkListSha256="),
                "兼容旧表恢复失败");
        lineStatus(server, true);
        System.out.println("PASS foreign save and stale regions held, legacy table upgraded before dispatch");
    }

    private static void checkDuplicateInput(MinecraftServer server) throws Exception {
        try {
            queueList(server, server.level, ChunkListType.WALL, new long[]{0, 0, 1});
            throw new AssertionError("接收了重复坐标");
        } catch (InvalidChunkList expected) {
            check(!hasPendingQueue(server), "重复坐标留下了队列");
        }
        System.out.println("PASS duplicate new selection refused before writing");
    }

    private static void checkSlowPreflight(MinecraftServer server, ChunkListType type) throws Exception {
        var river = new CompletableFuture<Void>();
        var village = new CompletableFuture<Void>();
        RoadWeaverApi.provider = new CorridorPlanning() {
            public CompletableFuture<Void> prewarmCorridor(ServerLevel level, long[] area, BooleanSupplier current) {
                var progress = (java.util.function.IntConsumer) current;
                progress.accept(61);
                progress.accept(54);
                return river;
            }
            public CompletableFuture<Void> connectCorridorVillages(ServerLevel level, long[] area, boolean wall,
                    BooleanSupplier current) {
                check(wall == (type == ChunkListType.WALL), "选区类型错误");
                ((java.util.function.IntConsumer) current).accept(13);
                return village;
            }
        };
        state = ReadinessState.BLOCKED;
        int before = server.level.requests;
        queueList(server, server.level, type, CHUNKS);
        onServerTick(server);
        var task = menuTask(server);
        check(task.state() == MenuTask.State.RIVERS && task.percent() == 61 && task.active()
                && server.level.requests == before, "慢河网时提前申请道路或进度倒退");
        river.complete(null);
        onServerTick(server);
        check(menuTask(server).state() == MenuTask.State.CHECKING && server.level.requests == before + 2,
                "河网完成后未检查道路");
        state = ReadinessState.READY;
        onServerTick(server);
        check(menuTask(server).state() == MenuTask.State.VILLAGES && menuTask(server).percent() == 13,
                "村庄补接进度未独立计算");
        cancelFromMenu(server, task.id());
        village.complete(null);
        onServerTick(server);
        check(!hasPendingQueue(server) && !exclusive && menuTask(server).state() == MenuTask.State.STOPPED,
                "取消后重新派发");
        System.out.println("PASS " + type + " river progress -> road -> villages -> cancel");
    }

    private static void restart(MinecraftServer server) throws Exception {
        onServerStopping(server);
        onServerStarted(server);
        awaitRestore(server);
    }

    private static void awaitRestore(MinecraftServer server) throws Exception {
        for (int i = 0; i < 1000; i++) {
            onServerTick(server);
            if (!menuTask(server).checking()) return;
            Thread.sleep(1);
        }
        throw new AssertionError("恢复未结束");
    }

    private static void assertHeld(MinecraftServer server) {
        check(!exclusive && !preflight && hasPendingQueue(server) && Files.isRegularFile(server.save.resolve(QUEUE))
                && menuTask(server).state() == MenuTask.State.FAILED && reads.isEmpty(), "异表误派发或丢失队列");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static <T> T stub(Class<T> type, Function<String, Object> answer) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class[]{type}, (proxy, method, args) -> {
            Object result = answer.apply(method.getName());
            if (result == null && method.getReturnType() == boolean.class) return false;
            return result;
        }));
    }

    private static final class CheckCorridor implements CorridorPlanning {
        @Override public CompletableFuture<Void> prewarmCorridor(ServerLevel level, long[] area, BooleanSupplier current) {
            check(current.getAsBoolean() && Arrays.equals(area, CHUNKS) && rivers == villages, "沿线河流选区错位");
            rivers++;
            return CompletableFuture.completedFuture(null);
        }
        @Override public CompletableFuture<Void> connectCorridorVillages(ServerLevel level, long[] area,
                                                                        boolean wall, BooleanSupplier current) {
            check(current.getAsBoolean() && Arrays.equals(area, CHUNKS) && rivers == villages + 1, "沿线村庄选区错位");
            villages++;
            return CompletableFuture.completedFuture(null);
        }
    }
}
