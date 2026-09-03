/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.locks.LockSupport;
import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.NormalPlayQoS;

public final class HugeTreeRegionBoundaryYield {
    private HugeTreeRegionBoundaryYield() {
    }

    public static boolean intraRegionYieldEnabled() {
        return false;
    }

    public static void yieldAfterRegion() {
        if (AdaptiveChunkController.hasActiveTasks()) {
            return;
        }
        long l = Math.max(0L, NormalPlayQoS.hugeTreeYieldNanos());
        if (l > 0L) {
            LockSupport.parkNanos(l);
        }
    }

    static long regionYieldNanosForTest(boolean bl, long l) {
        return bl ? 0L : Math.max(0L, l);
    }
}

