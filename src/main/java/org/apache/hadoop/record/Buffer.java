// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.record;

import java.io.UnsupportedEncodingException;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@Deprecated
@InterfaceAudience.Public
@InterfaceStability.Stable
public class Buffer implements Comparable, Cloneable
{
    private int count;
    private byte[] bytes;
    
    public Buffer() {
        this.bytes = null;
        this.count = 0;
    }
    
    public Buffer(final byte[] bytes) {
        this.bytes = null;
        this.bytes = bytes;
        this.count = ((bytes == null) ? 0 : bytes.length);
    }
    
    public Buffer(final byte[] bytes, final int offset, final int length) {
        this.bytes = null;
        this.copy(bytes, offset, length);
    }
    
    public void set(final byte[] bytes) {
        this.count = ((bytes == null) ? 0 : bytes.length);
        this.bytes = bytes;
    }
    
    public final void copy(final byte[] bytes, final int offset, final int length) {
        if (this.bytes == null || this.bytes.length < length) {
            this.bytes = new byte[length];
        }
        System.arraycopy(bytes, offset, this.bytes, 0, length);
        this.count = length;
    }
    
    public byte[] get() {
        if (this.bytes == null) {
            this.bytes = new byte[0];
        }
        return this.bytes;
    }
    
    public int getCount() {
        return this.count;
    }
    
    public int getCapacity() {
        return this.get().length;
    }
    
    public void setCapacity(final int newCapacity) {
        if (newCapacity < 0) {
            throw new IllegalArgumentException("Invalid capacity argument " + newCapacity);
        }
        if (newCapacity == 0) {
            this.bytes = null;
            this.count = 0;
            return;
        }
        if (newCapacity != this.getCapacity()) {
            final byte[] data = new byte[newCapacity];
            if (newCapacity < this.count) {
                this.count = newCapacity;
            }
            if (this.count != 0) {
                System.arraycopy(this.get(), 0, data, 0, this.count);
            }
            this.bytes = data;
        }
    }
    
    public void reset() {
        this.setCapacity(0);
    }
    
    public void truncate() {
        this.setCapacity(this.count);
    }
    
    public void append(final byte[] bytes, final int offset, final int length) {
        this.setCapacity(this.count + length);
        System.arraycopy(bytes, offset, this.get(), this.count, length);
        this.count += length;
    }
    
    public void append(final byte[] bytes) {
        this.append(bytes, 0, bytes.length);
    }
    
    @Override
    public int hashCode() {
        int hash = 1;
        final byte[] b = this.get();
        for (int i = 0; i < this.count; ++i) {
            hash = 31 * hash + b[i];
        }
        return hash;
    }
    
    @Override
    public int compareTo(final Object other) {
        final Buffer right = (Buffer)other;
        final byte[] lb = this.get();
        final byte[] rb = right.get();
        for (int i = 0; i < this.count && i < right.count; ++i) {
            final int a = lb[i] & 0xFF;
            final int b = rb[i] & 0xFF;
            if (a != b) {
                return a - b;
            }
        }
        return this.count - right.count;
    }
    
    @Override
    public boolean equals(final Object other) {
        if (other instanceof Buffer && this != other) {
            return this.compareTo(other) == 0;
        }
        return this == other;
    }
    
    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder(2 * this.count);
        for (int idx = 0; idx < this.count; ++idx) {
            sb.append(Character.forDigit((this.bytes[idx] & 0xF0) >> 4, 16));
            sb.append(Character.forDigit(this.bytes[idx] & 0xF, 16));
        }
        return sb.toString();
    }
    
    public String toString(final String charsetName) throws UnsupportedEncodingException {
        return new String(this.get(), 0, this.getCount(), charsetName);
    }
    
    public Object clone() throws CloneNotSupportedException {
        final Buffer result = (Buffer)super.clone();
        result.copy(this.get(), 0, this.getCount());
        return result;
    }
}
