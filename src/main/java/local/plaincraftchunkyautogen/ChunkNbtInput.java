package local.plaincraftchunkyautogen;

import java.io.ByteArrayInputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** One dictionary per full chunk read. It cannot retain text across worlds or workers. */
public final class ChunkNbtInput implements DataInput {
    private static final int MAX_CACHED_BYTES = 64;
    private final DataInputStream input;
    private final String[] dictionary = new String[128];
    private final byte[][] keys = new byte[dictionary.length][];
    private final byte[] scratch = new byte[MAX_CACHED_BYTES + 2];

    public ChunkNbtInput(DataInputStream input) {
        this.input = input;
    }

    @Override
    public String readUTF() throws IOException {
        int length = input.readUnsignedShort();
        if (length == 0) return "";
        byte[] bytes = length <= MAX_CACHED_BYTES ? scratch : new byte[length + 2];
        input.readFully(bytes, 2, length);
        // Probe in constant time. A collision still compares every byte, so
        // neither a hash collision nor a non-ASCII name can alias a cached key.
        int slot = (31 * length + 17 * bytes[2] + bytes[2 + length / 2] + 7 * bytes[length + 1])
                & (dictionary.length - 1);
        String cached = dictionary[slot];
        if (cached != null && cached.length() == length && Arrays.equals(bytes, 2, 2 + length, keys[slot], 0, length)) {
            return cached;
        }
        for (int i = 2; i < length + 2; i++) {
            if (bytes[i] <= 0) {
                // Java's modified UTF-8 includes encoded NULs and surrogate pairs.
                // Replay the length too, so malformed sequences fail as in the JDK.
                bytes[0] = (byte) (length >>> 8);
                bytes[1] = (byte) length;
                return new DataInputStream(new ByteArrayInputStream(bytes, 0, length + 2)).readUTF();
            }
        }
        // The bytes above are all in 1..127. ISO-8859-1 copies them directly.
        String text = new String(bytes, 2, length, StandardCharsets.ISO_8859_1);
        if (length <= MAX_CACHED_BYTES) {
            keys[slot] = Arrays.copyOfRange(bytes, 2, 2 + length);
            dictionary[slot] = text;
        }
        return text;
    }

    @Override public void readFully(byte[] bytes) throws IOException { input.readFully(bytes); }
    @Override public void readFully(byte[] bytes, int offset, int length) throws IOException {
        input.readFully(bytes, offset, length);
    }
    @Override public int skipBytes(int count) throws IOException { return input.skipBytes(count); }
    @Override public boolean readBoolean() throws IOException { return input.readBoolean(); }
    @Override public byte readByte() throws IOException { return input.readByte(); }
    @Override public int readUnsignedByte() throws IOException { return input.readUnsignedByte(); }
    @Override public short readShort() throws IOException { return input.readShort(); }
    @Override public int readUnsignedShort() throws IOException { return input.readUnsignedShort(); }
    @Override public char readChar() throws IOException { return input.readChar(); }
    @Override public int readInt() throws IOException { return input.readInt(); }
    @Override public long readLong() throws IOException { return input.readLong(); }
    @Override public float readFloat() throws IOException { return input.readFloat(); }
    @Override public double readDouble() throws IOException { return input.readDouble(); }
    @SuppressWarnings("deprecation")
    @Override public String readLine() throws IOException { return input.readLine(); }
}
