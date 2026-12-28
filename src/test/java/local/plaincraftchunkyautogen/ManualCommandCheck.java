package local.plaincraftchunkyautogen;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** 离线解析命令，确认权限在注册时即生效。测试只解析，不派发区块任务。 */
public final class ManualCommandCheck {
    public static void main(String[] args) {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        new PlainCraftChunkyAutoGen().registerManualCommands(dispatcher);
        WallChunkyTask.register(dispatcher);
        String[] commands = {"plaincraftchunky start 1 0", "plaincraftchunky start 8192 2048", "plaincraftchunky cancel",
                "plaincraftchunky enable", "plaincraftchunky disable", "plaincraftchunky status",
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
        System.out.println("PASS Chunky manual commands, permission levels 0..4");
    }
}
