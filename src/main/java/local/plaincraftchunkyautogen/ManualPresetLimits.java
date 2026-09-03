/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

public final class ManualPresetLimits {
    private ManualPresetLimits() {
    }

    public static int playable() {
        return Math.max(4, ManualPresetLimits.hardMaximum() / 2);
    }

    public static int fast() {
        return Math.max(ManualPresetLimits.playable(), ManualPresetLimits.hardMaximum() * 3 / 4);
    }

    public static int aggressive() {
        return ManualPresetLimits.hardMaximum();
    }

    private static int hardMaximum() {
        String string = System.getProperty("chunky.maxWorkingCount", "24");
        try {
            return Math.max(4, Math.min(64, Integer.parseInt(string)));
        }
        catch (NumberFormatException numberFormatException) {
            return 24;
        }
    }
}

