package local.plaincraftchunkyautogen.mixin;

import java.io.DataInput;
import java.io.DataInputStream;
import local.plaincraftchunkyautogen.ChunkNbtInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.ishland.c2me.rewrites.chunkio.common.C2MEStorageThread", remap = false)
public abstract class C2MEChunkReadMixin {
    @ModifyArg(
        method = "lambda$scheduleChunkRead$0",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/class_2507;method_10627(Ljava/io/DataInput;)Lnet/minecraft/class_2487;"),
        index = 0, require = 0, remap = false
    )
    private static DataInput plaincraft$reuseChunkStrings(DataInput stream) {
        return stream instanceof DataInputStream input ? new ChunkNbtInput(input) : stream;
    }
}
