// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import com.google.common.base.Preconditions;
import com.google.common.math.IntMath;
import java.math.RoundingMode;

enum BloomFilterStrategies implements BloomFilter.Strategy
{
    MURMUR128_MITZ_32 {
        public <T> void put(final T object, final Funnel<? super T> funnel, final int numHashFunctions, final BitArray bits) {
            final long hash64 = Hashing.murmur3_128().newHasher().putObject(object, funnel).hash().asLong();
            final int hash65 = (int)hash64;
            final int hash66 = (int)(hash64 >>> 32);
            for (int i = 1; i <= numHashFunctions; ++i) {
                int nextHash = hash65 + i * hash66;
                if (nextHash < 0) {
                    nextHash ^= -1;
                }
                bits.set(nextHash % bits.size());
            }
        }
        
        public <T> boolean mightContain(final T object, final Funnel<? super T> funnel, final int numHashFunctions, final BitArray bits) {
            final long hash64 = Hashing.murmur3_128().newHasher().putObject(object, funnel).hash().asLong();
            final int hash65 = (int)hash64;
            final int hash66 = (int)(hash64 >>> 32);
            for (int i = 1; i <= numHashFunctions; ++i) {
                int nextHash = hash65 + i * hash66;
                if (nextHash < 0) {
                    nextHash ^= -1;
                }
                if (!bits.get(nextHash % bits.size())) {
                    return false;
                }
            }
            return true;
        }
    };
    
    static class BitArray
    {
        final long[] data;
        
        BitArray(final int bits) {
            this(new long[IntMath.divide(bits, 64, RoundingMode.CEILING)]);
        }
        
        BitArray(final long[] data) {
            Preconditions.checkArgument(data.length > 0, (Object)"data length is zero!");
            this.data = data;
        }
        
        void set(final int index) {
            final long[] data = this.data;
            final int n = index >> 6;
            data[n] |= 1L << index;
        }
        
        boolean get(final int index) {
            return (this.data[index >> 6] & 1L << index) != 0x0L;
        }
        
        int size() {
            return this.data.length * 64;
        }
    }
}
