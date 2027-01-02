package local.plaincraftchunkyautogen;

import com.mojang.brigadier.CommandDispatcher;
import io.netty.buffer.Unpooled;
import java.util.function.Function;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** 离线解析命令，确认权限在注册时即生效。测试只解析，不派发区块任务。 */
public final class ManualCommandCheck {
    private static void checkPreflightBudget() {
        String key = "plaincraft.autotune.heapPressure";
        String previous = System.getProperty(key);
        try {
            AdaptiveChunkController.setRoadReadinessPreflightActive(true);
            int[] expected = {14, 10, 7, 1};
            for (int i = 0; i < expected.length; i++) {
                System.setProperty(key, Integer.toString(i));
                if (AdaptiveChunkController.preflightSamplerThreads(14) != expected[i]) throw new AssertionError(i);
            }
        } finally {
            AdaptiveChunkController.setRoadReadinessPreflightActive(false);
            if (previous == null) System.clearProperty(key);
            else System.setProperty(key, previous);
        }
        if (AdaptiveChunkController.preflightSamplerThreads(14) != -1) throw new AssertionError("预检结束未释放");
    }

    public static void main(String[] args) {
        checkPreflightBudget();
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        var nativeRoot = dispatcher.register(Commands.literal("chunky")
                .then(Commands.literal("progress").executes(context -> 1)));
        new PlainCraftChunkyAutoGen().registerManualCommands(dispatcher);
        if (nativeRoot != dispatcher.getRoot().getChild("chunky") || nativeRoot.getChild("progress") == null) {
            throw new AssertionError("原有 Chunky 命令丢失");
        }
        if (nativeRoot.getChild("wall") != null) throw new AssertionError("长城未加载时出现了长城命令");
        WallChunkyTask.register(dispatcher);
        var occupied = new CommandDispatcher<CommandSourceStack>();
        var thirdPartyWall = Commands.literal("wall").executes(context -> 42).build();
        occupied.register(Commands.literal("chunky").then(thirdPartyWall));
        new PlainCraftChunkyAutoGen().registerManualCommands(occupied);
        WallChunkyTask.register(occupied);
        if (thirdPartyWall.getChild("cancel") != null
                || occupied.getRoot().getChild("chunky").getChild("wall") != thirdPartyWall) {
            throw new AssertionError("已有同名子命令被覆盖");
        }
        String[] commands = {"plaincraftchunky start 1 0", "plaincraftchunky start 8192 2048", "plaincraftchunky cancel",
                "plaincraftchunky enable", "plaincraftchunky disable", "plaincraftchunky status",
                "chunky line erdtree", "chunky line city", "chunky line status", "chunky line cancel",
                "plaincraftchunky line erdtree", "plaincraftchunky line city", "plaincraftchunky line status", "plaincraftchunky line cancel",
                "chunky wall", "chunky wall status", "chunky wall cancel",
                "plaincraftchunky wall", "plaincraftchunky wall status", "plaincraftchunky wall cancel",
                "greatwall chunky", "greatwall chunky status", "greatwall chunky cancel"};
        for (int level = 0; level <= 4; level++) {
            var source = new CommandSourceStack(CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null,
                    level, "test", Component.empty(), null, null);
            for (String command : commands) {
                var parsed = dispatcher.parse(command, source);
                boolean executable = !parsed.getReader().canRead() && parsed.getContext().getCommand() != null;
                if (executable != (level >= 2)) {
                    throw new AssertionError("权限等级 " + level + " 的命令解析结果异常 " + command);
                }
            }
        }
        for (int[] bounds : new int[][] {null, {1, 2}, {1, 2, 0}, {-17, 0, 2600}, {200, -80, 1024, 16}}) {
            Function<ServerLevel, int[]> provider = level -> bounds;
            boolean valid = bounds != null && bounds.length >= 3 && bounds[2] > 0;
            if (LandmarkLineCommand.publishedBounds(provider, null) != (valid ? bounds : null)) {
                throw new AssertionError("巨构发布范围读取错误");
            }
        }
        if (LandmarkLineCommand.publishedBounds(null, null) != null) throw new AssertionError("缺少模组时虚构了坐标");
        System.out.println("PASS Chunky manual commands, permission levels 0..4, published landmark bounds");
        checkMenu(dispatcher);
        CacheRetentionCheck.main(args);
    }

    private static void checkMenu(CommandDispatcher<CommandSourceStack> dispatcher) {
        var source = new CommandSourceStack(CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null,
                2, "test", Component.empty(), null, null);
        String[] commands = {"plaincraftchunky start 32 0", "plaincraftchunky wall",
                "plaincraftchunky line erdtree", "plaincraftchunky line city"};
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (MenuTarget target : MenuTarget.values()) {
                String command = target.menuCommand(32);
                var parsed = dispatcher.parse(command, source);
                if (!command.equals(commands[target.ordinal()]) || parsed.getReader().canRead()
                        || parsed.getContext().getCommand() == null) throw new AssertionError(command);
                String phase = target.list == null ? "manual" : target.list.phase;
                var task = new MenuTask(12, phase, MenuTask.State.RUNNING, 3_000_000_000L, 4_000_000_000L);
                if (task.percent() != 75 || MenuTarget.forTask(task) != target) throw new AssertionError(target);
                var query = new ChunkyMenuProtocol.Query(101, target, true, -3);
                var reply = new ChunkyMenuProtocol.Reply(101, true, -1, task);
                ChunkyMenuProtocol.Query.CODEC.encode(buffer, query);
                ChunkyMenuProtocol.Reply.CODEC.encode(buffer, reply);
                if (!query.equals(ChunkyMenuProtocol.Query.CODEC.decode(buffer))
                        || !reply.equals(ChunkyMenuProtocol.Reply.CODEC.decode(buffer)) || buffer.isReadable()) {
                    throw new AssertionError("菜单状态同步丢失字段");
                }
            }
        } finally {
            buffer.release();
        }
        for (int[] resolution : new int[][] {{320, 240}, {367, 244}, {551, 366}, {640, 360}, {960, 540}}) {
            var box = MenuLayout.fit(resolution[0], resolution[1]);
            if (box.x() < 0 || box.y() < 0 || box.tabHeight() < 27 || box.artBottom() - box.top() < 64
                    || box.right() - box.panel() < 170 || box.rowCenter(2) + 8 >= box.bottom()
                    || box.tabY(3) + box.tabHeight() != box.bottom() || box.footerCenter() + 12 >= resolution[1]) {
                throw new AssertionError("菜单越界 " + box);
            }
        }
        System.out.println("PASS menu: four launch actions, protocol round trip, five GUI scales");
    }
}
