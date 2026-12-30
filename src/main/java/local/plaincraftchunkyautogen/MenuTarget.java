package local.plaincraftchunkyautogen;

enum MenuTarget {
    NEARBY("当前位置", "圆形 · 自定义半径", "以当前位置为中心", null, "plaincraftchunky start"),
    WALL("万里长城", "全部长城群系", "沿长城全线预生成", ChunkListType.WALL, "chunky wall"),
    ERDTREE("黄金树", "直线到树心", "当前位置 → 黄金树中心", ChunkListType.ERDTREE, "chunky line erdtree"),
    CITY("圣名之城", "直线到城心", "当前位置 → 圣名之城中心", ChunkListType.CITY, "chunky line city");

    final String label;
    final String subtitle;
    final String title;
    final ChunkListType list;
    final String command;

    MenuTarget(String label, String subtitle, String title, ChunkListType list, String command) {
        this.label = label;
        this.subtitle = subtitle;
        this.title = title;
        this.list = list;
        this.command = command;
    }

    String startCommand(int radius) {
        if (this != NEARBY) return command;
        if (radius < 1 || radius > 8192) throw new IllegalArgumentException("生成半径超出范围");
        return command + " " + radius + " 0";
    }

    // 按钮经自有入口派发，以免执行第三方已经占用的 /chunky 子命令。
    String menuCommand(int radius) {
        return this == NEARBY ? startCommand(radius) : "plaincraft" + command;
    }

    static MenuTarget forTask(MenuTask task) {
        ChunkListType type = ChunkListType.forPhase(task.phase());
        for (MenuTarget target : values()) {
            if (target.list == type) return target;
        }
        return NEARBY;
    }
}
