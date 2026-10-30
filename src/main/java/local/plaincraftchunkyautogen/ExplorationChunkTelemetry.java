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
        System.out.println("[PlainCraft Runtime Telemetry] reason=" + string + ", chunky=" + bl + ", heap=" + ExplorationChunkTelemetry.mib(memoryUsage.getUsed()) + "/" + ExplorationChunkTelemetry.mib(memoryUsage.getCommitted()) + "/" + ExplorationChunkTelemetry.mib(memoryUsage.getMax()) + " MiB, nonHeap=" + ExplorationChunkTelemetry.mib(memoryUsage2.getUsed()) + " MiB, direct=" + ExplorationChunkTelemetry.mib(l) + " MiB, voxyOutstanding=" + n + ", voxyIngestBacklog=" + n2 + ", voxySaveBacklog=" + n3 + ", vssServer=" + vssSnapshot.serverActive + ", vssPlayers=" + vssSnapshot.serverPlayers + ", vssActiveGen=" + vssSnapshot.activeGeneration + ", vssSubmitted=" + vssSnapshot.totalSubmitted + ", vssCompleted=" + vssSnapshot.totalCompleted + ", vssTimeouts=" + vssSnapshot.totalTimeouts + ", vssClient=" + vssSnapshot.clientEnabled + ", vssCache=" + vssSnapshot.clientCache + ", vssPending=" + vssSnapshot.clientPending + ", vssQueue=" + vssSnapshot.clientQueue + ", vssDirty=" + vssSnapshot.clientDirty + ", vssReceiveRate=" + ExplorationChunkTelemetry.formatRate(vssSnapshot.receiveRate) + ", vssRequestRate=" + ExplorationChunkTelemetry.formatRate(vssSnapshot.requestRate) + ", vssColumnQueue=" + vssSnapshot.clientColumnQueue + "/8000, vssMissingVanilla=" + vssSnapshot.missingVanilla + ", vssBudget=" + vssSnapshot.lastBudget + ", vssRing=" + vssSnapshot.confirmedRing + "/" + vssSnapshot.scanRing + "/" + vssSnapshot.lodDistance + ", vssNotGenerated=" + vssSnapshot.totalNotGenerated + ", vssRateLimited=" + vssSnapshot.totalRateLimited);
        for (ServerLevel serverLevel : minecraftServer.method_3738()) {
            if (serverLevel == null) continue;
            ExplorationChunkTelemetry.sampleDimension(serverLevel, string);
        }
    }

    private static void sampleDimension(ServerLevel serverLevel, String string2) {
        String string3 = serverLevel.method_27983().method_29177().toString();
        ServerChunkCache serverChunkCache = serverLevel.method_14178();
        ChunkMap chunkMap = serverChunkCache.field_17254;
        DistanceManager distanceManager = chunkMap.method_17263();
        int n = serverChunkCache.method_14151();
        int n2 = chunkMap.method_17260();
        int n3 = serverChunkCache.method_21694();
        int n4 = TICKET_POSITIONS.size(distanceManager);
        int n5 = TICKETS_TO_RELEASE.size(distanceManager);
        int n6 = PENDING_UNLOADS.size(chunkMap);
        int n7 = UNLOAD_QUEUE.size(chunkMap);
        int n8 = serverLevel.method_18456().size();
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

    private static final class VssReflection {
        private final boolean clientEnvironment = FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
        private volatile boolean serverUnavailable;
        private volatile boolean clientUnavailable;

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
                return;
            }
            try {
                Class<?> clazz = Class.forName("dev.micr.vss.networking.server.VSSServerNetworking");
                Object object = clazz.getMethod("getRequestService", new Class[0]).invoke(null, new Object[0]);
                if (object == null) {
                    return;
                }
                vssSnapshot.serverActive = true;
                Object object2 = object.getClass().getMethod("getPlayers", new Class[0]).invoke(object, new Object[0]);
                vssSnapshot.serverPlayers = VssReflection.sizeOf(object2);
                Object object3 = object.getClass().getMethod("getGenerationService", new Class[0]).invoke(object, new Object[0]);
                if (object3 != null) {
                    vssSnapshot.activeGeneration = new FieldAccess("active").size(object3);
                    vssSnapshot.totalSubmitted = VssReflection.number(object3, "getTotalSubmitted");
                    vssSnapshot.totalCompleted = VssReflection.number(object3, "getTotalCompleted");
                    vssSnapshot.totalTimeouts = VssReflection.number(object3, "getTotalTimeouts");
                }
            }
            catch (ClassNotFoundException classNotFoundException) {
                this.serverUnavailable = true;
            }
            catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
                // empty catch block
            }
        }

        private void readClient(VssSnapshot vssSnapshot) {
            if (this.clientUnavailable) {
                return;
            }
            try {
                Class<?> clazz = Class.forName("dev.micr.vss.networking.client.VSSClientNetworking");
                vssSnapshot.clientEnabled = Boolean.TRUE.equals(clazz.getMethod("isServerEnabled", new Class[0]).invoke(null, new Object[0]));
                Object object = clazz.getMethod("getRequestManager", new Class[0]).invoke(null, new Object[0]);
                if (object == null) {
                    return;
                }
                vssSnapshot.clientCache = VssReflection.integer(object, "getReceivedColumnCount");
                vssSnapshot.clientPending = VssReflection.integer(object, "getPendingCount");
                vssSnapshot.clientQueue = VssReflection.integer(object, "getQueueRemaining");
                vssSnapshot.clientDirty = VssReflection.integer(object, "getDirtyColumnCount");
                vssSnapshot.receiveRate = VssReflection.decimal(object, "getReceiveRate");
                vssSnapshot.requestRate = VssReflection.decimal(object, "getRequestRate");
                // 2026-09-19 诊断增强：LOD 不出来时，必须能直接看到 VSS 预算被谁压掉。
                vssSnapshot.clientColumnQueue = VssReflection.staticInteger(clazz, "getQueuedColumnCount");
                vssSnapshot.missingVanilla = VssReflection.integer(object, "getMissingVanillaChunks");
                vssSnapshot.lastBudget = VssReflection.integer(object, "getLastBudget");
                vssSnapshot.confirmedRing = VssReflection.integer(object, "getConfirmedRing");
                vssSnapshot.scanRing = VssReflection.integer(object, "getScanRing");
                vssSnapshot.lodDistance = VssReflection.integer(object, "getEffectiveLodDistanceChunks");
                vssSnapshot.totalNotGenerated = VssReflection.number(object, "getTotalNotGenerated");
                vssSnapshot.totalRateLimited = VssReflection.number(object, "getTotalRateLimited");
            }
            catch (ClassNotFoundException classNotFoundException) {
                this.clientUnavailable = true;
            }
            catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
                // empty catch block
            }
        }

        private static int sizeOf(Object object) {
            if (object instanceof Map) {
                Map map = (Map)object;
                return map.size();
            }
            if (object instanceof Collection) {
                Collection collection = (Collection)object;
                return collection.size();
            }
            return -1;
        }

        /** 读取静态 getter，例如 {@code VSSClientNetworking.getQueuedColumnCount()}。 */
        private static int staticInteger(Class<?> clazz, String string) {
            try {
                Object result = clazz.getMethod(string, new Class[0]).invoke(null, new Object[0]);
                return result instanceof Number ? ((Number) result).intValue() : -1;
            }
            catch (ReflectiveOperationException | RuntimeException throwable) {
                return -1;
            }
        }

        private static int integer(Object object, String string) throws ReflectiveOperationException {
            int n;
            Object object2 = object.getClass().getMethod(string, new Class[0]).invoke(object, new Object[0]);
            if (object2 instanceof Number) {
                Number number = (Number)object2;
                n = number.intValue();
            } else {
                n = -1;
            }
            return n;
        }

        private static long number(Object object, String string) throws ReflectiveOperationException {
            long l;
            Object object2 = object.getClass().getMethod(string, new Class[0]).invoke(object, new Object[0]);
            if (object2 instanceof Number) {
                Number number = (Number)object2;
                l = number.longValue();
            } else {
                l = -1L;
            }
            return l;
        }

        private static double decimal(Object object, String string) throws ReflectiveOperationException {
            double d;
            Object object2 = object.getClass().getMethod(string, new Class[0]).invoke(object, new Object[0]);
            if (object2 instanceof Number) {
                Number number = (Number)object2;
                d = number.doubleValue();
            } else {
                d = -1.0;
            }
            return d;
        }
    }

    private static final class VssSnapshot {
        private boolean serverActive;
        private int serverPlayers = -1;
        private int activeGeneration = -1;
        private long totalSubmitted = -1L;
        private long totalCompleted = -1L;
        private long totalTimeouts = -1L;
        private boolean clientEnabled;
        private int clientCache = -1;
        private int clientPending = -1;
        private int clientQueue = -1;
        private int clientDirty = -1;
        private double receiveRate = -1.0;
        private double requestRate = -1.0;
        // 2026-09-19 诊断增强：用于定位「LOD 不出来」到底卡在预算哪一环。
        private int clientColumnQueue = -1;
        private int missingVanilla = -1;
        private int lastBudget = -1;
        private int confirmedRing = -1;
        private int scanRing = -1;
        private int lodDistance = -1;
        private long totalNotGenerated = -1L;
        private long totalRateLimited = -1L;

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

