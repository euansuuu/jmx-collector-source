// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.io.DataInputStream;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Unstable
public class DataInputBuffer extends DataInputStream
{
    private Buffer buffer;
    
    public DataInputBuffer() {
        this(new Buffer());
    }
    
    private DataInputBuffer(final Buffer buffer) {
        super(buffer);
        this.buffer = buffer;
    }
    
    public void reset(final byte[] input, final int length) {
        this.buffer.reset(input, 0, length);
    }
    
    public void reset(final byte[] input, final int start, final int length) {
        this.buffer.reset(input, start, length);
    }
    
    public byte[] getData() {
        return this.buffer.getData();
    }
    
    public int getPosition() {
        return this.buffer.getPosition();
    }
    
    public int getLength() {
        return this.buffer.getLength();
    }
    
    private static class Buffer extends ByteArrayInputStream
    {
        public Buffer() {
            super(new byte[0]);
        }
        
        public void reset(final byte[] input, final int start, final int length) {
            this.buf = input;
            this.count = start + length;
            this.mark = start;
            this.pos = start;
        }
        
        public byte[] getData() {
            return this.buf;
        }
        
        public int getPosition() {
            return this.pos;
        }
        
        public int getLength() {
            return this.count;
        }
    }
}
