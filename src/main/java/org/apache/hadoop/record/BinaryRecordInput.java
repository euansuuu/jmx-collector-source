// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import java.io.IOException;
import java.io.DataInputStream;
import java.io.InputStream;
import java.io.DataInput;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class BinaryRecordInput implements RecordInput
{
    private DataInput in;
    private static ThreadLocal bIn;
    
    private BinaryRecordInput() {
    }
    
    private void setDataInput(final DataInput inp) {
        this.in = inp;
    }
    
    public static BinaryRecordInput get(final DataInput inp) {
        final BinaryRecordInput bin = BinaryRecordInput.bIn.get();
        bin.setDataInput(inp);
        return bin;
    }
    
    public BinaryRecordInput(final InputStream strm) {
        this.in = new DataInputStream(strm);
    }
    
    public BinaryRecordInput(final DataInput din) {
        this.in = din;
    }
    
    @Override
    public byte readByte(final String tag) throws IOException {
        return this.in.readByte();
    }
    
    @Override
    public boolean readBool(final String tag) throws IOException {
        return this.in.readBoolean();
    }
    
    @Override
    public int readInt(final String tag) throws IOException {
        return Utils.readVInt(this.in);
    }
    
    @Override
    public long readLong(final String tag) throws IOException {
        return Utils.readVLong(this.in);
    }
    
    @Override
    public float readFloat(final String tag) throws IOException {
        return this.in.readFloat();
    }
    
    @Override
    public double readDouble(final String tag) throws IOException {
        return this.in.readDouble();
    }
    
    @Override
    public String readString(final String tag) throws IOException {
        return Utils.fromBinaryString(this.in);
    }
    
    @Override
    public Buffer readBuffer(final String tag) throws IOException {
        final int len = Utils.readVInt(this.in);
        final byte[] barr = new byte[len];
        this.in.readFully(barr);
        return new Buffer(barr);
    }
    
    @Override
    public void startRecord(final String tag) throws IOException {
    }
    
    @Override
    public void endRecord(final String tag) throws IOException {
    }
    
    @Override
    public Index startVector(final String tag) throws IOException {
        return new BinaryIndex(this.readInt(tag));
    }
    
    @Override
    public void endVector(final String tag) throws IOException {
    }
    
    @Override
    public Index startMap(final String tag) throws IOException {
        return new BinaryIndex(this.readInt(tag));
    }
    
    @Override
    public void endMap(final String tag) throws IOException {
    }
    
    static {
        BinaryRecordInput.bIn = new ThreadLocal() {
            @Override
            protected synchronized Object initialValue() {
                return new BinaryRecordInput((BinaryRecordInput$1)null);
            }
        };
    }
    
    private static class BinaryIndex implements Index
    {
        private int nelems;
        
        private BinaryIndex(final int nelems) {
            this.nelems = nelems;
        }
        
        @Override
        public boolean done() {
            return this.nelems <= 0;
        }
        
        @Override
        public void incr() {
            --this.nelems;
        }
    }
}
