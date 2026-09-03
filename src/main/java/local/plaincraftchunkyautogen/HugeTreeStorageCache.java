/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.io.File;
import java.util.concurrent.ConcurrentHashMap;

public final class HugeTreeStorageCache {
    private static final ConcurrentHashMap<String, File[]> FILES = new ConcurrentHashMap();

    private HugeTreeStorageCache() {
    }

    public static File[] listFiles(File file) {
        if (file == null) {
            return null;
        }
        File[] fileArray = FILES.computeIfAbsent(file.getAbsolutePath(), string -> {
            File[] fileArray = file.listFiles();
            return fileArray == null ? new File[]{} : fileArray;
        });
        return fileArray.length == 0 && !file.isDirectory() ? null : fileArray;
    }

    public static void clear() {
        FILES.clear();
    }
}

