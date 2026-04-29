// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import java.security.MessageDigest;
import com.google.common.base.Preconditions;
import com.google.common.primitives.Ints;
import com.google.common.annotations.Beta;

@Beta
public abstract class HashCode
{
    private static final char[] hexDigits;
    
    HashCode() {
    }
    
    public abstract int asInt();
    
    public abstract long asLong();
    
    public abstract byte[] asBytes();
    
    public int writeBytesTo(final byte[] dest, final int offset, int maxLength) {
        final byte[] hash = this.asBytes();
        maxLength = Ints.min(maxLength, hash.length);
        Preconditions.checkPositionIndexes(offset, offset + maxLength, dest.length);
        System.arraycopy(hash, 0, dest, offset, maxLength);
        return maxLength;
    }
    
    public abstract int bits();
    
    @Override
    public boolean equals(final Object object) {
        if (object instanceof HashCode) {
            final HashCode that = (HashCode)object;
            return MessageDigest.isEqual(this.asBytes(), that.asBytes());
        }
        return false;
    }
    
    @Override
    public int hashCode() {
        return this.asInt();
    }
    
    @Override
    public String toString() {
        final byte[] bytes = this.asBytes();
        final StringBuilder sb = new StringBuilder(2 * bytes.length);
        for (final byte b : bytes) {
            sb.append(HashCode.hexDigits[b >> 4 & 0xF]).append(HashCode.hexDigits[b & 0xF]);
        }
        return sb.toString();
    }
    
    static {
        hexDigits = "0123456789abcdef".toCharArray();
    }
}
