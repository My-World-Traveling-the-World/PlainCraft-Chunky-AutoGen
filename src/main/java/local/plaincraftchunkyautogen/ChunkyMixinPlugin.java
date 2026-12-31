package local.plaincraftchunkyautogen;

import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class ChunkyMixinPlugin implements IMixinConfigPlugin {
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        if (!mixin.endsWith(".TreeLegacyRegionReadsMixin")) return true;
        // 巨树自己处理缺块时，必须由它同时接管状态判断和结构引用。其余精查缓存仍由 AutoGen 注入。
        return FabricLoader.getInstance().getModContainer("tanshugetrees")
                .map(mod -> mod.findPath("local/tanshugetreesfabric/mixin/TreeDetectionRegionMixin.class").isEmpty())
                .orElse(false);
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode type, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode type, String mixin, IMixinInfo info) {}
}
