/* 文件职责：在预生成期间暂停昼夜，保留规则恢复与独立控制。 */
package local.plaincraftchunkyautogen;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.shiroha233.roadweaver.api.incoming.ChunkyRuntimeApi;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 只改变昼夜循环，保留旧命令和异常退出的恢复标记。任务来源走公共 API，
 * 因为除本模组外，道路也会通过它报告正在执行的预生成任务。 */
public final class ChunkyTimeFreeze implements ModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("PlainCraft Chunky Time Freeze");

    private static final String STATE_FILE = "plaincraft-chunky-time-freeze.properties";
    private static final String KEY_FROZEN_BY_US = "frozenByUs";

    /** 每多少 tick 检查一次闸门。10 tick = 0.5 秒，足够跟手又不浪费。 */
    private static final int POLL_INTERVAL_TICKS = 10;

    /** 当前是否<b>由我们</b>把规则冻着（用于判断该不该恢复）。 */
    private static volatile boolean frozenByUs;

    /** 玩家用 /plaincraftchunktime auto off 关掉自动行为时为 false。 */
    private static volatile boolean autoEnabled = true;

    private static int tickCounter;

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(this::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(this::restoreIfOwned);
        ServerTickEvents.END_SERVER_TICK.register(this::onEndServerTick);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("plaincraftchunktime")
                        .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())))
                        .then(Commands.literal("on").requires(source -> source.hasPermission(2)).executes(ctx -> manual(ctx.getSource(), true)))
                        .then(Commands.literal("off").requires(source -> source.hasPermission(2)).executes(ctx -> manual(ctx.getSource(), false)))
                        .then(Commands.literal("auto").requires(source -> source.hasPermission(2))
                                .then(Commands.literal("on").executes(ctx -> setAuto(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> setAuto(ctx.getSource(), false))))));

        LOGGER.info("【预生成时间】昼夜控制已载入");
    }

    // ------------------------------------------------------------------
    // 生命周期
    // ------------------------------------------------------------------

    private void onServerStarted(MinecraftServer server) {
        tickCounter = 0;
        frozenByUs = false;
        try {
            // 若上次是崩溃退出，规则可能还停在 false —— 恢复它。
            if (readFrozenFlag()) {
                applyRule(server, true);
                clearFrozenFlag();
                LOGGER.info("【预生成时间】已恢复异常退出前的昼夜循环");
            }
        } catch (Throwable failure) {
            LOGGER.warn("【预生成时间】恢复昼夜循环失败：{}", failure.toString());
        }
    }

    private void onEndServerTick(MinecraftServer server) {
        if (!autoEnabled) {
            return;
        }
        // 轮询而不是挂事件：不受 chunky-autogen 内部时序影响，也不会漏掉手动 /chunky start。
        if (++tickCounter < POLL_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        try {
            boolean shouldFreeze = chunkyActive();

            if (shouldFreeze && !frozenByUs) {
                // 只在原本为 true 时才动手，避免覆盖玩家自己的设置。
                if (isDaylightCycleOn(server)) {
                    applyRule(server, false);
                    frozenByUs = true;
                    writeFrozenFlag();
                    LOGGER.info("【预生成时间】已暂停昼夜循环");
                }
            } else if (!shouldFreeze && frozenByUs) {
                restoreIfOwned(server);
            }
        } catch (Throwable failure) {
            LOGGER.warn("【预生成时间】处理昼夜循环失败：{}", failure.toString());
        }
    }

    // ------------------------------------------------------------------
    // 闸门
    // ------------------------------------------------------------------

    private static boolean chunkyActive() {
        return ChunkyRuntimeApi.hasActiveTasks();
    }

    // ------------------------------------------------------------------
    // 规则读写
    // ------------------------------------------------------------------

    private static boolean isDaylightCycleOn(MinecraftServer server) {
        return server.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
    }

    /**
     * 写入 {@code doDaylightCycle}。
     *
     * <p>走 {@code GameRules.BooleanValue#set(boolean, MinecraftServer)} 而不是
     * {@code getRule(...)} 上的通用接口，因为只有这个重载会走
     * {@code onChanged} 回调 —— 那才是把新值同步给所有客户端的地方。
     * 少了它，服务端时间停了但客户端天空还在走。</p>
     */
    private static void applyRule(MinecraftServer server, boolean value) {
        server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(value, server);
    }

    // ------------------------------------------------------------------
    // 指令
    // ------------------------------------------------------------------

    private int status(CommandSourceStack source) {
        boolean on = isDaylightCycleOn(source.getServer());
        String text = "时间循环(doDaylightCycle)=" + (on ? "开" : "关")
                + "，自动冻结=" + (autoEnabled ? "开" : "关")
                + "，当前由本模组冻结=" + (frozenByUs ? "是" : "否")
                + "，Chunky任务=" + (chunkyActive() ? "进行中" : "空闲");
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private void restoreIfOwned(MinecraftServer server) {
        // 仅恢复自己更改的规则，玩家手动关闭昼夜循环时不会被开启。
        if (frozenByUs) {
            applyRule(server, true);
            frozenByUs = false;
            clearFrozenFlag();
            LOGGER.info("【预生成时间】已恢复昼夜循环");
        }
    }

    private int manual(CommandSourceStack source, boolean resume) {
        MinecraftServer server = source.getServer();
        applyRule(server, resume);
        frozenByUs = false;
        clearFrozenFlag();
        source.sendSuccess(() -> Component.literal(
                resume ? "已开启时间循环（太阳/月亮恢复移动）。" : "已冻结时间循环（太阳/月亮停止）。"), true);
        return 1;
    }

    private int setAuto(CommandSourceStack source, boolean enabled) {
        autoEnabled = enabled;
        if (!enabled) {
            // 关掉轮询前归还由本功能冻结的规则，否则任务结束也不会恢复。
            restoreIfOwned(source.getServer());
        }
        source.sendSuccess(() -> Component.literal(
                "Chunky 自动冻结时间已" + (enabled ? "开启" : "关闭") + "。"), true);
        return 1;
    }

    // ------------------------------------------------------------------
    // 崩溃恢复标记
    // ------------------------------------------------------------------

    private static Path statePath() {
        return FabricLoader.getInstance().getConfigDir().resolve(STATE_FILE);
    }

    private static boolean readFrozenFlag() {
        Path path = statePath();
        if (!Files.isRegularFile(path)) {
            return false;
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            properties.load(in);
        } catch (IOException failure) {
            return false;
        }
        return Boolean.parseBoolean(properties.getProperty(KEY_FROZEN_BY_US, "false").trim());
    }

    private static void writeFrozenFlag() {
        try {
            Path path = statePath();
            Files.createDirectories(path.getParent());
            Properties properties = new Properties();
            properties.setProperty(KEY_FROZEN_BY_US, "true");
            try (OutputStream out = Files.newOutputStream(path)) {
                properties.store(out, "PlainCraft Chunky Time Freeze - do not edit while the game is running");
            }
        } catch (IOException failure) {
            LOGGER.warn("【预生成时间】写入恢复标记失败：{}", failure.toString());
        }
    }

    private static void clearFrozenFlag() {
        try {
            Files.deleteIfExists(statePath());
        } catch (IOException failure) {
            LOGGER.warn("【预生成时间】清除恢复标记失败：{}", failure.toString());
        }
    }
}
