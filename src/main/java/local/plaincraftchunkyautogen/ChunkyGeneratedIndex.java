/*
 * 跨会话「已生成区块」落盘索引。
 *
 * 背景：Chunky AutoGen 的 FabricWorld.isChunkGenerated 快路径有一条内存位图，
 * 跨会话会清空，于是重启后每一轮都要重新问一遍「这个区块生成过没有」，
 * 白白浪费调度时间。本索引把「已确认生成」的区块按 region 时间戳落盘到
 * <存档>/data/plaincraft-chunky-autogen/generated-chunks.bin，下次启动直接回答，
 * 命中后 Chunky 可以立即跳过这些区块。
 *
 * 失效保护（三条都命中才采用）：
 *   ① magic 正确；② schema 版本一致；③ 存档种子一致。
 * 另外每个 region 带时间戳：region 文件被改动过（时间戳变化）就整体作废该 region，
 * 避免用过期记录回答。
 *
 * 开关：config/plaincraft-chunky-autogen.properties 的 chunkyGeneratedIndexEnabled；
 * 若 forceLoadExistingChunks=true 则强制关闭（那份配置语义要求真正遍历世界）。
 */
package local.plaincraftchunkyautogen;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.GZIPInputStream;

public final class ChunkyGeneratedIndex {

    /** 区块坐标 -> 确认时间戳（0 表示仅内存确认，尚未落盘）。 */
    private static final ConcurrentHashMap<Long, Long> CONFIRMED = new ConcurrentHashMap<>();
    /** region 键 -> 该 region 文件最后修改时间，用来判断记录是否过期。 */
    private static final ConcurrentHashMap<String, Long> REGION_STAMPS = new ConcurrentHashMap<>();
    private static final AtomicLong HITS = new AtomicLong();
    private static final AtomicLong MISSES = new AtomicLong();
    private static final AtomicLong STALE_INVALIDATIONS = new AtomicLong();
    private static final AtomicLong SAVES = new AtomicLong();
    private static final AtomicLong SERVED_FROM_DISK = new AtomicLong();
    private static final AtomicLong CONFIRMED_COUNT = new AtomicLong();

    private static volatile boolean enabled;
    private static volatile boolean configured;
    private static volatile Path regionRoot;
    private static volatile Path indexFile;
    private static volatile long worldSeed;
    private static volatile boolean fastPathSeen;
    private static volatile Object pendingWorld;
    private static volatile boolean confirmUnboundNoted;

    /** 记录尚未落盘时使用的时间戳占位（落盘时统一改写为真实时间）。 */
    private static final long PENDING_STAMP = 0L;
    private static final int INDEX_SCHEMA = 1;
    private static final byte[] INDEX_MAGIC = {'P', 'C', 'G', 'I'};

    private ChunkyGeneratedIndex() {
    }

    public static void noteFastPathInvocation() {
        fastPathSeen = true;
    }

    private static boolean active() {
        if (!configured) {
            synchronized (ChunkyGeneratedIndex.class) {
                if (!configured) {
                    enabled = readEnabledFromConfig();
                    configured = true;
                }
            }
        }
        return enabled;
    }

    private static boolean readEnabledFromConfig() {
        Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
        if (!Files.isRegularFile(path)) return true;
        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException ignored) {
            return true;
        }
        // forceLoadExistingChunks=true 语义上要求真正遍历世界，索引会掩盖未生成的区块。
        if (Boolean.parseBoolean(properties.getProperty("forceLoadExistingChunks", "false"))) {
            System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index disabled: forceLoadExistingChunks=true.");
            return false;
        }
        if (!Boolean.parseBoolean(properties.getProperty("chunkyGeneratedIndexEnabled", "true"))) {
            System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index disabled by config.");
            return false;
        }
        return true;
    }

    public static void bindWorld(Path worldRoot) {
        if (worldRoot == null) return;
        Path region = worldRoot.resolve("region");
        Path data = worldRoot.resolve("data").resolve("plaincraft-chunky-autogen");
        regionRoot = region;
        indexFile = data.resolve("generated-chunks.bin");
        worldSeed = readSeedFromLevelDat(worldRoot.resolve("level.dat"));
        loadFromDisk();
    }

    public static void bindWorldFromChunkyWorld(Object world) {
        if (world == null || regionRoot != null) return;
        Path resolved = resolveViaServerLevel(world);
        if (resolved != null) {
            bindWorld(resolved);
        }
    }

    private static Path resolveViaServerLevel(Object world) {
        Path direct = invokeDirectory(world, "getDirectory(\"\")");
        if (direct != null) return direct;
        Path viaRegion = invokeDirectory(world, "getDirectory(\"region\")");
        if (viaRegion != null && viaRegion.getParent() != null) return viaRegion.getParent();
        return null;
    }

    private static Path invokeDirectory(Object world, String ignoredHint) {
        try {
            Method method = null;
            for (Method candidate : world.getClass().getMethods()) {
                if (candidate.getName().equals("getDirectory") && candidate.getParameterCount() == 1) {
                    method = candidate;
                    break;
                }
            }
            if (method == null) return null;
            Object argument = method.getParameterTypes()[0] == String.class ? "" : null;
            if (argument == null && method.getParameterTypes()[0] != String.class) return null;
            Object result = method.invoke(world, argument);
            if (result instanceof Path path) return path;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // 反射失败时保持未绑定，索引不参与判定。
        }
        return null;
    }

    private static long readSeedFromLevelDat(Path levelDat) {
        if (levelDat == null || !Files.isRegularFile(levelDat)) return 0L;
        try {
            return parseSeed(levelDat);
        } catch (IOException ignored) {
            return 0L;
        }
    }

    /** 供 isChunkGenerated 快路径查询：命中返回 TRUE，未命中返回 null（不干预）。 */
    public static Boolean cachedForSkip(int chunkX, int chunkZ) {
        if (!active()) return null;
        if (!isBound()) {
            bindPendingWorld();
            if (!isBound()) return null;
        }
        return cached(chunkX, chunkZ);
    }

    public static void rememberChunkyWorld(Object world) {
        if (world == null) return;
        pendingWorld = world;
        if (regionRoot == null) bindPendingWorld();
    }

    public static boolean isBound() {
        return regionRoot != null && indexFile != null;
    }

    public static void noteServedFromDiskIndex() {
        if (SERVED_FROM_DISK.incrementAndGet() == 1L) {
            System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index: first cross-session skip served (persistent index hit).");
        }
    }

    public static long servedFromDiskIndex() {
        return SERVED_FROM_DISK.get();
    }

    private static void bindPendingWorld() {
        Object world = pendingWorld;
        if (world == null) return;
        bindWorldFromChunkyWorld(world);
    }

    private static long parseSeed(Path levelDat) throws IOException {
        byte[] raw = Files.readAllBytes(levelDat);
        byte[] nbt = gunzipIfNeeded(raw, raw.length);
        long seed = findLongTag(nbt, "RandomSeed");
        if (seed != Long.MIN_VALUE) return seed;
        long fallback = findLongTag(nbt, "seed");
        return fallback == Long.MIN_VALUE ? 0L : fallback;
    }

    private static byte[] gunzipIfNeeded(byte[] data, int length) {
        if (length < 2 || (data[0] & 0xFF) != 0x1F || (data[1] & 0xFF) != 0x8B) return data;
        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(data, 0, length))) {
            return in.readAllBytes();
        } catch (IOException ignored) {
            return data;
        }
    }

    /** 极简 NBT 扫描：找指定名字的 TAG_Long 值。找不到返回 Long.MIN_VALUE。 */
    private static long findLongTag(byte[] nbt, String name) {
        byte[] target = name.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i + 3 + target.length < nbt.length; i++) {
            if ((nbt[i] & 0xFF) != 4) continue; // TAG_Long
            int nameLength = ((nbt[i + 1] & 0xFF) << 8) | (nbt[i + 2] & 0xFF);
            if (nameLength != target.length) continue;
            boolean match = true;
            for (int j = 0; j < target.length; j++) {
                if (nbt[i + 3 + j] != target[j]) {
                    match = false;
                    break;
                }
            }
            if (!match) continue;
            int offset = i + 3 + target.length;
            if (offset + 8 > nbt.length) return Long.MIN_VALUE;
            long value = 0L;
            for (int j = 0; j < 8; j++) {
                value = (value << 8) | (nbt[offset + j] & 0xFFL);
            }
            return value;
        }
        return Long.MIN_VALUE;
    }

    /** 查询区块是否已确认生成；命中计数，未命中返回 null。 */
    public static Boolean cached(int chunkX, int chunkZ) {
        if (!active()) return null;
        if (!isBound()) return null;
        String key = regionKey(chunkX, chunkZ);
        Long confirmedStamp = CONFIRMED.get(pack(chunkX, chunkZ));
        if (confirmedStamp == null) {
            MISSES.incrementAndGet();
            return null;
        }
        if (confirmedStamp != PENDING_STAMP) {
            Long current = currentStamp(key);
            if (current != null && !current.equals(confirmedStamp)) {
                invalidateRegion(chunkX, chunkZ);
                STALE_INVALIDATIONS.incrementAndGet();
                return null;
            }
        }
        HITS.incrementAndGet();
        return Boolean.TRUE;
    }

    public static void confirm(int chunkX, int chunkZ) {
        if (!active()) return;
        if (!isBound()) {
            noteConfirmWithoutBinding();
            return;
        }
        Long stamp = currentStamp(regionKey(chunkX, chunkZ));
        CONFIRMED.put(pack(chunkX, chunkZ), stamp == null ? PENDING_STAMP : stamp);
        CONFIRMED_COUNT.incrementAndGet();
    }

    private static void noteConfirmWithoutBinding() {
        if (confirmUnboundNoted) return;
        confirmUnboundNoted = true;
        System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index: a chunk was recorded before the world directory was bound; records are being dropped until binding succeeds.");
    }

    public static synchronized void saveToDisk() {
        if (!active() || !isBound() || CONFIRMED.isEmpty()) return;
        try {
            Path parent = indexFile.getParent();
            if (parent != null) Files.createDirectories(parent);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(buffer)) {
                out.write(INDEX_MAGIC);
                out.writeInt(INDEX_SCHEMA);
                out.writeLong(worldSeed);
                // region 时间戳表
                out.writeInt(REGION_STAMPS.size());
                for (Map.Entry<String, Long> entry : REGION_STAMPS.entrySet()) {
                    out.writeUTF(entry.getKey());
                    out.writeLong(entry.getValue());
                }
                // 已确认区块
                out.writeInt(CONFIRMED.size());
                for (Map.Entry<Long, Long> entry : CONFIRMED.entrySet()) {
                    out.writeLong(entry.getKey());
                }
            }
            Path temporary = indexFile.resolveSibling(indexFile.getFileName() + ".tmp");
            Files.write(temporary, buffer.toByteArray());
            Files.move(temporary, indexFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            SAVES.incrementAndGet();
        } catch (IOException ignored) {
            // 落盘失败不影响本次会话的判定。
        }
    }

    private static synchronized void loadFromDisk() {
        CONFIRMED.clear();
        REGION_STAMPS.clear();
        if (!isBound() || !Files.isRegularFile(indexFile)) return;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(indexFile)))) {
            byte[] magic = new byte[INDEX_MAGIC.length];
            in.readFully(magic);
            for (int i = 0; i < INDEX_MAGIC.length; i++) {
                if (magic[i] != INDEX_MAGIC[i]) {
                    System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index ignored: bad magic.");
                    return;
                }
            }
            int schema = in.readInt();
            if (schema != INDEX_SCHEMA) {
                System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index ignored: schema mismatch.");
                return;
            }
            long seed = in.readLong();
            if (worldSeed != 0L && seed != worldSeed) {
                System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index ignored: different world seed.");
                return;
            }
            int regions = in.readInt();
            for (int i = 0; i < regions; i++) {
                REGION_STAMPS.put(in.readUTF(), in.readLong());
            }
            int chunks = in.readInt();
            for (int i = 0; i < chunks; i++) {
                long key = in.readLong();
                String region = regionKey(unpackX(key), unpackZ(key));
                Long stamp = REGION_STAMPS.get(region);
                CONFIRMED.put(key, stamp == null ? PENDING_STAMP : stamp);
            }
            CONFIRMED_COUNT.set(CONFIRMED.size());
        } catch (IOException ignored) {
            CONFIRMED.clear();
            REGION_STAMPS.clear();
        }
    }

    public static long saveCount() {
        return SAVES.get();
    }

    static Path indexFileForTests() {
        return indexFile;
    }

    private static void invalidateRegion(int chunkX, int chunkZ) {
        String key = regionKey(chunkX, chunkZ);
        int regionX = Math.floorDiv(chunkX, 32);
        int regionZ = Math.floorDiv(chunkZ, 32);
        CONFIRMED.keySet().removeIf(packed ->
                Math.floorDiv(unpackX(packed), 32) == regionX
                        && Math.floorDiv(unpackZ(packed), 32) == regionZ);
        REGION_STAMPS.remove(key);
    }

    private static String regionKey(int chunkX, int chunkZ) {
        return "r." + Math.floorDiv(chunkX, 32) + "." + Math.floorDiv(chunkZ, 32) + ".mca";
    }

    /** region 文件最后修改时间；文件不存在返回 null。 */
    private static Long currentStamp(String regionFileName) {
        Path root = regionRoot;
        if (root == null) return null;
        Path file = root.resolve(regionFileName);
        if (!Files.isRegularFile(file)) return null;
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException ignored) {
            return null;
        }
    }

    private static long pack(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
    }

    private static int unpackX(long packed) {
        return (int) (packed >> 32);
    }

    private static int unpackZ(long packed) {
        return (int) packed;
    }

    public static long hits() {
        return HITS.get();
    }

    public static long misses() {
        return MISSES.get();
    }

    public static long staleInvalidations() {
        return STALE_INVALIDATIONS.get();
    }

    public static int size() {
        return CONFIRMED.size();
    }

    public static boolean isActive() {
        return active();
    }

    static {
        CONFIRMED_COUNT.set(0L);
    }
}
