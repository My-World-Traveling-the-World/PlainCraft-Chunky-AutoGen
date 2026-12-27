package local.plaincraftchunkyautogen.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 结构模板在工作线程创建蜜蜂时，回巢和寻花目标的首次延迟使用蜜蜂自身的随机源。 */
@Mixin(targets = {"net.minecraft.class_4466$class_4472", "net.minecraft.class_4466$class_4473"}, remap = false)
public abstract class BeeHiveGoalRandomMixin {
    @Redirect(method = "<init>(Lnet/minecraft/class_4466;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/class_5819;method_43048(I)I"),
            remap = false, require = 1)
    private int plaincraft$hiveDelay(RandomSource worldRandom, int bound, Bee bee) {
        if (bee.level() instanceof ServerLevel level && !level.getServer().isSameThread()) {
            return bee.getRandom().nextInt(bound);
        }
        return worldRandom.nextInt(bound);
    }
}
