package local.plaincraftchunkyautogen;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.shiroha233.roadweaver.api.RoadWeaverApi;
import net.shiroha233.roadweaver.api.incoming.CorridorPlanning;
import net.shiroha233.roadweaver.api.incoming.ReadinessState;
import org.popcraft.chunky.ChunkyProvider;
import static local.plaincraftchunkyautogen.ChunkyRoadAwareCoordinator.*;
import static net.shiroha233.roadweaver.api.incoming.PlanningReadinessApi.*;

/** 回放两个同名主世界、同一选区在预检和执行期间的交接。 */
public final class SelectionSessionCheck {
    private static final String WORLD = "minecraft:overworld";
    private static final String QUEUE = "plaincraft-chunky-road-coordinator-v2.properties";

    public static void main(String[] args) throws Exception {
        MinecraftServer a = new MinecraftServer(Files.createTempDirectory(Path.of("."), "save-a-"));
        MinecraftServer b = new MinecraftServer(Files.createTempDirectory(Path.of("."), "save-b-"));
        onServerStarted(a);
        for (int tick = 0; tick < 1200; tick++) {
            onServerTick(a);
            check(!hasPendingQueue(a), "空档被标为待办");
        }
        int probes = a.pathLookups;
        submit(a);
        boolean leaked = hasPendingQueue(b);
        System.out.println("idleTicks=1200 probes=" + probes + " crossSavePending=" + leaked);
        check(probes == 1, "空闲 1200 刻应只查一次队列路径");
        check(!leaked, "新存档误用了旧存档的预检");
        check(preflight && !exclusive && a.level.requests > 0, "首档未预检");
        Path pathA = a.save.resolve(QUEUE);
        Path pathB = b.save.resolve(QUEUE);
        String savedA = Files.readString(pathA);
        onServerStopping(a);
        check(!preflight && !exclusive, "旧预检未让出");
        onServerStarted(b);
        submit(b);
        check(b.level.requests > 0 && Files.exists(pathB), "同坐标重选未归属于新档");
        onServerStopping(a);
        cancelPending(a);
        cancel(a, a.level);
        onServerTick(a);
        check(preflight && hasPendingQueue(b), "迟到的旧档取消影响新队列");
        check(Files.readString(pathA).equals(savedA), "旧存档的待办被改写");

        state = ReadinessState.READY;
        onServerTick(b);
        Object oldTask = ChunkyProvider.register(WORLD, true);
        onTaskStarted(oldTask);
        check(exclusive && b.starts == 1 && b.level.dispatched > 0, "首轮未派发");
        String savedB = Files.readString(pathB);
        // 上游先停任务，本模组随后收到服务器停止事件。
        b.running = false;
        ChunkyProvider.clear();
        onTaskFinished(oldTask, 0);
        onServerStopping(b);
        check(!exclusive && Files.readString(pathB).equals(savedB), "停服误删未完成的选区");

        MinecraftServer nextA = new MinecraftServer(a.save);
        onServerStarted(nextA);
        nextA.level = null;
        onServerTick(nextA);
        nextA.level = new ServerLevel();
        onServerTick(nextA);
        check(nextA.starts == 1 && nextA.level.requests > 0 && preflight, "主世界就绪后未恢复原档");
        Object taskA = ChunkyProvider.register(WORLD, false);
        onTaskStarted(taskA);
        onTaskStarted(oldTask);
        onTaskFinished(oldTask, 0);
        onServerStopping(b);
        check(exclusive && hasPendingQueue(nextA) && Files.exists(pathA), "迟到任务错误释放独占");
        ChunkyProvider.clear();
        onTaskFinished(taskA, 0);
        check(!hasPendingQueue(nextA) && Files.notExists(pathA), "完成后仍有原档待办");
        check(Files.readString(pathB).equals(savedB), "完成一个存档误删其他存档待办");
        int doneProbes = nextA.pathLookups;
        for (int tick = 0; tick < 1200; tick++) onServerTick(nextA);
        check(nextA.pathLookups == doneProbes, "任务结束后恢复逐刻查盘");

        // 丢失停止回调时，新实例启动仍应解除旧绑定，并认领上游已恢复的任务。
        MinecraftServer nextB = new MinecraftServer(b.save);
        onServerStarted(nextB);
        Object resumed = ChunkyProvider.register(WORLD, false);
        onServerTick(nextB);
        check(exclusive && nextB.starts == 0 && nextB.level.dispatched > 0, "已派发的恢复任务被重复启动");
        onTaskFinished(taskA, 0);
        check(exclusive && hasPendingQueue(nextB), "旧任务迟到的成功通知覆盖新任务");
        ChunkyProvider.clear();
        onTaskFinished(resumed, 0);
        check(!exclusive && Files.notExists(pathB), "恢复后未完成交接");
        checkReselection(nextB);
        checkReadinessRetries(nextB);
        checkWall(nextB);
        checkLines(nextB);
        checkMenu(nextB);
        CorridorCheck.run();
        checkCorridorStages(nextB);
        onServerStopping(nextB);
        Files.delete(a.save);
        Files.delete(b.save);
        System.out.println("PASS Chunky queue session: idle, reselect, switch, late events, readiness retries, restore, cancel");
    }

    private static void checkCorridorStages(MinecraftServer server) throws Exception {
        onServerStarted(server);
        onServerTick(server);
        var calls = new java.util.ArrayList<String>();
        var rivers = new CompletableFuture<Void>();
        var villages = new CompletableFuture<Void>();
        var valid = new java.util.concurrent.atomic.AtomicReference<BooleanSupplier>();
        long[] chunks = {0L, 32L, 64L};
        RoadWeaverApi.provider = new CorridorPlanning() {
            @Override public CompletableFuture<Void> prewarmCorridor(ServerLevel level, long[] area, BooleanSupplier current) {
                check(java.util.Arrays.equals(chunks, area), "走廊预检覆盖发生变化");
                calls.add("rivers");
                valid.set(current);
                return rivers;
            }

            @Override public CompletableFuture<Void> connectCorridorVillages(ServerLevel level, long[] area,
                                                                            boolean wall, BooleanSupplier current) {
                check(wall && java.util.Arrays.equals(chunks, area), "长城补接误用外接矩形");
                calls.add("villages");
                return villages;
            }
        };
        int requests = server.level.requests;
        state = ReadinessState.IN_PROGRESS;
        queueList(server, server.level, ChunkListType.WALL, chunks);
        onServerTick(server);
        check(server.level.requests == requests && preflight && calls.size() == 1, "河网未完成就申请道路");
        check(wallStatus(server, false).contains("预热沿线河网"), "未显示河流阶段");
        rivers.complete(null);
        onServerTick(server);
        check(server.level.requests == requests + 3 && calls.size() == 1, "区域未就绪就补接村庄");
        state = ReadinessState.READY;
        onServerTick(server);
        onServerTick(server);
        check(calls.equals(java.util.List.of("rivers", "villages")) && !exclusive, "补接重复或提前派发");
        check(wallStatus(server, false).contains("补接两侧村庄"), "未显示补接阶段");
        wallStatus(server, true);
        check(!valid.get().getAsBoolean(), "取消后仍允许旧任务发布");
        villages.complete(null);
        onServerTick(server);
        check(!exclusive && !hasPendingQueue(server), "已取消的任务被重新唤起");
        queueList(server, server.level, ChunkListType.WALL, chunks);
        onServerTick(server);
        check(exclusive && calls.size() == 4, "走廊未能完成交接");
        Object task = ChunkyProvider.active(WORLD);
        ChunkyProvider.clear();
        onTaskFinished(task, 0);
        var pending = new CompletableFuture<Void>();
        RoadWeaverApi.provider = new CorridorPlanning() {
            @Override public CompletableFuture<Void> prewarmCorridor(ServerLevel level, long[] area, BooleanSupplier current) {
                valid.set(current);
                return pending;
            }

            @Override public CompletableFuture<Void> connectCorridorVillages(ServerLevel level, long[] area,
                                                                            boolean wall, BooleanSupplier current) {
                throw new AssertionError("未完成河网时调用村庄复核");
            }
        };
        queueList(server, server.level, ChunkListType.CITY, chunks);
        RoadWeaverApi.provider = null;
        onServerTick(server);
        pending.complete(null);
        onServerTick(server);
        check(!valid.get().getAsBoolean() && menuTask(server).state() == MenuTask.State.FAILED
                && !hasPendingQueue(server) && !exclusive && !preflight && ChunkyProvider.active(WORLD) == null,
                "走廊后端卸载后跳过河流或村庄阶段派发");
        System.out.println("PASS corridor: river, readiness, village links, cancellation, dispatch, backend detached");
    }

    private static void checkMenu(MinecraftServer server) throws Exception {
        state = ReadinessState.BLOCKED;
        check(intercept(null, server, server.level, WORLD, 0, 0, "manual", 32, 0), "默认预生成未进入预检");
        check(Files.readString(server.save.resolve(QUEUE)).contains("shape=circle"), "默认形状不是圆形");
        // Chunky 1.4.23 用 65 区块直径，(32,-1) 和 (-1,32) 的中心也在圆内。
        check(menuTask(server).total() == 8, "漏掉原生圆形最外围的两个区域");
        String circle = Files.readString(server.save.resolve(QUEUE));
        check(circle.contains("1,-1") && circle.contains("-1,1"), "圆周相邻区域漏检");
        cancelFromMenu(server, menuTask(server).id());
        // 模拟弯折的长城群系，沿两个直角边覆盖 17 个区域，中间的 64 个区域不应申请。
        var wall = new java.util.LinkedHashSet<Long>();
        for (int x = 0; x < 288; x++) {
            for (int width = 0; width < 8; width++) {
                wall.add(((long) width << 32) | x);
                wall.add(((long) x << 32) | width);
            }
        }
        int before = server.level.requests;
        queueList(server, server.level, ChunkListType.WALL, wall.stream().mapToLong(Long::longValue).toArray());
        MenuTask preview = menuTask(server);
        check(preview.state() == MenuTask.State.CHECKING && preview.total() == 17 && preview.done() == 0, "长城预检范围错误");
        for (int i = 0; i < 30; i++) menuTask(server);
        check(server.level.requests - before == 17, "打开菜单重复申请或填满长城外接矩形");
        cancelFromMenu(server, preview.id());
        check(menuTask(server).state() == MenuTask.State.STOPPED && !preflight, "取消预检未生效");

        state = ReadinessState.READY;
        long[] chunks = ChunkCorridor.between(-1250, 800, 1250, -800);
        before = server.level.requests;
        queueList(server, server.level, ChunkListType.ERDTREE, chunks);
        MenuTask line = menuTask(server);
        var expected = new java.util.HashSet<Long>();
        for (long key : chunks) {
            int regionX = (int) key >> 5;
            int regionZ = (int) (key >> 32) >> 5;
            expected.add(Integer.toUnsignedLong(regionX) | ((long) regionZ << 32));
        }
        check(line.total() == expected.size() && line.done() == line.total()
                && line.total() == server.level.requests - before, "长斜线预检区域扩张");
        onServerTick(server);
        cancelFromMenu(server, preview.id());
        MenuTask running = menuTask(server);
        check(running.state() == MenuTask.State.RUNNING && running.total() == chunks.length && running.done() == 2,
                "未从预检切换至原生区块计数");
        check(!ChunkListTask.stopped, "旧的取消请求误停新选区");
        Object task = ChunkyProvider.active(WORLD);
        cancelFromMenu(server, running.id());
        check(ChunkListTask.stopped && exclusive, "取消后尚未排空便释放独占");
        ChunkyProvider.clear();
        onTaskFinished(task, 0);
        check(!exclusive && menuTask(server).state() == MenuTask.State.STOPPED, "取消误报为完成");

        queueList(server, server.level, ChunkListType.CITY, new long[] {1L, 2L});
        onServerTick(server);
        Object city = ChunkyProvider.active(WORLD);
        ChunkyProvider.clear();
        onTaskFinished(city, 0);
        check(menuTask(server).state() == MenuTask.State.DONE && menuTask(server).percent() == 100, "任务完成计数错误");
        System.out.println("PASS menu progress: L-wall=17/81 regions, long line=" + expected.size()
                + " regions, chunks=" + chunks.length + ", stale cancel, drain, finish");
    }

    private static void checkReadinessRetries(MinecraftServer server) throws Exception {
        int starts = server.starts;
        int dispatched = server.level.dispatched;
        int requests = server.level.requests;
        int beforePolls = polls;
        state = ReadinessState.NOT_STARTED;
        readyOutsideOrigin = true;
        submit(server);
        var saved = new java.util.Properties();
        try (var reader = Files.newBufferedReader(server.save.resolve(QUEUE))) {
            saved.load(reader);
        }
        int regions = saved.getProperty("regions").split(";").length;
        submit(server);
        int firstRequests = server.level.requests - requests;
        state = ReadinessState.IN_PROGRESS;
        for (int tick = 0; tick < 80; tick++) onServerTick(server);
        System.out.println("regions=" + regions + " firstRequests=" + firstRequests + " polls=" + (polls - beforePolls));
        check(firstRequests == regions, "同选区首轮重复申请区域");
        check(polls - beforePolls == 80, "持续重查已持久化就绪区域");
        check(server.level.requests == requests + regions, "规划中被重复申请");
        state = ReadinessState.BLOCKED;
        onServerTick(server);
        check(server.level.requests == requests + regions && server.starts == starts, "跳过前置条件");
        state = ReadinessState.NOT_STARTED;
        onServerTick(server);
        check(server.level.requests > requests + regions && server.starts == starts, "队列满后未重新申请");
        state = ReadinessState.UNKNOWN;
        retryResult = ReadinessState.IN_PROGRESS;
        onServerTick(server);
        check(server.starts == starts && preflight && !exclusive, "查询失败后忽略了重试中的区域");
        retryResult = ReadinessState.READY;
        onServerTick(server);
        check(server.starts == starts + 1, "重试就绪后没有启动选区");
        Object task = ChunkyProvider.register(WORLD, false);
        onTaskStarted(task);
        check(server.level.dispatched == dispatched + regions, "派发区域丢失或重复");
        ChunkyProvider.clear();
        onTaskFinished(task, 0);
        readyOutsideOrigin = false;
        retryResult = null;
    }

    private static void checkWall(MinecraftServer server) throws Exception {
        Path path = server.save.resolve(QUEUE);
        long[] chunks = {-1L, -2L, 96L};
        state = ReadinessState.READY;
        ChunkListTask.failStart = true;
        queueList(server, server.level, ChunkListType.WALL, chunks);
        onServerTick(server);
        check(!hasPendingQueue(server) && !preflight && !exclusive && Files.notExists(path), "启动失败后未释放选区");
        ChunkListTask.failStart = false;
        state = ReadinessState.IN_PROGRESS;
        queueList(server, server.level, ChunkListType.WALL, chunks);
        onServerTick(server);
        check(preflight && !exclusive, "长城选区跳过道路预检");
        String saved = Files.readString(path);
        check(saved.contains("wallChunks=3") && saved.contains("phase=greatwall"), "旧长城队列格式改变");
        lineStatus(server, true);
        check(hasPendingQueue(server), "直线命令误取消长城");
        check(saved.contains("regions=-1,-1;3,0"), "外接矩形或负坐标产生多余区域");
        onServerStopping(server);
        Files.writeString(path, saved.replace("regions=-1,-1;3,0", "regions=-1,-1;3,0;-1,-1"));
        int requests = server.level.requests;
        int dispatched = server.level.dispatched;
        onServerStarted(server);
        state = ReadinessState.READY;
        onServerTick(server);
        check(exclusive && wallStatus(server, false).contains("2/3"), "长城选区重开后未恢复");
        check(ChunkListTask.started == 1, "长城选区重复派发");
        check(server.level.requests == requests + 2 && server.level.dispatched == dispatched + 2, "恢复后重复申请或登记相同区域");
        Object task = ChunkyProvider.active(WORLD);
        check(wallStatus(server, true).contains("正在停止"), "长城命令把排空误报为停止");
        check(ChunkListTask.stopped && exclusive && hasPendingQueue(server), "长城任务提前释放独占");
        ChunkyProvider.clear();
        onServerTick(server);
        check(exclusive && hasPendingQueue(server), "原生任务移出注册表后仍需等待结束回调");
        onTaskFinished(task, 0);
        check(!exclusive && !hasPendingQueue(server) && Files.notExists(path), "长城回调未清理选区");
    }

    private static void checkLines(MinecraftServer server) throws Exception {
        var path = server.save.resolve(QUEUE);
        long[] chunks = ChunkCorridor.between(-31, 16, 65, 16);
        state = ReadinessState.BLOCKED;
        queueList(server, server.level, ChunkListType.ERDTREE, chunks);
        onServerTick(server);
        String saved = Files.readString(path);
        check(saved.contains("regions=-1,0;0,0;1,0;2,0") && saved.contains("lineChunks=2037"), "直线区域或负坐标换算错误");
        check(lineStatus(server, false).contains("黄金树") && preflight && !exclusive, "直线跳过预检");
        var scheduler = new Object();
        check(intercept(scheduler, server, server.level, WORLD, 0, 0, "startup", 128, 4), "开局任务抢占了直线预检");
        check(StartupTaskScheduleState.consumeStartupDeferred(scheduler), "开局任务没有延期");
        try {
            queueList(server, server.level, ChunkListType.CITY, chunks);
            throw new AssertionError("直线覆盖了进行中的选区");
        } catch (IllegalStateException expected) {
            check(Files.readString(path).equals(saved), "已有选区被改写");
        }
        wallStatus(server, true);
        check(hasPendingQueue(server), "长城命令误取消直线");
        lineStatus(server, true);
        check(!preflight && !hasPendingQueue(server) && Files.notExists(path), "预检取消仍有残留");

        long[] diagonal = ChunkCorridor.between(-64, -64, 64, 64);
        queueList(server, server.level, ChunkListType.CITY, diagonal);
        onServerStopping(server);
        onServerStarted(server);
        int dispatched = server.level.dispatched;
        state = ReadinessState.READY;
        onServerTick(server);
        check(exclusive && ChunkListTask.started == 2 && ChunkListTask.startedCount == diagonal.length, "直线恢复后任务数量异常");
        // 5 个对角区域，两侧各 5 个相邻区域。
        check(server.level.dispatched - dispatched == 15, "斜线误预检整个外接矩形或漏区");
        check(lineStatus(server, false).contains("圣名之城已检查 2/" + diagonal.length), "直线恢复后丢失目标或总数");
        check(!hasPendingStartupQueue(server, WORLD), "直线任务被计作自动开局");
        Object task = ChunkyProvider.active(WORLD);
        lineStatus(server, true);
        check(ChunkListTask.stopped && exclusive && hasPendingQueue(server), "直线取消提前释放独占");
        check(lineStatus(server, false).contains("正在停止"), "取消后仍显示正在生成");
        ChunkyProvider.clear();
        try {
            queueList(server, server.level, ChunkListType.WALL, chunks);
            throw new AssertionError("直线尚在排空时不应启动下一个选区");
        } catch (IllegalStateException expected) {
            check(exclusive && hasPendingQueue(server), "新请求破坏尚未结束的直线");
        }
        onTaskFinished(task, 0);
        check(!exclusive && !hasPendingQueue(server) && Files.notExists(path), "直线结束回调未交还独占");
    }

    private static void checkReselection(MinecraftServer server) {
        state = ReadinessState.IN_PROGRESS;
        check(intercept(null, server, server.level, WORLD, 0, 0, "startup", 128, 4), "开局预检失败");
        check(hasPendingStartupQueue(server, WORLD), "开局队列丢失");
        check(intercept(null, server, server.level, WORLD, 0, 0, "manual", 100, 4), "手动重选失败");
        check(!hasPendingStartupQueue(server, WORLD), "手动任务仍标为开局");
        check(requestCancellation(server), "协调预检被转发给原生取消命令");
        check(!preflight && !hasPendingQueue(server), "预检取消失败");
        state = ReadinessState.READY;
        submit(server);
        Object oldTask = ChunkyProvider.register(WORLD, false);
        ChunkListTask.stopped = false;
        check(requestCancellation(server) && ChunkListTask.stopped && exclusive, "注册后、run 前的取消漏停任务");
        onTaskStarted(oldTask);
        ChunkyProvider.clear();
        cancel(server, server.level);
        int starts = server.starts;
        submit(server);
        var scheduler = new Object();
        intercept(scheduler, server, server.level, WORLD, 0, 0, "startup", 128, 4);
        check(StartupTaskScheduleState.consumeStartupDeferred(scheduler), "自动任务在排空期间抢占");
        check(server.starts == starts && exclusive && hasPendingQueue(server), "排空期间重复启动或释放旧任务");
        onTaskFinished(oldTask, 0);
        check(!exclusive && !hasPendingQueue(server) && !requestCancellation(server), "排空后仍占用原生任务入口");
        submit(server);
        Object nextTask = ChunkyProvider.register(WORLD, false);
        onTaskStarted(nextTask);
        onTaskFinished(oldTask, 0);
        check(server.starts == starts + 1 && exclusive && hasPendingQueue(server), "同半径重选被旧回调取消");
        ChunkyProvider.clear();
        onTaskFinished(nextTask, 0);
        check(!preflight && !exclusive && !hasPendingQueue(server), "短任务未完成交接");
        submit(server);
        ChunkListTask.stopped = false;
        cancelFromMenu(server, menuTask(server).id());
        check(hasPendingQueue(server) && !ChunkListTask.stopped, "派发待登记时丢失任务身份");
        Object delayed = ChunkyProvider.register(WORLD, false);
        onTaskStarted(delayed);
        check(exclusive && ChunkListTask.stopped, "迟到登记没有被取消");
        ChunkyProvider.clear();
        onTaskFinished(delayed, 0);
        check(!preflight && !exclusive && !hasPendingQueue(server), "迟到登记未完成交接");
    }

    private static void submit(MinecraftServer server) {
        check(intercept(null, server, server.level, WORLD, 0, 0, "manual", 32, 4), "选区未进入协调器");
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
}

final class ChunkListTask {
    static int started;
    static int startedCount;
    static boolean stopped;
    static boolean failStart;
    static CompletableFuture<long[]> restoreChunks(String name, int count) {
        return CompletableFuture.failedFuture(new AssertionError("新任务应直接复用选区"));
    }
    static String write(Path path, ChunkListType type, long[] chunks) {
        return type.prefix + "00000000-0000-0000-0000-000000000001";
    }
    static Object start(String name, double x, double z, int radius, int count) {
        if (failStart) throw new IllegalStateException("模拟坐标表不可用");
        stopped = false;
        startedCount = count;
        started++;
        return ChunkyProvider.register("minecraft:overworld", false);
    }
    static boolean matches(Object task, String name) { return true; }
    static long checked(Object task) { return 2; }
    static MenuTask progress(Object task, long id, String phase) {
        return new MenuTask(id, phase, MenuTask.State.RUNNING, checked(task), startedCount);
    }
    static void stop(Object task) { stopped = true; }
}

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
