package org.popcraft.chunky;

import java.util.HashMap;
import java.util.Map;

public final class ChunkyProvider {
    private static final Chunky instance = new Chunky();

    public static Chunky get() { return instance; }
    public static Object active(String world) { return instance.getGenerationTasks().get(world); }
    public static Object register(String world, boolean stopped) {
        GenerationTask task = new GenerationTask();
        task.stopped = stopped;
        instance.getGenerationTasks().put(world, task);
        return task;
    }
    public static void clear() { instance.getGenerationTasks().clear(); }
}

final class Chunky {
    private final Map<String, GenerationTask> tasks = new HashMap<>();
    public Map<String, GenerationTask> getGenerationTasks() { return tasks; }
}

final class GenerationTask {
    boolean stopped;
}
