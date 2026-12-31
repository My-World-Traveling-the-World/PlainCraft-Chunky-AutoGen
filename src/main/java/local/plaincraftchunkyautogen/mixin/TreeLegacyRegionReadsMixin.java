package local.plaincraftchunkyautogen.mixin;

import java.util.Map;
import local.plaincraftchunkyautogen.DetailedDetectionRegionCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 仅供未自带区域读取补丁的巨树版本使用。 */
@Pseudo
@Mixin(targets = "tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer$DetailedDetection", remap = false)
abstract class TreeLegacyRegionReadsMixin {
    @Redirect(method = "test", require = 0, remap = false, at = @At(value = "INVOKE",
            target = "Ltannyjung/tanshugetrees_core/game/GameUtils$Space;testChunkStatus(Lnet/minecraft/class_1936;Lnet/minecraft/class_1923;Ljava/lang/String;)Z"))
    private static boolean plaincraft$cachedChunkStatus(LevelAccessor level, ChunkPos pos, String status) {
        return DetailedDetectionRegionCache.chunkStatus(level, pos, pos.x, pos.z, status);
    }

    @Redirect(method = "test", require = 0, remap = false, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/class_2791;method_12179()Ljava/util/Map;"))
    private static Map<?, ?> plaincraft$blockingStructureReferences(ChunkAccess chunk) {
        return DetailedDetectionRegionCache.blockingStructureReferences(chunk);
    }
}
