package local.plaincraftchunkyautogen;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.GZIPInputStream;

public final class ChunkyGeneratedIndex {
   private static final ConcurrentHashMap<Long, Long> CONFIRMED = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, Long> REGION_STAMPS = new ConcurrentHashMap<>();
   private static final AtomicLong HITS = new AtomicLong();
   private static final AtomicLong MISSES = new AtomicLong();
   private static final AtomicLong STALE_INVALIDATIONS = new AtomicLong();
   private static final AtomicLong SAVES = new AtomicLong();
   private static final AtomicLong SERVED_FROM_DISK = new AtomicLong();
   private static volatile boolean enabled = true;
   private static volatile boolean configured;
   private static volatile Path regionRoot;
   private static volatile Path indexFile;
   private static volatile long worldSeed;
   private static volatile boolean fastPathSeen;
   private static volatile WeakReference<Object> pendingWorld;
   private static final AtomicLong CONFIRMED_COUNT = new AtomicLong();
   private static volatile boolean confirmUnboundNoted;
   private static final long PENDING_STAMP = 0L;
   private static final int INDEX_SCHEMA = 1;
   private static final byte[] INDEX_MAGIC = new byte[]{80, 67, 71, 88};

   public static void noteFastPathInvocation() {
      if (!fastPathSeen) {
         fastPathSeen = true;
         System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index: first isChunkGenerated invocation observed; indexActive=" + active() + ".");
      }
   }

   private ChunkyGeneratedIndex() {
   }

   private static boolean active() {
      if (!configured) {
         synchronized (ChunkyGeneratedIndex.class) {
            if (!configured) {
               enabled = readEnabledFromConfig();
               configured = true;
            }
         }
      }

      return enabled;
   }

   private static boolean readEnabledFromConfig() {
      Properties var0 = new Properties();
      Path var1 = Path.of("config", "plaincraft-chunky-autogen.properties");
      if (Files.isRegularFile(var1)) {
         try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
            var0.load(var2);
         } catch (IOException var7) {
         }
      }

      if (Boolean.parseBoolean(var0.getProperty("forceLoadExistingChunks", "false"))) {
         System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index disabled: forceLoadExistingChunks=true.");
         return false;
      } else {
         boolean var8 = Boolean.parseBoolean(var0.getProperty("chunkyGeneratedIndexEnabled", "true"));
         if (!var8) {
            System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index disabled by config.");
         }

         return var8;
      }
   }

   public static void bindWorld(Path var0) {
      if (var0 != null && Files.isDirectory(var0)) {
         regionRoot = var0;
      }
   }

   public static void bindWorldFromChunkyWorld(Object var0) {
      if (regionRoot == null && var0 != null && active()) {
         synchronized (ChunkyGeneratedIndex.class) {
            if (regionRoot == null) {
               try {
                  Path var2 = invokeDirectory(var0, "");
                  String var3 = "getDirectory(\"\")";
                  if (var2 == null) {
                     Path var4 = invokeDirectory(var0, "region");
                     if (var4 != null) {
                        var2 = var4.getParent();
                        var3 = "getDirectory(\"region\").getParent()";
                     }
                  }

                  if (var2 == null) {
                     var2 = resolveViaServerLevel(var0);
                     var3 = "ServerLevel.getServer().getWorldPath(ROOT)";
                  }

                  if (var2 == null) {
                     System.err
                        .println(
                           "[PlainCraft Chunky AutoGen] Generated-chunk index: could not resolve the dimension directory from Chunky world "
                              + var0.getClass().getName()
                              + "; index disabled for this session."
                        );
                     return;
                  }

                  Path var8 = var2.resolve("region");
                  if (!Files.isDirectory(var8)) {
                     System.err
                        .println(
                           "[PlainCraft Chunky AutoGen] Generated-chunk index: " + var8 + " is not a directory (resolved via " + var3 + "); index disabled."
                        );
                     return;
                  }

                  regionRoot = var8;
                  indexFile = var2.resolve("data").resolve("plaincraft-chunky-autogen").resolve("generated-chunks.bin");
                  worldSeed = readSeedFromLevelDat(var2);
                  loadFromDisk();
                  pendingWorld = null;
                  System.out
                     .println(
                        "[PlainCraft Chunky AutoGen] Generated-chunk index bound to "
                           + var8
                           + " via "
                           + var3
                           + " (persisted at "
                           + indexFile
                           + ", seed="
                           + worldSeed
                           + ")."
                     );
               } catch (Throwable var6) {
                  System.err
                     .println(
                        "[PlainCraft Chunky AutoGen] Generated-chunk index could not resolve the region directory; continuing without file-based invalidation: "
                           + var6
                     );
               }
            }
         }
      }
   }

   private static Path resolveViaServerLevel(Object var0) {
      try {
         Object var1 = null;

         for (Class var2 = var0.getClass(); var2 != null && var1 == null; var2 = var2.getSuperclass()) {
            for (Field var6 : var2.getDeclaredFields()) {
               if (var6.getType().getName().endsWith("server.level.ServerLevel") || var6.getType().getName().equals("net.minecraft.server.level.ServerLevel")) {
                  var6.setAccessible(true);
                  var1 = var6.get(var0);
                  break;
               }
            }
         }

         if (var1 == null) {
            return null;
         }

         for (Method var15 : var1.getClass().getMethods()) {
            if (var15.getParameterCount() == 0
               && Path.class.isAssignableFrom(var15.getReturnType())
               && var15.invoke(var1) instanceof Path var7
               && Files.isDirectory(var7.resolve("region"))) {
               return var7;
            }
         }

         Object var10 = var1.getClass().getMethod("getServer").invoke(var1);
         if (var10 == null) {
            return null;
         }

         Class var12 = Class.forName("net.minecraft.world.level.storage.LevelResource");
         Object var14 = var12.getField("ROOT").get(null);
         Object var16 = var10.getClass().getMethod("getWorldPath", var12).invoke(var10, var14);
         if (var16 instanceof Path) {
            return (Path)var16;
         }
      } catch (Throwable var8) {
      }

      return null;
   }

   private static Path invokeDirectory(Object var0, String var1) {
      try {
         if (var0.getClass().getMethod("getDirectory", String.class).invoke(var0, var1) instanceof Optional var3 && var3.isPresent()) {
            Object var5 = var3.get();
            if (var5 instanceof Path) {
               return (Path)var5;
            }
         }
      } catch (Throwable var6) {
      }

      return null;
   }

   private static long readSeedFromLevelDat(Path var0) {
      Path var1 = var0;

      for (int var2 = 0; var2 < 3 && var1 != null; var2++) {
         Path var3 = var1.resolve("level.dat");
         if (Files.isRegularFile(var3)) {
            return parseSeed(var3);
         }

         var1 = var1.getParent();
      }

      return 0L;
   }

   public static Boolean cachedForSkip(int var0, int var1) {
      if (!active()) {
         return null;
      } else {
         if (regionRoot == null) {
            bindPendingWorld();
         }

         if (CONFIRMED.isEmpty()) {
            MISSES.incrementAndGet();
            return null;
         } else {
            Long var2 = CONFIRMED.get(pack(var0, var1));
            if (var2 == null) {
               MISSES.incrementAndGet();
               return null;
            } else {
               String var3 = regionKey(var0, var1);
               Long var4 = currentStamp(var3);
               Long var5 = REGION_STAMPS.get(var3);
               if (var4 == null) {
                  MISSES.incrementAndGet();
                  return null;
               } else if (var5 != null && var5 == 0L) {
                  REGION_STAMPS.put(var3, var4);
                  HITS.incrementAndGet();
                  return Boolean.TRUE;
               } else if (!var4.equals(var5)) {
                  invalidateRegion(var0, var1);
                  STALE_INVALIDATIONS.incrementAndGet();
                  MISSES.incrementAndGet();
                  return null;
               } else {
                  HITS.incrementAndGet();
                  return Boolean.TRUE;
               }
            }
         }
      }
   }

   public static void rememberChunkyWorld(Object var0) {
      if (var0 != null && regionRoot == null && active()) {
         pendingWorld = new WeakReference<>(var0);
      }
   }

   public static boolean isBound() {
      return regionRoot != null;
   }

   static synchronized void releaseWorld() {
      pendingWorld = null;
      regionRoot = null;
      indexFile = null;
      worldSeed = 0L;
      CONFIRMED.clear();
      REGION_STAMPS.clear();
      CONFIRMED_COUNT.set(0);
      confirmUnboundNoted = false;
      fastPathSeen = false;
   }

   public static void noteServedFromDiskIndex() {
      long var0 = SERVED_FROM_DISK.incrementAndGet();
      if (var0 == 1L) {
         System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index: first cross-session skip served (persistent index hit).");
      } else if (var0 % 100000L == 0L) {
         System.out
            .println(
               "[PlainCraft Chunky AutoGen] Generated-chunk index: "
                  + var0
                  + " chunks skipped via persistent index; hits="
                  + HITS.get()
                  + ", misses="
                  + MISSES.get()
                  + "."
            );
      }
   }

   public static long servedFromDiskIndex() {
      return SERVED_FROM_DISK.get();
   }

   private static void bindPendingWorld() {
      WeakReference<Object> pending = pendingWorld;
      if (pending != null) bindWorldFromChunkyWorld(pending.get());
   }

   private static long parseSeed(Path var0) {
      try {
         byte[] var1 = Files.readAllBytes(var0);
         byte[] var2 = gunzipIfNeeded(var1, 1048576);
         long var3 = findLongTag(var2, "seed");
         if (var3 != Long.MIN_VALUE) {
            return var3;
         }

         var3 = findLongTag(var2, "RandomSeed");
         if (var3 != Long.MIN_VALUE) {
            return var3;
         }
      } catch (Throwable var5) {
      }

      return 0L;
   }

   private static byte[] gunzipIfNeeded(byte[] var0, int var1) {
      if (var0.length >= 2 && (var0[0] & 255) == 31 && (var0[1] & 255) == 139) {
         try {
            byte[] var3;
            try (GZIPInputStream var2 = new GZIPInputStream(new ByteArrayInputStream(var0))) {
               var3 = var2.readNBytes(var1);
            }

            return var3;
         } catch (Throwable var7) {
            return new byte[0];
         }
      } else {
         return var0;
      }
   }

   private static long findLongTag(byte[] var0, String var1) {
      byte[] var2 = var1.getBytes(StandardCharsets.UTF_8);

      label41:
      for (int var3 = 0; var3 + 3 + var2.length + 8 <= var0.length; var3++) {
         if (var0[var3] == 4) {
            int var4 = (var0[var3 + 1] & 255) << 8 | var0[var3 + 2] & 255;
            if (var4 == var2.length) {
               for (int var5 = 0; var5 < var2.length; var5++) {
                  if (var0[var3 + 3 + var5] != var2[var5]) {
                     continue label41;
                  }
               }

               int var9 = var3 + 3 + var2.length;
               long var6 = 0L;

               for (int var8 = 0; var8 < 8; var8++) {
                  var6 = var6 << 8 | (long)var0[var9 + var8] & 255L;
               }

               return var6;
            }
         }
      }

      return Long.MIN_VALUE;
   }

   public static Boolean cached(int var0, int var1) {
      if (active() && !CONFIRMED.isEmpty()) {
         long var2 = pack(var0, var1);
         Long var4 = CONFIRMED.get(var2);
         if (var4 == null) {
            MISSES.incrementAndGet();
            return null;
         } else {
            String var5 = regionKey(var0, var1);
            Long var6 = currentStamp(var5);
            Long var7 = REGION_STAMPS.get(var5);
            if (var6 == null) {
               MISSES.incrementAndGet();
               return null;
            } else if (var7 != null && var7 == 0L) {
               REGION_STAMPS.put(var5, var6);
               HITS.incrementAndGet();
               return Boolean.TRUE;
            } else if (!var6.equals(var7)) {
               invalidateRegion(var0, var1);
               STALE_INVALIDATIONS.incrementAndGet();
               MISSES.incrementAndGet();
               return null;
            } else {
               HITS.incrementAndGet();
               return Boolean.TRUE;
            }
         }
      } else {
         return null;
      }
   }

   public static void confirm(int var0, int var1) {
      if (active()) {
         String var2 = regionKey(var0, var1);
         Long var3 = currentStamp(var2);
         if (var3 == null) {
            if (regionRoot == null) {
               noteConfirmWithoutBinding();
               return;
            }

            var3 = 0L;
         }

         REGION_STAMPS.put(var2, var3);
         CONFIRMED.put(pack(var0, var1), var3);
         long var4 = CONFIRMED_COUNT.incrementAndGet();
         if (var4 == 1L) {
            System.out
               .println(
                  "[PlainCraft Chunky AutoGen] Generated-chunk index: first chunk recorded ("
                     + var0
                     + ", "
                     + var1
                     + "); region stamps="
                     + REGION_STAMPS.size()
                     + "."
               );
         } else if (var4 % 50000L == 0L) {
            System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index: " + var4 + " chunks recorded, region stamps=" + REGION_STAMPS.size() + ".");
         }
      }
   }

   private static void noteConfirmWithoutBinding() {
      if (!confirmUnboundNoted) {
         confirmUnboundNoted = true;
         System.err
            .println(
               "[PlainCraft Chunky AutoGen] Generated-chunk index: a chunk was recorded before the world directory was bound; records are being dropped until binding succeeds."
            );
      }
   }

   public static synchronized void saveToDisk() {
      Path var0 = indexFile;
      if (var0 != null && active() && !CONFIRMED.isEmpty() && !REGION_STAMPS.isEmpty()) {
         try {
            Files.createDirectories(var0.getParent());
            LinkedHashMap var1 = new LinkedHashMap<>(REGION_STAMPS);
            long[] var2 = CONFIRMED.keySet().stream().mapToLong(Long::longValue).sorted().toArray();
            Path var3 = var0.resolveSibling(var0.getFileName() + ".tmp");

            try (DataOutputStream var4 = new DataOutputStream(
                  new BufferedOutputStream(
                     Files.newOutputStream(var3, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE), 1048576
                  )
               )) {
               var4.write(INDEX_MAGIC);
               var4.writeInt(1);
               var4.writeLong(worldSeed);
               var4.writeInt(var1.size());

               for (Entry var6 : (Iterable<Entry>)(Object)var1.entrySet()) {
                  var4.writeUTF((String)var6.getKey());
                  var4.writeLong((Long)var6.getValue());
               }

               var4.writeInt(var2.length);

               for (long var8 : var2) {
                  var4.writeLong(var8);
               }
            }

            try {
               Files.move(var3, var0, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException var11) {
               Files.move(var3, var0, StandardCopyOption.REPLACE_EXISTING);
            }

            SAVES.incrementAndGet();
         } catch (Throwable var13) {
            System.err.println("[PlainCraft Chunky AutoGen] Generated-chunk index save failed (ignored): " + var13);
         }
      }
   }

   private static synchronized void loadFromDisk() {
      Path var0 = indexFile;
      if (var0 != null && Files.isRegularFile(var0)) {
         try {
            try (DataInputStream var1 = new DataInputStream(new BufferedInputStream(Files.newInputStream(var0), 1048576))) {
               byte[] var2 = new byte[4];
               var1.readFully(var2);
               if (!Arrays.equals(var2, INDEX_MAGIC)) {
                  System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index ignored: bad magic.");
                  return;
               }

               if (var1.readInt() != 1) {
                  System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index ignored: schema mismatch.");
                  return;
               }

               long var3 = var1.readLong();
               boolean var5 = var3 == 0L;
               if (worldSeed == 0L || var5 || var3 == worldSeed) {
                  if (var5 && worldSeed != 0L) {
                     System.out
                        .println(
                           "[PlainCraft Chunky AutoGen] Generated-chunk index loaded from a legacy file without a seed stamp; it will be rewritten with seed="
                              + worldSeed
                              + " on next save."
                        );
                  }

                  int var6 = var1.readInt();

                  for (int var7 = 0; var7 < var6; var7++) {
                     REGION_STAMPS.put(var1.readUTF(), var1.readLong());
                  }

                  int var12 = var1.readInt();

                  for (int var8 = 0; var8 < var12; var8++) {
                     CONFIRMED.put(var1.readLong(), 0L);
                  }

                  System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index loaded: regions=" + var6 + ", chunks=" + var12 + ".");
                  return;
               }

               System.out.println("[PlainCraft Chunky AutoGen] Generated-chunk index ignored: different world seed.");
            }
         } catch (Throwable var11) {
            CONFIRMED.clear();
            REGION_STAMPS.clear();
            System.err.println("[PlainCraft Chunky AutoGen] Generated-chunk index load failed (ignored): " + var11);
         }
      }
   }

   public static long saveCount() {
      return SAVES.get();
   }

   static Path indexFileForTests() {
      return indexFile;
   }

   private static void invalidateRegion(int var0, int var1) {
      int var2 = var0 >> 5;
      int var3 = var1 >> 5;
      REGION_STAMPS.remove(regionKey(var0, var1));

      for (int var4 = 0; var4 < 32; var4++) {
         for (int var5 = 0; var5 < 32; var5++) {
            CONFIRMED.remove(pack((var2 << 5) + var4, (var3 << 5) + var5));
         }
      }
   }

   private static String regionKey(int var0, int var1) {
      return (var0 >> 5) + "," + (var1 >> 5);
   }

   private static Long currentStamp(String var0) {
      Path var1 = regionRoot;
      if (var1 == null) {
         return null;
      } else {
         int var2 = var0.indexOf(44);
         if (var2 <= 0) {
            return null;
         } else {
            String var3 = "r." + var0.substring(0, var2) + "." + var0.substring(var2 + 1) + ".mca";

            try {
               Path var4 = var1.resolve(var3);
               return !Files.isRegularFile(var4) ? null : Files.getLastModifiedTime(var4).toMillis();
            } catch (IOException var5) {
               return null;
            }
         }
      }
   }

   private static long pack(int var0, int var1) {
      return (long)var0 << 32 | (long)var1 & 4294967295L;
   }

   public static long hits() {
      return HITS.get();
   }

   public static long misses() {
      return MISSES.get();
   }

   public static long staleInvalidations() {
      return STALE_INVALIDATIONS.get();
   }

   public static int size() {
      return CONFIRMED.size();
   }

   public static boolean isActive() {
      return active();
   }
}
