// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.hadoop.fs.ChecksumException;
import java.nio.ByteBuffer;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.DataInputStream;
import java.util.zip.CRC32;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.util.zip.Checksum;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Evolving
public class DataChecksum implements Checksum
{
    public static final int CHECKSUM_NULL = 0;
    public static final int CHECKSUM_CRC32 = 1;
    public static final int CHECKSUM_CRC32C = 2;
    public static final int CHECKSUM_DEFAULT = 3;
    public static final int CHECKSUM_MIXED = 4;
    private final Type type;
    private final Checksum summer;
    private final int bytesPerChecksum;
    private int inSum;
    public static final int SIZE_OF_INTEGER = 4;
    
    public static Checksum newCrc32() {
        return Shell.isJava7OrAbove() ? new CRC32() : new PureJavaCrc32();
    }
    
    public static DataChecksum newDataChecksum(final Type type, final int bytesPerChecksum) {
        if (bytesPerChecksum <= 0) {
            return null;
        }
        switch (type) {
            case NULL: {
                return new DataChecksum(type, new ChecksumNull(), bytesPerChecksum);
            }
            case CRC32: {
                return new DataChecksum(type, newCrc32(), bytesPerChecksum);
            }
            case CRC32C: {
                return new DataChecksum(type, new PureJavaCrc32C(), bytesPerChecksum);
            }
            default: {
                return null;
            }
        }
    }
    
    public static DataChecksum newDataChecksum(final byte[] bytes, final int offset) {
        if (offset < 0 || bytes.length < offset + getChecksumHeaderSize()) {
            return null;
        }
        final int bytesPerChecksum = (bytes[offset + 1] & 0xFF) << 24 | (bytes[offset + 2] & 0xFF) << 16 | (bytes[offset + 3] & 0xFF) << 8 | (bytes[offset + 4] & 0xFF);
        return newDataChecksum(Type.valueOf(bytes[offset]), bytesPerChecksum);
    }
    
    public static DataChecksum newDataChecksum(final DataInputStream in) throws IOException {
        final int type = in.readByte();
        final int bpc = in.readInt();
        final DataChecksum summer = newDataChecksum(Type.valueOf(type), bpc);
        if (summer == null) {
            throw new IOException("Could not create DataChecksum of type " + type + " with bytesPerChecksum " + bpc);
        }
        return summer;
    }
    
    public void writeHeader(final DataOutputStream out) throws IOException {
        out.writeByte(this.type.id);
        out.writeInt(this.bytesPerChecksum);
    }
    
    public byte[] getHeader() {
        final byte[] header = new byte[getChecksumHeaderSize()];
        header[0] = (byte)(this.type.id & 0xFF);
        header[1] = (byte)(this.bytesPerChecksum >>> 24 & 0xFF);
        header[2] = (byte)(this.bytesPerChecksum >>> 16 & 0xFF);
        header[3] = (byte)(this.bytesPerChecksum >>> 8 & 0xFF);
        header[4] = (byte)(this.bytesPerChecksum & 0xFF);
        return header;
    }
    
    public int writeValue(final DataOutputStream out, final boolean reset) throws IOException {
        if (this.type.size <= 0) {
            return 0;
        }
        if (this.type.size == 4) {
            out.writeInt((int)this.summer.getValue());
            if (reset) {
                this.reset();
            }
            return this.type.size;
        }
        throw new IOException("Unknown Checksum " + this.type);
    }
    
    public int writeValue(final byte[] buf, final int offset, final boolean reset) throws IOException {
        if (this.type.size <= 0) {
            return 0;
        }
        if (this.type.size == 4) {
            final int checksum = (int)this.summer.getValue();
            buf[offset + 0] = (byte)(checksum >>> 24 & 0xFF);
            buf[offset + 1] = (byte)(checksum >>> 16 & 0xFF);
            buf[offset + 2] = (byte)(checksum >>> 8 & 0xFF);
            buf[offset + 3] = (byte)(checksum & 0xFF);
            if (reset) {
                this.reset();
            }
            return this.type.size;
        }
        throw new IOException("Unknown Checksum " + this.type);
    }
    
    public boolean compare(final byte[] buf, final int offset) {
        if (this.type.size == 4) {
            final int checksum = (buf[offset + 0] & 0xFF) << 24 | (buf[offset + 1] & 0xFF) << 16 | (buf[offset + 2] & 0xFF) << 8 | (buf[offset + 3] & 0xFF);
            return checksum == (int)this.summer.getValue();
        }
        return this.type.size == 0;
    }
    
    private DataChecksum(final Type type, final Checksum checksum, final int chunkSize) {
        this.inSum = 0;
        this.type = type;
        this.summer = checksum;
        this.bytesPerChecksum = chunkSize;
    }
    
    public Type getChecksumType() {
        return this.type;
    }
    
    public int getChecksumSize() {
        return this.type.size;
    }
    
    public int getChecksumSize(final int dataSize) {
        return ((dataSize - 1) / this.getBytesPerChecksum() + 1) * this.getChecksumSize();
    }
    
    public int getBytesPerChecksum() {
        return this.bytesPerChecksum;
    }
    
    public int getNumBytesInSum() {
        return this.inSum;
    }
    
    public static int getChecksumHeaderSize() {
        return 5;
    }
    
    @Override
    public long getValue() {
        return this.summer.getValue();
    }
    
    @Override
    public void reset() {
        this.summer.reset();
        this.inSum = 0;
    }
    
    @Override
    public void update(final byte[] b, final int off, final int len) {
        if (len > 0) {
            this.summer.update(b, off, len);
            this.inSum += len;
        }
    }
    
    @Override
    public void update(final int b) {
        this.summer.update(b);
        ++this.inSum;
    }
    
    public void verifyChunkedSums(final ByteBuffer data, final ByteBuffer checksums, final String fileName, final long basePos) throws ChecksumException {
        if (this.type.size == 0) {
            return;
        }
        if (data.hasArray() && checksums.hasArray()) {
            this.verifyChunkedSums(data.array(), data.arrayOffset() + data.position(), data.remaining(), checksums.array(), checksums.arrayOffset() + checksums.position(), fileName, basePos);
            return;
        }
        if (NativeCrc32.isAvailable()) {
            NativeCrc32.verifyChunkedSums(this.bytesPerChecksum, this.type.id, checksums, data, fileName, basePos);
            return;
        }
        final int startDataPos = data.position();
        data.mark();
        checksums.mark();
        try {
            final byte[] buf = new byte[this.bytesPerChecksum];
            final byte[] sum = new byte[this.type.size];
            while (data.remaining() > 0) {
                final int n = Math.min(data.remaining(), this.bytesPerChecksum);
                checksums.get(sum);
                data.get(buf, 0, n);
                this.summer.reset();
                this.summer.update(buf, 0, n);
                final int calculated = (int)this.summer.getValue();
                final int stored = (sum[0] << 24 & 0xFF000000) | (sum[1] << 16 & 0xFF0000) | (sum[2] << 8 & 0xFF00) | (sum[3] & 0xFF);
                if (calculated != stored) {
                    final long errPos = basePos + data.position() - startDataPos - n;
                    throw new ChecksumException("Checksum error: " + fileName + " at " + errPos + " exp: " + stored + " got: " + calculated, errPos);
                }
            }
        }
        finally {
            data.reset();
            checksums.reset();
        }
    }
    
    private void verifyChunkedSums(final byte[] data, final int dataOff, final int dataLen, final byte[] checksums, int checksumsOff, final String fileName, final long basePos) throws ChecksumException {
        if (this.type.size == 0) {
            return;
        }
        if (NativeCrc32.isAvailable()) {
            NativeCrc32.verifyChunkedSumsByteArray(this.bytesPerChecksum, this.type.id, checksums, checksumsOff, data, dataOff, dataLen, fileName, basePos);
            return;
        }
        int remaining = dataLen;
        int dataPos = 0;
        while (remaining > 0) {
            final int n = Math.min(remaining, this.bytesPerChecksum);
            this.summer.reset();
            this.summer.update(data, dataOff + dataPos, n);
            dataPos += n;
            remaining -= n;
            final int calculated = (int)this.summer.getValue();
            final int stored = (checksums[checksumsOff] << 24 & 0xFF000000) | (checksums[checksumsOff + 1] << 16 & 0xFF0000) | (checksums[checksumsOff + 2] << 8 & 0xFF00) | (checksums[checksumsOff + 3] & 0xFF);
            checksumsOff += 4;
            if (calculated != stored) {
                final long errPos = basePos + dataPos - n;
                throw new ChecksumException("Checksum error: " + fileName + " at " + errPos + " exp: " + stored + " got: " + calculated, errPos);
            }
        }
    }
    
    public void calculateChunkedSums(final ByteBuffer data, final ByteBuffer checksums) {
        if (this.type.size == 0) {
            return;
        }
        if (data.hasArray() && checksums.hasArray()) {
            this.calculateChunkedSums(data.array(), data.arrayOffset() + data.position(), data.remaining(), checksums.array(), checksums.arrayOffset() + checksums.position());
            return;
        }
        if (NativeCrc32.isAvailable()) {
            NativeCrc32.calculateChunkedSums(this.bytesPerChecksum, this.type.id, checksums, data);
            return;
        }
        data.mark();
        checksums.mark();
        try {
            final byte[] buf = new byte[this.bytesPerChecksum];
            while (data.remaining() > 0) {
                final int n = Math.min(data.remaining(), this.bytesPerChecksum);
                data.get(buf, 0, n);
                this.summer.reset();
                this.summer.update(buf, 0, n);
                checksums.putInt((int)this.summer.getValue());
            }
        }
        finally {
            data.reset();
            checksums.reset();
        }
    }
    
    public void calculateChunkedSums(final byte[] data, int dataOffset, final int dataLength, final byte[] sums, int sumsOffset) {
        if (this.type.size == 0) {
            return;
        }
        if (NativeCrc32.isAvailable()) {
            NativeCrc32.calculateChunkedSumsByteArray(this.bytesPerChecksum, this.type.id, sums, sumsOffset, data, dataOffset, dataLength);
            return;
        }
        int n;
        long calculated;
        for (int remaining = dataLength; remaining > 0; remaining -= n, calculated = this.summer.getValue(), sums[sumsOffset++] = (byte)(calculated >> 24), sums[sumsOffset++] = (byte)(calculated >> 16), sums[sumsOffset++] = (byte)(calculated >> 8), sums[sumsOffset++] = (byte)calculated) {
            n = Math.min(remaining, this.bytesPerChecksum);
            this.summer.reset();
            this.summer.update(data, dataOffset, n);
            dataOffset += n;
        }
    }
    
    @Override
    public boolean equals(final Object other) {
        if (!(other instanceof DataChecksum)) {
            return false;
        }
        final DataChecksum o = (DataChecksum)other;
        return o.bytesPerChecksum == this.bytesPerChecksum && o.type == this.type;
    }
    
    @Override
    public int hashCode() {
        return (this.type.id + 31) * this.bytesPerChecksum;
    }
    
    @Override
    public String toString() {
        return "DataChecksum(type=" + this.type + ", chunkSize=" + this.bytesPerChecksum + ")";
    }
    
    public enum Type
    {
        NULL(0, 0), 
        CRC32(1, 4), 
        CRC32C(2, 4), 
        DEFAULT(3, 0), 
        MIXED(4, 0);
        
        public final int id;
        public final int size;
        
        private Type(final int id, final int size) {
            this.id = id;
            this.size = size;
        }
        
        public static Type valueOf(final int id) {
            if (id < 0 || id >= values().length) {
                throw new IllegalArgumentException("id=" + id + " out of range [0, " + values().length + ")");
            }
            return values()[id];
        }
    }
    
    static class ChecksumNull implements Checksum
    {
        public ChecksumNull() {
        }
        
        @Override
        public long getValue() {
            return 0L;
        }
        
        @Override
        public void reset() {
        }
        
        @Override
        public void update(final byte[] b, final int off, final int len) {
        }
        
        @Override
        public void update(final int b) {
        }
    }
}
