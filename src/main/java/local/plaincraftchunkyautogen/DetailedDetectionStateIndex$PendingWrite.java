package local.plaincraftchunkyautogen;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;

final class DetailedDetectionStateIndex$PendingWrite {
   private final Path path;
   private final DetailedDetectionStateIndex.FileSignature beforeSignature;
   private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
   private final ConcurrentHashMap<Long, byte[]> records = new ConcurrentHashMap<>();
   private int recordCount;

   private DetailedDetectionStateIndex$PendingWrite(Path var1, DetailedDetectionStateIndex.FileSignature var2) {
      this.path = var1;
      this.beforeSignature = var2;
   }

   private void append(byte[] var1) {
      this.bytes.writeBytes(var1);
      this.records.putIfAbsent(DetailedDetectionStateIndex.coordinate(var1), var1);
      this.recordCount++;
   }

   private byte[] record(long var1) {
      return this.records.get(var1);
   }

   private void writeTo(OutputStream var1) throws IOException {
      this.bytes.writeTo(var1);
   }

   private int recordCount() {
      return this.recordCount;
   }

   private int byteCount() {
      return this.bytes.size();
   }
}
