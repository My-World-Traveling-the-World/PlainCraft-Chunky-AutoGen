package local.plaincraftchunkyautogen;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class HugeTreeConfigValueCache {
   private static final ConcurrentHashMap<String, Double> DOUBLES = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, Integer> INTEGERS = new ConcurrentHashMap<>();
   private static volatile int configFingerprint;

   private HugeTreeConfigValueCache() {
   }

   public static void observe(Map<String, Map<String, String>> var0) {
      int var1 = var0.hashCode();
      if (var1 != configFingerprint) {
         synchronized (HugeTreeConfigValueCache.class) {
            if (var1 != configFingerprint) {
               DOUBLES.clear();
               INTEGERS.clear();
               var0.values().parallelStream().forEach(HugeTreeConfigValueCache::preparse);
               configFingerprint = var1;
            }
         }
      }
   }

   public static double parseDouble(String var0) {
      return DOUBLES.computeIfAbsent(var0, Double::parseDouble);
   }

   public static int parseInt(String var0) {
      return INTEGERS.computeIfAbsent(var0, Integer::parseInt);
   }

   public static int doubleCount() {
      return DOUBLES.size();
   }

   public static int integerCount() {
      return INTEGERS.size();
   }

   private static void preparse(Map<String, String> var0) {
      cacheDouble(var0.get("rarity"));
      cacheInt(var0.get("min_distance"));
      String var1 = var0.get("group_size");
      if (var1 != null) {
         for (String var5 : var1.split(" <> ")) {
            cacheInt(var5);
         }
      }
   }

   private static void cacheDouble(String var0) {
      if (var0 != null) {
         DOUBLES.computeIfAbsent(var0, Double::parseDouble);
      }
   }

   private static void cacheInt(String var0) {
      if (var0 != null) {
         INTEGERS.computeIfAbsent(var0, Integer::parseInt);
      }
   }
}
