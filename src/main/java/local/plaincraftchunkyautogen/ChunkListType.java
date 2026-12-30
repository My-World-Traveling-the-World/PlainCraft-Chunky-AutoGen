package local.plaincraftchunkyautogen;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;

/** 坐标表任务各自持有存档标识，长城继续使用原来的文件名和阶段名。 */
enum ChunkListType {
    WALL("greatwall", "长城", "plaincraft-wall-"),
    ERDTREE("line-erdtree", "黄金树", "plaincraft-line-erdtree-"),
    CITY("line-city", "圣名之城", "plaincraft-line-city-");

    final String phase;
    final String label;
    final String prefix;

    ChunkListType(String phase, String label, String prefix) {
        this.phase = phase;
        this.label = label;
        this.prefix = prefix;
    }

    static ChunkListType forPhase(String phase) {
        for (var type : values()) {
            if (type.phase.equals(phase)) return type;
        }
        return null;
    }

    String fileName(Path statePath) {
        String key = statePath.toAbsolutePath().normalize().toString();
        return prefix + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }
}
