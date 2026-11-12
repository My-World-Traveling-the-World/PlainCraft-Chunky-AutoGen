package local.plaincraftchunkyautogen;

import net.shiroha233.roadweaver.api.incoming.CruiseSignalsApi;

/**
 * 读取超速巡航的资源档位，用来决定区块预生成该退让多少。
 *
 * <h2>改造前</h2>
 * <p>纯反射：{@code Class.forName("local.plaincraft.hyperspeed.CruiseState")}，再按方法名
 * 逐个试（{@code isCpuProtectionActive} 试不到就试 {@code isActive}），取到
 * {@code Method} 之后每 25 ms 反射调用一次，三个值全挂在自己的缓存里。</p>
 *
 * <p>问题不是性能，是<b>静默失效</b>：超速飞行一改名，这里就退回默认值
 * （protection=false / limit=16 / stage=NORMAL），不报错、不崩溃，只是降载不再生效 ——
 * 和当年 {@code api.interop} 是同一类故障。</p>
 *
 * <h2>现在</h2>
 * <p>走 {@link CruiseSignalsApi}（契约由道路 Jar-in-Jar 提供，超速飞行实现并注册）。
 * 方法改名变成<b>编译期</b>错误。本类只保留两件消费方该负责的事：</p>
 * <ul>
 *   <li><b>夹取值域</b>：契约说「建议值」，把 Sodium 线程数夹到 {@code [1, 16]} 是本侧策略，
 *       不放给提供方猜；</li>
 *   <li><b>25 ms 缓存</b>：这三个值在渲染热路径上被频繁读取，而巡航档位的变化频率远低于
 *       每帧，缓存是纯本地优化，与契约无关。</li>
 * </ul>
 *
 * <p>{@link CruiseSignalsApi#NO_OPINION}（{@code -1}）表示提供方没意见，<b>不是零线程</b>，
 * 这里必须退回默认上限 16。</p>
 */
final class HyperSpeedCruiseBridge {

    /** 这三个值的刷新间隔；巡航档位变化远慢于每帧，缓存是纯本地优化。 */
    private static final long REFRESH_NANOS = 25_000_000L;

    /** Sodium 地形构建线程的默认上限（超速飞行不在、或它对这条没意见时使用）。 */
    private static final int DEFAULT_SODIUM_LIMIT = 16;

    private static volatile long refreshAfterNanos;
    private static volatile boolean cachedProtectionActive;
    private static volatile int cachedSodiumLimit = DEFAULT_SODIUM_LIMIT;
    private static volatile String cachedResourceStage = "NORMAL";

    private HyperSpeedCruiseBridge() {
    }

    static boolean isProtectionActive() {
        refresh();
        return cachedProtectionActive;
    }

    static int sodiumBuilderThreadLimit() {
        refresh();
        return cachedSodiumLimit;
    }

    static String resourceStageName() {
        refresh();
        return cachedResourceStage;
    }

    private static void refresh() {
        if (!CruiseSignalsApi.isLinked()) {
            // 超速飞行不在：保持默认，不做任何缓存节流（省掉一次 nanoTime）。
            return;
        }
        long now = System.nanoTime();
        if (now - refreshAfterNanos < 0L) {
            return;
        }
        synchronized (HyperSpeedCruiseBridge.class) {
            now = System.nanoTime();
            if (now - refreshAfterNanos < 0L) {
                return;
            }
            try {
                boolean active = CruiseSignalsApi.cpuProtectionActive();
                int limit = CruiseSignalsApi.sodiumBuilderThreadLimit();
                String stage = CruiseSignalsApi.resourceStageName();
                cachedProtectionActive = active;
                cachedSodiumLimit = limit == CruiseSignalsApi.NO_OPINION
                        ? DEFAULT_SODIUM_LIMIT
                        : Math.max(1, Math.min(DEFAULT_SODIUM_LIMIT, limit));
                cachedResourceStage = stage == null
                        ? (active ? "PROTECTED_COMPAT" : "NORMAL")
                        : stage;
                refreshAfterNanos = now + REFRESH_NANOS;
            } catch (RuntimeException | LinkageError failure) {
                cachedProtectionActive = false;
                cachedSodiumLimit = DEFAULT_SODIUM_LIMIT;
                cachedResourceStage = "UNAVAILABLE";
                // 契约已保证不抛异常；这里兜的是消费方自己的意外，退避 1 秒别把日志刷爆。
                refreshAfterNanos = now + 1_000_000_000L;
            }
        }
    }
}
