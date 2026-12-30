package local.plaincraftchunkyautogen;

/** 预检按区域计数，运行按 Chunky 实际迭代器计数。编号只在本次服务器会话内使用。 */
record MenuTask(long id, String phase, State state, long done, long total) {
    enum State { IDLE, CHECKING, RUNNING, DONE, STOPPED, FAILED }

    static final MenuTask IDLE = new MenuTask(0, "", State.IDLE, 0, 0);

    boolean active() {
        return state == State.CHECKING || state == State.RUNNING;
    }

    int percent() {
        return total <= 0 ? 0 : (int) Math.clamp(100.0 * done / total, 0, 100);
    }
}
