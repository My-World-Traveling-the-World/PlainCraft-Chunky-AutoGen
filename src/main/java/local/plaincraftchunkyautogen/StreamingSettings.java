package local.plaincraftchunkyautogen;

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
