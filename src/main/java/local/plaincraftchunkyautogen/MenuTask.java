package local.plaincraftchunkyautogen;

/** 河网和村路使用阶段百分比，道路使用区域数，生成使用 Chunky 迭代器计数。 */
record MenuTask(long id, String phase, State state, long done, long total, int elapsedSeconds) {
    enum State {
        IDLE, CHECKING, RUNNING, DONE, STOPPED, FAILED, READING, RIVERS, VILLAGES;

        boolean timed() {
            return this == READING || this == RIVERS || this == VILLAGES;
        }
    }

    MenuTask(long id, String phase, State state, long done, long total) {
        this(id, phase, state, done, total, 0);
    }

    static final MenuTask IDLE = new MenuTask(0, "", State.IDLE, 0, 0);

    boolean active() {
        return checking() || state == State.RUNNING;
    }

    boolean checking() {
        return state == State.CHECKING || state.timed();
    }

    String preflightLabel() {
        return switch (state) {
            case READING -> "读取选区";
            case RIVERS -> "预热沿线河网";
            case VILLAGES -> "补接两侧村庄";
            default -> "预检道路区域";
        };
    }

    String preflightStatus() {
        if (state == State.CHECKING) return preflightLabel() + "  已就绪区域 " + done + "/" + total;
        return preflightLabel() + (total > 0 ? "  " + percent() + "%" : "…") + "  " + elapsedSeconds + " 秒";
    }

    int percent() {
        return total <= 0 ? 0 : (int) Math.clamp(100.0 * done / total, 0, 100);
    }
}
