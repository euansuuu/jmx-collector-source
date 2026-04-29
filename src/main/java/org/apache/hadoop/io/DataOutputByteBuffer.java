// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io;

import java.util.LinkedList;
import java.util.ArrayList;
import java.util.List;
import java.nio.ByteBuffer;
import java.io.OutputStream;
import java.io.DataOutputStream;

public class DataOutputByteBuffer extends DataOutputStream
{
    private final Buffer buffers;
    
    public DataOutputByteBuffer() {
        this(32);
    }
    
    public DataOutputByteBuffer(final int size) {
        this(size, false);
    }
    
    public DataOutputByteBuffer(final int size, final boolean direct) {
        this(new Buffer(size, direct));
    }
    
    private DataOutputByteBuffer(final Buffer buffers) {
        super(buffers);
        this.buffers = buffers;
    }
    
    public ByteBuffer[] getData() {
        return this.buffers.getData();
    }
    
    public int getLength() {
        return this.buffers.getLength();
    }
    
    public void reset() {
        this.written = 0;
        this.buffers.reset();
    }
    
    static class Buffer extends OutputStream
    {
        final byte[] b;
        final boolean direct;
        final List<ByteBuffer> active;
        final List<ByteBuffer> inactive;
        int size;
        int length;
        ByteBuffer current;
        
        Buffer(final int size, final boolean direct) {
            this.b = new byte[1];
            this.active = new ArrayList<ByteBuffer>();
            this.inactive = new LinkedList<ByteBuffer>();
            this.direct = direct;
            this.size = size;
            this.current = (direct ? ByteBuffer.allocateDirect(size) : ByteBuffer.allocate(size));
        }
        
        @Override
        public void write(final int b) {
            this.b[0] = (byte)(b & 0xFF);
            this.write(this.b);
        }
        
        @Override
        public void write(final byte[] b) {
            this.write(b, 0, b.length);
        }
        
        @Override
        public void write(final byte[] b, int off, int len) {
            for (int rem = this.current.remaining(); len > rem; len -= rem, rem = this.getBuffer(len)) {
                this.current.put(b, off, rem);
                this.length += rem;
                this.current.flip();
                this.active.add(this.current);
                off += rem;
            }
            this.current.put(b, off, len);
            this.length += len;
        }
        
        int getBuffer(final int newsize) {
            if (this.inactive.isEmpty()) {
                this.size = Math.max(this.size << 1, newsize);
                this.current = (this.direct ? ByteBuffer.allocateDirect(this.size) : ByteBuffer.allocate(this.size));
            }
            else {
                this.current = this.inactive.remove(0);
            }
            return this.current.remaining();
        }
        
        ByteBuffer[] getData() {
            final ByteBuffer[] ret = this.active.toArray(new ByteBuffer[this.active.size() + 1]);
            final ByteBuffer tmp = this.current.duplicate();
            tmp.flip();
            ret[ret.length - 1] = tmp.slice();
            return ret;
        }
        
        int getLength() {
            return this.length;
        }
        
        void reset() {
            this.length = 0;
            this.current.rewind();
            this.inactive.add(0, this.current);
            for (int i = this.active.size() - 1; i >= 0; --i) {
                final ByteBuffer b = this.active.remove(i);
                b.rewind();
                this.inactive.add(0, b);
            }
            this.current = this.inactive.remove(0);
        }
    }
}
