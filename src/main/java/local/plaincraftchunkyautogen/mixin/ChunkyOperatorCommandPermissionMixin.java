/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.brigadier.builder.LiteralArgumentBuilder
 *  net.minecraft.commands.CommandSourceStack
 *  net.minecraft.commands.Commands
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Redirect
 */
package local.plaincraftchunkyautogen.mixin;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen"}, remap=false)
public abstract class ChunkyOperatorCommandPermissionMixin {
    private static final String COMMAND_ROOT = "plaincraftchunky";
    private static final int REQUIRED_PERMISSION_LEVEL = 2;

    @Redirect(method={"lambda$onInitialize$1"}, at=@At(value="INVOKE", target="Lnet/minecraft/class_2170;method_9247(Ljava/lang/String;)Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;"), require=6)
    private LiteralArgumentBuilder<CommandSourceStack> plaincraft$restrictManualChunkyCommands(String string) {
        LiteralArgumentBuilder literalArgumentBuilder = Commands.method_9247((String)string);
        if (COMMAND_ROOT.equals(string)) {
            literalArgumentBuilder.requires(commandSourceStack -> commandSourceStack.method_9259(2));
        }
        return literalArgumentBuilder;
    }
}

