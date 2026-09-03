/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class TreePlacementIdempotency {
    private static final ConcurrentHashMap<TreeKey, ChunkBitmap> COMPLETED = new ConcurrentHashMap();
    private static final ThreadLocal<Pending> CURRENT = new ThreadLocal();
    private static final AtomicLong SKIPS = new AtomicLong();
    private static final AtomicLong COMMITS = new AtomicLong();

    private TreePlacementIdempotency() {
    }

    public static boolean begin(Object object, String string, String string2, String string3, int n, int n2, int n3, int n4, int n5, int n6, int n7, boolean bl, int n8, int n9) {
        CURRENT.remove();
        TreeKey treeKey = new TreeKey(object, string, string2, string3, n, n2, n3, n4, n5, n6, n7, bl);
        ChunkBitmap chunkBitmap = COMPLETED.get(treeKey);
        if (chunkBitmap != null && chunkBitmap.get(n8, n9)) {
            SKIPS.incrementAndGet();
            return false;
        }
        CURRENT.set(new Pending(treeKey, n8, n9));
        return true;
    }

    public static void complete() {
        Pending pending = CURRENT.get();
        CURRENT.remove();
        if (pending == null) {
            return;
        }
        COMPLETED.computeIfAbsent(pending.tree, treeKey -> new ChunkBitmap()).set(pending.chunkX, pending.chunkZ);
        COMMITS.incrementAndGet();
    }

    public static void reset() {
        CURRENT.remove();
        COMPLETED.clear();
        SKIPS.set(0L);
        COMMITS.set(0L);
    }

    public static long skips() {
        return SKIPS.get();
    }

    public static long commits() {
        return COMMITS.get();
    }

    public static int trees() {
        return COMPLETED.size();
    }

    private static final class TreeKey {
        private final Object world;
        private final String id;
        private final String location;
        private final String settings;
        private final int centerX;
        private final int centerY;
        private final int centerZ;
        private final int rotation;
        private final int mirrored;
        private final int deadTreeLevel;
        private final int fallenDirection;
        private final boolean worldGeneration;
        private final int hash;

        private TreeKey(Object object, String string, String string2, String string3, int n, int n2, int n3, int n4, int n5, int n6, int n7, boolean bl) {
            this.world = object;
            this.id = string;
            this.location = string2;
            this.settings = string3;
            this.centerX = n;
            this.centerY = n2;
            this.centerZ = n3;
            this.rotation = n4;
            this.mirrored = n5;
            this.deadTreeLevel = n6;
            this.fallenDirection = n7;
            this.worldGeneration = bl;
            int n8 = System.identityHashCode(object);
            n8 = 31 * n8 + string.hashCode();
            n8 = 31 * n8 + string2.hashCode();
            n8 = 31 * n8 + string3.hashCode();
            n8 = 31 * n8 + n;
            n8 = 31 * n8 + n2;
            n8 = 31 * n8 + n3;
            n8 = 31 * n8 + n4;
            n8 = 31 * n8 + n5;
            n8 = 31 * n8 + n6;
            n8 = 31 * n8 + n7;
            this.hash = n8 = 31 * n8 + Boolean.hashCode(bl);
        }

        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof TreeKey)) {
                return false;
            }
            TreeKey treeKey = (TreeKey)object;
            return this.world == treeKey.world && this.centerX == treeKey.centerX && this.centerY == treeKey.centerY && this.centerZ == treeKey.centerZ && this.rotation == treeKey.rotation && this.mirrored == treeKey.mirrored && this.deadTreeLevel == treeKey.deadTreeLevel && this.fallenDirection == treeKey.fallenDirection && this.worldGeneration == treeKey.worldGeneration && this.id.equals(treeKey.id) && this.location.equals(treeKey.location) && this.settings.equals(treeKey.settings);
        }

        public int hashCode() {
            return this.hash;
        }
    }

    private static final class ChunkBitmap {
        private final ConcurrentHashMap<Long, AtomicLong> rows = new ConcurrentHashMap();

        private ChunkBitmap() {
        }

        private boolean get(int n, int n2) {
            AtomicLong atomicLong = this.rows.get(ChunkBitmap.rowKey(n, n2));
            if (atomicLong == null) {
                return false;
            }
            long l = 1L << Math.floorMod(n, 64);
            return (atomicLong.get() & l) != 0L;
        }

        private void set(int n, int n2) {
            long l2;
            AtomicLong atomicLong = this.rows.computeIfAbsent(ChunkBitmap.rowKey(n, n2), l -> new AtomicLong());
            long l3 = 1L << Math.floorMod(n, 64);
            do {
                if (((l2 = atomicLong.get()) & l3) == 0L) continue;
                return;
            } while (!atomicLong.compareAndSet(l2, l2 | l3));
        }

        private static long rowKey(int n, int n2) {
            int n3 = Math.floorDiv(n, 64);
            return (long)n3 << 32 ^ (long)n2 & 0xFFFFFFFFL;
        }
    }

    private record Pending(TreeKey tree, int chunkX, int chunkZ) {
    }
}

