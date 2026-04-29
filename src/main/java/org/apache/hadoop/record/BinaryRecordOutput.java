// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import java.util.TreeMap;
import java.util.ArrayList;
import java.io.IOException;
import java.io.DataOutputStream;
import java.io.OutputStream;
import java.io.DataOutput;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class BinaryRecordOutput implements RecordOutput
{
    private DataOutput out;
    private static ThreadLocal bOut;
    
    private BinaryRecordOutput() {
    }
    
    private void setDataOutput(final DataOutput out) {
        this.out = out;
    }
    
    public static BinaryRecordOutput get(final DataOutput out) {
        final BinaryRecordOutput bout = BinaryRecordOutput.bOut.get();
        bout.setDataOutput(out);
        return bout;
    }
    
    public BinaryRecordOutput(final OutputStream out) {
        this.out = new DataOutputStream(out);
    }
    
    public BinaryRecordOutput(final DataOutput out) {
        this.out = out;
    }
    
    @Override
    public void writeByte(final byte b, final String tag) throws IOException {
        this.out.writeByte(b);
    }
    
    @Override
    public void writeBool(final boolean b, final String tag) throws IOException {
        this.out.writeBoolean(b);
    }
    
    @Override
    public void writeInt(final int i, final String tag) throws IOException {
        Utils.writeVInt(this.out, i);
    }
    
    @Override
    public void writeLong(final long l, final String tag) throws IOException {
        Utils.writeVLong(this.out, l);
    }
    
    @Override
    public void writeFloat(final float f, final String tag) throws IOException {
        this.out.writeFloat(f);
    }
    
    @Override
    public void writeDouble(final double d, final String tag) throws IOException {
        this.out.writeDouble(d);
    }
    
    @Override
    public void writeString(final String s, final String tag) throws IOException {
        Utils.toBinaryString(this.out, s);
    }
    
    @Override
    public void writeBuffer(final Buffer buf, final String tag) throws IOException {
        final byte[] barr = buf.get();
        final int len = buf.getCount();
        Utils.writeVInt(this.out, len);
        this.out.write(barr, 0, len);
    }
    
    @Override
    public void startRecord(final Record r, final String tag) throws IOException {
    }
    
    @Override
    public void endRecord(final Record r, final String tag) throws IOException {
    }
    
    @Override
    public void startVector(final ArrayList v, final String tag) throws IOException {
        this.writeInt(v.size(), tag);
    }
    
    @Override
    public void endVector(final ArrayList v, final String tag) throws IOException {
    }
    
    @Override
    public void startMap(final TreeMap v, final String tag) throws IOException {
        this.writeInt(v.size(), tag);
    }
    
    @Override
    public void endMap(final TreeMap v, final String tag) throws IOException {
    }
    
    static {
        BinaryRecordOutput.bOut = new ThreadLocal() {
            @Override
            protected synchronized Object initialValue() {
                return new BinaryRecordOutput((BinaryRecordOutput$1)null);
            }
        };
    }
}
