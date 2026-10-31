package local.plaincraftchunkyautogen.mixin;

import java.lang.reflect.Array;
import local.plaincraftchunkyautogen.ManualPresetLimits;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyManualScreen$Preset"},
   remap = false
)
public abstract class ManualPresetMixin {
   @Shadow
   @Final
   @Mutable
   private String displayName;
   @Shadow
   @Final
   @Mutable
   private int workingCount;

   @Inject(
      method = {"values"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private static void plaincraft$onlyAutomatic(CallbackInfoReturnable<Object> var0) {
      Object var1 = var0.getReturnValue();
      if (var1 instanceof Object[] var2 && var2.length > 1) {
         Object var3 = Array.newInstance(var1.getClass().getComponentType(), 1);
         Array.set(var3, 0, var2[0]);
         var0.setReturnValue(var3);
      }
   }

   @Inject(
      method = {"<init>"},
      at = {@At("TAIL")}
   )
   private void plaincraft$automaticLabel(CallbackInfo var1) {
      this.displayName = "自动";
      this.workingCount = ManualPresetLimits.aggressive();
   }

   @ModifyConstant(
      method = {"<clinit>"},
      constant = {@Constant(
         intValue = 64
      )},
      require = 1
   )
   private static int plaincraft$playableWorkingCount(int var0) {
      return ManualPresetLimits.playable();
   }

   @ModifyConstant(
      method = {"<clinit>"},
      constant = {@Constant(
         intValue = 128
      )},
      require = 1
   )
   private static int plaincraft$fastWorkingCount(int var0) {
      return ManualPresetLimits.fast();
   }

   @ModifyConstant(
      method = {"<clinit>"},
      constant = {@Constant(
         intValue = 192
      )},
      require = 1
   )
   private static int plaincraft$aggressiveWorkingCount(int var0) {
      return ManualPresetLimits.aggressive();
   }
}
