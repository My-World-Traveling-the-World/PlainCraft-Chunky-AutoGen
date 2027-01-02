package local.plaincraftchunkyautogen;

import net.shiroha233.roadweaver.api.outgoing.LoadKind;
import net.shiroha233.roadweaver.api.outgoing.RoadLoadSignals;
import net.shiroha233.roadweaver.api.outgoing.RoadLoadSignalsRegistry;

/**
 * 把 chunky-autogen 的负载状态以 <b>RoadWeaver 标准 API</b> 暴露出去。
 *
 * <h2>替代了什么</h2>
 * <p>改造前有<b>两个</b> mod 用硬编码反射探测本 mod，共 7 个方法：</p>
 * <pre>
 * RoadWeaver RuntimeLoadPolicy:
 *   AdaptiveChunkController.hasActiveTasks
 *   AdaptiveChunkController.shouldPauseAuxiliaryWorldgen
 *   AdaptiveChunkController.shouldPauseRoadCoordinator
 *   AdaptiveChunkController.recommendedRoadPlanningLanes(int,int,int)
 *   AdaptiveChunkController.recommendedRoadWorkerThreads(int)
 *   PlayerChunkPriorityGuard.isInteractionActive
 * c2me QoS RuntimeLimiter:
 *   AdaptiveChunkController.hasActiveTasks
 *   ChunkyRuntimeSafety.teleportAdmissionPauseActive
 *   PlayerChunkPriorityGuard.isForegroundActivityActive
 * </pre>
 * <p>本 mod 对此毫不知情 —— 改个方法名，两边都只会安静地退回默认线程数。</p>
 *
 * <h2>★ 两个前台判定的区别（不要合并）</h2>
 * <p>{@link #foregroundInteraction()} 用 {@code isInteractionActive()}（只看交互），
 * {@link #foregroundActivity()} 用 {@code isForegroundActivityActive()}
 * （{@code movingPlayers > 0 || 交互}）。改造前 RoadWeaver 读前者、c2meQoS 读后者 ——
 * 这是两套不同口径，合并会同时改变两个消费方的行为。</p>
 *
 * <h2>推荐值为什么带参数</h2>
 * <p>{@code recommendedRoadWorkerThreads(int)} / {@code recommendedRoadPlanningLanes(int,int,int)}
 * 本来就是自适应计算（参考当前线程数 / 排队区域数）。接口透传这些上下文，
 * 语义与改造前的反射调用逐位一致；若接口做成无参，本实现只能瞎猜参数，推荐反而失真。</p>
 */
public final class RoadWeaverLoadSignals implements RoadLoadSignals {

    /** RoadWeaver 侧约定的注册 id，不要改。 */
    public static final String OWNER_ID = "chunky-autogen";

    private RoadWeaverLoadSignals() {
    }

    /** 在 mod 初始化时调用一次。 */
    public static void register() {
        RoadLoadSignalsRegistry.register(new RoadWeaverLoadSignals());
    }

    @Override
    public String ownerId() {
        return OWNER_ID;
    }

    @Override
    public LoadKind kind() {
        return LoadKind.PREGENERATION;
    }

    @Override
    public boolean busy() {
        return AdaptiveChunkController.hasActiveTasks();
    }

    @Override
    public boolean shouldPauseRoadCoordinator() {
        return AdaptiveChunkController.shouldPauseRoadCoordinator();
    }

    @Override
    public int recommendedRoadWorkerThreads(int currentThreads) {
        return AdaptiveChunkController.recommendedRoadWorkerThreads(currentThreads);
    }

    @Override
    public int recommendedRoadPlanningLanes(int pendingRegions, int readyAheadRegions, int currentLanes) {
        return AdaptiveChunkController.recommendedRoadPlanningLanes(
                pendingRegions, readyAheadRegions, currentLanes);
    }

    /**
     * 按消费者分派推荐线程数。
     *
     * <p>本 mod 有<b>两个独立的自适应算法</b>：{@code recommendedRoadWorkerThreads(int)}
     * 给道路，{@code recommendedStreamsWorkerThreads(int)} 给河流采样。
     * 改造前它们分别被 RoadWeaver 与 Streams 用硬编码反射探测，
     * 现在统一从这里按 {@code consumerId} 分派。</p>
     */
    @Override
    public int recommendedThreadsFor(String consumerId, int currentThreads) {
        if ("streams-preflight".equals(consumerId)) {
            return AdaptiveChunkController.preflightSamplerThreads(currentThreads);
        }
        if ("streams-generation".equals(consumerId)) {
            return AdaptiveChunkController.generationSamplerThreads(currentThreads);
        }
        if (CONSUMER_STREAMS.equals(consumerId)) {
            return AdaptiveChunkController.recommendedStreamsWorkerThreads(currentThreads);
        }
        if (CONSUMER_ROAD.equals(consumerId)) {
            return AdaptiveChunkController.recommendedRoadWorkerThreads(currentThreads);
        }
        return -1;
    }

    @Override
    public boolean shouldPauseAuxiliaryWorldgen() {
        return AdaptiveChunkController.shouldPauseAuxiliaryWorldgen();
    }

    @Override
    public boolean foregroundInteraction() {
        return PlayerChunkPriorityGuard.isInteractionActive();
    }

    @Override
    public boolean foregroundActivity() {
        return PlayerChunkPriorityGuard.isForegroundActivityActive();
    }
}
