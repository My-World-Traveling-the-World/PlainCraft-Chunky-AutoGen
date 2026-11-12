package local.plaincraftchunkyautogen;

import net.shiroha233.roadweaver.api.outgoing.ChunkyRuntime;
import net.shiroha233.roadweaver.api.outgoing.ChunkyRuntimeRegistry;

/**
 * 把 chunky 的运行期状态通过<b>标准契约</b>公布出去。
 *
 * <p>原先有两个 mod 各自 {@code Class.forName} 反射进来：</p>
 * <ul>
 *   <li>{@code plaincraft-autotune} 调 {@code StreamingSettings.reload()}；</li>
 *   <li>{@code plaincraft-chunky-time-freeze} 调 {@code AdaptiveChunkController.hasActiveTasks()}。</li>
 * </ul>
 *
 * <p>本类只做转发，不加任何策略 —— 什么时候重载、要不要冻结时间，都由消费方决定。</p>
 *
 * <p>目标方法本来就是 {@code public static}，不需要 {@code setAccessible}。</p>
 */
public final class ChunkyRuntimeProvider implements ChunkyRuntime {

    /** 注册表里的 id，不要去改。 */
    public static final String OWNER_ID = "chunky-autogen";

    private ChunkyRuntimeProvider() {
    }

    /** 在本 mod 的 {@code onInitialize} 里调用一次。 */
    public static void register() {
        ChunkyRuntimeRegistry.register(new ChunkyRuntimeProvider());
    }

    @Override
    public String ownerId() {
        return OWNER_ID;
    }

    @Override
    public boolean hasActiveTasks() {
        return AdaptiveChunkController.hasActiveTasks();
    }

    @Override
    public boolean reloadSettings() {
        StreamingSettings.reload();
        return true;
    }
}
