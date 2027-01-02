package local.plaincraftchunkyautogen;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class VoxyNewChunkIngestTracker {
   private static final ConcurrentHashMap<Long, Boolean> NEW_CHUNKS = new ConcurrentHashMap<>();
   private static final ThreadLocal<Boolean> CURRENT_NEW_CHUNK = new ThreadLocal<>();
   private static final AtomicLong MARKED = new AtomicLong();
   private static final AtomicLong DUPLICATE_MARKS = new AtomicLong();
   private static final AtomicLong MATCHED_NEW = new AtomicLong();
   private static final AtomicLong MATCHED_EXISTING = new AtomicLong();
   private static final AtomicLong SKIPPED_EMPTY_SECTIONS = new AtomicLong();

   private VoxyNewChunkIngestTracker() {
   }

   public static void markNewChunk(int var0, int var1) {
      if (NEW_CHUNKS.putIfAbsent(pack(var0, var1), Boolean.TRUE) == null) {
         MARKED.incrementAndGet();
      } else {
         DUPLICATE_MARKS.incrementAndGet();
      }
   }

   public static void beginChunk(int var0, int var1, boolean var2) {
      if (!var2) {
         CURRENT_NEW_CHUNK.remove();
      } else {
         boolean var3 = NEW_CHUNKS.remove(pack(var0, var1)) != null;
         CURRENT_NEW_CHUNK.set(var3 ? Boolean.TRUE : Boolean.FALSE);
         if (var3) {
            MATCHED_NEW.incrementAndGet();
         } else {
            MATCHED_EXISTING.incrementAndGet();
         }
      }
   }

   public static boolean shouldSubmitSection(boolean var0) {
      if (var0 && Boolean.TRUE.equals(CURRENT_NEW_CHUNK.get())) {
         SKIPPED_EMPTY_SECTIONS.incrementAndGet();
         return false;
      } else {
         return true;
      }
   }

   public static void endChunk() {
      CURRENT_NEW_CHUNK.remove();
   }

   public static void finishChunk(int chunkX, int chunkZ) {
      // Ingest normally consumes the marker first. Disabled/failed ingest can leave it behind.
      if (!NEW_CHUNKS.isEmpty()) NEW_CHUNKS.remove(pack(chunkX, chunkZ));
   }

   static int pendingMarkers() {
      return NEW_CHUNKS.size();
   }

   public static void resetTelemetry() {
      NEW_CHUNKS.clear();
      CURRENT_NEW_CHUNK.remove();
      MARKED.set(0L);
      DUPLICATE_MARKS.set(0L);
      MATCHED_NEW.set(0L);
      MATCHED_EXISTING.set(0L);
      SKIPPED_EMPTY_SECTIONS.set(0L);
   }

   public static void logTelemetry() {
      System.out
         .println(
            String.format(
               Locale.ROOT,
               "[PlainCraft Chunky AutoGen] Voxy empty-section elimination: marked=%d, matchedNew=%d, matchedExisting=%d, duplicateMarks=%d, skippedAir=%d, remainingMarkers=%d.",
               MARKED.get(),
               MATCHED_NEW.get(),
               MATCHED_EXISTING.get(),
               DUPLICATE_MARKS.get(),
               SKIPPED_EMPTY_SECTIONS.get(),
               NEW_CHUNKS.size()
            )
         );
   }

   private static long pack(int var0, int var1) {
      return (long)var0 << 32 ^ Integer.toUnsignedLong(var1);
   }
}
