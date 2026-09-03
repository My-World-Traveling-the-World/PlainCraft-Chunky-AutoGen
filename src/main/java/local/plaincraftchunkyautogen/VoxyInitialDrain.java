/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyIngestBatchScheduler;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;
import local.plaincraftchunkyautogen.VoxySaveBatchScheduler;

public final class VoxyInitialDrain {
    private VoxyInitialDrain() {
    }

    public static void awaitBeforeChunky() {
        VoxyIngestBatchScheduler.setInitialDrainActive(true);
        VoxySaveBatchScheduler.setInitialDrainActive(true);
        try {
            VoxyChunkyBackpressure.awaitInitialDrain();
            VoxySaveBackpressure.awaitInitialDrain();
        }
        finally {
            VoxyIngestBatchScheduler.setInitialDrainActive(false);
            VoxySaveBatchScheduler.setInitialDrainActive(false);
        }
    }
}

