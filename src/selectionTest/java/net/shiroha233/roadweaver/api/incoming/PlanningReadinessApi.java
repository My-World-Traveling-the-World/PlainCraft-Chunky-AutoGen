package net.shiroha233.roadweaver.api.incoming;

import net.minecraft.server.level.ServerLevel;

/** 区域状态使用正式契约的枚举，按世界实例统计请求与派发。 */
public final class PlanningReadinessApi {
    public static boolean preflight;
    public static boolean exclusive;
    public static ReadinessState state = ReadinessState.IN_PROGRESS;
    public static boolean readyOutsideOrigin;
    public static ReadinessState retryResult;
    public static int polls;

    public static ReadinessState regionState(ServerLevel level, int x, int z) {
        polls++;
        return readyOutsideOrigin && (x != 0 || z != 0) ? ReadinessState.READY : state;
    }

    public static ReadinessState requestRegion(ServerLevel level, int x, int z) {
        level.requests++;
        if (readyOutsideOrigin && (x != 0 || z != 0)) return ReadinessState.READY;
        return retryResult == null ? state : retryResult;
    }
    public static void markRegionDispatched(ServerLevel level, int x, int z) { level.dispatched++; }
    public static void setChunkyExclusiveActive(boolean value) { exclusive = value; }
    public static void setChunkyPreflightActive(boolean value) { preflight = value; }
    public static String progressSummary(ServerLevel level) { return state.name(); }
}
