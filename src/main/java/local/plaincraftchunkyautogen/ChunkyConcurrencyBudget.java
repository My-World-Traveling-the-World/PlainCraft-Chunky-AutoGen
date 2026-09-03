/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;

public final class ChunkyConcurrencyBudget {
    private static int pendingWorkingCount;
    private static long expiresAtMillis;
    private static String pendingPhase;

    private ChunkyConcurrencyBudget() {
    }

    public static synchronized void prepareNextTask(String string, int n, long l) {
        if (n <= 0) {
            ChunkyConcurrencyBudget.clear();
            return;
        }
        pendingWorkingCount = n;
        pendingPhase = string == null ? "unknown" : string;
        expiresAtMillis = System.currentTimeMillis() + Math.max(1000L, l);
        System.out.println("[PlainCraft Chunky AutoGen] Prepared Chunky " + pendingPhase + " concurrency override: workingCount=" + pendingWorkingCount);
    }

    public static synchronized int chooseWorkingCount(int n) {
        int n2 = n;
        String string = "default";
        if (pendingWorkingCount > 0) {
            long l = System.currentTimeMillis();
            if (expiresAtMillis <= 0L || l <= expiresAtMillis) {
                n2 = pendingWorkingCount;
                string = pendingPhase;
            }
            ChunkyConcurrencyBudget.clear();
        }
        int n3 = VoxyChunkyBackpressure.clampWorkingCount(n2);
        if (AdaptiveChunkController.enabled()) {
            AdaptiveChunkController.configureTask(n3, string);
            int n4 = AdaptiveChunkController.maximumWorkingCount();
            if (n3 != n2) {
                System.out.println("[PlainCraft Chunky AutoGen] Capped Chunky " + string + " baseline: requested=" + n2 + ", chosen=" + n3);
            }
            return n4;
        }
        if (n3 != n2) {
            System.out.println("[PlainCraft Chunky AutoGen] Capped Chunky " + string + " concurrency: requested=" + n2 + ", chosen=" + n3);
        } else if (!"default".equals(string)) {
            System.out.println("[PlainCraft Chunky AutoGen] Applying Chunky " + string + " concurrency override: original=" + n + ", chosen=" + n3);
        }
        return n3;
    }

    private static void clear() {
        pendingWorkingCount = 0;
        pendingPhase = "";
        expiresAtMillis = 0L;
    }

    static {
        pendingPhase = "";
    }
}

