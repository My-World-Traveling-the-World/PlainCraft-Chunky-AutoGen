package local.plaincraftchunkyautogen.mixin;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(
   targets = {"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"},
   remap = false
)
public abstract class ChunkyOperatorCommandPermissionMixin {
   private static final String COMMAND_ROOT = "plaincraftchunky";
   private static final int REQUIRED_PERMISSION_LEVEL = 2;

   @Redirect(
      method = {"lambda$onInitialize$6"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_2170;method_9247(Ljava/lang/String;)Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;"
      ),
      require = 6
   )
   private LiteralArgumentBuilder<CommandSourceStack> plaincraft$restrictManualChunkyCommands(String var1) {
      LiteralArgumentBuilder var2 = Commands.literal(var1);
      if ("plaincraftchunky".equals(var1)) {
         var2.requires((Object var0) -> ((net.minecraft.commands.CommandSourceStack)var0).hasPermission(2));
      }

      return var2;
   }
}
