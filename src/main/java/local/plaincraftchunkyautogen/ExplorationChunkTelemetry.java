/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.api.EnvType
 *  net.fabricmc.api.ModInitializer
 *  net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
 *  net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
 *  net.fabricmc.loader.api.FabricLoader
 *  net.minecraft.server.MinecraftServer
 *  net.minecraft.server.level.ChunkMap
 *  net.minecraft.server.level.DistanceManager
 *  net.minecraft.server.level.ServerChunkCache
 *  net.minecraft.server.level.ServerLevel
 */
package local.plaincraftchunkyautogen;

import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;

public final class ExplorationChunkTelemetry
implements ModInitializer {
    private static final int SAMPLE_INTERVAL_TICKS = 1200;
    private static final Map<String, DimensionState> DIMENSIONS = new HashMap<String, DimensionState>();
    private static final FieldAccess TICKET_POSITIONS = new FieldAccess("field_13895", "tickets");
    private static final FieldAccess TICKETS_TO_RELEASE = new FieldAccess("field_17459", "ticketsToRelease");
    private static final FieldAccess PENDING_UNLOADS = new FieldAccess("field_18807", "pendingUnloads");
    private static final FieldAccess UNLOAD_QUEUE = new FieldAccess("field_19343", "unloadQueue");
    private static final VssReflection VSS = new VssReflection();
    private static int ticks;
    private static boolean active;

    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(ExplorationChunkTelemetry::onServerStarted);
        ServerTickEvents.END_SERVER_TICK.register(ExplorationChunkTelemetry::onServerTick);
        ServerLifecycleEvents.SERVER_STOPPING.register(ExplorationChunkTelemetry::onServerStopping);
        System.out.println("[PlainCraft Chunky AutoGen] Low-frequency chunk ticket, VSS, Voxy, and memory telemetry registered at 60-second intervals.");
    }

    private static void onServerStarted(MinecraftServer minecraftServer) {
        DIMENSIONS.clear();
        ticks = 0;
        active = true;
    }

    private static void onServerTick(MinecraftServer minecraftServer) {
        if (!active || ++ticks < 1200) {
            return;
        }
        ticks = 0;
        ExplorationChunkTelemetry.sample(minecraftServer, "periodic");
    }

    private static void onServerStopping(MinecraftServer minecraftServer) {
        if (active) {
            ExplorationChunkTelemetry.sample(minecraftServer, "stopping");
        }
        active = false;
        ticks = 0;
        DIMENSIONS.clear();
    }

    private static void sample(MinecraftServer minecraftServer, String string) {
        MemoryUsage memoryUsage = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        MemoryUsage memoryUsage2 = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();
        long l = ExplorationChunkTelemetry.directBufferBytes();
        VssSnapshot vssSnapshot = VSS.snapshot();
        int n = VoxyIngestBatchScheduler.outstanding();
        int n2 = VoxyChunkyBackpressure.currentBacklog();
        int n3 = VoxySaveBackpressure.currentBacklog();
        boolean bl = AdaptiveChunkController.hasActiveTasks();
        System.out.println("[PlainCraft Runtime Telemetry] reason=" + string + ", chunky=" + bl + ", heap=" + ExplorationChunkTelemetry.mib(memoryUsage.getUsed()) + "/" + ExplorationChunkTelemetry.mib(memoryUsage.getCommitted()) + "/" + ExplorationChunkTelemetry.mib(memoryUsage.getMax()) + " MiB, nonHeap=" + ExplorationChunkTelemetry.mib(memoryUsage2.getUsed()) + " MiB, direct=" + ExplorationChunkTelemetry.mib(l) + " MiB, voxyOutstanding=" + n + ", voxyIngestBacklog=" + n2 + ", voxySaveBacklog=" + n3 + ", vssServer=" + vssSnapshot.serverState + ", vssClient=" + vssSnapshot.clientState + ", vssColumns=" + vssSnapshot.clientColumns + ", vssDropped=" + vssSnapshot.clientDropped + ", vssLodDistance=" + vssSnapshot.lodDistance);
        // VSS 自带的诊断串单独一行打印：它们是 VSS 官方维护的权威汇总，比在本模组里
        // 逐个反射内部字段可靠得多（旧实现反射的是 dev.micr.vss，本实例根本没有这个包）。
        if (!vssSnapshot.serverDiagnostics.isEmpty()) {
            System.out.println("[PlainCraft VSS Telemetry] side=server " + vssSnapshot.serverDiagnostics);
        }
        if (!vssSnapshot.clientDiagnostics.isEmpty()) {
            System.out.println("[PlainCraft VSS Telemetry] side=client " + vssSnapshot.clientDiagnostics);
        }

        for (ServerLevel serverLevel : minecraftServer.getAllLevels()) {
            if (serverLevel == null) continue;
            ExplorationChunkTelemetry.sampleDimension(serverLevel, string);
        }
    }

    private static void sampleDimension(ServerLevel serverLevel, String string2) {
        String string3 = serverLevel.dimension().location().toString();
        ServerChunkCache serverChunkCache = serverLevel.getChunkSource();
        ChunkMap chunkMap = serverChunkCache.chunkMap;
        DistanceManager distanceManager = chunkMap.getDistanceManager();
        int n = serverChunkCache.getLoadedChunksCount();
        int n2 = chunkMap.size();
        int n3 = serverChunkCache.getPendingTasksCount();
        int n4 = TICKET_POSITIONS.size(distanceManager);
        int n5 = TICKETS_TO_RELEASE.size(distanceManager);
        int n6 = PENDING_UNLOADS.size(chunkMap);
        int n7 = UNLOAD_QUEUE.size(chunkMap);
        int n8 = serverLevel.players().size();
        DimensionState dimensionState = DIMENSIONS.computeIfAbsent(string3, string -> new DimensionState());
        int n9 = dimensionState.initialized ? n - dimensionState.lastLoaded : 0;
        dimensionState.initialized = true;
        dimensionState.lastLoaded = n;
        dimensionState.highWater = Math.max(dimensionState.highWater, n);
        System.out.println("[PlainCraft Chunk Telemetry] reason=" + string2 + ", dimension=" + string3 + ", loaded=" + n + ", delta=" + ExplorationChunkTelemetry.signed(n9) + ", highWater=" + dimensionState.highWater + ", visible=" + n2 + ", ticketPositions=" + n4 + ", ticketsToRelease=" + n5 + ", pendingUnloads=" + n6 + ", unloadQueue=" + n7 + ", pendingTasks=" + n3 + ", players=" + n8);
    }

    private static long directBufferBytes() {
        long l = 0L;
        for (BufferPoolMXBean bufferPoolMXBean : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) {
            if (!"direct".equals(bufferPoolMXBean.getName()) && !"mapped".equals(bufferPoolMXBean.getName())) continue;
            l += Math.max(0L, bufferPoolMXBean.getMemoryUsed());
        }
        return l;
    }

    private static long mib(long l) {
        return l < 0L ? -1L : l / 0x100000L;
    }

    private static String signed(int n) {
        return n > 0 ? "+" + n : Integer.toString(n);
    }

    private static String formatRate(double d) {
        if (d < 0.0) {
            return "n/a";
        }
        return String.format(Locale.ROOT, "%.1f/s", d);
    }

    /**
     * 2026-10-31：改成只消费 VSS 的公开 API。
     *
     * <p>旧实现反射 {@code dev.micr.vss.networking.client.VSSClientNetworking}（另有一个
     * 源码已丢失的 {@code VssGroundDiag} 用 {@code dev.baimiao.vsspatch}），本实例里这两个
     * 包都不存在 —— 部署件里唯一的 LOD 传输是 {@code voxy-server-side-fabric.jar}，包名
     * {@code dev.xantha.vss}。所以旧实现每 60 秒打印的那一长串 {@code vssXxx=} 全是
     * {@code -1}，属于误导性诊断（比无声更糟）。</p>
     *
     * <p>现在只用文档化的公开面：
     * {@code VSSServerNetworking.hasRegisteredPlayers()/diagnostics()} 与
     * {@code VSSClientNetworking.isServerEnabled()/getColumnsReceived()/
     * getColumnsDropped()/getEffectiveLodDistanceChunks()/diagnostics()}。
     * 拿不到的字段就干脆不打，而不是打一个假值。</p>
     */
    private static final class VssReflection {
        private static final String SERVER_CLASS = "dev.xantha.vss.networking.server.VSSServerNetworking";
        private static final String CLIENT_CLASS = "dev.xantha.vss.networking.client.VSSClientNetworking";

        private final boolean clientEnvironment = FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
        private volatile boolean serverUnavailable;
        private volatile boolean clientUnavailable;
        private volatile Class<?> serverType;
        private volatile Class<?> clientType;
        private volatile boolean absenceLogged;

        private VssReflection() {
        }

        private VssSnapshot snapshot() {
            VssSnapshot vssSnapshot = new VssSnapshot();
            this.readServer(vssSnapshot);
            if (this.clientEnvironment) {
                this.readClient(vssSnapshot);
            }
            return vssSnapshot;
        }

        private void readServer(VssSnapshot vssSnapshot) {
            if (this.serverUnavailable) {
                vssSnapshot.serverState = "absent";
                return;
            }
            try {
                Class<?> clazz = this.serverType;
                if (clazz == null) {
                    clazz = Class.forName(SERVER_CLASS);
                    this.serverType = clazz;
                }
                vssSnapshot.serverState = Boolean.TRUE.equals(clazz.getMethod("hasRegisteredPlayers").invoke(null)) ? "active" : "idle";
                vssSnapshot.serverDiagnostics = VssReflection.text(clazz, "diagnostics");
            }
            catch (ClassNotFoundException classNotFoundException) {
                this.serverUnavailable = true;
                vssSnapshot.serverState = "absent";
                this.logAbsence(SERVER_CLASS);
            }
            catch (ReflectiveOperationException | RuntimeException | LinkageError throwable) {
                vssSnapshot.serverState = "error:" + throwable.getClass().getSimpleName();
            }
        }

        private void readClient(VssSnapshot vssSnapshot) {
            if (this.clientUnavailable) {
                vssSnapshot.clientState = "absent";
                return;
            }
            try {
                Class<?> clazz = this.clientType;
                if (clazz == null) {
                    clazz = Class.forName(CLIENT_CLASS);
                    this.clientType = clazz;
                }
                vssSnapshot.clientState = Boolean.TRUE.equals(clazz.getMethod("isServerEnabled").invoke(null)) ? "enabled" : "disabled";
                vssSnapshot.clientColumns = VssReflection.longValue(clazz, "getColumnsReceived");
                vssSnapshot.clientDropped = VssReflection.longValue(clazz, "getColumnsDropped");
                vssSnapshot.lodDistance = VssReflection.intValue(clazz, "getEffectiveLodDistanceChunks");
                vssSnapshot.clientDiagnostics = VssReflection.text(clazz, "diagnostics");
            }
            catch (ClassNotFoundException classNotFoundException) {
                this.clientUnavailable = true;
                vssSnapshot.clientState = "absent";
                this.logAbsence(CLIENT_CLASS);
            }
            catch (ReflectiveOperationException | RuntimeException | LinkageError throwable) {
                vssSnapshot.clientState = "error:" + throwable.getClass().getSimpleName();
            }
        }

        /** 类缺失只记一次：以前这类失败完全无声，正是错误包名能活很久的原因。 */
        private void logAbsence(String className) {
            if (this.absenceLogged) {
                return;
            }
            this.absenceLogged = true;
            System.out.println("[PlainCraft Chunky AutoGen] VSS class not found: " + className + " (that side's VSS LOD telemetry is disabled; this instance ships dev.xantha.vss).");
        }

        private static long longValue(Class<?> clazz, String method) {
            try {
                Object value = clazz.getMethod(method).invoke(null);
                return value instanceof Number ? ((Number)value).longValue() : -1L;
            }
            catch (ReflectiveOperationException | RuntimeException | LinkageError throwable) {
                return -1L;
            }
        }

        private static int intValue(Class<?> clazz, String method) {
            try {
                Object value = clazz.getMethod(method).invoke(null);
                return value instanceof Number ? ((Number)value).intValue() : -1;
            }
            catch (ReflectiveOperationException | RuntimeException | LinkageError throwable) {
                return -1;
            }
        }

        private static String text(Class<?> clazz, String method) {
            try {
                Object value = clazz.getMethod(method).invoke(null);
                return value == null ? "" : value.toString();
            }
            catch (ReflectiveOperationException | RuntimeException | LinkageError throwable) {
                return "";
            }
        }
    }

    private static final class VssSnapshot {
        private String serverState = "unknown";
        private String clientState = "n/a";
        private String serverDiagnostics = "";
        private String clientDiagnostics = "";
        private long clientColumns = -1L;
        private long clientDropped = -1L;
        private int lodDistance = -1;

        private VssSnapshot() {
        }
    }
    private static final class FieldAccess {
        private final String[] names;
        private volatile Class<?> ownerClass;
        private volatile Field field;
        private volatile boolean unavailable;

        private FieldAccess(String ... stringArray) {
            this.names = stringArray;
        }

        private int size(Object object) {
            if (object == null) {
                return -1;
            }
            Field field = this.resolve(object.getClass());
            if (field == null) {
                return -1;
            }
            try {
                int n;
                Object object2;
                Object object3 = field.get(object);
                if (object3 instanceof Map) {
                    Map map = (Map)object3;
                    return map.size();
                }
                if (object3 instanceof Collection) {
                    Collection collection = (Collection)object3;
                    return collection.size();
                }
                Method method = object3 == null ? null : object3.getClass().getMethod("size", new Class[0]);
                Object object4 = object2 = method == null ? null : method.invoke(object3, new Object[0]);
                if (object2 instanceof Number) {
                    Number number = (Number)object2;
                    n = number.intValue();
                } else {
                    n = -1;
                }
                return n;
            }
            catch (ReflectiveOperationException | RuntimeException exception) {
                return -1;
            }
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        private Field resolve(Class<?> clazz) {
            if (this.unavailable && clazz == this.ownerClass) {
                return null;
            }
            Field field = this.field;
            if (field != null && clazz == this.ownerClass) {
                return field;
            }
            FieldAccess fieldAccess = this;
            synchronized (fieldAccess) {
                if (this.field != null && clazz == this.ownerClass) {
                    return this.field;
                }
                this.ownerClass = clazz;
                this.unavailable = false;
                for (String string : this.names) {
                    try {
                        Field field2 = clazz.getDeclaredField(string);
                        field2.setAccessible(true);
                        this.field = field2;
                        return field2;
                    }
                    catch (ReflectiveOperationException reflectiveOperationException) {
                    }
                }
                this.field = null;
                this.unavailable = true;
                return null;
            }
        }
    }

    private static final class DimensionState {
        private boolean initialized;
        private int lastLoaded;
        private int highWater;

        private DimensionState() {
        }
    }
}

