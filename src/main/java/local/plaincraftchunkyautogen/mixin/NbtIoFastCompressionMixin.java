/*
 * 区块 NBT 写盘时的压缩级别下调。
 *
 * 背景：autosave 期间每个区块都要 Deflater 压缩一遍，默认级别（6）在 CPU 上很贵。
 * 真机实测把级别降到 1 能显著缩短 autosave 的写盘时间，代价是存档稍微大一点，
 * 对「跑图时别被 autosave 拖出 tick 尖峰」这个目标来说非常划算。
 *
 * 级别从 config/plaincraft-chunky-autogen.properties 的 chunkyNbtCompressionLevel 读取
 * （上限 9），每 RECHECK_NANOS 复查一次，改配置不重启也能生效。
 *
 * 热路径优化：
 *   - Deflater 本身很重，用 ThreadLocal 池化，避免每个区块都 new 一个；
 *   - DeflaterOutputStream 的缓冲区给到 BUFFER_SIZE，减少 write 次数。
 */
package local.plaincraftchunkyautogen.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

@Mixin(targets = "net.minecraft.class_4486", remap = false)
public abstract class NbtIoFastCompressionMixin {

    private static volatile int level = 1;
    private static volatile long lastCheckNanos;
    private static final long RECHECK_NANOS = 30_000_000_000L;
    private static final ThreadLocal<Integer> POOL_LEVEL = new ThreadLocal<>();
    private static final int BUFFER_SIZE = 8 * 1024;
    private static final ThreadLocal<Deflater> POOL = ThreadLocal.withInitial(() -> new Deflater(1));

    private static void refreshLevelIfDue() {
        long now = System.nanoTime();
        if (now - lastCheckNanos < RECHECK_NANOS) return;
        lastCheckNanos = now;
        int updated = readLevel();
        if (updated != level) {
            level = updated;
            System.out.println("[PlainCraft Chunky AutoGen] Chunk NBT compression level changed to " + updated + ".");
        }
    }

    private static int readLevel() {
        Properties properties = new Properties();
        Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (IOException ignored) {
                return level;
            }
        }
        try {
            int configured = Integer.parseInt(properties.getProperty("chunkyNbtCompressionLevel", "1").trim());
            return Math.min(9, Math.max(0, configured));
        } catch (NumberFormatException ignored) {
            return level;
        }
    }

    @Redirect(method = "method_39804", at = @At(value = "NEW", target = "()Ljava/util/zip/Deflater;"), remap = false, require = 0)
    private static DeflaterOutputStream plaincraft$fastChunkCompression(OutputStream output) {
        refreshLevelIfDue();
        Integer pooledLevel = POOL_LEVEL.get();
        Deflater deflater = POOL.get();
        if (pooledLevel == null || pooledLevel != level) {
            deflater.setLevel(level);
            POOL_LEVEL.set(level);
        } else {
            deflater.reset();
        }
        return new DeflaterOutputStream(output, deflater, BUFFER_SIZE);
    }

    static {
        POOL_LEVEL.set(1);
    }
}
