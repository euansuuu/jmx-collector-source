// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import com.google.common.base.Throwables;
import com.google.common.base.Preconditions;

abstract class AbstractNonStreamingHashFunction implements HashFunction
{
    public Hasher newHasher() {
        return new BufferingHasher(32);
    }
    
    public Hasher newHasher(final int expectedInputSize) {
        Preconditions.checkArgument(expectedInputSize >= 0);
        return new BufferingHasher(expectedInputSize);
    }
    
    private final class BufferingHasher extends AbstractHasher
    {
        final ExposedByteArrayOutputStream stream;
        static final int BOTTOM_BYTE = 255;
        
        BufferingHasher(final int expectedInputSize) {
            this.stream = new ExposedByteArrayOutputStream(expectedInputSize);
        }
        
        public Hasher putByte(final byte b) {
            this.stream.write(b);
            return this;
        }
        
        public Hasher putBytes(final byte[] bytes) {
            try {
                this.stream.write(bytes);
            }
            catch (final IOException e) {
                throw Throwables.propagate(e);
            }
            return this;
        }
        
        public Hasher putBytes(final byte[] bytes, final int off, final int len) {
            this.stream.write(bytes, off, len);
            return this;
        }
        
        public Hasher putShort(final short s) {
            this.stream.write(s & 0xFF);
            this.stream.write(s >>> 8 & 0xFF);
            return this;
        }
        
        public Hasher putInt(final int i) {
            this.stream.write(i & 0xFF);
            this.stream.write(i >>> 8 & 0xFF);
            this.stream.write(i >>> 16 & 0xFF);
            this.stream.write(i >>> 24 & 0xFF);
            return this;
        }
        
        public Hasher putLong(final long l) {
            for (int i = 0; i < 64; i += 8) {
                this.stream.write((byte)(l >>> i & 0xFFL));
            }
            return this;
        }
        
        public Hasher putChar(final char c) {
            this.stream.write(c & '\u00ff');
            this.stream.write(c >>> 8 & 0xFF);
            return this;
        }
        
        public <T> Hasher putObject(final T instance, final Funnel<? super T> funnel) {
            funnel.funnel(instance, this);
            return this;
        }
        
        public HashCode hash() {
            return AbstractNonStreamingHashFunction.this.hashBytes(this.stream.byteArray(), 0, this.stream.length());
        }
    }
    
    private static final class ExposedByteArrayOutputStream extends ByteArrayOutputStream
    {
        ExposedByteArrayOutputStream(final int expectedInputSize) {
            super(expectedInputSize);
        }
        
        byte[] byteArray() {
            return this.buf;
        }
        
        int length() {
            return this.count;
        }
    }
}
