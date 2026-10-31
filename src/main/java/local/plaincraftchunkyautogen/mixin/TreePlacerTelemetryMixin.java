package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.TreePlacerTelemetry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"tannyjung.tanshugetrees_handcode.systems.world_gen.TreePlacer"},
   remap = false
)
public abstract class TreePlacerTelemetryMixin {
   @Inject(
      method = {"start"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private static void plaincraft$beginStart(CallbackInfo var0) {
      TreePlacerTelemetry.beginStart();
   }

   @Inject(
      method = {"start"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private static void plaincraft$endStart(CallbackInfo var0) {
      TreePlacerTelemetry.endStart();
   }

   @Inject(
      method = {"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private static void plaincraft$beginPlace(CallbackInfo var0) {
      TreePlacerTelemetry.beginPlace();
   }

   @Inject(
      method = {"place(Lnet/minecraft/class_1936;Lnet/minecraft/class_3218;Lnet/minecraft/class_1923;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/class_2338;[IIIZ)V"},
      at = {@At("RETURN")},
      remap = false,
      require = 0
   )
   private static void plaincraft$endPlace(CallbackInfo var0) {
      TreePlacerTelemetry.endPlace();
   }
}
