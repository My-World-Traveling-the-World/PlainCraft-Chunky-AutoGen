/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.network.chat.Component
 *  net.minecraft.server.MinecraftServer
 *  net.minecraft.server.level.ServerPlayer
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.ChunkyConcurrencyBudget;
import local.plaincraftchunkyautogen.StartupCompletionCoordinator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class ChunkyRoadAwareCoordinator {
    private static final String ROADWEAVER = "net.shiroha233.roadweaver.planning.RoadPlanningReadinessIndex";
    private static final int REGION_CHUNKS = 32;
    private static final long START_CONFIRM_GRACE_MILLIS = 2000L;
    private static final Object LOCK = new Object();
    private static final AtomicReference<Reflection> REFLECTION = new AtomicReference();
    private static Plan plan;
    private static boolean activeChunkyTask;
    private static boolean awaitingTaskRegistration;
    private static boolean cancelRequested;
    private static long nextStartAttemptMillis;
    private static long lastProgressLogMillis;
    private static long lastPreflightActionBarMillis;
    private static long lastFailureLogMillis;
    private static long lastStartFailureLogMillis;

    private ChunkyRoadAwareCoordinator() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean intercept(Object object, Object object2, Object object3, String string, double d, double d2, String string2, int n, int n2) {
        if (!ChunkyRoadAwareCoordinator.isOverworld(string) || !ChunkyRoadAwareCoordinator.roadWeaverAvailable(object3)) {
            return false;
        }
        Object object4 = LOCK;
        synchronized (object4) {
            if (plan != null && !ChunkyRoadAwareCoordinator.sameSelection(plan, string, d, d2, n, string2)) {
                ChunkyRoadAwareCoordinator.cancelLocked(object2, object3);
            }
            if (plan == null) {
                plan = Plan.create(object2, object3, string, d, d2, n, string2, n2);
                cancelRequested = false;
                ChunkyRoadAwareCoordinator.savePlan(plan);
                ChunkyRoadAwareCoordinator.requestRegions(object3, plan);
                ChunkyRoadAwareCoordinator.log("Chunky selection queued behind RoadWeaver readiness: " + ChunkyRoadAwareCoordinator.plan.regions.size() + " regions.");
            }
            ChunkyRoadAwareCoordinator.setRoadWeaverPreflight(true);
            ChunkyRoadAwareCoordinator.startWholeSelectionWhenReadyLocked(object2, object3);
        }
        return true;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void onServerTick(Object object) {
        block10: {
            try {
                Object object2 = LOCK;
                synchronized (object2) {
                    Object object3;
                    Plan plan;
                    if (ChunkyRoadAwareCoordinator.plan == null && (plan = ChunkyRoadAwareCoordinator.loadPlan(object, object3 = ChunkyRoadAwareCoordinator.reflection().overworld(object))) != null) {
                        boolean bl;
                        ChunkyRoadAwareCoordinator.plan = plan;
                        boolean bl2 = bl = ChunkyRoadAwareCoordinator.plan.wholeTaskDispatched && ChunkyRoadAwareCoordinator.reflection().hasActiveChunkyTask();
                        if (!bl) {
                            ChunkyRoadAwareCoordinator.plan.wholeTaskDispatched = false;
                        }
                        ChunkyRoadAwareCoordinator.requestRegions(object3, ChunkyRoadAwareCoordinator.plan);
                        activeChunkyTask = bl;
                        awaitingTaskRegistration = false;
                        nextStartAttemptMillis = 0L;
                        ChunkyRoadAwareCoordinator.setRoadWeaverPreflight(!activeChunkyTask);
                        ChunkyRoadAwareCoordinator.setRoadWeaverExclusive(activeChunkyTask);
                        ChunkyRoadAwareCoordinator.log("Restored Chunky RoadWeaver queue: remaining=" + ChunkyRoadAwareCoordinator.plan.regions.size() + ", activeTask=" + activeChunkyTask + ".");
                    }
                    if (ChunkyRoadAwareCoordinator.plan == null || cancelRequested) {
                        return;
                    }
                    object3 = ChunkyRoadAwareCoordinator.plan.level;
                    if (object3 == null) {
                        return;
                    }
                    ChunkyRoadAwareCoordinator.logProgressIfDue(object3);
                    if (activeChunkyTask) {
                        return;
                    }
                    ChunkyRoadAwareCoordinator.startWholeSelectionWhenReadyLocked(object, object3);
                }
            }
            catch (Throwable throwable) {
                long l = System.currentTimeMillis();
                if (l - lastFailureLogMillis < 30000L) break block10;
                lastFailureLogMillis = l;
                ChunkyRoadAwareCoordinator.log("RoadWeaver coordinator tick failed and will retry: " + String.valueOf(throwable));
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void onTaskFinished(Object object, int n) {
        Object object2 = LOCK;
        synchronized (object2) {
            if (plan == null || !activeChunkyTask) {
                AdaptiveChunkController.allowCoordinatedContinuation(false);
                return;
            }
            activeChunkyTask = false;
            awaitingTaskRegistration = false;
            nextStartAttemptMillis = 0L;
            ChunkyRoadAwareCoordinator.setRoadWeaverPreflight(false);
            ChunkyRoadAwareCoordinator.setRoadWeaverExclusive(false);
            boolean bl = ChunkyRoadAwareCoordinator.reflection().taskStopped(object);
            if (bl || cancelRequested) {
                AdaptiveChunkController.allowCoordinatedContinuation(false);
                cancelRequested = false;
                Path path = ChunkyRoadAwareCoordinator.plan.statePath;
                plan = null;
                ChunkyRoadAwareCoordinator.deletePlan(path);
                ChunkyRoadAwareCoordinator.log("Chunky whole-selection task stopped; readiness queue cancelled.");
                return;
            }
            ChunkyRoadAwareCoordinator.markAllRegionsDispatchedLocked(ChunkyRoadAwareCoordinator.plan.level, plan);
            ChunkyRoadAwareCoordinator.plan.completed = ChunkyRoadAwareCoordinator.plan.regions.size();
            ChunkyRoadAwareCoordinator.log("Chunky RoadWeaver whole selection completed: regions=" + ChunkyRoadAwareCoordinator.plan.completed + ".");
            boolean bl2 = plan.isStartup();
            String string = ChunkyRoadAwareCoordinator.plan.worldId;
            Object object3 = ChunkyRoadAwareCoordinator.plan.server;
            Path path = ChunkyRoadAwareCoordinator.plan.statePath;
            plan = null;
            ChunkyRoadAwareCoordinator.deletePlan(path);
            if (bl2) {
                StartupCompletionCoordinator.completeCoordinatedStartup(object3, string);
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void cancel(Object object, Object object2) {
        Object object3 = LOCK;
        synchronized (object3) {
            cancelRequested = true;
            ChunkyRoadAwareCoordinator.cancelLocked(object, object2);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void cancelPending() {
        Object object = LOCK;
        synchronized (object) {
            cancelRequested = true;
            if (!activeChunkyTask) {
                Path path = plan == null ? null : ChunkyRoadAwareCoordinator.plan.statePath;
                plan = null;
                cancelRequested = false;
                ChunkyRoadAwareCoordinator.setRoadWeaverPreflight(false);
                ChunkyRoadAwareCoordinator.setRoadWeaverExclusive(false);
                ChunkyRoadAwareCoordinator.deletePlan(path);
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean hasPendingStartupQueue(String string) {
        Object object = LOCK;
        synchronized (object) {
            return plan != null && plan.isStartup() && (string == null || ChunkyRoadAwareCoordinator.plan.worldId.equals(string));
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean hasPendingStartupQueue(Object object, String string) {
        Object object2 = LOCK;
        synchronized (object2) {
            if (plan != null) {
                return plan.isStartup() && (string == null || ChunkyRoadAwareCoordinator.plan.worldId.equals(string));
            }
            return ChunkyRoadAwareCoordinator.persistedPlanMatches(object, string, true);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean hasPendingQueue(Object object) {
        Object object2 = LOCK;
        synchronized (object2) {
            return plan != null || ChunkyRoadAwareCoordinator.persistedPlanMatches(object, null, false);
        }
    }

    private static void startWholeSelectionWhenReadyLocked(Object object, Object object2) {
        if (plan == null || activeChunkyTask || ChunkyRoadAwareCoordinator.plan.regions.isEmpty() || cancelRequested) {
            return;
        }
        long l = System.currentTimeMillis();
        if (ChunkyRoadAwareCoordinator.reflection().hasActiveChunkyTask()) {
            if (awaitingTaskRegistration) {
                awaitingTaskRegistration = false;
                nextStartAttemptMillis = 0L;
                activeChunkyTask = true;
                ChunkyRoadAwareCoordinator.plan.wholeTaskDispatched = true;
                ChunkyRoadAwareCoordinator.savePlan(plan);
                ChunkyRoadAwareCoordinator.markAllRegionsDispatchedLocked(object2, plan);
                ChunkyRoadAwareCoordinator.log("Chunky registered the confirmed RoadWeaver-ready whole selection after a delayed start.");
            }
            return;
        }
        if (awaitingTaskRegistration) {
            if (l < nextStartAttemptMillis) {
                return;
            }
            awaitingTaskRegistration = false;
            ChunkyRoadAwareCoordinator.plan.wholeTaskDispatched = false;
            ChunkyRoadAwareCoordinator.savePlan(plan);
        }
        if (l < nextStartAttemptMillis) {
            return;
        }
        int n = 0;
        int failed = 0;
        for (Region region : ChunkyRoadAwareCoordinator.plan.regions) {
            String string = ChunkyRoadAwareCoordinator.regionState(object2, region.x, region.z);
            if ("READY".equals(string)) continue;
            ++n;
            if ("FAILED".equals(string)) ++failed;
            ChunkyRoadAwareCoordinator.invokeRoadWeaver("requestRegion", object2, region.x, region.z);
        }
        if (failed > 0 && l - lastFailureLogMillis >= 30000L) {
            lastFailureLogMillis = l;
            ChunkyRoadAwareCoordinator.log("Startup Chunky blocked by " + failed + " RoadWeaver region(s) in FAILED state after exhausting retries; Chunky waits for real readiness. Fix the region errors or reset their attempts to allow startup.");
        }
        if (n > 0) {
            ChunkyRoadAwareCoordinator.showPreflightActionBar(object, ChunkyRoadAwareCoordinator.plan.regions.size() - n, ChunkyRoadAwareCoordinator.plan.regions.size());
            return;
        }
        int n2 = Math.max(8, ChunkyRoadAwareCoordinator.plan.radiusChunks * 16);
        ChunkyRoadAwareCoordinator.execute(object, object2, "chunky world " + ChunkyRoadAwareCoordinator.plan.worldId);
        ChunkyRoadAwareCoordinator.execute(object, object2, "chunky center " + ChunkyRoadAwareCoordinator.plan.centerX + " " + ChunkyRoadAwareCoordinator.plan.centerZ);
        ChunkyRoadAwareCoordinator.execute(object, object2, "chunky shape " + ChunkyRoadAwareCoordinator.plan.shape);
        ChunkyRoadAwareCoordinator.execute(object, object2, "chunky radius " + n2 + " " + n2);
        ChunkyRoadAwareCoordinator.execute(object, object2, "chunky pattern " + ChunkyRoadAwareCoordinator.plan.pattern);
        ChunkyRoadAwareCoordinator.setRoadWeaverPreflight(false);
        ChunkyRoadAwareCoordinator.setRoadWeaverExclusive(true);
        ChunkyConcurrencyBudget.prepareNextTask(ChunkyRoadAwareCoordinator.plan.phase + "-whole", ChunkyRoadAwareCoordinator.plan.workingCount, 30000L);
        ChunkyRoadAwareCoordinator.plan.wholeTaskDispatched = true;
        ChunkyRoadAwareCoordinator.savePlan(plan);
        ChunkyRoadAwareCoordinator.execute(object, object2, "chunky start");
        if (!ChunkyRoadAwareCoordinator.reflection().hasActiveChunkyTask()) {
            ChunkyRoadAwareCoordinator.execute(object, object2, "chunky confirm");
        }
        if (!ChunkyRoadAwareCoordinator.reflection().hasActiveChunkyTask()) {
            ChunkyRoadAwareCoordinator.setRoadWeaverExclusive(false);
            activeChunkyTask = false;
            awaitingTaskRegistration = true;
            nextStartAttemptMillis = l + 2000L;
            ChunkyRoadAwareCoordinator.savePlan(plan);
            if (l - lastStartFailureLogMillis >= 30000L) {
                lastStartFailureLogMillis = l;
                ChunkyRoadAwareCoordinator.log("Chunky did not register the confirmed RoadWeaver-ready whole selection; waiting 2000ms before retrying.");
            }
            return;
        }
        awaitingTaskRegistration = false;
        nextStartAttemptMillis = 0L;
        activeChunkyTask = true;
        ChunkyRoadAwareCoordinator.plan.wholeTaskDispatched = true;
        ChunkyRoadAwareCoordinator.savePlan(plan);
        ChunkyRoadAwareCoordinator.markAllRegionsDispatchedLocked(object2, plan);
        ChunkyRoadAwareCoordinator.log("Chunky started one RoadWeaver-ready whole selection: regions=" + ChunkyRoadAwareCoordinator.plan.regions.size() + ", radiusChunks=" + ChunkyRoadAwareCoordinator.plan.radiusChunks + ".");
    }

    private static void markAllRegionsDispatchedLocked(Object object, Plan plan) {
        for (Region region : plan.regions) {
            ChunkyRoadAwareCoordinator.invokeRoadWeaver("markRegionDispatched", object, region.x, region.z);
        }
    }

    private static void requestRegions(Object object, Plan plan) {
        for (Region region : plan.regions) {
            ChunkyRoadAwareCoordinator.invokeRoadWeaver("requestRegion", object, region.x, region.z);
        }
    }

    private static String regionState(Object object, int n, int n2) {
        Object object2 = ChunkyRoadAwareCoordinator.invokeRoadWeaver("regionState", object, n, n2);
        return object2 == null ? "UNSUPPORTED" : String.valueOf(object2);
    }

    private static Object invokeRoadWeaver(String string, Object object, int n, int n2) {
        try {
            Method method = ChunkyRoadAwareCoordinator.reflection().roadWeaverMethod(string);
            return method.getParameterCount() == 1 ? method.invoke(null, object) : method.invoke(null, object, n, n2);
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private static void setRoadWeaverPreflight(boolean bl) {
        AdaptiveChunkController.setRoadReadinessPreflightActive(bl);
        try {
            ChunkyRoadAwareCoordinator.reflection().roadWeaverSetChunkyPreflightActive.invoke(null, bl);
        }
        catch (Throwable throwable) {
            ChunkyRoadAwareCoordinator.log("Could not set RoadWeaver Chunky preflight mode=" + bl + ": " + String.valueOf(throwable));
        }
    }

    private static void setRoadWeaverExclusive(boolean bl) {
        try {
            Method method = ChunkyRoadAwareCoordinator.reflection().roadWeaverSetChunkyExclusiveActive;
            if (method != null) {
                method.invoke(null, bl);
            }
        }
        catch (Throwable throwable) {
            ChunkyRoadAwareCoordinator.log("Could not set RoadWeaver Chunky exclusive mode=" + bl + ": " + String.valueOf(throwable));
        }
    }

    private static boolean roadWeaverAvailable(Object object) {
        try {
            return ChunkyRoadAwareCoordinator.invokeRoadWeaver("regionState", object, 0, 0) != null;
        }
        catch (Throwable throwable) {
            return false;
        }
    }

    private static void execute(Object object, Object object2, String string) {
        try {
            ChunkyRoadAwareCoordinator.reflection().execute.invoke(null, object, object2, string);
        }
        catch (Throwable throwable) {
            ChunkyRoadAwareCoordinator.log("Could not execute coordinated Chunky command '" + string + "': " + String.valueOf(throwable));
        }
    }

    private static void cancelLocked(Object object, Object object2) {
        Path path;
        Path path2 = path = plan == null ? ChunkyRoadAwareCoordinator.planPath(object) : ChunkyRoadAwareCoordinator.plan.statePath;
        if (activeChunkyTask) {
            ChunkyRoadAwareCoordinator.execute(object, object2, "chunky cancel");
            ChunkyRoadAwareCoordinator.execute(object, object2, "chunky confirm");
        }
        activeChunkyTask = false;
        awaitingTaskRegistration = false;
        nextStartAttemptMillis = 0L;
        ChunkyRoadAwareCoordinator.setRoadWeaverPreflight(false);
        plan = null;
        ChunkyRoadAwareCoordinator.deletePlan(path);
    }

    private static boolean sameSelection(Plan plan, String string, double d, double d2, int n, String string2) {
        return plan.worldId.equals(string) && plan.centerX == d && plan.centerZ == d2 && plan.radiusChunks == n && plan.phase.equals(string2);
    }

    private static boolean isOverworld(String string) {
        return "minecraft:overworld".equals(string);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static Reflection reflection() {
        Reflection reflection = REFLECTION.get();
        if (reflection != null) {
            return reflection;
        }
        AtomicReference<Reflection> atomicReference = REFLECTION;
        synchronized (atomicReference) {
            reflection = REFLECTION.get();
            if (reflection == null) {
                try {
                    reflection = new Reflection();
                    REFLECTION.set(reflection);
                }
                catch (ReflectiveOperationException reflectiveOperationException) {
                    throw new IllegalStateException("Chunky coordinator reflection unavailable", reflectiveOperationException);
                }
            }
            return reflection;
        }
    }

    private static void log(String string) {
        System.out.println("[PlainCraft Chunky AutoGen] " + string);
    }

    private static void logProgressIfDue(Object object) {
        long l = System.currentTimeMillis();
        if (l - lastProgressLogMillis < 10000L) {
            return;
        }
        lastProgressLogMillis = l;
        Object object2 = ChunkyRoadAwareCoordinator.invokeRoadWeaver("progressSummary", object, 0, 0);
        if (object2 != null && plan != null) {
            ChunkyRoadAwareCoordinator.log("RoadWeaver readiness progress: " + String.valueOf(object2) + "; Chunky completed=" + ChunkyRoadAwareCoordinator.plan.completed + ", waiting=" + ChunkyRoadAwareCoordinator.plan.regions.size() + ", active=" + activeChunkyTask + ".");
        }
    }

    private static void showPreflightActionBar(Object object, int n, int n2) {
        long l = System.currentTimeMillis();
        if (l - lastPreflightActionBarMillis < 1000L) {
            return;
        }
        lastPreflightActionBarMillis = l;
        int n3 = Math.max(0, Math.min(n, n2));
        if (!(object instanceof MinecraftServer)) {
            return;
        }
        MinecraftServer minecraftServer = (MinecraftServer)object;
        Component component = Component.method_30163((String)("Chunky \u7b49\u5f85\u9053\u8def/\u6cb3\u6d41\u89c4\u5212\uff1a" + n3 + "/" + n2));
        for (ServerPlayer serverPlayer : minecraftServer.method_3760().method_14571()) {
            serverPlayer.method_7353(component, true);
        }
    }

    private static void savePlan(Plan plan) {
        if (plan == null) {
            return;
        }
        Properties properties = new Properties();
        properties.setProperty("worldId", plan.worldId);
        properties.setProperty("centerX", Double.toString(plan.centerX));
        properties.setProperty("centerZ", Double.toString(plan.centerZ));
        properties.setProperty("radiusChunks", Integer.toString(plan.radiusChunks));
        properties.setProperty("phase", plan.phase);
        properties.setProperty("workingCount", Integer.toString(plan.workingCount));
        properties.setProperty("shape", plan.shape);
        properties.setProperty("pattern", plan.pattern);
        properties.setProperty("dispatchMode", "whole-selection");
        properties.setProperty("completed", Integer.toString(plan.completed));
        properties.setProperty("wholeTaskDispatched", Boolean.toString(plan.wholeTaskDispatched));
        StringBuilder stringBuilder = new StringBuilder();
        for (Region object : plan.regions) {
            if (!stringBuilder.isEmpty()) {
                stringBuilder.append(';');
            }
            stringBuilder.append(object.x).append(',').append(object.z);
        }
        properties.setProperty("regions", stringBuilder.toString());
        try {
            Files.createDirectories(plan.statePath.getParent(), new FileAttribute[0]);
            Path path = Files.createTempFile(plan.statePath.getParent(), "plaincraft-chunky-road-", ".tmp", new FileAttribute[0]);
            try (BufferedWriter exception = Files.newBufferedWriter(path, StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING);){
                properties.store(exception, "PlainCraft Chunky RoadWeaver coordinator");
            }
            try {
                Files.move(path, plan.statePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
            catch (Exception exception) {
                Files.move(path, plan.statePath, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch (Exception exception) {
            ChunkyRoadAwareCoordinator.log("Could not persist Chunky RoadWeaver queue: " + String.valueOf(exception));
        }
    }

    private static void deletePlan(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        }
        catch (Exception exception) {
            ChunkyRoadAwareCoordinator.log("Could not delete completed Chunky RoadWeaver queue: " + String.valueOf(exception));
        }
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    private static Plan loadPlan(Object object, Object object2) {
        Path path = ChunkyRoadAwareCoordinator.planPath(object);
        if (object2 == null) return null;
        if (path == null) return null;
        if (!Files.isRegularFile(path, new LinkOption[0])) {
            return null;
        }
        Properties properties = new Properties();
        try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
            properties.load(bufferedReader);
            if (!"whole-selection".equals(properties.getProperty("dispatchMode", ""))) {
                ChunkyRoadAwareCoordinator.log("Discarding legacy region-by-region Chunky queue; submit the selection again for whole-selection mode.");
                ChunkyRoadAwareCoordinator.deletePlan(path);
                Plan plan2 = null;
                return plan2;
            }
            ArrayDeque<Region> arrayDeque = new ArrayDeque<Region>();
            String string = properties.getProperty("regions", "");
            if (!string.isBlank()) {
                for (String string2 : string.split(";")) {
                    Region region = ChunkyRoadAwareCoordinator.parseRegion(string2);
                    if (region == null) continue;
                    arrayDeque.addLast(region);
                }
            }
            Plan plan3 = new Plan(properties.getProperty("worldId", "minecraft:overworld"), Double.parseDouble(properties.getProperty("centerX", "0")), Double.parseDouble(properties.getProperty("centerZ", "0")), Integer.parseInt(properties.getProperty("radiusChunks", "1")), properties.getProperty("phase", "manual"), Integer.parseInt(properties.getProperty("workingCount", "0")), properties.getProperty("shape", "circle"), properties.getProperty("pattern", "region"), object, path, object2, arrayDeque);
            plan3.completed = Integer.parseInt(properties.getProperty("completed", "0"));
            plan3.wholeTaskDispatched = Boolean.parseBoolean(properties.getProperty("wholeTaskDispatched", "false"));
            Plan plan = plan3.regions.isEmpty() ? null : plan3;
            return plan;
        }
        catch (Exception exception) {
            ChunkyRoadAwareCoordinator.log("Could not restore Chunky RoadWeaver queue; discarding stale state: " + String.valueOf(exception));
            ChunkyRoadAwareCoordinator.deletePlan(path);
            return null;
        }
    }

    private static Path planPath(Object object) {
        try {
            Path path = ChunkyRoadAwareCoordinator.reflection().startupStatePath(object);
            if (path != null) {
                return path.getParent().resolve("plaincraft-chunky-road-coordinator-v2.properties");
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        return null;
    }

    private static boolean persistedPlanMatches(Object object, String string, boolean bl) {
        boolean bl2;
        block9: {
            Path path = ChunkyRoadAwareCoordinator.planPath(object);
            if (path == null || !Files.isRegularFile(path, new LinkOption[0])) {
                return false;
            }
            Properties properties = new Properties();
            BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
            try {
                properties.load(bufferedReader);
                String string2 = properties.getProperty("phase", "manual");
                String string3 = properties.getProperty("worldId", "minecraft:overworld");
                boolean bl3 = bl2 = !(bl && !"startup".equalsIgnoreCase(string2) || string != null && !string.equals(string3));
                if (bufferedReader == null) break block9;
            }
            catch (Throwable throwable) {
                try {
                    if (bufferedReader != null) {
                        try {
                            bufferedReader.close();
                        }
                        catch (Throwable throwable2) {
                            throwable.addSuppressed(throwable2);
                        }
                    }
                    throw throwable;
                }
                catch (Exception exception) {
                    ChunkyRoadAwareCoordinator.log("Could not inspect persisted Chunky RoadWeaver queue: " + String.valueOf(exception));
                    return false;
                }
            }
            bufferedReader.close();
        }
        return bl2;
    }

    private static Region parseRegion(String string) {
        if (string == null || string.isBlank()) {
            return null;
        }
        String[] stringArray = string.split(",", 2);
        if (stringArray.length != 2) {
            return null;
        }
        try {
            return new Region(Integer.parseInt(stringArray[0].trim()), Integer.parseInt(stringArray[1].trim()));
        }
        catch (NumberFormatException numberFormatException) {
            return null;
        }
    }

    private static final class Plan {
        private final String worldId;
        private final double centerX;
        private final double centerZ;
        private final int radiusChunks;
        private final String phase;
        private final int workingCount;
        private final String shape;
        private final String pattern;
        private final Object server;
        private final Path statePath;
        private final Object level;
        private final Deque<Region> regions;
        private int completed;
        private boolean wholeTaskDispatched;

        private Plan(String string, double d, double d2, int n, String string2, int n2, String string3, String string4, Object object, Path path, Object object2, Deque<Region> deque) {
            this.worldId = string;
            this.centerX = d;
            this.centerZ = d2;
            this.radiusChunks = n;
            this.phase = string2;
            this.workingCount = n2;
            this.shape = string3;
            this.pattern = string4;
            this.server = object;
            this.statePath = path;
            this.level = object2;
            this.regions = deque;
        }

        static Plan create(Object object, Object object2, String string, double d, double d2, int n, String string2, int n2) {
            int n3 = Plan.floorChunk(d);
            int n4 = Plan.floorChunk(d2);
            int n5 = n3 - Math.max(1, n);
            int n6 = n3 + Math.max(1, n);
            int n7 = n4 - Math.max(1, n);
            int n8 = n4 + Math.max(1, n);
            Properties properties = Plan.loadSettings();
            String string3 = properties.getProperty("shape", "circle").trim().toLowerCase(Locale.ROOT);
            String string4 = properties.getProperty("pattern", "region").trim().toLowerCase(Locale.ROOT);
            ArrayList<Region> arrayList = new ArrayList<Region>();
            for (int i = Math.floorDiv(n5, 32); i <= Math.floorDiv(n6, 32); ++i) {
                for (int j = Math.floorDiv(n7, 32); j <= Math.floorDiv(n8, 32); ++j) {
                    if (!Plan.intersectsSelection(i, j, n3, n4, n, string3)) continue;
                    arrayList.add(new Region(i, j));
                }
            }
            arrayList.sort(Comparator.comparingLong(region -> {
                long l = (long)region.x * 32L + 16L - (long)n3;
                long l2 = (long)region.z * 32L + 16L - (long)n4;
                return l * l + l2 * l2;
            }));
            return new Plan(string, d, d2, Math.max(1, n), string2 == null ? "manual" : string2.toLowerCase(Locale.ROOT), n2, string3, string4.isBlank() ? "region" : string4, object, ChunkyRoadAwareCoordinator.planPath(object), object2, new ArrayDeque<Region>(arrayList));
        }

        private boolean isStartup() {
            return "startup".equalsIgnoreCase(this.phase);
        }

        private static boolean intersectsSelection(int n, int n2, int n3, int n4, int n5, String string) {
            long l;
            int n6;
            long l2;
            if (!("circle".equals(string) || "ellipse".equals(string) || "oval".equals(string))) {
                return true;
            }
            int n7 = n * 32;
            int n8 = n7 + 32 - 1;
            int n9 = n2 * 32;
            int n10 = n9 + 32 - 1;
            int n11 = Math.max(n7, Math.min(n3, n8));
            long l3 = (long)n11 - (long)n3;
            return l3 * l3 + (l2 = (long)(n6 = Math.max(n9, Math.min(n4, n10))) - (long)n4) * l2 <= (l = (long)Math.max(1, n5)) * l;
        }

        private static Properties loadSettings() {
            Properties properties = new Properties();
            Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
            try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
                properties.load(bufferedReader);
            }
            catch (Exception exception) {
                // empty catch block
            }
            return properties;
        }

        private static int floorChunk(double d) {
            return (int)Math.floor(d / 16.0);
        }
    }

    private static final class Reflection {
        private final Method execute;
        private final Field taskStopped;
        private final Method roadWeaverRegionState;
        private final Method roadWeaverRequestRegion;
        private final Method roadWeaverMarkRegionDispatched;
        private final Method roadWeaverProgressSummary;
        private final Method roadWeaverSetChunkyPreflightActive;
        private final Method roadWeaverSetChunkyExclusiveActive;
        private final Method serverOverworld;
        private final Method chunkyProviderGet;
        private final Method generationTasks;
        private final Method startupStatePath;

        private Reflection() throws ReflectiveOperationException {
            Class<?> clazz = Class.forName("local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen");
            this.execute = Reflection.method(clazz, "execute", 3);
            Class<?> clazz2 = Class.forName("org.popcraft.chunky.GenerationTask");
            this.taskStopped = clazz2.getDeclaredField("stopped");
            this.taskStopped.setAccessible(true);
            Class<?> clazz3 = Class.forName(ChunkyRoadAwareCoordinator.ROADWEAVER);
            this.roadWeaverRegionState = clazz3.getMethod("regionState", Object.class, Integer.TYPE, Integer.TYPE);
            this.roadWeaverRequestRegion = clazz3.getMethod("requestRegion", Object.class, Integer.TYPE, Integer.TYPE);
            this.roadWeaverMarkRegionDispatched = clazz3.getMethod("markRegionDispatched", Object.class, Integer.TYPE, Integer.TYPE);
            this.roadWeaverProgressSummary = clazz3.getMethod("progressSummary", Object.class);
            this.roadWeaverSetChunkyPreflightActive = clazz3.getMethod("setChunkyPreflightActive", Boolean.TYPE);
            this.roadWeaverSetChunkyExclusiveActive = Reflection.optionalMethod(clazz3, "setChunkyExclusiveActive", Boolean.TYPE);
            Class<?> clazz4 = Class.forName("net.minecraft.server.MinecraftServer");
            this.serverOverworld = Reflection.firstMethod(clazz4, new String[]{"overworld", "getOverworld", "method_30002"}, 0);
            Class<?> clazz5 = Class.forName("org.popcraft.chunky.ChunkyProvider");
            this.chunkyProviderGet = Reflection.method(clazz5, "get", 0);
            Class<?> clazz6 = Class.forName("org.popcraft.chunky.Chunky");
            this.generationTasks = Reflection.method(clazz6, "getGenerationTasks", 0);
            this.startupStatePath = Reflection.method(clazz, "startupStatePath", 1);
        }

        private Method roadWeaverMethod(String string) {
            if ("requestRegion".equals(string)) {
                return this.roadWeaverRequestRegion;
            }
            if ("markRegionDispatched".equals(string)) {
                return this.roadWeaverMarkRegionDispatched;
            }
            if ("progressSummary".equals(string)) {
                return this.roadWeaverProgressSummary;
            }
            return this.roadWeaverRegionState;
        }

        private Path startupStatePath(Object object) {
            if (this.startupStatePath == null || object == null) {
                return null;
            }
            try {
                return (Path)this.startupStatePath.invoke(null, object);
            }
            catch (Throwable throwable) {
                return null;
            }
        }

        private boolean taskStopped(Object object) {
            try {
                return this.taskStopped.getBoolean(object);
            }
            catch (Throwable throwable) {
                return false;
            }
        }

        private Object overworld(Object object) {
            if (object == null || this.serverOverworld == null) {
                return null;
            }
            try {
                return this.serverOverworld.invoke(object, new Object[0]);
            }
            catch (Throwable throwable) {
                return null;
            }
        }

        private boolean hasActiveChunkyTask() {
            try {
                Map map;
                Object object = this.chunkyProviderGet.invoke(null, new Object[0]);
                Object object2 = this.generationTasks.invoke(object, new Object[0]);
                return object2 instanceof Map && !(map = (Map)object2).isEmpty();
            }
            catch (Throwable throwable) {
                return false;
            }
        }

        private static Method method(Class<?> clazz, String string, int n) {
            for (Method method : clazz.getDeclaredMethods()) {
                if (!method.getName().equals(string) || method.getParameterCount() != n) continue;
                method.setAccessible(true);
                return method;
            }
            return null;
        }

        private static Method firstMethod(Class<?> clazz, String[] stringArray, int n) {
            for (String string : stringArray) {
                Method method = Reflection.method(clazz, string, n);
                if (method == null) continue;
                return method;
            }
            return null;
        }

        private static Method optionalMethod(Class<?> clazz, String string, Class<?> ... classArray) {
            try {
                Method method = clazz.getMethod(string, classArray);
                method.setAccessible(true);
                return method;
            }
            catch (NoSuchMethodException noSuchMethodException) {
                return null;
            }
        }
    }

    private record Region(int x, int z) {
    }
}

