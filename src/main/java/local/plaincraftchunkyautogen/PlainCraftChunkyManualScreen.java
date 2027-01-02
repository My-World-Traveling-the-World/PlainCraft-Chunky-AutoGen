package local.plaincraftchunkyautogen;

import static local.plaincraftchunkyautogen.ChunkyMenuArt.*;

import java.io.IOException;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.Properties;
import local.plaincraftchunkyautogen.ChunkyMenuArt.Control;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;

/** 手动预生成。服务端确认选区后才切换到进度页，关闭窗口不停止预生成。 */
public final class PlainCraftChunkyManualScreen extends Screen {
    private static int nextSerial;
    private final EnumMap<MenuTarget, Control> tabs = new EnumMap<>(MenuTarget.class);
    private MenuTarget selected = MenuTarget.NEARBY;
    private MenuTask task = MenuTask.IDLE;
    private MenuLayout box;
    private ChunkyMenuArt art;
    private EditBox radius;
    private Control minus, plus, back, action, close, keep, stop;
    private boolean confirming, authorized, connected, submitted;
    private int serial, ticks, nextQuery, nextWallCount, lastReply, submittedAt, size = -1;
    private long previousId;
    private String message = "";

    public PlainCraftChunkyManualScreen() {
        super(Component.literal("Chunky 区块预生成"));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        box = MenuLayout.fit(width, height);
        art = new ChunkyMenuArt(font, box);
        for (MenuTarget target : MenuTarget.values()) {
            tabs.put(target, addRenderableWidget(art.new Control(target, b -> select(target))));
        }
        close = addRenderableWidget(art.new Control(box.right() - 19, box.y() + box.header() / 2 - 8,
                19, 18, "×", b -> onClose()));
        int editY = box.rowCenter(1) - 8;
        int editX = box.right() - 102;
        minus = addRenderableWidget(art.new Control(editX, editY, 16, 16, "−", b -> step(-1)));
        String value = radius == null ? defaultRadius() : radius.getValue();
        radius = new EditBox(font, editX + 19, editY, 36, 16, Component.literal("生成半径（区块）"));
        radius.setMaxLength(4);
        radius.setFilter(s -> s.chars().allMatch(ch -> ch >= '0' && ch <= '9'));
        radius.setValue(value);
        radius.setTextColor(GOLD);
        radius.setResponder(s -> { message = ""; updateControls(); });
        addRenderableWidget(radius);
        plus = addRenderableWidget(art.new Control(editX + 58, editY, 16, 16, "+", b -> step(1)));
        int buttonHeight = box.compact() ? 20 : 23;
        int buttonY = box.footerCenter() - buttonHeight / 2;
        int buttonWidth = box.compact() ? 73 : 92;
        int backWidth = box.compact() ? 47 : 54;
        back = addRenderableWidget(art.new Control(box.right() - buttonWidth - backWidth - 6, buttonY,
                backWidth, buttonHeight, "返回", b -> onClose()));
        action = addRenderableWidget(art.new Control(box.right() - buttonWidth, buttonY, buttonWidth,
                buttonHeight, "开始预生成", b -> act()));
        keep = addRenderableWidget(art.new Control(width / 2 - 76, height / 2 + 13, 72, 20, "继续生成", b -> confirm(false)));
        stop = addRenderableWidget(art.new Control(width / 2 + 4, height / 2 + 13, 72, 20, "确认取消", b -> cancelTask()));
        stop.style = Style.CANCEL;
        resetQuery();
    }

    private static String defaultRadius() {
        var path = FabricLoader.getInstance().getConfigDir().resolve("plaincraft-chunky-autogen.properties");
        if (Files.isRegularFile(path)) {
            var settings = new Properties();
            try (var input = Files.newBufferedReader(path)) {
                settings.load(input);
                int radius = Integer.parseInt(settings.getProperty("radiusChunks", "32").trim());
                return Integer.toString(Math.clamp(radius, 1, 8192));
            } catch (IOException | IllegalArgumentException ignored) {
                // 仍可手动输入半径。
            }
        }
        return "32";
    }

    private int radiusValue() {
        return radius.getValue().isEmpty() ? 0 : Integer.parseInt(radius.getValue());
    }

    private void step(int delta) {
        radius.setValue(Integer.toString(Math.clamp(radiusValue() + delta, 1, 8192)));
    }

    private boolean mainWorld() {
        return minecraft.level != null && minecraft.level.dimension() == Level.OVERWORLD;
    }

    private void select(MenuTarget target) {
        if (task.active() || confirming || submitted) return;
        selected = target;
        task = MenuTask.IDLE;
        message = "";
        resetQuery();
    }

    private void resetQuery() {
        size = -1;
        nextWallCount = ticks;
        serial = ++nextSerial;
        query(0);
        updateControls();
    }

    private void query(long cancelId) {
        nextQuery = ticks + (task.active() || submitted ? 10 : 20);
        if (!ClientPlayNetworking.canSend(ChunkyMenuProtocol.Query.TYPE)) {
            connected = false;
            message = "服务端未启用新版菜单";
            return;
        }
        boolean inspect = selected != MenuTarget.NEARBY && !task.active() && !submitted;
        if (inspect && selected == MenuTarget.WALL) {
            inspect = size <= 0 && ticks >= nextWallCount;
            if (inspect) nextWallCount = ticks + 100;
        }
        ClientPlayNetworking.send(new ChunkyMenuProtocol.Query(serial, selected, inspect, cancelId));
    }

    @Override public void tick() {
        ticks++;
        if (ticks >= nextQuery) query(0);
        if (ticks - lastReply > 100 && connected) {
            connected = false;
            confirming = false;
            submitted = false;
            message = "等待服务器响应";
            updateControls();
        }
    }

    void receive(ChunkyMenuProtocol.Reply reply) {
        if (reply.serial() != serial) return;
        lastReply = ticks;
        if (!connected) message = "";
        connected = true;
        authorized = reply.permitted();
        MenuTask current = reply.task();
        // 打开菜单时忽略前一场已结束的任务。只显示亲自看到或刚刚提交的这一次结果。
        boolean observed = task.active() && task.id() == current.id();
        boolean newTask = submitted && current.id() != previousId;
        // 命令和状态查询可能在相邻的服务端刻处理。
        if (authorized && submitted && !current.active() && !newTask && ticks - submittedAt < 20) return;
        if (current.active()) {
            if (!observed) confirming = false;
            MenuTarget activeTarget = MenuTarget.forTask(current);
            if (activeTarget != selected) size = -1;
            selected = activeTarget;
            message = "";
            task = current;
        } else if (observed || newTask || task.active() || submitted) {
            confirming = false;
            if ((observed || newTask) && current.state() == MenuTask.State.DONE) {
                task = current;
            } else {
                task = MenuTask.IDLE;
                message = submitted && !newTask ? "请求未生效，请查看聊天提示" : switch (current.state()) {
                    case FAILED -> "任务启动失败，请查看日志";
                    case STOPPED -> "任务已停止，已生成区块保留";
                    default -> "任务已结束";
                };
            }
        }
        submitted = false;
        previousId = current.id();
        if (!authorized || current.active()) size = -1;
        else if (reply.size() >= 0 || selected != MenuTarget.WALL) size = reply.size();
        updateControls();
    }

    private boolean progressPage() { return task.active() || task.state() == MenuTask.State.DONE; }

    private String restriction() {
        if (!connected) return message.isEmpty() ? "正在读取服务器状态" : message;
        if (!authorized) return "需要权限等级 2";
        if (task.active()) {
            if (selected == MenuTarget.WALL && !mainWorld()) return "请在主世界管理长城任务";
            return "";
        }
        if (submitted) return "等待服务端确认";
        if (selected == MenuTarget.NEARBY) {
            return radiusValue() < 1 || radiusValue() > 8192 ? "半径需为 1 至 8192 的整数" : "";
        }
        if (!mainWorld()) return "请在主世界使用";
        if (size < 0) return "等待" + selected.label + "发布位置";
        if (size == 0) return selected == MenuTarget.WALL ? "长城群系尚未发布" : "已在目标中心区块";
        return "";
    }

    private void updateControls() {
        boolean running = task.active();
        boolean showRadius = selected == MenuTarget.NEARBY && !progressPage();
        tabs.forEach((target, button) -> {
            button.selected = selected == target;
            button.active = !confirming && !running && !submitted;
        });
        radius.visible = minus.visible = plus.visible = showRadius;
        radius.active = showRadius && !submitted;
        if (!radius.active && getFocused() == radius) setFocused(null);
        minus.active = radius.active && radiusValue() > 1;
        plus.active = radius.active && radiusValue() < 8192;
        keep.visible = stop.visible = keep.active = stop.active = confirming;
        close.active = back.active = !confirming;
        back.setMessage(Component.literal(running ? "关闭菜单" : "返回"));
        boolean done = task.state() == MenuTask.State.DONE;
        action.active = !confirming && (done || restriction().isEmpty());
        action.style = running ? Style.CANCEL : Style.START;
        action.setMessage(Component.literal(running ? "取消任务" : done ? "完成" : "开始预生成"));
    }

    private void act() {
        if (!action.active) return;
        if (task.active()) {
            confirm(true);
        } else if (task.state() == MenuTask.State.DONE) {
            select(MenuTarget.NEARBY);
        } else {
            submitted = true;
            submittedAt = ticks;
            PlainCraftChunkyAutoGenClient.sendCommand(selected.menuCommand(radiusValue()));
            serial = ++nextSerial;
            query(0);
            updateControls();
        }
    }

    private void confirm(boolean value) {
        confirming = value;
        updateControls();
        setFocused(value ? keep : action);
    }

    private void cancelTask() {
        if (!confirming || !task.active()) return;
        confirm(false);
        serial = ++nextSerial;
        query(task.id());
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (confirming && key == GLFW.GLFW_KEY_ESCAPE) {
            confirm(false);
            return true;
        }
        if (!confirming && !task.active() && !submitted && getFocused() != radius
                && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN)) {
            var targets = MenuTarget.values();
            select(targets[Math.floorMod(selected.ordinal() + (key == GLFW.GLFW_KEY_UP ? -1 : 1), targets.length)]);
            setFocused(tabs.get(selected));
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        String dimension = mainWorld() ? "主世界" : "当前维度";
        String location = dimension;
        if (minecraft.player != null) {
            var pos = minecraft.player.blockPosition();
            location += "  |  X " + pos.getX() + "   Z " + pos.getZ();
        }
        String title = progressPage() && selected == MenuTarget.NEARBY && !"manual".equals(task.phase())
                ? "Chunky 当前任务" : selected.title;
        art.draw(g, selected, title, location);
        if (progressPage()) art.progress(g, task);
        else drawSettings(g);
        drawHint(g);
        for (var tab : tabs.values()) tab.render(g, mouseX, mouseY, partialTick);
        close.render(g, mouseX, mouseY, partialTick);
        minus.render(g, mouseX, mouseY, partialTick);
        radius.render(g, mouseX, mouseY, partialTick);
        plus.render(g, mouseX, mouseY, partialTick);
        back.render(g, mouseX, mouseY, partialTick);
        action.render(g, mouseX, mouseY, partialTick);
        if (confirming) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(0, 0, width, height, 0xb0061019);
            frame(g, width / 2 - 100, height / 2 - 44, 200, 88);
            g.drawCenteredString(font, "取消当前预生成？", width / 2, height / 2 - 29, GOLD);
            g.drawCenteredString(font, "已生成的区块会保留", width / 2, height / 2 - 10, WHITE);
            keep.render(g, mouseX, mouseY, partialTick);
            stop.render(g, mouseX, mouseY, partialTick);
            g.pose().popPose();
        }
    }

    private void drawSettings(GuiGraphics g) {
        switch (selected) {
            case NEARBY -> {
                art.row(g, 0, "范围形状", "圆形", WHITE);
                art.row(g, 1, "生成半径", "", WHITE);
                g.drawString(font, "区块", box.right() - 25, box.rowCenter(1) - 4, MUTED);
            }
            case WALL -> {
                art.row(g, 0, "选区范围", "已发布的全部长城群系", WHITE);
                art.row(g, 1, "区块总数", size >= 0 ? format(size) + " 个区块" : "…", GOLD);
            }
            case ERDTREE, CITY -> {
                art.row(g, 0, "直线距离", size >= 0 ? format(size) + " 格" : "…", WHITE);
                art.row(g, 1, "沿线宽度", "左右各 " + ChunkCorridor.SIDE + " 区块，共 " + (ChunkCorridor.SIDE * 2 + 1) + " 区块", GOLD);
            }
        }
        art.row(g, 2, "并发调节", "服务端自动调节", WHITE);
    }

    private void drawHint(GuiGraphics g) {
        String text = restriction();
        int color = WARN;
        if (task.state() == MenuTask.State.DONE) {
            text = "选区已检查完毕";
            color = GREEN;
        } else if (text.isEmpty()) {
            if (task.state() == MenuTask.State.RUNNING && AdaptiveChunkController.waitingForHeap()) {
                text = "内存恢复后自动继续";
            } else if (task.active()) {
                text = "关闭菜单后继续生成";
                color = GREEN;
            } else if (!message.isEmpty()) {
                text = message;
            } else {
                text = (box.compact() ? "" : "对应指令  ") + "/" + selected.startCommand(radiusValue());
                color = MUTED;
            }
        }
        g.drawString(font, art.fit(text, back.getX() - box.left() - 5), box.left(), box.footerCenter() - 4, color);
    }
}
