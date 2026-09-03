/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.gui.components.LerpingBossEvent
 */
package local.plaincraftchunkyautogen;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.components.LerpingBossEvent;

public final class PlainCraftChunkyProgress {
    private static final Pattern CHUNKY_BOSS_BAR_TITLE = Pattern.compile("^([A-Za-z0-9_.-]+:[A-Za-z0-9_./-]+) \\| (\\d+(?:\\.\\d+)?)% \\| (\\d+):(\\d{2}):(\\d{2})$");
    private static final long ACTIVE_TIMEOUT_MILLIS = 5000L;
    private static volatile Snapshot snapshot = Snapshot.idle("\u6ca1\u6709\u6b63\u5728\u8fd0\u884c\u7684 Chunky \u4efb\u52a1");

    private PlainCraftChunkyProgress() {
    }

    public static void updateFromBossBars(Collection<LerpingBossEvent> collection) {
        if (collection == null || collection.isEmpty()) {
            PlainCraftChunkyProgress.markStaleIfNeeded();
            return;
        }
        Snapshot snapshot = null;
        for (LerpingBossEvent lerpingBossEvent : collection) {
            Snapshot snapshot2 = PlainCraftChunkyProgress.parseBossBar(lerpingBossEvent);
            if (snapshot2 == null || snapshot != null && !(snapshot2.percent > snapshot.percent)) continue;
            snapshot = snapshot2;
        }
        if (snapshot != null) {
            PlainCraftChunkyProgress.snapshot = snapshot;
        } else {
            PlainCraftChunkyProgress.markStaleIfNeeded();
        }
    }

    public static boolean isChunkyBossBar(LerpingBossEvent lerpingBossEvent) {
        return PlainCraftChunkyProgress.parseBossBar(lerpingBossEvent) != null;
    }

    public static void markTaskSubmitted(int n, int n2) {
        snapshot = new Snapshot(true, "\u6b63\u5728\u7b49\u5f85 Chunky \u5efa\u7acb\u4efb\u52a1", "", 0.0, 0L, 0L, n, n2, System.currentTimeMillis());
    }

    public static void markTaskCancelled() {
        snapshot = Snapshot.idle("\u5df2\u8bf7\u6c42\u5173\u95ed Chunky \u4efb\u52a1");
    }

    public static Snapshot current() {
        PlainCraftChunkyProgress.markStaleIfNeeded();
        return snapshot;
    }

    private static Snapshot parseBossBar(LerpingBossEvent lerpingBossEvent) {
        if (lerpingBossEvent == null || lerpingBossEvent.method_5414() == null) {
            return null;
        }
        String string = lerpingBossEvent.method_5414().getString();
        Matcher matcher = CHUNKY_BOSS_BAR_TITLE.matcher(string);
        if (!matcher.matches()) {
            return null;
        }
        try {
            String string2 = matcher.group(1);
            double d = Double.parseDouble(matcher.group(2));
            long l = PlainCraftChunkyProgress.parseSeconds(matcher.group(3), matcher.group(4), matcher.group(5));
            long l2 = PlainCraftChunkyProgress.estimateTotalSeconds(d, l);
            return new Snapshot(true, string, string2, PlainCraftChunkyProgress.clampPercent(d), l, l2, 0, 0, System.currentTimeMillis());
        }
        catch (RuntimeException runtimeException) {
            return null;
        }
    }

    private static void markStaleIfNeeded() {
        Snapshot snapshot = PlainCraftChunkyProgress.snapshot;
        if (snapshot.active && System.currentTimeMillis() - snapshot.updatedAtMillis > 5000L) {
            PlainCraftChunkyProgress.snapshot = Snapshot.idle("\u6ca1\u6709\u6b63\u5728\u8fd0\u884c\u7684 Chunky \u4efb\u52a1");
        }
    }

    private static long parseSeconds(String string, String string2, String string3) {
        return Long.parseLong(string) * 3600L + Long.parseLong(string2) * 60L + Long.parseLong(string3);
    }

    private static long estimateTotalSeconds(double d, long l) {
        double d2 = 1.0 - PlainCraftChunkyProgress.clampPercent(d) / 100.0;
        if (l <= 0L || d2 <= 0.001) {
            return l;
        }
        return Math.max(l, Math.round((double)l / d2));
    }

    private static double clampPercent(double d) {
        return Math.max(0.0, Math.min(100.0, d));
    }

    public record Snapshot(boolean active, String message, String world, double percent, long remainingSeconds, long totalSeconds, int radiusChunks, int workingCount, long updatedAtMillis) {
        static Snapshot idle(String string) {
            return new Snapshot(false, string, "", 0.0, 0L, 0L, 0, 0, System.currentTimeMillis());
        }

        public String percentText() {
            return String.format(Locale.ROOT, "%.2f%%", this.percent);
        }

        public String remainingText() {
            return this.remainingSeconds > 0L ? Snapshot.formatTime(this.remainingSeconds) : "--:--:--";
        }

        public String totalText() {
            return this.totalSeconds > 0L ? Snapshot.formatTime(this.totalSeconds) : "--:--:--";
        }

        private static String formatTime(long l) {
            long l2 = Math.max(0L, l);
            long l3 = l2 / 3600L;
            long l4 = l2 % 3600L / 60L;
            long l5 = l2 % 60L;
            return String.format(Locale.ROOT, "%d:%02d:%02d", l3, l4, l5);
        }
    }
}

