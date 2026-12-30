package local.plaincraftchunkyautogen;

/** 使用 Minecraft GUI 坐标计算布局。小窗口保留四个目标和三行参数，优先压缩插画。 */
record MenuLayout(int x, int y, int width, int height, int margin, int header, int footer,
                  int inset, int navWidth, int row, int gap, int tabHeight) {
    static MenuLayout fit(int screenWidth, int screenHeight) {
        int height = Math.min(336, screenHeight - 14);
        int width = Math.min(Math.min(screenWidth - 14, 520), height * 17 / 10);
        int margin = Math.clamp(width / 36, 8, 14);
        int header = Math.clamp(height / 7, 30, 44);
        int footer = Math.clamp(height / 6, 35, 47);
        int inset = Math.clamp(height / 28, 6, 11);
        int nav = width * 28 / 100;
        int row = Math.clamp(height / 11, 20, 27);
        int gap = Math.clamp(height / 60, 3, 5);
        int tab = (height - header - footer - 2 * inset - 3 * gap) / 4;
        return new MenuLayout((screenWidth - width) / 2, (screenHeight - height) / 2, width, height,
                margin, header, footer, inset, nav, row, gap, tab);
    }

    int left() { return x + margin; }
    int right() { return x + width - margin; }
    int top() { return y + header + inset; }
    int bottom() { return top() + tabHeight * 4 + gap * 3; }
    int panel() { return left() + navWidth + inset; }
    int artBottom() { return bottom() - row * 3; }
    int rowCenter(int index) { return artBottom() + row * index + row / 2; }
    int footerCenter() { return y + height - footer / 2; }
    int tabY(int index) { return top() + index * (tabHeight + gap); }
    boolean compact() { return width < 420; }
}
