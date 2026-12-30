package local.plaincraftchunkyautogen;

/** 校验失败时保留队列和原生任务，允许恢复原表后续跑。 */
final class InvalidChunkList extends IllegalStateException {
    InvalidChunkList(String message) {
        super(message);
    }

    InvalidChunkList(String message, Throwable cause) {
        super(message, cause);
    }
}
