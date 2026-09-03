/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.Locale;

public final class DiagnosticLog {
    private DiagnosticLog() {
    }

    public static void infof(String string, Object ... objectArray) {
        char c;
        int n;
        String string2 = String.format(Locale.ROOT, string, objectArray);
        for (n = string2.length(); n > 0 && ((c = string2.charAt(n - 1)) == '\r' || c == '\n'); --n) {
        }
        System.out.println(string2.substring(0, n));
    }
}

