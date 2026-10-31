package local.plaincraftchunkyautogen;

import java.io.File;
import java.util.concurrent.ConcurrentHashMap;

public final class HugeTreeStorageCache {
   private static final ConcurrentHashMap<String, File[]> FILES = new ConcurrentHashMap<>();

   private HugeTreeStorageCache() {
   }

   public static File[] listFiles(File var0) {
      if (var0 == null) {
         return null;
      } else {
         File[] var1 = FILES.computeIfAbsent(var0.getAbsolutePath(), var1x -> {
            File[] var2 = var0.listFiles();
            return var2 == null ? new File[0] : var2;
         });
         return var1.length == 0 && !var0.isDirectory() ? null : var1;
      }
   }

   public static void clear() {
      FILES.clear();
   }
}
