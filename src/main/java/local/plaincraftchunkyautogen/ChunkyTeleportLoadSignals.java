package local.plaincraftchunkyautogen;

import net.shiroha233.roadweaver.api.outgoing.LoadKind;
import net.shiroha233.roadweaver.api.outgoing.RoadLoadSignals;
import net.shiroha233.roadweaver.api.outgoing.RoadLoadSignalsRegistry;

/**
 * 本 mod 的<b>传送</b>类负载信号（第二个 provider）。
 *
 * <h2>为什么本 mod 要注册两个 provider</h2>
 * <p>{@link RoadLoadSignals} 每个 {@code ownerId()} 只有一个 {@code kind()}，
 * 而本 mod 同时拥有两种<b>语义完全不同</b>的信号：</p>
 * <ul>
 *   <li>预生成（{@link LoadKind#PREGENERATION}）—— 见 {@link RoadWeaverLoadSignals}；</li>
 *   <li>传送准入暂停（{@link LoadKind#TELEPORT}）—— 本类。</li>
 * </ul>
 * <p>消费方对这两种要用<b>不同档位</b>处理（c2me QoS 里 TELEPORT 优先级高于 CHUNKY），
 * 合并进一个 provider 会把档位判定搞坏。所以按语义拆成两个，用不同 ownerId 注册。</p>
 *
 * <h2>替代了什么</h2>
 * <p>改造前 c2me QoS 反射探测
 * {@code local.plaincraftchunkyautogen.ChunkyRuntimeSafety.teleportAdmissionPauseActive}。</p>
 */
public final class ChunkyTeleportLoadSignals implements RoadLoadSignals {

    /** 独立于 {@link RoadWeaverLoadSignals#OWNER_ID} 的注册 id。 */
    public static final String OWNER_ID = "chunky-teleport";

    private ChunkyTeleportLoadSignals() {
    }

    /** 在 mod 初始化时调用一次。 */
    public static void register() {
        RoadLoadSignalsRegistry.register(new ChunkyTeleportLoadSignals());
    }

    @Override
    public String ownerId() {
        return OWNER_ID;
    }

    @Override
    public LoadKind kind() {
        return LoadKind.TELEPORT;
    }

    @Override
    public boolean busy() {
        return ChunkyRuntimeSafety.teleportAdmissionPauseActive();
    }
}
