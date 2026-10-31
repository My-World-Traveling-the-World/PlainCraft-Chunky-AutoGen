package local.plaincraftchunkyautogen.mixin;

import java.io.BufferedReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(
   targets = {"net.minecraft.class_4486"},
   remap = false
)
public abstract class NbtIoFastCompressionMixin {
   private static volatile int level = readLevel();
   private static volatile long lastCheckNanos = System.nanoTime();
   private static final long RECHECK_NANOS = 5000000000L;
   private static final ThreadLocal<Integer> POOL_LEVEL = new ThreadLocal<>();
   private static final int BUFFER_SIZE = 8192;
   private static final ThreadLocal<Deflater> POOL = ThreadLocal.withInitial(() -> new Deflater(level));

   private static void refreshLevelIfDue() {
      long var0 = System.nanoTime();
      if (var0 - lastCheckNanos >= 5000000000L) {
         lastCheckNanos = var0;
         int var2 = readLevel();
         if (var2 != level) {
            level = var2;
            System.out.println("[PlainCraft Chunky AutoGen] Chunk NBT compression level changed to " + var2 + ".");
         }
      }
   }

   private static int readLevel() {
      try {
         Properties var0 = new Properties();
         Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
         if (Files.isRegularFile(var1)) {
            try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
               var0.load(var2);
            }
         }

         int var8 = Integer.parseInt(var0.getProperty("chunkyNbtCompressionLevel", "1").trim());
         return var8 < 0 ? 0 : Math.min(9, var8);
      } catch (Throwable var7) {
         return 1;
      }
   }

   @Redirect(
      method = {"method_39804"},
      at = @At(
         value = "NEW",
         target = "java/util/zip/DeflaterOutputStream"
      ),
      remap = false,
      require = 0
   )
   private static DeflaterOutputStream plaincraft$fastChunkCompression(OutputStream var0) {
      refreshLevelIfDue();
      int var1 = level;
      Deflater var2 = POOL.get();
      Integer var3 = POOL_LEVEL.get();
      if (var3 != null && var3 == var1) {
         try {
            var2.reset();
         } catch (Throwable var5) {
            var2 = new Deflater(var1);
            POOL.set(var2);
         }
      } else {
         var2 = new Deflater(var1);
         POOL.set(var2);
         POOL_LEVEL.set(var1);
      }

      return new DeflaterOutputStream(var0, var2, 8192);
   }
}
