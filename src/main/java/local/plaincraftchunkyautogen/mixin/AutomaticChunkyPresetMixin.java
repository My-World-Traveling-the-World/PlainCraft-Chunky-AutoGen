package local.plaincraftchunkyautogen.mixin;

import java.lang.reflect.Array;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGenModMenu$Preset"},
   remap = false
)
public abstract class AutomaticChunkyPresetMixin {
   @Shadow
   @Final
   @Mutable
   private String key;
   @Shadow
   @Final
   @Mutable
   private String label;
   @Shadow
   @Final
   @Mutable
   private String summary;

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
      this.key = "auto";
      this.label = "自动";
      this.summary = "根据当前硬件和运行压力自动决定并发。";
   }

   @Inject(
      method = {"toString"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void plaincraft$automaticToString(CallbackInfoReturnable<String> var1) {
      var1.setReturnValue("自动");
   }
}
