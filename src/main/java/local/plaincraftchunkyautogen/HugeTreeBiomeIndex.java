package local.plaincraftchunkyautogen;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class HugeTreeBiomeIndex {
   private static final ConcurrentHashMap<String, Set<String>> ENABLED_BY_BIOME = new ConcurrentHashMap<>();
   private static volatile int configFingerprint;
   private static volatile Map<String, Map<String, String>> lastConfigReference;

   private HugeTreeBiomeIndex() {
   }

   public static void observeConfig(Map<String, Map<String, String>> var0) {
      if (var0 != lastConfigReference) {
         int var1 = var0.hashCode();
         if (var1 == configFingerprint) {
            lastConfigReference = var0;
         } else {
            synchronized (HugeTreeBiomeIndex.class) {
               if (var1 != configFingerprint) {
                  ENABLED_BY_BIOME.clear();
                  configFingerprint = var1;
                  lastConfigReference = var0;
               }
            }
         }
      }
   }

   public static Map<String, Set<String>> index(String var0) {
      return "set_tree".equals(var0) ? ENABLED_BY_BIOME : new ConcurrentHashMap<>();
   }

   public static void store(String var0, String var1, Set<String> var2) {
      if ("set_tree".equals(var0) && var1 != null && var2 != null) {
         ENABLED_BY_BIOME.putIfAbsent(var1, Set.copyOf(var2));
      }
   }

   public static int size() {
      return ENABLED_BY_BIOME.size();
   }
}
