/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import local.plaincraftchunkyautogen.AdaptiveChunkController;
import local.plaincraftchunkyautogen.ChunkyTaskDrain;
import local.plaincraftchunkyautogen.VoxyBackgroundMode;
import local.plaincraftchunkyautogen.VoxyChunkyBackpressure;
import local.plaincraftchunkyautogen.VoxyMemoryTuning;
import local.plaincraftchunkyautogen.VoxySaveBackpressure;
import local.plaincraftchunkyautogen.VoxyServiceTuning;

public final class StreamingSettings {
    private StreamingSettings() {
    }

    public static void reload() {
        AdaptiveChunkController.reloadSettings();
        VoxyChunkyBackpressure.reloadSettings();
        VoxySaveBackpressure.reloadSettings();
        ChunkyTaskDrain.reloadSettings();
        VoxyBackgroundMode.reloadSettings();
        VoxyServiceTuning.reloadSettings();
        VoxyMemoryTuning.reloadSettings();
    }
}

