// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs;

import org.xml.sax.SAXException;
import org.xml.sax.Attributes;
import org.znerd.xmlenc.XMLOutputter;
import java.io.DataOutput;
import java.io.DataInput;
import org.apache.hadoop.io.WritableUtils;
import org.apache.hadoop.io.Writable;
import java.io.IOException;
import org.apache.hadoop.util.DataChecksum;
import org.apache.hadoop.io.MD5Hash;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS" })
@InterfaceStability.Unstable
public class MD5MD5CRC32FileChecksum extends FileChecksum
{
    public static final int LENGTH = 28;
    private int bytesPerCRC;
    private long crcPerBlock;
    private MD5Hash md5;
    
    public MD5MD5CRC32FileChecksum() {
        this(0, 0L, null);
    }
    
    public MD5MD5CRC32FileChecksum(final int bytesPerCRC, final long crcPerBlock, final MD5Hash md5) {
        this.bytesPerCRC = bytesPerCRC;
        this.crcPerBlock = crcPerBlock;
        this.md5 = md5;
    }
    
    @Override
    public String getAlgorithmName() {
        return "MD5-of-" + this.crcPerBlock + "MD5-of-" + this.bytesPerCRC + this.getCrcType().name();
    }
    
    public static DataChecksum.Type getCrcTypeFromAlgorithmName(final String algorithm) throws IOException {
        if (algorithm.endsWith(DataChecksum.Type.CRC32.name())) {
            return DataChecksum.Type.CRC32;
        }
        if (algorithm.endsWith(DataChecksum.Type.CRC32C.name())) {
            return DataChecksum.Type.CRC32C;
        }
        throw new IOException("Unknown checksum type in " + algorithm);
    }
    
    @Override
    public int getLength() {
        return 28;
    }
    
    @Override
    public byte[] getBytes() {
        return WritableUtils.toByteArray(this);
    }
    
    public DataChecksum.Type getCrcType() {
        return DataChecksum.Type.CRC32;
    }
    
    @Override
    public Options.ChecksumOpt getChecksumOpt() {
        return new Options.ChecksumOpt(this.getCrcType(), this.bytesPerCRC);
    }
    
    @Override
    public void readFields(final DataInput in) throws IOException {
        this.bytesPerCRC = in.readInt();
        this.crcPerBlock = in.readLong();
        this.md5 = MD5Hash.read(in);
    }
    
    @Override
    public void write(final DataOutput out) throws IOException {
        out.writeInt(this.bytesPerCRC);
        out.writeLong(this.crcPerBlock);
        this.md5.write(out);
    }
    
    public static void write(final XMLOutputter xml, final MD5MD5CRC32FileChecksum that) throws IOException {
        xml.startTag(MD5MD5CRC32FileChecksum.class.getName());
        if (that != null) {
            xml.attribute("bytesPerCRC", "" + that.bytesPerCRC);
            xml.attribute("crcPerBlock", "" + that.crcPerBlock);
            xml.attribute("crcType", "" + that.getCrcType().name());
            xml.attribute("md5", "" + that.md5);
        }
        xml.endTag();
    }
    
    public static MD5MD5CRC32FileChecksum valueOf(final Attributes attrs) throws SAXException {
        final String bytesPerCRC = attrs.getValue("bytesPerCRC");
        final String crcPerBlock = attrs.getValue("crcPerBlock");
        final String md5 = attrs.getValue("md5");
        final String crcType = attrs.getValue("crcType");
        if (bytesPerCRC == null || crcPerBlock == null || md5 == null) {
            return null;
        }
        try {
            DataChecksum.Type finalCrcType;
            if (crcType == null || crcType.equals("")) {
                finalCrcType = DataChecksum.Type.CRC32;
            }
            else {
                finalCrcType = DataChecksum.Type.valueOf(crcType);
            }
            switch (finalCrcType) {
                case CRC32: {
                    return new MD5MD5CRC32GzipFileChecksum(Integer.parseInt(bytesPerCRC), Integer.parseInt(crcPerBlock), new MD5Hash(md5));
                }
                case CRC32C: {
                    return new MD5MD5CRC32CastagnoliFileChecksum(Integer.parseInt(bytesPerCRC), Integer.parseInt(crcPerBlock), new MD5Hash(md5));
                }
                default: {
                    return null;
                }
            }
        }
        catch (final Exception e) {
            throw new SAXException("Invalid attributes: bytesPerCRC=" + bytesPerCRC + ", crcPerBlock=" + crcPerBlock + ", crcType=" + crcType + ", md5=" + md5, e);
        }
    }
    
    @Override
    public String toString() {
        return this.getAlgorithmName() + ":" + this.md5;
    }
}
