package local.plaincraftchunkyautogen;

import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** 菜单图像和控件共用一套像素边框。插画仅表示目标，数量由服务端提供。 */
final class ChunkyMenuArt {
    static final int GOLD = 0xffffd994;
    static final int WHITE = 0xfff4efdf;
    static final int MUTED = 0xffafbfbe;
    static final int RULE = 0xff39444c;
    static final int GREEN = 0xffa9e5ba;
    static final int WARN = 0xffffb594;
    private static final int DARK = 0xff111b23;
    private static final ResourceLocation COMPASS = texture("compass_icon");
    private final Font font;
    private final MenuLayout box;
    private final ResourceLocation[] scenes = new ResourceLocation[MenuTarget.values().length];

    ChunkyMenuArt(Font font, MenuLayout box) {
        this.font = font;
        this.box = box;
        for (MenuTarget target : MenuTarget.values()) {
            scenes[target.ordinal()] = texture(target.name().toLowerCase(Locale.ROOT) + "_scene");
        }
    }

    private static ResourceLocation texture(String name) {
        return ChunkyMenuProtocol.id("textures/gui/chunky/" + name + ".png");
    }

    private static void icon(GuiGraphics g, ResourceLocation image, int x, int y, int size) {
        g.blit(image, x, y, size, size, 0, 0, 36, 36, 36, 36);
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y, x + w + 1, y + h + 3, 0xb8090e13);
        g.fillGradient(x, y, x + w, y + h, 0xff1f2c36, 0xff141e27);
        g.renderOutline(x, y, w, h, 0xff8b7856);
        g.renderOutline(x + 2, y + 2, w - 4, h - 4, 0xff504c3e);
        for (int dx : new int[] {0, w - 1}) {
            for (int dy : new int[] {0, h - 1}) {
                int u = dx == 0 ? 1 : -1;
                int v = dy == 0 ? 1 : -1;
                int cx = x + dx, cy = y + dy;
                g.hLine(cx, cx + 12 * u, cy, 0xffdfbb79);
                g.vLine(cx, cy, cy + 12 * v, 0xffdfbb79);
                g.fill(cx + u * 2, cy + v * 2, cx + u * 6, cy + v * 6, GOLD);
            }
        }
    }

    void draw(GuiGraphics g, MenuTarget target, String title, String location) {
        frame(g, box.x(), box.y(), box.width(), box.height());
        int left = box.left(), right = box.right();
        int cy = box.y() + box.header() / 2 + 1;
        int size = box.compact() ? 18 : 23;
        icon(g, COMPASS, left, cy - size / 2, size);
        int x = left + size + 5;
        g.drawString(font, "Chunky", x, cy - 4, GOLD);
        x += font.width("Chunky") + 8;
        g.drawString(font, "区块预生成", x, cy - 4, WHITE);
        int free = right - 30 - x - font.width("区块预生成") - 12;
        if (font.width(location) <= free) {
            int start = right - 30 - font.width(location);
            g.fill(start - 8, cy - 2, start - 4, cy + 2, GREEN);
            g.drawString(font, location, start, cy - 4, MUTED);
        }
        g.hLine(left, right - 1, box.y() + box.header(), 0xff575348);
        g.hLine(left, right - 1, box.y() + box.height() - box.footer(), 0xff575348);
        int panel = box.panel(), top = box.top(), split = box.artBottom();
        g.fill(panel, top, right, box.bottom(), DARK);
        g.blit(scenes[target.ordinal()], panel, top, right - panel, split - top, 0, 0, 300, 110, 300, 110);
        g.fillGradient(panel, split - 24, right, split, 0x0007111a, 0xef07111a);
        g.renderOutline(panel, top, right - panel, box.bottom() - top, 0xff4a535b);
        g.hLine(panel, right - 1, split, 0xff85704e);
        g.drawString(font, fit(title, right - panel - 16), panel + 8, split - 15, WHITE);
    }

    String fit(String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }

    void row(GuiGraphics g, int index, String label, String value, int color) {
        int y = box.rowCenter(index) - 4;
        int x = box.panel() + 8;
        int end = box.right() - 8;
        if (index > 0) g.hLine(x, end, box.artBottom() + index * box.row(), RULE);
        g.drawString(font, label, x, y, MUTED);
        String text = fit(value, end - x - font.width(label) - 5);
        g.drawString(font, text, end - font.width(text), y, color);
    }

    void progress(GuiGraphics g, MenuTask task) {
        String phase = switch (task.state()) {
            case READING, RIVERS, VILLAGES, CHECKING -> task.preflightLabel();
            case DONE -> "预生成完成";
            case RUNNING -> AdaptiveChunkController.waitingForHeap() ? "等待内存回收" : "正在预生成";
            default -> "正在预生成";
        };
        int x = box.panel() + 8, right = box.right() - 8;
        int y = box.artBottom() + box.row() / 2 - 6;
        g.drawString(font, phase, x, y, WHITE);
        String percent = task.total() > 0 ? task.percent() + "%" : "…";
        g.drawString(font, percent, right - font.width(percent), y, GOLD);
        int bar = box.artBottom() + box.row() - 4;
        g.fill(x, bar, right, bar + 7, 0xff070e12);
        g.renderOutline(x, bar, right - x, 7, 0xff455058);
        int filled = x + 2 + (right - x - 4) * task.percent() / 100;
        if (filled > x + 2) {
            g.fillGradient(x + 2, bar + 2, filled, bar + 5, GOLD, 0xffbc803e);
            for (int k = x + 11; k < filled; k += 10) g.fill(k, bar + 2, k + 1, bar + 5, 0x66434333);
        }
        if (task.state().timed()) {
            row(g, 1, "当前操作", switch (task.state()) {
                case RIVERS -> "计算河流板块";
                case VILLAGES -> "复核村路连接";
                default -> "核对区块清单";
            }, WHITE);
            row(g, 2, "阶段用时", task.elapsedSeconds() + " 秒", WHITE);
            return;
        }
        String count = format(task.done()) + " / " + (task.total() > 0 ? format(task.total()) : "…");
        g.drawString(font, task.checking() ? "已就绪区域" : "已检查区块", x, box.rowCenter(1) - 3, MUTED);
        String fitted = fit(count, right - x - font.width("已检查区块") - 4);
        g.drawString(font, fitted, right - font.width(fitted), box.rowCenter(1) - 3, WHITE);
        if (task.checking()) row(g, 2, "当前操作", "等待区域规划就绪", WHITE);
        else row(g, 2, "剩余区块", task.total() > 0 ? format(Math.max(0, task.total() - task.done())) : "…", WHITE);
    }

    static String format(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    enum Style { TAB, NEUTRAL, START, CANCEL }

    final class Control extends Button {
        private final MenuTarget target;
        private final ResourceLocation image;
        Style style;
        boolean selected;

        Control(int x, int y, int w, int h, String text, OnPress press) {
            super(x, y, w, h, Component.literal(text), press, DEFAULT_NARRATION);
            style = Style.NEUTRAL;
            target = null;
            image = null;
        }

        Control(MenuTarget target, OnPress press) {
            super(box.left(), box.tabY(target.ordinal()), box.navWidth(), box.tabHeight(),
                    Component.literal(target.label + "，" + target.subtitle), press, DEFAULT_NARRATION);
            this.target = target;
            image = texture(target.name().toLowerCase(Locale.ROOT) + "_icon");
            style = Style.TAB;
        }

        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hover = active && isHoveredOrFocused();
            int bg = hover ? 0xff394c58 : 0xff293844;
            int rim = 0xff536069, bottom = 0xff142029, ink = WHITE;
            if (style == Style.START) {
                bg = hover ? 0xfffbd184 : 0xffe7b564;
                rim = GOLD;
                bottom = 0xffa47033;
                ink = 0xff30220e;
            } else if (style == Style.CANCEL) {
                bg = hover ? 0xff773e33 : 0xff58322d;
                rim = 0xffb06a58;
                bottom = 0xff39221f;
                ink = WARN;
            } else if (selected) {
                bg = 0xff403727;
                rim = 0xffe0b470;
                bottom = 0xff393224;
                ink = GOLD;
            }
            g.fill(x, y, x + w, y + h, bg);
            g.fill(x, y + h - 3, x + w, y + h, bottom);
            g.renderOutline(x, y, w, h, hover ? 0xffffedc9 : rim);
            if (target != null) {
                if (selected) g.fill(x + 1, y + 1, x + 3, y + h - 1, GOLD);
                int size = Math.min(box.compact() ? 18 : 25, h - 6);
                icon(g, image, x + 5, y + (h - size) / 2, size);
                int textX = x + size + 8;
                int free = x + w - textX - 3;
                g.drawString(font, fit(target.label, free), textX, y + h / 2 - 11, ink);
                String subtitle = target.subtitle;
                if (target == MenuTarget.NEARBY && font.width(subtitle) > free) subtitle = "圆形范围";
                g.drawString(font, fit(subtitle, free), textX, y + h / 2 + 2, selected ? 0xffdccba6 : MUTED);
                if (selected && free > font.width(subtitle) + 10) {
                    g.fill(x + w - 9, y + h / 2 - 2, x + w - 5, y + h / 2 + 2, GOLD);
                }
            } else {
                String label = fit(getMessage().getString(), w - 4);
                g.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 9) / 2, ink, style != Style.START);
            }
            if (!active && !selected) g.fill(x, y, x + w, y + h, 0x830c1720);
        }
    }
}
