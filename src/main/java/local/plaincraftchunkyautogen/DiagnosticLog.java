package local.plaincraftchunkyautogen;

import java.util.Locale;

public final class DiagnosticLog {
   private DiagnosticLog() {
   }

   public static void infof(String var0, Object... var1) {
      String var2 = String.format(Locale.ROOT, var0, var1);

      int var3;
      for (var3 = var2.length(); var3 > 0; var3--) {
         char var4 = var2.charAt(var3 - 1);
         if (var4 != '\r' && var4 != '\n') {
            break;
         }
      }

      System.out.println(var2.substring(0, var3));
   }
}
