// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import com.google.common.primitives.UnsignedBytes;
import java.nio.ByteBuffer;
import java.io.Serializable;

final class Murmur3_32HashFunction extends AbstractStreamingHashFunction implements Serializable
{
    private final int seed;
    private static final long serialVersionUID = 0L;
    
    Murmur3_32HashFunction(final int seed) {
        this.seed = seed;
    }
    
    public int bits() {
        return 32;
    }
    
    public Hasher newHasher() {
        return new Murmur3_32Hasher(this.seed);
    }
    
    private static final class Murmur3_32Hasher extends AbstractStreamingHasher
    {
        int h1;
        int c1;
        int c2;
        int len;
        
        Murmur3_32Hasher(final int seed) {
            super(4);
            this.c1 = -862048943;
            this.c2 = 461845907;
            this.h1 = seed;
        }
        
        @Override
        protected void process(final ByteBuffer bb) {
            int k1 = bb.getInt();
            this.len += 4;
            k1 *= this.c1;
            k1 = Integer.rotateLeft(k1, 15);
            k1 *= this.c2;
            this.h1 ^= k1;
            this.h1 = Integer.rotateLeft(this.h1, 13);
            this.h1 = this.h1 * 5 - 430675100;
        }
        
        @Override
        protected void processRemaining(final ByteBuffer bb) {
            this.len += bb.remaining();
            int k1 = 0;
            switch (bb.remaining()) {
                case 3: {
                    k1 ^= UnsignedBytes.toInt(bb.get(2)) << 16;
                }
                case 2: {
                    k1 ^= UnsignedBytes.toInt(bb.get(1)) << 8;
                }
                case 1: {
                    k1 ^= UnsignedBytes.toInt(bb.get(0));
                    break;
                }
            }
            k1 *= this.c1;
            k1 = Integer.rotateLeft(k1, 15);
            k1 *= this.c2;
            this.h1 ^= k1;
        }
        
        public HashCode makeHash() {
            this.h1 ^= this.len;
            this.h1 ^= this.h1 >>> 16;
            this.h1 *= -2048144789;
            this.h1 ^= this.h1 >>> 13;
            this.h1 *= -1028477387;
            this.h1 ^= this.h1 >>> 16;
            return HashCodes.fromInt(this.h1);
        }
    }
}
