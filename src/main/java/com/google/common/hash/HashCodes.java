// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

final class HashCodes
{
    private HashCodes() {
    }
    
    static HashCode fromInt(final int hash) {
        return new IntHashCode(hash);
    }
    
    static HashCode fromLong(final long hash) {
        return new LongHashCode(hash);
    }
    
    static HashCode fromBytes(final byte[] bytes) {
        return new BytesHashCode(bytes);
    }
    
    private static class IntHashCode extends HashCode
    {
        final int hash;
        
        IntHashCode(final int hash) {
            this.hash = hash;
        }
        
        @Override
        public int bits() {
            return 32;
        }
        
        @Override
        public byte[] asBytes() {
            return new byte[] { (byte)this.hash, (byte)(this.hash >> 8), (byte)(this.hash >> 16), (byte)(this.hash >> 24) };
        }
        
        @Override
        public int asInt() {
            return this.hash;
        }
        
        @Override
        public long asLong() {
            throw new IllegalStateException("this HashCode only has 32 bits; cannot create a long");
        }
    }
    
    private static class LongHashCode extends HashCode
    {
        final long hash;
        
        LongHashCode(final long hash) {
            this.hash = hash;
        }
        
        @Override
        public int bits() {
            return 64;
        }
        
        @Override
        public byte[] asBytes() {
            return new byte[] { (byte)this.hash, (byte)(this.hash >> 8), (byte)(this.hash >> 16), (byte)(this.hash >> 24), (byte)(this.hash >> 32), (byte)(this.hash >> 40), (byte)(this.hash >> 48), (byte)(this.hash >> 56) };
        }
        
        @Override
        public int asInt() {
            return (int)this.hash;
        }
        
        @Override
        public long asLong() {
            return this.hash;
        }
    }
    
    private static class BytesHashCode extends HashCode
    {
        final byte[] bytes;
        
        BytesHashCode(final byte[] bytes) {
            this.bytes = bytes;
        }
        
        @Override
        public int bits() {
            return this.bytes.length * 8;
        }
        
        @Override
        public byte[] asBytes() {
            return this.bytes.clone();
        }
        
        @Override
        public int asInt() {
            return (this.bytes[0] & 0xFF) | (this.bytes[1] & 0xFF) << 8 | (this.bytes[2] & 0xFF) << 16 | (this.bytes[3] & 0xFF) << 24;
        }
        
        @Override
        public long asLong() {
            if (this.bytes.length < 8) {
                throw new IllegalStateException("Not enough bytes");
            }
            return ((long)this.bytes[0] & 0xFFL) | ((long)this.bytes[1] & 0xFFL) << 8 | ((long)this.bytes[2] & 0xFFL) << 16 | ((long)this.bytes[3] & 0xFFL) << 24 | ((long)this.bytes[4] & 0xFFL) << 32 | ((long)this.bytes[5] & 0xFFL) << 40 | ((long)this.bytes[6] & 0xFFL) << 48 | ((long)this.bytes[7] & 0xFFL) << 56;
        }
    }
}
