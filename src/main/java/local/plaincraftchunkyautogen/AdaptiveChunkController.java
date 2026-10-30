/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.BufferedReader;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import local.plaincraftchunkyautogen.BenchmarkMetadata;
import local.plaincraftchunkyautogen.ChunkyPressureGuardian;
import local.plaincraftchunkyautogen.ChunkyPressureTokenBucket;
import local.plaincraftchunkyautogen.DiagnosticLog;
import local.plaincraftchunkyautogen.DynamicPipelineWindow;
import local.plaincraftchunkyautogen.PipelinePhaseController;
import local.plaincraftchunkyautogen.PlayerChunkPriorityGuard;
import local.plaincraftchunkyautogen.SystemPressureMonitor;
import local.plaincraftchunkyautogen.TreeBodyBudget;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;
import local.plaincraftchunkyautogen.VoxySaveBatchScheduler;

public final class AdaptiveChunkController {
    private static final long COORDINATED_CARRY_TTL_NANOS = 30000000000L;
    private static final long BACKGROUND_BUDGET_INCREASE_NANOS = 1500000000L;
    private static final long BACKGROUND_BUDGET_DECREASE_NANOS = 2000000000L;
    private static final long BACKGROUND_BUDGET_LOG_NANOS = 5000000000L;
    /**
     * 0.7.19：硬内存闸门的强制逃生口。
     *
     * <p>2026-09-12 真机事故：堆长期贴顶（`-Xmx8499m`，实测 08:05 起 75 次采样全部 ≥8159 MiB）
     * 时 {@code hardMemoryEmergency()} 会持续停发许可；而"解除停发"的唯一途径是堆降下来，
     * 堆要降下来又必须让在飞区块完成 —— 于是形成封闭死锁：Chunky 从 09:04:55 起彻底静默
     * 29 分钟，cps 由 300+ 单调衰减到 0.9，最终 OOM。</p>
     *
     * <p>本逃生口给停发加上<b>时间维度</b>：连续停发超过该阈值就强制放行一批
     * （不是解除整个闸门）。放行批次仍受 {@code GLOBAL_IN_FLIGHT} 与令牌桶约束，
     * 且每次放行后重置计时，因此最多让在飞数量回到当前窗口上限附近，不会一次性涌入。</p>
     *
     * <p><b>0.7.34 真机修正（2026-09-16）</b>：原实现为 {@code 30s} 且每次只放行
     * <b>一个</b>批次。实测在 419 万区块的大任务下，堆贴顶后闸门持续关闭，
     * 逃生口以"每 30 秒 1 批"的速率放行 —— 等效吞吐 <b>0.1 cps</b>，与"卡死"
     * 无异（真机日志：连续 23~128 次 escape，cps 全程 0.1）。28 分钟只推进 0.05%。
     * 故两处同时放宽：</p>
     * <ul>
     *   <li>阈值 {@code 30s -> 5s}：更快越过"恢复无望"的判定；</li>
     *   <li>放行量 {@code 1 批 -> 当前窗口的 1/4}：用一次性额度（credit）而非
     *       单批，使在飞数量恢复到窗口的 1/4 附近，吞吐回到可观测区间。</li>
     * </ul>
     * <p>额度按"阈值跨越"补发：每跨越一次阈值只补一次（用 CAS 保证唯一），
     * 额度耗尽后线程重新回到等待分支，因此不会退化成"闸门失效"。</p>
     */
    private static final long MEMORY_GATE_ESCAPE_NANOS = 5000000000L;
    /** 连续停发的起始时刻；0 表示当前未处于停发状态。 */
    private static final AtomicLong MEMORY_GATE_SUSPEND_SINCE = new AtomicLong();
    /** 逃生口生效次数，便于真机取证时确认它是否被触发。 */
    private static final AtomicLong MEMORY_GATE_ESCAPES = new AtomicLong();
    /** 0.7.34：本轮到阈值跨越为止剩余的放行额度；每个穿越线程消耗 1。 */
    private static final AtomicInteger MEMORY_GATE_ESCAPE_CREDITS = new AtomicInteger();
    private static volatile Settings SETTINGS = Settings.load();
    private static final AtomicInteger GLOBAL_IN_FLIGHT = new AtomicInteger();
    private static final Set<Thread> COMPLETION_WAITERS = ConcurrentHashMap.newKeySet();
    private static volatile int activeTasks;
    private static final ConcurrentHashMap<String, AtomicInteger> ACTIVE_TASK_DIMENSIONS;
    private static volatile boolean roadReadinessPreflightActive;
    private static volatile int requestedWorkingCount;
    private static volatile int currentWorkingCount;
    private static volatile double frameTimeEwmaNanos;
    private static volatile double idleFrameTimeEwmaNanos;
    private static volatile double taskBaselineFrameTimeNanos;
    private static volatile double serverTickEwmaNanos;
    private static volatile long lastFrameNanos;
    private static volatile long lastAdjustmentNanos;
    private static volatile long lastIncreaseNanos;
    private static volatile long lastStatusLogNanos;
    private static volatile long taskStartNanos;
    private static volatile long lastStartupRampNanos;
    private static volatile long startupRampAdvanceUntilNanos;
    private static volatile long lastStartupRampLogNanos;
    private static volatile long lastStartupRampWaitLogNanos;
    private static volatile long lastGuaranteedFloorLogNanos;
    private static volatile int lastGuaranteedFloor;
    private static volatile int startupRampWorkingCount;
    private static volatile int startupRampAdvanceFloor;
    private static volatile long lastFocusCheckNanos;
    private static volatile long openClBusyUntilNanos;
    private static volatile long lastOpenClAdjustmentNanos;
    private static volatile long lastOpenClIncreaseNanos;
    private static volatile long lastOpenClStatusLogNanos;
    private static volatile int currentOpenClLimit;
    private static volatile boolean clientFocused;
    private static volatile Method focusMethod;
    private static volatile Field optionsField;
    private static volatile Field currentScreenField;
    private static volatile Field maxFpsField;
    private static volatile Method optionGetMethod;
    private static volatile Method optionSetMethod;
    private static volatile Object maxFpsOption;
    private static volatile int savedMaxFps;
    private static volatile boolean turboFpsApplied;
    private static volatile boolean activeTaskCoordinated;
    private static volatile boolean coordinatedContinuationAllowed;
    private static volatile long carriedStateExpiresNanos;
    private static volatile int carriedWorkingCount;
    private static volatile int carriedStartupRampWorkingCount;
    private static volatile int carriedOpenClLimit;
    private static volatile int roadBackgroundBudget;
    private static volatile int streamsBackgroundBudget;
    private static volatile long lastRoadBackgroundIncreaseNanos;
    private static volatile long lastStreamsBackgroundIncreaseNanos;
    private static volatile int pendingRoadBackgroundDecrease;
    private static volatile int pendingStreamsBackgroundDecrease;
    private static volatile long pendingRoadBackgroundDecreaseSinceNanos;
    private static volatile long pendingStreamsBackgroundDecreaseSinceNanos;
    private static volatile long lastBackgroundBudgetLogNanos;

    private AdaptiveChunkController() {
    }

    public static boolean enabled() {
        return AdaptiveChunkController.SETTINGS.enabled;
    }

    static synchronized void reloadSettings() {
        SETTINGS = Settings.load();
        AdaptiveChunkController.configurePressureGuardian();
        AdaptiveChunkController.configurePlayerChunkPriority();
        requestedWorkingCount = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        currentWorkingCount = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        startupRampWorkingCount = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        lastGuaranteedFloor = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        taskStartNanos = 0L;
        lastStartupRampNanos = 0L;
        startupRampAdvanceUntilNanos = 0L;
        lastStartupRampWaitLogNanos = 0L;
        startupRampAdvanceFloor = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        currentOpenClLimit = 0;
        roadBackgroundBudget = 1;
        streamsBackgroundBudget = 1;
        lastRoadBackgroundIncreaseNanos = 0L;
        lastStreamsBackgroundIncreaseNanos = 0L;
        pendingRoadBackgroundDecrease = Integer.MAX_VALUE;
        pendingStreamsBackgroundDecrease = Integer.MAX_VALUE;
        pendingRoadBackgroundDecreaseSinceNanos = 0L;
        pendingStreamsBackgroundDecreaseSinceNanos = 0L;
        lastBackgroundBudgetLogNanos = 0L;
        roadReadinessPreflightActive = false;
        activeTaskCoordinated = false;
        coordinatedContinuationAllowed = false;
        AdaptiveChunkController.clearCoordinatedCarry();
        System.out.println("[PlainCraft Chunky AutoGen] Reloaded adaptive streaming settings after AutoTune.");
    }

    public static int maximumWorkingCount() {
        return AdaptiveChunkController.SETTINGS.maximumWorkingCount;
    }

    public static boolean hasActiveTasks() {
        return activeTasks > 0;
    }

    public static boolean chunkyExclusiveActive() {
        return activeTasks > 0;
    }

    static boolean playerProtectionApplies() {
        return !AdaptiveChunkController.chunkyExclusiveActive();
    }

    static boolean foregroundActivityForScheduling() {
        return AdaptiveChunkController.playerProtectionApplies() && PlayerChunkPriorityGuard.isForegroundActivityActive();
    }

    public static boolean hasActiveTaskForDimension(String string) {
        if (string == null || string.isBlank()) {
            return activeTasks > 0;
        }
        AtomicInteger atomicInteger = ACTIVE_TASK_DIMENSIONS.get(string);
        return atomicInteger != null && atomicInteger.get() > 0;
    }

    public static String activeTaskDimensions() {
        return ACTIVE_TASK_DIMENSIONS.keySet().toString();
    }

    public static void setRoadReadinessPreflightActive(boolean bl) {
        roadReadinessPreflightActive = bl;
    }

    static boolean backgroundChunkyWorkActive() {
        return activeTasks > 0 || roadReadinessPreflightActive;
    }

    public static boolean isClientFocused() {
        return clientFocused;
    }

    public static boolean backgroundAccelerationActive() {
        return activeTasks > 0 && !clientFocused && AdaptiveChunkController.SETTINGS.fullSpeedWhenUnfocused;
    }

    public static boolean turboModeActive() {
        return activeTasks > 0 && AdaptiveChunkController.SETTINGS.turboModeEnabled;
    }

    public static boolean openClActive() {
        return System.nanoTime() < openClBusyUntilNanos;
    }

    public static boolean shouldPauseHugeTreeLivingMechanics() {
        return AdaptiveChunkController.turboModeActive() && AdaptiveChunkController.SETTINGS.pauseHugeTreeLivingMechanics;
    }

    public static boolean shouldPauseAuxiliaryWorldgen() {
        if (AdaptiveChunkController.backgroundChunkyWorkActive()) {
            return true;
        }
        if (AdaptiveChunkController.foregroundActivityForScheduling()) {
            return true;
        }
        Pressure pressure = AdaptiveChunkController.readPressure();
        return pressure.critical || pressure.pressured;
    }

    public static boolean shouldPauseRoadCoordinator() {
        return false;
    }

    public static int recommendedRoadWorkerThreads(int n) {
        return AdaptiveChunkController.recommendedBackgroundWorkers(BackgroundWork.ROAD, n);
    }

    public static int recommendedStreamsWorkerThreads(int n) {
        return AdaptiveChunkController.recommendedBackgroundWorkers(BackgroundWork.STREAMS, n);
    }

    public static int recommendedRoadPlanningLanes(int n, int n2, int n3) {
        if (n <= 0) {
            return 0;
        }
        PlayerChunkPriorityGuard.Snapshot snapshot = PlayerChunkPriorityGuard.snapshot();
        if (AdaptiveChunkController.playerProtectionApplies()) {
            if (snapshot.interacting()) {
                return 1;
            }
            if (snapshot.movingPlayers() > 0) {
                return Math.min(2, n);
            }
        }
        Pressure pressure = AdaptiveChunkController.readPressure();
        if (pressure.critical) {
            return 1;
        }
        if (pressure.pressured) {
            return 1;
        }
        int n4 = AdaptiveChunkController.clamp(n3, 1, 4);
        if (n2 >= 2) {
            return 1;
        }
        if (n2 == 1) {
            return n >= 3 ? 2 : 1;
        }
        if (n4 >= 4 && n >= 8) {
            return 4;
        }
        if (n4 >= 3 && n >= 5) {
            return 3;
        }
        if (n4 >= 2 && n >= 2) {
            return 2;
        }
        if (n >= 12) {
            return 4;
        }
        if (n >= 8) {
            return 3;
        }
        if (n >= 3) {
            return 2;
        }
        return 1;
    }

    private static synchronized int recommendedBackgroundWorkers(BackgroundWork backgroundWork, int n) {
        int n2;
        int n3 = Math.max(1, n);
        PlayerChunkPriorityGuard.Snapshot snapshot = PlayerChunkPriorityGuard.snapshot();
        Pressure pressure = AdaptiveChunkController.readPressure();
        boolean bl = AdaptiveChunkController.backgroundChunkyWorkActive();
        boolean bl2 = AdaptiveChunkController.playerProtectionApplies();
        int n4 = AdaptiveChunkController.targetBackgroundWorkers(backgroundWork, n3, bl, bl2 && snapshot.movingPlayers() > 0, bl2 && snapshot.interacting(), pressure.critical, pressure.pressured);
        boolean bl3 = roadReadinessPreflightActive && (!bl2 || !snapshot.interacting() && snapshot.movingPlayers() == 0) && !pressure.critical && !pressure.pressured;
        long l = System.nanoTime();
        int n5 = backgroundWork == BackgroundWork.ROAD ? roadBackgroundBudget : streamsBackgroundBudget;
        long l2 = backgroundWork == BackgroundWork.ROAD ? lastRoadBackgroundIncreaseNanos : lastStreamsBackgroundIncreaseNanos;
        int n6 = backgroundWork == BackgroundWork.ROAD ? pendingRoadBackgroundDecrease : pendingStreamsBackgroundDecrease;
        long l3 = backgroundWork == BackgroundWork.ROAD ? pendingRoadBackgroundDecreaseSinceNanos : pendingStreamsBackgroundDecreaseSinceNanos;
        boolean bl4 = AdaptiveChunkController.backgroundDecreaseImmediate(bl2 && snapshot.interacting(), pressure.tickMillis, pressure.heapRatio, AdaptiveChunkController.SETTINGS.criticalTickMillis, AdaptiveChunkController.SETTINGS.criticalHeapRatio);
        if (bl3) {
            n2 = n3;
            n6 = Integer.MAX_VALUE;
            l3 = 0L;
            l2 = l;
        } else if (n4 < n5) {
            if (bl4) {
                n2 = n4;
                n6 = Integer.MAX_VALUE;
                l3 = 0L;
            } else {
                if (n6 != n4) {
                    n6 = n4;
                    l3 = l;
                }
                int n7 = n2 = AdaptiveChunkController.backgroundDecreaseReady(n6, n4, l3, l) ? n4 : n5;
                if (n2 == n4) {
                    n6 = Integer.MAX_VALUE;
                    l3 = 0L;
                }
            }
        } else if (n5 < Math.min(2, n4)) {
            n6 = Integer.MAX_VALUE;
            l3 = 0L;
            n2 = Math.min(2, n4);
        } else if (n4 > n5 && l - l2 >= 1500000000L) {
            n6 = Integer.MAX_VALUE;
            l3 = 0L;
            n2 = n5 + 1;
            l2 = l;
        } else {
            if (n4 >= n5) {
                n6 = Integer.MAX_VALUE;
                l3 = 0L;
            }
            n2 = n5;
        }
        n2 = AdaptiveChunkController.clamp(n2, 1, n3);
        if (backgroundWork == BackgroundWork.ROAD) {
            roadBackgroundBudget = n2;
            lastRoadBackgroundIncreaseNanos = l2;
            pendingRoadBackgroundDecrease = n6;
            pendingRoadBackgroundDecreaseSinceNanos = l3;
        } else {
            streamsBackgroundBudget = n2;
            lastStreamsBackgroundIncreaseNanos = l2;
            pendingStreamsBackgroundDecrease = n6;
            pendingStreamsBackgroundDecreaseSinceNanos = l3;
        }
        if (n2 != n5 && l - lastBackgroundBudgetLogNanos >= 5000000000L) {
            lastBackgroundBudgetLogNanos = l;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Background QoS subsystem=%s workers=%d->%d target=%d max=%d chunky=%s moving=%s interaction=%s critical=%s pressured=%s.%n", backgroundWork.name().toLowerCase(), n5, n2, n4, n3, bl, snapshot.movingPlayers() > 0, snapshot.interacting(), pressure.critical, pressure.pressured);
        }
        return n2;
    }

    static boolean backgroundDecreaseReady(int n, int n2, long l, long l2) {
        return n == n2 && l > 0L && l2 - l >= 2000000000L;
    }

    static boolean backgroundDecreaseImmediate(boolean bl, double d, double d2, double d3, double d4) {
        return bl || d2 >= d4 || d >= d3 * 1.5;
    }

    static int targetBackgroundWorkers(BackgroundWork backgroundWork, int n, boolean bl, boolean bl2, boolean bl3, boolean bl4, boolean bl5) {
        int n2 = Math.max(1, n);
        if (bl3) {
            // 交互中（开背包/聊天/菜单）不再把 streams 压到 1：原来一打开界面
            // 世界生成就停摆，关掉后 LOD 要很久才追上。保留 2 —— 与 tick
            // critical 分支同一理由（不能让 runtime prewarm 队列被饿死）。
            // ROAD 仍保持 1（道路 worker 有独立死锁下限，见下）。
            return backgroundWork == BackgroundWork.STREAMS ? 2 : 1;
        }
        if (bl4) {
            // tick critical 时 Streams 必须保留最小消化能力(2),不能压到 1:
            // 压到 1 会让 runtime prewarm 队列(57 个 plate 级)迟迟清不完,
            // 每个 plate 持续产生脏 chunk → autosave 写盘时间暴涨 → tick 更
            // critical,形成"压力→更慢→更压"的正反馈死循环。尽快消化完 plate
            // 才能止住脏数据堆积。ROAD 保持 1(道路 worker 有独立死锁下限)。
            //
            // 修复（2026-09-18 真机）：原来这里固定返回 2，而 movingCap 配置
            // 只作用于 AdaptiveChunkController.adaptedWorkingCount() 那条主路径，
            // 管不到 Background QoS 的 streams/road 子系统。真机日志因此长期是
            // 「subsystem=streams workers=5->2 target=2 moving=true」—— 玩家一走动，
            // 世界生成/河流预热的并发就被钉死在 2，跑图时 LOD 追不上，出现大片
            // 未加载地形。现在统一改读配置的 movingCap，让"移动时保留多少并发"
            // 只有一个来源，调参即生效。
            return backgroundWork == BackgroundWork.STREAMS
                    ? Math.max(2, movingCapFloor())
                    : 1;
        }
        if (bl2) {
            return Math.min(n2, Math.max(2, movingCapFloor()));
        }
        if (bl5) {
            // tick 有压力（超过 adaptiveChunkyTargetTickMillis）：比"移动"更保守，
            // 但不再直接压到 1~2。压到 1 会让 runtime prewarm 队列清不完，反而
            // 延长 tick 高位时间。Chunky 活跃时仍让路（返回 1）。
            return Math.min(n2, bl ? 1 : Math.max(3, movingCapFloor() / 2));
        }
        if (bl && !roadReadinessPreflightActive) {
            return Math.min(n2, backgroundWork == BackgroundWork.ROAD ? 4 : 3);
        }
        return n2;
    }

    /**
     * 玩家移动/前台交互时，后台子系统（streams / road）允许保留的并发数。
     * 直接取配置的 {@code playerChunkPriorityMovingCap}，与主路径同一口径；
     * 下限 2 以避免把 runtime prewarm 队列饿死（见上方注释说明的死循环）。
     */
    private static int movingCapFloor() {
        return Math.max(2, AdaptiveChunkController.SETTINGS.playerChunkPriorityMovingCap);
    }

    public static int filterOpenClAvailablePermits(int n, int n2) {
        if (!AdaptiveChunkController.SETTINGS.openClAdaptiveEnabled || n <= 0 || n2 <= 1) {
            return n;
        }
        long l = System.nanoTime();
        openClBusyUntilNanos = l + AdaptiveChunkController.SETTINGS.openClBusyGraceNanos;
        int n3 = Math.max(1, Math.min(n2, AdaptiveChunkController.SETTINGS.openClMaximumTasks));
        int n4 = Math.max(1, Math.min(n3, AdaptiveChunkController.SETTINGS.openClMinimumTasks));
        int n5 = Math.max(0, n2 - n);
        if (AdaptiveChunkController.turboModeActive()) {
            currentOpenClLimit = n3;
            return n5 < n3 ? n : 0;
        }
        if (activeTasks <= 0) {
            int n6 = AdaptiveChunkController.clamp(AdaptiveChunkController.SETTINGS.openClInitialTasks, n4, n3);
            return n5 < n6 ? n : 0;
        }
        int n7 = AdaptiveChunkController.adjustedOpenClLimit(l, n4, n3);
        return n5 < n7 ? n : 0;
    }

    public static synchronized void configureTask(int n, String string) {
        boolean bl;
        requestedWorkingCount = AdaptiveChunkController.clamp(n, AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount);
        long l = System.nanoTime();
        activeTaskCoordinated = bl = string != null && string.endsWith("-region");
        coordinatedContinuationAllowed = false;
        if (activeTasks > 0 && bl && carriedWorkingCount > 0 && l <= carriedStateExpiresNanos) {
            int n2 = AdaptiveChunkController.clamp(carriedWorkingCount, AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount);
            int n3 = AdaptiveChunkController.clamp(Math.max(n2, carriedStartupRampWorkingCount), AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount);
            int n4 = Math.max(1, AdaptiveChunkController.SETTINGS.openClMaximumTasks);
            int n5 = Math.max(1, Math.min(n4, AdaptiveChunkController.SETTINGS.openClMinimumTasks));
            int n6 = AdaptiveChunkController.clamp(carriedOpenClLimit, n5, n4);
            currentWorkingCount = n2;
            startupRampWorkingCount = n3;
            startupRampAdvanceFloor = n2;
            lastStartupRampNanos = l;
            currentOpenClLimit = n6;
            lastOpenClAdjustmentNanos = l;
            lastOpenClIncreaseNanos = l;
            DynamicPipelineWindow.reset(n2, n6);
            AdaptiveChunkController.clearCoordinatedCarry();
            System.out.println("[PlainCraft Chunky AutoGen] Continued coordinated region at healthy adaptive state: workingCount=" + n2 + ", startupLimit=" + n3 + ", opencl=" + n6 + "/" + n4 + ".");
        } else {
            if (!bl || l > carriedStateExpiresNanos) {
                AdaptiveChunkController.clearCoordinatedCarry();
            }
            currentWorkingCount = activeTasks > 0 ? AdaptiveChunkController.SETTINGS.minimumWorkingCount : requestedWorkingCount;
        }
        lastAdjustmentNanos = l;
        lastIncreaseNanos = l;
        double d = idleFrameTimeEwmaNanos > 0.0 ? idleFrameTimeEwmaNanos : frameTimeEwmaNanos;
        taskBaselineFrameTimeNanos = d > 0.0 ? d : 1.0E9 / AdaptiveChunkController.SETTINGS.minimumTargetFps;
        System.out.println("[PlainCraft Chunky AutoGen] Adaptive QoS prepared: baseline=" + requestedWorkingCount + ", range=" + AdaptiveChunkController.SETTINGS.minimumWorkingCount + "-" + AdaptiveChunkController.SETTINGS.maximumWorkingCount + ".");
    }

    public static synchronized void onTaskStart() {
        AdaptiveChunkController.onTaskStart(null);
    }

    public static synchronized void onTaskStart(Object object) {
        ++activeTasks;
        String string2 = BenchmarkMetadata.dimensionOf(object);
        if (string2 != null) {
            ACTIVE_TASK_DIMENSIONS.computeIfAbsent(string2, string -> new AtomicInteger()).incrementAndGet();
            System.out.println("[PlainCraft Chunky AutoGen] Chunky task dimension registered: " + string2 + ", activeDimensions=" + String.valueOf(ACTIVE_TASK_DIMENSIONS.keySet()) + ".");
        }
        if (activeTasks == 1) {
            long l = System.nanoTime();
            boolean bl = AdaptiveChunkController.turboModeActive();
            if (!bl) {
                AdaptiveChunkController.configurePressureGuardian();
            }
            AdaptiveChunkController.configurePlayerChunkPriority();
            if (bl) {
                ChunkyPressureGuardian.stop();
            } else {
                ChunkyPressureGuardian.start();
            }
            taskStartNanos = l;
            lastStartupRampNanos = l;
            startupRampAdvanceUntilNanos = 0L;
            lastStartupRampWaitLogNanos = 0L;
            startupRampAdvanceFloor = startupRampWorkingCount = bl ? AdaptiveChunkController.SETTINGS.maximumWorkingCount : AdaptiveChunkController.clamp(AdaptiveChunkController.SETTINGS.startupInitialWorkingCount, AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount);
            lastGuaranteedFloor = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
            currentWorkingCount = startupRampWorkingCount;
            int n = Math.max(1, AdaptiveChunkController.SETTINGS.openClMaximumTasks);
            int n2 = Math.max(1, Math.min(n, AdaptiveChunkController.SETTINGS.openClMinimumTasks));
            currentOpenClLimit = bl ? n : AdaptiveChunkController.clamp(AdaptiveChunkController.SETTINGS.openClInitialTasks, n2, n);
            lastOpenClAdjustmentNanos = l;
            lastOpenClIncreaseNanos = l;
            lastOpenClStatusLogNanos = 0L;
            ChunkyPressureTokenBucket.reset(AdaptiveChunkController.SETTINGS.maximumWorkingCount);
            DynamicPipelineWindow.reset(startupRampWorkingCount, currentOpenClLimit);
            activeTaskCoordinated = false;
            coordinatedContinuationAllowed = false;
            if (bl) {
                System.out.println("[PlainCraft Chunky AutoGen] Full-throughput Chunky active: workingCount=" + AdaptiveChunkController.SETTINGS.maximumWorkingCount + ", OpenCL=" + currentOpenClLimit + "/" + n + ", player and soft-pressure QoS bypassed.");
            } else {
                System.out.println("[PlainCraft Chunky AutoGen] Staged startup active: workingCount=" + startupRampWorkingCount + ", sequence=4->6->8->10->12->dynamic every " + AdaptiveChunkController.SETTINGS.startupRampIntervalNanos / 1000000L + "ms while pipeline pressure is stable.");
                System.out.println("[PlainCraft Chunky AutoGen] OpenCL task epoch reset: player-view tuning ignored, initial=" + currentOpenClLimit + "/" + n + ".");
            }
        }
        if (activeTasks == 1 && AdaptiveChunkController.SETTINGS.turboModeEnabled) {
            System.out.println("[PlainCraft Chunky AutoGen] Pregeneration turbo active: render cap=" + AdaptiveChunkController.SETTINGS.turboTargetFps + " FPS only while paused or unfocused, frame pressure ignored, Huge Trees living mechanics paused.");
        }
        if (taskBaselineFrameTimeNanos <= 0.0) {
            double d = idleFrameTimeEwmaNanos > 0.0 ? idleFrameTimeEwmaNanos : frameTimeEwmaNanos;
            taskBaselineFrameTimeNanos = d > 0.0 ? d : 1.0E9 / AdaptiveChunkController.SETTINGS.minimumTargetFps;
        }
    }

    public static synchronized void onTaskEnd() {
        AdaptiveChunkController.onTaskEnd(null);
    }

    public static synchronized void onTaskEnd(Object object) {
        String string2 = BenchmarkMetadata.dimensionOf(object);
        if (string2 != null) {
            ACTIVE_TASK_DIMENSIONS.computeIfPresent(string2, (string, atomicInteger) -> {
                if (atomicInteger.decrementAndGet() <= 0) {
                    return null;
                }
                return atomicInteger;
            });
            System.out.println("[PlainCraft Chunky AutoGen] Chunky task dimension released: " + string2 + ", activeDimensions=" + String.valueOf(ACTIVE_TASK_DIMENSIONS.keySet()) + ".");
        }
        if (activeTasks > 0) {
            --activeTasks;
        }
        if (activeTasks == 0) {
            if (activeTaskCoordinated && coordinatedContinuationAllowed) {
                carriedWorkingCount = AdaptiveChunkController.clamp(currentWorkingCount, AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount);
                carriedStartupRampWorkingCount = AdaptiveChunkController.clamp(Math.max(carriedWorkingCount, startupRampWorkingCount), AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount);
                int n = Math.max(1, AdaptiveChunkController.SETTINGS.openClMaximumTasks);
                int n2 = Math.max(1, Math.min(n, AdaptiveChunkController.SETTINGS.openClMinimumTasks));
                carriedOpenClLimit = AdaptiveChunkController.clamp(currentOpenClLimit, n2, n);
                carriedStateExpiresNanos = System.nanoTime() + 30000000000L;
                System.out.println("[PlainCraft Chunky AutoGen] Preserved healthy adaptive state for the next coordinated region: workingCount=" + carriedWorkingCount + ", startupLimit=" + carriedStartupRampWorkingCount + ", opencl=" + carriedOpenClLimit + "/" + n + ".");
            } else {
                AdaptiveChunkController.clearCoordinatedCarry();
            }
            ChunkyPressureGuardian.stop();
            PlayerChunkPriorityGuard.reset();
            // 0.7.19：任务结束重置逃生口计时，避免跨任务残留把下一局的首批误放行。
            MEMORY_GATE_SUSPEND_SINCE.set(0L);
            // 0.7.34：额度同理清零，否则下一局开局就带着上一局没用完的放行额度。
            MEMORY_GATE_ESCAPE_CREDITS.set(0);
            currentWorkingCount = requestedWorkingCount;
            startupRampWorkingCount = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
            lastGuaranteedFloor = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
            taskStartNanos = 0L;
            lastStartupRampNanos = 0L;
            startupRampAdvanceUntilNanos = 0L;
            lastStartupRampWaitLogNanos = 0L;
            startupRampAdvanceFloor = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
            taskBaselineFrameTimeNanos = 0.0;
            GLOBAL_IN_FLIGHT.set(0);
            activeTaskCoordinated = false;
            coordinatedContinuationAllowed = false;
            ACTIVE_TASK_DIMENSIONS.clear();
            if (AdaptiveChunkController.SETTINGS.turboModeEnabled) {
                System.out.println("[PlainCraft Chunky AutoGen] Pregeneration turbo ended; normal rendering and frame protection restored.");
            }
        }
    }

    static synchronized void allowCoordinatedContinuation(boolean bl) {
        boolean bl2 = coordinatedContinuationAllowed = activeTaskCoordinated && bl;
        if (!coordinatedContinuationAllowed) {
            AdaptiveChunkController.clearCoordinatedCarry();
        }
    }

    private static void clearCoordinatedCarry() {
        carriedStateExpiresNanos = 0L;
        carriedWorkingCount = 0;
        carriedStartupRampWorkingCount = 0;
        carriedOpenClLimit = 0;
    }

    public static void onClientFrame(Object object) {
        long l;
        long l2 = System.nanoTime();
        long l3 = lastFrameNanos;
        lastFrameNanos = l2;
        if (l3 != 0L && (l = l2 - l3) > 0L && l < 1000000000L) {
            frameTimeEwmaNanos = AdaptiveChunkController.ewma(frameTimeEwmaNanos, l, 0.12);
            if (activeTasks == 0 && l2 >= openClBusyUntilNanos) {
                idleFrameTimeEwmaNanos = AdaptiveChunkController.ewma(idleFrameTimeEwmaNanos, l, 0.025);
            }
        }
        if (l2 - lastFocusCheckNanos >= 500000000L) {
            lastFocusCheckNanos = l2;
            clientFocused = AdaptiveChunkController.readClientFocused(object);
        }
        AdaptiveChunkController.updateTurboFrameLimit(object);
    }

    public static void onServerTick(long l) {
        if (l > 0L && l < 5000000000L) {
            serverTickEwmaNanos = AdaptiveChunkController.ewma(serverTickEwmaNanos, l, 0.18);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean awaitPermit(Semaphore semaphore) throws InterruptedException {
        while (activeTasks > 0) {
            int n;
            Object object;
            VoxySaveBackpressure.refreshPressure();
            VoxyChunkyBackpressure.currentBacklog();
            // 0.7.19：Chunky 运行中的周期内存分解采样（含 direct/mapped/GC 与临界堆转储）。
            // 挂在准入路径上，天然随 Chunky 活跃度驱动，无需额外线程。
            TaskMemoryTelemetry.maybeSamplePeriodic();
            boolean bl = AdaptiveChunkController.turboModeActive();
            boolean bl2 = AdaptiveChunkController.playerProtectionApplies();
            boolean gateClosed = bl2 && PlayerChunkPriorityGuard.isInteractionActive()
                    || !bl && ChunkyPressureGuardian.shouldSuspendAdmissions()
                    || bl && AdaptiveChunkController.hardMemoryEmergency();
            if (gateClosed) {
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }
                // 0.7.19 逃生口：连续停发超过阈值就放行，避免"停发→区块完不成→
                // 堆不降→继续停发"的封闭死锁（2026-09-12 真机实测卡死 29 分钟）。
                // 0.7.34：放行量由"1 批"改为"窗口的 1/4"额度，阈值 30s -> 5s。
                long now = System.nanoTime();
                long since = MEMORY_GATE_SUSPEND_SINCE.compareAndExchange(0L, now);
                boolean escape = false;
                if (since != 0L) {
                    long held = now - since;
                    if (held >= MEMORY_GATE_ESCAPE_NANOS) {
                        // CAS 成功者负责补发额度并重置计时；其余线程共享这批额度。
                        if (MEMORY_GATE_SUSPEND_SINCE.compareAndSet(since, now)) {
                            int window = AdaptiveChunkController.SETTINGS.maximumWorkingCount;
                            int credits = Math.max(1, window / 4);
                            MEMORY_GATE_ESCAPE_CREDITS.set(credits);
                            long count = MEMORY_GATE_ESCAPES.incrementAndGet();
                            DiagnosticLog.infof(
                                    "[PlainCraft Chunky AutoGen] Admission gate escape #%d engaged after %.1fs of continuous suspension; releasing %d batches (heap=%.0f%%).%n",
                                    count, held / 1.0E9, credits, AdaptiveChunkController.heapRatio() * 100.0);
                        }
                    }
                    // 额度 > 0 则本次放行；CAS 失败但额度已被别人补上时同样受益。
                    escape = MEMORY_GATE_ESCAPE_CREDITS.getAndUpdate(v -> v > 0 ? v - 1 : 0) > 0;
                }
                if (!escape) {
                    object = Thread.currentThread();
                    COMPLETION_WAITERS.add((Thread)object);
                    try {
                        LockSupport.parkNanos(AdaptiveChunkController.SETTINGS.permitPollNanos);
                    }
                    finally {
                        COMPLETION_WAITERS.remove(object);
                    }
                    continue;
                }
                // 逃生口放行：不 continue，落到下方正常准入逻辑。
            } else {
                // 闸门已开，停发计时清零。
                MEMORY_GATE_SUSPEND_SINCE.set(0L);
            }
            object = PipelinePhaseController.currentPhase();
            VoxySaveBatchScheduler.requestEmergencyDrain();
            VoxyIngestBatchScheduler.requestEmergencyDrain();
            int n2 = bl ? AdaptiveChunkController.SETTINGS.maximumWorkingCount : (AdaptiveChunkController.SETTINGS.enabled ? AdaptiveChunkController.adjustedWorkingCount((PipelinePhaseController.Phase)((Object)object)) : AdaptiveChunkController.SETTINGS.maximumWorkingCount);
            int n3 = n = bl ? n2 : ChunkyPressureGuardian.limit(n2);
            if (bl2) {
                n = PlayerChunkPriorityGuard.limitWorkingCount(n);
            }
            int n4 = GLOBAL_IN_FLIGHT.get();
            int n5 = AdaptiveChunkController.guaranteedWorkingCount(n);
            if ((!bl2 || !PlayerChunkPriorityGuard.shouldHoldNewAdmissions(n4)) && n4 < n && ChunkyPressureTokenBucket.tryAcquire(n4, n5, n, (PipelinePhaseController.Phase)((Object)object)) && GLOBAL_IN_FLIGHT.compareAndSet(n4, n4 + 1)) {
                return true;
            }
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }
            Thread thread = Thread.currentThread();
            COMPLETION_WAITERS.add(thread);
            try {
                LockSupport.parkNanos(AdaptiveChunkController.SETTINGS.permitPollNanos);
            }
            finally {
                COMPLETION_WAITERS.remove(thread);
            }
        }
        return false;
    }

    public static void releasePermit() {
        int n;
        do {
            if ((n = GLOBAL_IN_FLIGHT.get()) > 0) continue;
            return;
        } while (!GLOBAL_IN_FLIGHT.compareAndSet(n, n - 1));
        ChunkyPressureTokenBucket.onCompletion();
        for (Thread thread : COMPLETION_WAITERS) {
            LockSupport.unpark(thread);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static int adjustedWorkingCount(PipelinePhaseController.Phase phase) {
        if (AdaptiveChunkController.turboModeActive()) {
            currentWorkingCount = AdaptiveChunkController.SETTINGS.maximumWorkingCount;
            return currentWorkingCount;
        }
        long l = System.nanoTime();
        if (l - lastAdjustmentNanos < AdaptiveChunkController.SETTINGS.adjustmentIntervalNanos) {
            return AdaptiveChunkController.applyStartupBounds(currentWorkingCount, l, phase);
        }
        Class<AdaptiveChunkController> clazz = AdaptiveChunkController.class;
        synchronized (AdaptiveChunkController.class) {
            int n;
            int n2;
            if (l - lastAdjustmentNanos < AdaptiveChunkController.SETTINGS.adjustmentIntervalNanos) {
                // ** MonitorExit[var3_2] (shouldn't be in output)
                return AdaptiveChunkController.applyStartupBounds(currentWorkingCount, l, phase);
            }
            lastAdjustmentNanos = l;
            int n3 = n2 = currentWorkingCount;
            double d = frameTimeEwmaNanos;
            double d2 = serverTickEwmaNanos / 1000000.0;
            if (AdaptiveChunkController.turboModeActive()) {
                boolean bl;
                double heapRatio = AdaptiveChunkController.heapRatio();
                n = d2 >= AdaptiveChunkController.SETTINGS.criticalTickMillis || heapRatio >= AdaptiveChunkController.SETTINGS.criticalHeapRatio ? 1 : 0;
                boolean bl2 = n != 0 || d2 >= AdaptiveChunkController.SETTINGS.targetTickMillis || heapRatio >= AdaptiveChunkController.SETTINGS.targetHeapRatio;
                boolean bl3 = bl = (d2 == 0.0 || d2 <= AdaptiveChunkController.SETTINGS.targetTickMillis - 5.0) && heapRatio <= AdaptiveChunkController.SETTINGS.healthyHeapRatio;
                if (n != 0) {
                    n3 = Math.max(AdaptiveChunkController.SETTINGS.minimumWorkingCount, Math.min(n2 - 3, n2 / 2));
                } else if (bl2) {
                    n3 = Math.max(AdaptiveChunkController.SETTINGS.minimumWorkingCount, n2 - Math.max(1, n2 / 4));
                } else if (bl && l - lastIncreaseNanos >= AdaptiveChunkController.SETTINGS.increaseIntervalNanos) {
                    lastIncreaseNanos = l;
                    n3 = Math.min(AdaptiveChunkController.SETTINGS.maximumWorkingCount, n2 + 1);
                }
            } else if (!clientFocused && AdaptiveChunkController.SETTINGS.fullSpeedWhenUnfocused) {
                n3 = AdaptiveChunkController.SETTINGS.maximumWorkingCount;
            } else {
                boolean bl;
                double targetFps = taskBaselineFrameTimeNanos > 0.0 ? 1.0E9 / taskBaselineFrameTimeNanos : AdaptiveChunkController.SETTINGS.minimumTargetFps;
                double d3 = Math.min(targetFps, Math.max(AdaptiveChunkController.SETTINGS.minimumTargetFps, targetFps * AdaptiveChunkController.SETTINGS.preserveFpsRatio));
                double d4 = 1.0E9 / Math.max(1.0, d3);
                double d5 = d > 0.0 ? d / d4 : 0.0;
                boolean bl4 = d5 >= 1.35 || d2 >= AdaptiveChunkController.SETTINGS.criticalTickMillis;
                boolean bl5 = d5 >= 1.1 || d2 >= AdaptiveChunkController.SETTINGS.targetTickMillis;
                boolean bl6 = bl = (d5 == 0.0 || d5 <= 0.94) && (d2 == 0.0 || d2 <= AdaptiveChunkController.SETTINGS.targetTickMillis - 5.0);
                if (bl4) {
                    n3 = Math.max(AdaptiveChunkController.SETTINGS.minimumWorkingCount, Math.min(n2 - 3, n2 / 2));
                } else if (bl5) {
                    n3 = Math.max(AdaptiveChunkController.SETTINGS.minimumWorkingCount, n2 - Math.max(1, n2 / 4));
                } else if (bl && l - lastIncreaseNanos >= AdaptiveChunkController.SETTINGS.increaseIntervalNanos) {
                    lastIncreaseNanos = l;
                    n3 = Math.min(AdaptiveChunkController.SETTINGS.maximumWorkingCount, n2 + 1);
                }
            }
            Pressure pressure = AdaptiveChunkController.readPressure();
            int n4 = DynamicPipelineWindow.recommendChunkWindow(n2, AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount, pressure.critical, pressure.pressured, pressure.healthy, phase);
            n3 = pressure.pressured || DynamicPipelineWindow.chunkCapActive() ? Math.min(n3, n4) : Math.max(n3, n4);
            n3 = VoxyChunkyBackpressure.limitWorkingCount(n3, AdaptiveChunkController.SETTINGS.minimumWorkingCount);
            n3 = VoxySaveBackpressure.limitWorkingCount(n3, AdaptiveChunkController.SETTINGS.minimumWorkingCount);
            n3 = PipelinePhaseController.limitWorkingCount(n3, AdaptiveChunkController.SETTINGS.minimumWorkingCount, phase);
            n3 = TreeBodyBudget.limitWorkingCount(n3, AdaptiveChunkController.SETTINGS.minimumWorkingCount);
            n3 = AdaptiveChunkController.applyStartupBounds(n3, l, phase);
            n = AdaptiveChunkController.playerProtectionApplies() ? PlayerChunkPriorityGuard.limitWorkingCount(n3) : n3;
            currentWorkingCount = AdaptiveChunkController.clamp(n, AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount);
            if (l - lastStatusLogNanos >= AdaptiveChunkController.SETTINGS.statusLogIntervalNanos) {
                lastStatusLogNanos = l;
                double d6 = frameTimeEwmaNanos > 0.0 ? 1.0E9 / frameTimeEwmaNanos : 0.0;
                PlayerChunkPriorityGuard.Snapshot snapshot = PlayerChunkPriorityGuard.snapshot();
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Adaptive QoS workingCount=%d, guardianCap=%d, playerCap=%d, playerGuard=%s, playerPriority=%s, interaction=%s, players=%d, movingPlayers=%d, inFlight=%d, fps=%.1f, tick=%.1fms, ingest=%.2f, save=%.2f, phase=%s, focused=%s.%n", new Object[]{currentWorkingCount, ChunkyPressureGuardian.cap(), snapshot.cap(), AdaptiveChunkController.playerProtectionApplies() ? "enabled" : "disabled", snapshot.active(), snapshot.interacting(), snapshot.players(), snapshot.movingPlayers(), GLOBAL_IN_FLIGHT.get(), d6, d2, VoxyChunkyBackpressure.pressureRatio(), VoxySaveBackpressure.pressureRatio(), phase, clientFocused});
            }
            // ** MonitorExit[var3_2] (shouldn't be in output)
            return currentWorkingCount;
        }
    }

    private static int applyStartupBounds(int n, long l, PipelinePhaseController.Phase phase) {
        int n2 = AdaptiveChunkController.startupRampLimit(l, phase);
        int n3 = AdaptiveChunkController.startupGuaranteedFloor(l);
        int n4 = Math.max(Math.min(n, n2), n3);
        if (l <= startupRampAdvanceUntilNanos) {
            n4 = Math.max(n4, Math.min(startupRampAdvanceFloor, n2));
        }
        return AdaptiveChunkController.clamp(n4, AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static int startupRampLimit(long l, PipelinePhaseController.Phase phase) {
        boolean bl;
        if (taskStartNanos == 0L || startupRampWorkingCount >= AdaptiveChunkController.SETTINGS.maximumWorkingCount) {
            return AdaptiveChunkController.SETTINGS.maximumWorkingCount;
        }
        double d = Math.max(VoxySaveBackpressure.pressureRatio(), VoxyChunkyBackpressure.pressureRatio());
        double d2 = serverTickEwmaNanos / 1000000.0;
        boolean bl2 = bl = d < 0.65 && phase != PipelinePhaseController.Phase.VOXY_SAVE && phase != PipelinePhaseController.Phase.VOXY_INGEST && SystemPressureMonitor.voxySaveLatencyMillis() < 25.0 && (d2 == 0.0 || d2 < AdaptiveChunkController.SETTINGS.targetTickMillis) && AdaptiveChunkController.heapRatio() < AdaptiveChunkController.SETTINGS.targetHeapRatio;
        if (bl && l - lastStartupRampNanos >= AdaptiveChunkController.SETTINGS.startupRampIntervalNanos) {
            Class<AdaptiveChunkController> clazz = AdaptiveChunkController.class;
            synchronized (AdaptiveChunkController.class) {
                if (l - lastStartupRampNanos >= AdaptiveChunkController.SETTINGS.startupRampIntervalNanos) {
                    int n;
                    int n2 = startupRampWorkingCount;
                    startupRampWorkingCount = n = AdaptiveChunkController.nextStartupRampLimitForTest(n2, AdaptiveChunkController.SETTINGS.maximumWorkingCount);
                    lastStartupRampNanos = l;
                    startupRampAdvanceUntilNanos = l + Math.max(500000000L, AdaptiveChunkController.SETTINGS.adjustmentIntervalNanos * 2L);
                    if (n >= AdaptiveChunkController.SETTINGS.maximumWorkingCount) {
                        startupRampAdvanceFloor = DynamicPipelineWindow.releaseStartupRamp(Math.min(n2, AdaptiveChunkController.SETTINGS.maximumWorkingCount), AdaptiveChunkController.SETTINGS.maximumWorkingCount);
                        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Startup ramp released to dynamic target=%d, hardMax=%d, phase=%s, ingest=%.2f, save=%.2f.%n", new Object[]{startupRampAdvanceFloor, AdaptiveChunkController.SETTINGS.maximumWorkingCount, phase, VoxyChunkyBackpressure.pressureRatio(), VoxySaveBackpressure.pressureRatio()});
                    } else {
                        startupRampAdvanceFloor = n;
                        DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Startup ramp step %d->%d, phase=%s, ingest=%.2f, save=%.2f.%n", new Object[]{n2, n, phase, VoxyChunkyBackpressure.pressureRatio(), VoxySaveBackpressure.pressureRatio()});
                    }
                }
                // ** MonitorExit[var8_5] (shouldn't be in output)
            }
        } else if (!bl && l - lastStartupRampWaitLogNanos >= AdaptiveChunkController.SETTINGS.statusLogIntervalNanos) {
            lastStartupRampWaitLogNanos = l;
            DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Startup ramp waiting: workingCount=%d, phase=%s, pipeline=%.2f, saveLatency=%.1fms, tick=%.1fms, heap=%.2f.%n", new Object[]{startupRampWorkingCount, phase, d, SystemPressureMonitor.voxySaveLatencyMillis(), d2, AdaptiveChunkController.heapRatio()});
        }
        return startupRampWorkingCount;
    }

    static int nextStartupRampLimitForTest(int n, int n2) {
        int n3 = Math.max(1, n2);
        return Math.min(n3, Math.max(1, n) + 2);
    }

    private static int startupGuaranteedFloor(long l) {
        if (taskStartNanos == 0L) {
            return AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        }
        double d = Math.max(VoxySaveBackpressure.pressureRatio(), VoxyChunkyBackpressure.pressureRatio());
        double d2 = serverTickEwmaNanos / 1000000.0;
        double d3 = AdaptiveChunkController.heapRatio();
        if (d >= 0.9 || d2 >= AdaptiveChunkController.SETTINGS.criticalTickMillis * 1.5 || d3 >= Math.min(0.96, AdaptiveChunkController.SETTINGS.criticalHeapRatio + 0.05)) {
            return AdaptiveChunkController.reportStartupGuaranteedFloor(AdaptiveChunkController.SETTINGS.minimumWorkingCount, d, d2, d3);
        }
        long l2 = l - taskStartNanos;
        if (l2 >= 10000000000L && d < 0.75) {
            return AdaptiveChunkController.reportStartupGuaranteedFloor(Math.min(AdaptiveChunkController.SETTINGS.maximumWorkingCount, Math.max(AdaptiveChunkController.SETTINGS.minimumWorkingCount, 12)), d, d2, d3);
        }
        if (l2 >= 3000000000L) {
            return AdaptiveChunkController.reportStartupGuaranteedFloor(Math.min(AdaptiveChunkController.SETTINGS.maximumWorkingCount, Math.max(AdaptiveChunkController.SETTINGS.minimumWorkingCount, 8)), d, d2, d3);
        }
        return AdaptiveChunkController.reportStartupGuaranteedFloor(AdaptiveChunkController.SETTINGS.minimumWorkingCount, d, d2, d3);
    }

    private static int reportStartupGuaranteedFloor(int n, double d, double d2, double d3) {
        int n2 = lastGuaranteedFloor;
        if (n != n2) {
            lastGuaranteedFloor = n;
            long l = System.nanoTime();
            if (l - lastGuaranteedFloorLogNanos >= 1000000000L) {
                lastGuaranteedFloorLogNanos = l;
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Startup guaranteed floor=%d, pipeline=%.2f, tick=%.1fms, heap=%.2f.%n", n, d, d2, d3);
            }
        }
        return n;
    }

    private static int guaranteedWorkingCount(int n) {
        double d = Math.max(VoxySaveBackpressure.pressureRatio(), VoxyChunkyBackpressure.pressureRatio());
        int n2 = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        if (d >= 1.0) {
            n2 = Math.max(n2, 4);
        } else if (d >= 0.75) {
            n2 = Math.max(n2, 5);
        } else if (d >= 0.5) {
            n2 = Math.max(n2, 6);
        }
        return Math.min(n, Math.min(8, n2));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static int adjustedOpenClLimit(long l, int n, int n2) {
        if (AdaptiveChunkController.turboModeActive()) {
            currentOpenClLimit = n2;
            return n2;
        }
        int n3 = currentOpenClLimit;
        if (n3 < n || n3 > n2) {
            Class<AdaptiveChunkController> clazz = AdaptiveChunkController.class;
            synchronized (AdaptiveChunkController.class) {
                n3 = currentOpenClLimit;
                if (n3 < n || n3 > n2) {
                    currentOpenClLimit = AdaptiveChunkController.clamp(AdaptiveChunkController.SETTINGS.openClInitialTasks, n, n2);
                    lastOpenClAdjustmentNanos = l;
                    lastOpenClIncreaseNanos = l;
                }
                // ** MonitorExit[var5_4] (shouldn't be in output)
                return currentOpenClLimit;
            }
        }
        if (l - lastOpenClAdjustmentNanos < AdaptiveChunkController.SETTINGS.openClAdjustmentIntervalNanos) {
            return n3;
        }
        Class<AdaptiveChunkController> clazz = AdaptiveChunkController.class;
        synchronized (AdaptiveChunkController.class) {
            int n4;
            if (l - lastOpenClAdjustmentNanos < AdaptiveChunkController.SETTINGS.openClAdjustmentIntervalNanos) {
                // ** MonitorExit[var5_5] (shouldn't be in output)
                return currentOpenClLimit;
            }
            lastOpenClAdjustmentNanos = l;
            int n5 = n4 = AdaptiveChunkController.clamp(currentOpenClLimit, n, n2);
            Pressure pressure = AdaptiveChunkController.readPressure();
            if (AdaptiveChunkController.turboModeActive()) {
                if (pressure.critical) {
                    n5 = Math.max(n, Math.min(n4 - 2, Math.max(1, n4 / 2)));
                } else if (pressure.pressured) {
                    n5 = Math.max(n, n4 - Math.max(1, n4 / 4));
                } else if (pressure.healthy && l - lastOpenClIncreaseNanos >= AdaptiveChunkController.SETTINGS.openClIncreaseIntervalNanos) {
                    lastOpenClIncreaseNanos = l;
                    n5 = Math.min(n2, n4 + 1);
                }
            } else if (!clientFocused && AdaptiveChunkController.SETTINGS.fullSpeedWhenUnfocused) {
                n5 = n2;
            } else if (pressure.critical) {
                n5 = Math.max(n, Math.min(n4 - 2, Math.max(1, n4 / 2)));
            } else if (pressure.pressured) {
                n5 = Math.max(n, n4 - Math.max(1, n4 / 4));
            } else if (pressure.healthy && l - lastOpenClIncreaseNanos >= AdaptiveChunkController.SETTINGS.openClIncreaseIntervalNanos) {
                lastOpenClIncreaseNanos = l;
                n5 = Math.min(n2, n4 + 1);
            }
            int n6 = DynamicPipelineWindow.recommendOpenClWindow(n4, n, n2, pressure.critical, pressure.pressured, pressure.healthy);
            n5 = pressure.pressured ? Math.min(n5, n6) : Math.max(n5, n6);
            n5 = VoxyChunkyBackpressure.limitOpenClTasks(n5, n);
            n5 = VoxySaveBackpressure.limitOpenClTasks(n5, n);
            n5 = PipelinePhaseController.limitOpenClTasks(n5, n);
            n5 = TreeBodyBudget.limitOpenClTasks(n5, n);
            currentOpenClLimit = AdaptiveChunkController.clamp(n5, n, n2);
            if (currentOpenClLimit != n4 && l - lastOpenClStatusLogNanos >= AdaptiveChunkController.SETTINGS.statusLogIntervalNanos) {
                lastOpenClStatusLogNanos = l;
                DiagnosticLog.infof("[PlainCraft Chunky AutoGen] Adaptive OpenCL limit=%d/%d, fps=%.1f, tick=%.1fms, heap=%.0f%%, focused=%s.%n", currentOpenClLimit, n2, pressure.fps, pressure.tickMillis, pressure.heapRatio * 100.0, clientFocused);
            }
            // ** MonitorExit[var5_5] (shouldn't be in output)
            return currentOpenClLimit;
        }
    }

    private static Pressure readPressure() {
        double d = taskBaselineFrameTimeNanos > 0.0 ? taskBaselineFrameTimeNanos : (idleFrameTimeEwmaNanos > 0.0 ? idleFrameTimeEwmaNanos : frameTimeEwmaNanos);
        double d2 = d > 0.0 ? 1.0E9 / d : AdaptiveChunkController.SETTINGS.minimumTargetFps;
        double d3 = Math.min(d2, Math.max(AdaptiveChunkController.SETTINGS.minimumTargetFps, d2 * AdaptiveChunkController.SETTINGS.preserveFpsRatio));
        double d4 = 1.0E9 / Math.max(1.0, d3);
        double d5 = frameTimeEwmaNanos;
        double d6 = d5 > 0.0 ? d5 / d4 : 0.0;
        double d7 = serverTickEwmaNanos / 1000000.0;
        Runtime runtime = Runtime.getRuntime();
        long l = runtime.maxMemory();
        long l2 = runtime.totalMemory() - runtime.freeMemory();
        double d8 = l > 0L ? (double)l2 / (double)l : 0.0;
        boolean bl = AdaptiveChunkController.turboModeActive();
        boolean bl2 = !bl && d6 >= 1.3 || d7 >= AdaptiveChunkController.SETTINGS.criticalTickMillis || d8 >= AdaptiveChunkController.SETTINGS.criticalHeapRatio;
        boolean bl3 = bl2 || !bl && d6 >= 1.08 || d7 >= AdaptiveChunkController.SETTINGS.targetTickMillis || d8 >= AdaptiveChunkController.SETTINGS.targetHeapRatio;
        boolean bl4 = (bl || d6 == 0.0 || d6 <= 0.94) && (d7 == 0.0 || d7 <= AdaptiveChunkController.SETTINGS.targetTickMillis - 5.0) && d8 <= AdaptiveChunkController.SETTINGS.healthyHeapRatio;
        double d9 = d5 > 0.0 ? 1.0E9 / d5 : 0.0;
        return new Pressure(bl2, bl3, bl4, d9, d7, d8);
    }

    private static double heapRatio() {
        Runtime runtime = Runtime.getRuntime();
        long l = runtime.maxMemory();
        long l2 = runtime.totalMemory() - runtime.freeMemory();
        return l > 0L ? (double)l2 / (double)l : 0.0;
    }

    static double serverTickMillisForGuardian() {
        return serverTickEwmaNanos / 1000000.0;
    }

    public static double startupTickMillis() {
        return serverTickEwmaNanos / 1000000.0;
    }

    public static double startupHeapRatio() {
        return AdaptiveChunkController.heapRatio();
    }

    public static boolean postTaskStabilizationActive() {
        return false;
    }

    public static void reloadEscPausedFpsLimit() {
    }

    static int liveWorkingCountForGuardian() {
        return Math.max(currentWorkingCount, GLOBAL_IN_FLIGHT.get());
    }

    private static void configurePressureGuardian() {
        ChunkyPressureGuardian.configure(AdaptiveChunkController.SETTINGS.enabled, AdaptiveChunkController.SETTINGS.minimumWorkingCount, AdaptiveChunkController.SETTINGS.maximumWorkingCount, AdaptiveChunkController.SETTINGS.targetTickMillis, AdaptiveChunkController.SETTINGS.criticalTickMillis, AdaptiveChunkController.SETTINGS.targetHeapRatio, AdaptiveChunkController.SETTINGS.criticalHeapRatio);
    }

    private static void configurePlayerChunkPriority() {
        PlayerChunkPriorityGuard.configure(AdaptiveChunkController.SETTINGS.playerChunkPriorityEnabled, AdaptiveChunkController.SETTINGS.maximumWorkingCount, AdaptiveChunkController.SETTINGS.playerChunkPriorityMovingCap, AdaptiveChunkController.SETTINGS.playerChunkPrioritySampleMillis, AdaptiveChunkController.SETTINGS.playerChunkPrioritySettleMillis, AdaptiveChunkController.SETTINGS.playerInteractionGraceMillis);
    }

    private static boolean hardMemoryEmergency() {
        return AdaptiveChunkController.heapRatio() >= 0.96;
    }

    private static void updateTurboFrameLimit(Object object) {
        try {
            Object object2;
            Object object3;
            Object object4 = maxFpsOption;
            if (object4 == null) {
                object3 = optionsField;
                if (object3 == null) {
                    Field optionsF = object.getClass().getDeclaredField("field_1690");
                    optionsF.setAccessible(true);
                    optionsField = optionsF;
                    object3 = optionsF;
                }
                object2 = ((Field)object3).get(object);
                Field field = maxFpsField;
                if (field == null) {
                    field = object2.getClass().getDeclaredField("field_1909");
                    field.setAccessible(true);
                    maxFpsField = field;
                }
                maxFpsOption = object4 = field.get(object2);
                Method method = object4.getClass().getDeclaredMethod("method_41753", new Class[0]);
                method.setAccessible(true);
                optionGetMethod = method;
                Method method2 = object4.getClass().getDeclaredMethod("method_41748", Object.class);
                method2.setAccessible(true);
                optionSetMethod = method2;
            }
            if (AdaptiveChunkController.shouldApplyTurboFrameLimit(object)) {
                if (!turboFpsApplied) {
                    int n;
                    object3 = optionGetMethod.invoke(object4, new Object[0]);
                    if (object3 instanceof Number) {
                        object2 = (Number)object3;
                        n = ((Number)object2).intValue();
                    } else {
                        n = 260;
                    }
                    savedMaxFps = n;
                    int n2 = savedMaxFps > 0 ? Math.min(savedMaxFps, AdaptiveChunkController.SETTINGS.turboTargetFps) : AdaptiveChunkController.SETTINGS.turboTargetFps;
                    optionSetMethod.invoke(object4, n2);
                    turboFpsApplied = true;
                }
            } else if (turboFpsApplied) {
                optionSetMethod.invoke(object4, savedMaxFps > 0 ? savedMaxFps : 260);
                turboFpsApplied = false;
                savedMaxFps = -1;
            }
        }
        catch (ReflectiveOperationException | RuntimeException exception) {
            // empty catch block
        }
    }

    private static boolean shouldApplyTurboFrameLimit(Object object) throws ReflectiveOperationException {
        Object object2;
        if (!AdaptiveChunkController.turboModeActive()) {
            return false;
        }
        if (!clientFocused) {
            return true;
        }
        Field field = currentScreenField;
        if (field == null) {
            field = object.getClass().getDeclaredField("field_1755");
            field.setAccessible(true);
            currentScreenField = field;
        }
        return (object2 = field.get(object)) != null && "net.minecraft.class_442".equals(object2.getClass().getName());
    }

    private static boolean readClientFocused(Object object) {
        if (object == null) {
            return true;
        }
        try {
            Boolean bl;
            Method method = focusMethod;
            if (method == null || !method.getDeclaringClass().isAssignableFrom(object.getClass())) {
                focusMethod = method = AdaptiveChunkController.findNoArgMethod(object.getClass(), "method_1569", "isWindowFocused");
            }
            if (method == null) {
                return true;
            }
            Object object2 = method.invoke(object, new Object[0]);
            return !(object2 instanceof Boolean) || (bl = (Boolean)object2) != false;
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            return true;
        }
    }

    private static Method findNoArgMethod(Class<?> clazz, String ... stringArray) {
        for (String string : stringArray) {
            for (Class<?> clazz2 = clazz; clazz2 != null; clazz2 = clazz2.getSuperclass()) {
                try {
                    Method method = clazz2.getDeclaredMethod(string, new Class[0]);
                    method.setAccessible(true);
                    return method;
                }
                catch (NoSuchMethodException noSuchMethodException) {
                    continue;
                }
            }
        }
        return null;
    }

    private static double ewma(double d, double d2, double d3) {
        return d <= 0.0 ? d2 : d + d3 * (d2 - d);
    }

    private static int clamp(int n, int n2, int n3) {
        return Math.max(n2, Math.min(n3, n));
    }

    static {
        ACTIVE_TASK_DIMENSIONS = new ConcurrentHashMap();
        requestedWorkingCount = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        currentWorkingCount = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        startupRampWorkingCount = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        startupRampAdvanceFloor = AdaptiveChunkController.SETTINGS.minimumWorkingCount;
        clientFocused = true;
        savedMaxFps = -1;
        roadBackgroundBudget = 1;
        streamsBackgroundBudget = 1;
        pendingRoadBackgroundDecrease = Integer.MAX_VALUE;
        pendingStreamsBackgroundDecrease = Integer.MAX_VALUE;
    }

    private record Settings(boolean enabled, int minimumWorkingCount, int maximumWorkingCount, double minimumTargetFps, double preserveFpsRatio, double targetTickMillis, double criticalTickMillis, boolean fullSpeedWhenUnfocused, boolean turboModeEnabled, int turboTargetFps, boolean pauseHugeTreeLivingMechanics, long adjustmentIntervalNanos, long increaseIntervalNanos, int startupInitialWorkingCount, long startupRampIntervalNanos, long permitPollNanos, long statusLogIntervalNanos, boolean openClAdaptiveEnabled, int openClMinimumTasks, int openClMaximumTasks, int openClInitialTasks, long openClAdjustmentIntervalNanos, long openClIncreaseIntervalNanos, long openClBusyGraceNanos, double targetHeapRatio, double criticalHeapRatio, double healthyHeapRatio, boolean playerChunkPriorityEnabled, int playerChunkPriorityMovingCap, int playerChunkPrioritySampleMillis, int playerChunkPrioritySettleMillis, int playerInteractionGraceMillis) {
        private static Settings load() {
            Properties properties = Settings.loadProperties();
            int n = Settings.readInt(properties, "adaptiveChunkyMinWorkingCount", 4, 1, 64);
            boolean bl = Settings.readBoolean(properties, "performanceManualOverridesEnabled", false) && "manual".equalsIgnoreCase(properties.getProperty("performanceC2meParallelismMode", "auto").trim());
            int n2 = Settings.hardwareWorkingCeiling();
            int n3 = bl ? Settings.readInt(properties, "chunkyHardMaxWorkingCount", n2, n, 512) : n2;
            n3 = Math.max(n, n3);
            return new Settings(Settings.readBoolean(properties, "adaptiveChunkyEnabled", true), n, n3, Settings.readDouble(properties, "adaptiveChunkyMinimumTargetFps", 60.0, 20.0, 240.0), Settings.readDouble(properties, "adaptiveChunkyPreserveFpsPercent", 80.0, 50.0, 100.0) / 100.0, Settings.readDouble(properties, "adaptiveChunkyTargetTickMillis", 40.0, 20.0, 50.0), Settings.readDouble(properties, "adaptiveChunkyCriticalTickMillis", 50.0, 30.0, 100.0), Settings.readBoolean(properties, "adaptiveChunkyFullSpeedWhenUnfocused", true), Settings.readBoolean(properties, "chunkyTurboModeEnabled", true), Settings.readInt(properties, "chunkyTurboTargetFps", 15, 5, 60), Settings.readBoolean(properties, "chunkyTurboPauseHugeTreeLiving", true), (long)Settings.readInt(properties, "adaptiveChunkyAdjustmentMillis", 250, 50, 2000) * 1000000L, (long)Math.max(5000, Settings.readInt(properties, "adaptiveChunkyIncreaseMillis", 5000, 100, 10000)) * 1000000L, Settings.readInt(properties, "adaptiveChunkyStartupInitialWorkingCount", 4, n, n3), (long)Settings.readInt(properties, "adaptiveChunkyStartupRampMillis", 5000, 250, 10000) * 1000000L, (long)Settings.readInt(properties, "adaptiveChunkyPermitPollMicros", 250, 50, 10000) * 1000L, (long)Settings.readInt(properties, "adaptiveChunkyStatusLogSeconds", 5, 1, 60) * 1000000000L, Settings.readBoolean(properties, "adaptiveOpenclEnabled", true), Settings.readInt(properties, "adaptiveOpenclMinTasks", 1, 1, 16), Settings.readInt(properties, "adaptiveOpenclMaxTasks", 8, 1, 128), Settings.readInt(properties, "adaptiveOpenclInitialTasks", 4, 1, 128), (long)Settings.readInt(properties, "adaptiveOpenclAdjustmentMillis", 200, 50, 2000) * 1000000L, (long)Settings.readInt(properties, "adaptiveOpenclIncreaseMillis", 1000, 100, 10000) * 1000000L, (long)Settings.readInt(properties, "adaptiveOpenclBusyGraceMillis", 1000, 100, 10000) * 1000000L, Settings.readDouble(properties, "adaptiveTargetHeapPercent", 80.0, 50.0, 95.0) / 100.0, Settings.readDouble(properties, "adaptiveCriticalHeapPercent", 90.0, 60.0, 99.0) / 100.0, Settings.readDouble(properties, "adaptiveHealthyHeapPercent", 72.0, 30.0, 90.0) / 100.0, Settings.readBoolean(properties, "playerChunkPriorityEnabled", true), Settings.readInt(properties, "playerChunkPriorityMovingCap", 4, 1, n3), Settings.readInt(properties, "playerChunkPrioritySampleMillis", 250, 100, 2000), Settings.readInt(properties, "playerChunkPrioritySettleMillis", 4000, 250, 30000), Settings.readInt(properties, "playerInteractionGraceMillis", 5000, 500, 30000));
        }

        private static int hardwareWorkingCeiling() {
            int n = Math.max(1, Runtime.getRuntime().availableProcessors());
            int n2 = n <= 4 ? 1 : Math.max(2, n / 6);
            int n3 = Math.max(1, n - n2);
            int n4 = (int)Math.min(Integer.MAX_VALUE, Runtime.getRuntime().maxMemory() / 1024L / 1024L);
            int n5 = Math.max(8, n4 / 256);
            int n6 = Settings.readPhysicalMemoryMb();
            int n7 = n6 > 0 ? Math.max(8, n6 / 512) : n5;
            int n8 = Math.max(n3 * 2, n3 + 8);
            return Math.max(4, Math.min(n8, Math.min(n5, n7)));
        }

        private static int readPhysicalMemoryMb() {
            try {
                OperatingSystemMXBean operatingSystemMXBean = ManagementFactory.getOperatingSystemMXBean();
                if (operatingSystemMXBean instanceof com.sun.management.OperatingSystemMXBean) {
                    com.sun.management.OperatingSystemMXBean operatingSystemMXBean2 = (com.sun.management.OperatingSystemMXBean)operatingSystemMXBean;
                    long l = operatingSystemMXBean2.getTotalMemorySize();
                    return (int)Math.min(Integer.MAX_VALUE, l / 1024L / 1024L);
                }
            }
            catch (LinkageError | RuntimeException throwable) {
                // empty catch block
            }
            return 0;
        }

        private static Properties loadProperties() {
            Properties properties = new Properties();
            Path path = Path.of("config", "plaincraft-chunky-autogen.properties");
            if (!Files.isRegularFile(path, new LinkOption[0])) {
                return properties;
            }
            try (BufferedReader bufferedReader = Files.newBufferedReader(path, StandardCharsets.UTF_8);){
                properties.load(bufferedReader);
            }
            catch (IOException iOException) {
                System.err.println("[PlainCraft Chunky AutoGen] Failed to read adaptive settings: " + iOException.getMessage());
            }
            return properties;
        }

        private static boolean readBoolean(Properties properties, String string, boolean bl) {
            String string2 = properties.getProperty(string);
            return string2 == null ? bl : Boolean.parseBoolean(string2.trim());
        }

        private static int readInt(Properties properties, String string, int n, int n2, int n3) {
            String string2 = properties.getProperty(string);
            if (string2 == null) {
                return n;
            }
            try {
                return AdaptiveChunkController.clamp(Integer.parseInt(string2.trim()), n2, n3);
            }
            catch (NumberFormatException numberFormatException) {
                return n;
            }
        }

        private static double readDouble(Properties properties, String string, double d, double d2, double d3) {
            String string2 = properties.getProperty(string);
            if (string2 == null) {
                return d;
            }
            try {
                return Math.max(d2, Math.min(d3, Double.parseDouble(string2.trim())));
            }
            catch (NumberFormatException numberFormatException) {
                return d;
            }
        }
    }

    private record Pressure(boolean critical, boolean pressured, boolean healthy, double fps, double tickMillis, double heapRatio) {
    }

    static enum BackgroundWork {
        ROAD,
        STREAMS;

    }
}

