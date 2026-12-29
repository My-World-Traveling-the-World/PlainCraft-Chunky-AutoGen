package local.plaincraftchunkyautogen;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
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
        onServerStopping(nextB);
        Files.delete(a.save);
        Files.delete(b.save);
        System.out.println("PASS Chunky queue session: idle, reselect, switch, late events, readiness retries, restore, cancel");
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
        WallChunkyTask.failStart = true;
        queueWall(server, server.level, chunks);
        onServerTick(server);
        check(!hasPendingQueue(server) && !preflight && !exclusive && Files.notExists(path), "启动失败后未释放选区");
        WallChunkyTask.failStart = false;
        state = ReadinessState.IN_PROGRESS;
        queueWall(server, server.level, chunks);
        onServerTick(server);
        check(preflight && !exclusive, "长城选区跳过道路预检");
        String saved = Files.readString(path);
        check(saved.contains("regions=-1,-1;3,0"), "外接矩形或负坐标产生多余区域");
        onServerStopping(server);
        Files.writeString(path, saved.replace("regions=-1,-1;3,0", "regions=-1,-1;3,0;-1,-1"));
        int requests = server.level.requests;
        int dispatched = server.level.dispatched;
        onServerStarted(server);
        state = ReadinessState.READY;
        onServerTick(server);
        check(exclusive && wallStatus(server, false).contains("2/3"), "长城选区重开后未恢复");
        check(WallChunkyTask.started == 1, "长城选区重复派发");
        check(server.level.requests == requests + 2 && server.level.dispatched == dispatched + 2, "恢复后重复申请或登记相同区域");
        wallStatus(server, true);
        check(WallChunkyTask.stopped && !exclusive && !hasPendingQueue(server), "长城任务未独立取消");
        ChunkyProvider.clear();
    }

    private static void checkReselection(MinecraftServer server) {
        state = ReadinessState.IN_PROGRESS;
        check(intercept(null, server, server.level, WORLD, 0, 0, "startup", 128, 4), "开局预检失败");
        check(hasPendingStartupQueue(server, WORLD), "开局队列丢失");
        check(intercept(null, server, server.level, WORLD, 0, 0, "manual", 100, 4), "手动重选失败");
        check(!hasPendingStartupQueue(server, WORLD), "手动任务仍标为开局");
        cancelPending(server);
        check(!preflight && !hasPendingQueue(server), "预检取消失败");
        state = ReadinessState.READY;
        submit(server);
        Object oldTask = ChunkyProvider.register(WORLD, false);
        onTaskStarted(oldTask);
        ChunkyProvider.clear();
        cancel(server, server.level);
        submit(server);
        Object nextTask = ChunkyProvider.register(WORLD, false);
        onTaskStarted(nextTask);
        onTaskFinished(oldTask, 0);
        check(exclusive && hasPendingQueue(server), "同半径重选被旧回调取消");
        ChunkyProvider.clear();
        onTaskFinished(nextTask, 0);
        check(!preflight && !exclusive && !hasPendingQueue(server), "短任务未完成交接");
    }

    private static void submit(MinecraftServer server) {
        check(intercept(null, server, server.level, WORLD, 0, 0, "manual", 32, 4), "选区未进入协调器");
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
}

final class WallChunkyTask {
    static int started;
    static boolean stopped;
    static boolean failStart;
    static String write(Path path, long[] chunks) { return "plaincraft-wall-00000000-0000-0000-0000-000000000001"; }
    static Object start(String name, double x, double z, int radius, int count) {
        if (failStart) throw new IllegalStateException("模拟坐标表不可用");
        if (count != 3) throw new AssertionError("恢复后区块数量改变");
        started++;
        return ChunkyProvider.register("minecraft:overworld", false);
    }
    static boolean matches(Object task, String name) { return true; }
    static long checked(Object task) { return 2; }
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
