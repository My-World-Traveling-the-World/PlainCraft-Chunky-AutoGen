package local.plaincraftchunkyautogen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class ChunkyOperatorPolicy {
   private ChunkyOperatorPolicy() {
   }

   public static <T> List<T> onlyOperators(List<T> var0, Predicate<T> var1) {
      ArrayList<T> var2 = new ArrayList<T>();

      for (T var4 : var0) {
         if (var1.test(var4)) {
            var2.add(var4);
         }
      }

      return var2;
   }
}
