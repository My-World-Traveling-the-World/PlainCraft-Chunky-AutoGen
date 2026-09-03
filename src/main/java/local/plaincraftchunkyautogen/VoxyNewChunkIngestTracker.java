/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class VoxyNewChunkIngestTracker {
    private static final ConcurrentHashMap<Long, Boolean> NEW_CHUNKS = new ConcurrentHashMap();
    private static final ThreadLocal<Boolean> CURRENT_NEW_CHUNK = new ThreadLocal();
    private static final AtomicLong MARKED = new AtomicLong();
    private static final AtomicLong DUPLICATE_MARKS = new AtomicLong();
    private static final AtomicLong MATCHED_NEW = new AtomicLong();
    private static final AtomicLong MATCHED_EXISTING = new AtomicLong();
    private static final AtomicLong SKIPPED_EMPTY_SECTIONS = new AtomicLong();

    private VoxyNewChunkIngestTracker() {
    }

    public static void markNewChunk(int n, int n2) {
        if (NEW_CHUNKS.putIfAbsent(VoxyNewChunkIngestTracker.pack(n, n2), Boolean.TRUE) == null) {
            MARKED.incrementAndGet();
        } else {
            DUPLICATE_MARKS.incrementAndGet();
        }
    }

    public static void beginChunk(int n, int n2, boolean bl) {
        if (!bl) {
            CURRENT_NEW_CHUNK.remove();
            return;
        }
        boolean bl2 = NEW_CHUNKS.remove(VoxyNewChunkIngestTracker.pack(n, n2)) != null;
        CURRENT_NEW_CHUNK.set(bl2 ? Boolean.TRUE : Boolean.FALSE);
        if (bl2) {
            MATCHED_NEW.incrementAndGet();
        } else {
            MATCHED_EXISTING.incrementAndGet();
        }
    }

    public static boolean shouldSubmitSection(boolean bl) {
        if (bl && Boolean.TRUE.equals(CURRENT_NEW_CHUNK.get())) {
            SKIPPED_EMPTY_SECTIONS.incrementAndGet();
            return false;
        }
        return true;
    }

    public static void endChunk() {
        CURRENT_NEW_CHUNK.remove();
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
        System.out.println(String.format(Locale.ROOT, "[PlainCraft Chunky AutoGen] Voxy empty-section elimination: marked=%d, matchedNew=%d, matchedExisting=%d, duplicateMarks=%d, skippedAir=%d, remainingMarkers=%d.", MARKED.get(), MATCHED_NEW.get(), MATCHED_EXISTING.get(), DUPLICATE_MARKS.get(), SKIPPED_EMPTY_SECTIONS.get(), NEW_CHUNKS.size()));
    }

    private static long pack(int n, int n2) {
        return (long)n << 32 ^ Integer.toUnsignedLong(n2);
    }
}

