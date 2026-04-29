// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import java.nio.ByteBuffer;
import java.util.Iterator;
import com.google.common.base.Preconditions;
import com.google.common.primitives.UnsignedInts;
import com.google.common.annotations.Beta;

@Beta
public final class Hashing
{
    private static final Murmur3_32HashFunction MURMUR3_32;
    private static final Murmur3_128HashFunction MURMUR3_128;
    private static final HashFunction MD5;
    private static final HashFunction SHA_1;
    private static final HashFunction SHA_256;
    private static final HashFunction SHA_512;
    
    private Hashing() {
    }
    
    public static HashFunction goodFastHash(final int minimumBits) {
        final int bits = checkPositiveAndMakeMultipleOf32(minimumBits);
        if (bits == 32) {
            return murmur3_32();
        }
        if (bits <= 128) {
            return murmur3_128();
        }
        final int hashFunctionsNeeded = (bits + 127) / 128;
        final HashFunction[] hashFunctions = new HashFunction[hashFunctionsNeeded];
        for (int i = 0; i < hashFunctionsNeeded; ++i) {
            hashFunctions[i] = murmur3_128(i * 1500450271);
        }
        return new ConcatenatedHashFunction(hashFunctions);
    }
    
    public static HashFunction murmur3_32(final int seed) {
        return new Murmur3_32HashFunction(seed);
    }
    
    public static HashFunction murmur3_32() {
        return Hashing.MURMUR3_32;
    }
    
    public static HashFunction murmur3_128(final int seed) {
        return new Murmur3_128HashFunction(seed);
    }
    
    public static HashFunction murmur3_128() {
        return Hashing.MURMUR3_128;
    }
    
    public static HashFunction md5() {
        return Hashing.MD5;
    }
    
    public static HashFunction sha1() {
        return Hashing.SHA_1;
    }
    
    public static HashFunction sha256() {
        return Hashing.SHA_256;
    }
    
    public static HashFunction sha512() {
        return Hashing.SHA_512;
    }
    
    public static long padToLong(final HashCode hashCode) {
        return (hashCode.bits() < 64) ? UnsignedInts.toLong(hashCode.asInt()) : hashCode.asLong();
    }
    
    public static int consistentHash(final HashCode hashCode, final int buckets) {
        return consistentHash(padToLong(hashCode), buckets);
    }
    
    public static int consistentHash(final long input, final int buckets) {
        Preconditions.checkArgument(buckets > 0, "buckets must be positive: %s", buckets);
        long h = input;
        int candidate = 0;
        while (true) {
            h = 2862933555777941757L * h + 1L;
            final double inv = 2.147483648E9 / ((int)(h >>> 33) + 1);
            final int next = (int)((candidate + 1) * inv);
            if (next < 0 || next >= buckets) {
                break;
            }
            candidate = next;
        }
        return candidate;
    }
    
    public static HashCode combineOrdered(final Iterable<HashCode> hashCodes) {
        final Iterator<HashCode> iterator = hashCodes.iterator();
        Preconditions.checkArgument(iterator.hasNext(), (Object)"Must be at least 1 hash code to combine.");
        final int bits = iterator.next().bits();
        final byte[] resultBytes = new byte[bits / 8];
        for (final HashCode hashCode : hashCodes) {
            final byte[] nextBytes = hashCode.asBytes();
            Preconditions.checkArgument(nextBytes.length == resultBytes.length, (Object)"All hashcodes must have the same bit length.");
            for (int i = 0; i < nextBytes.length; ++i) {
                resultBytes[i] = (byte)(resultBytes[i] * 37 ^ nextBytes[i]);
            }
        }
        return HashCodes.fromBytes(resultBytes);
    }
    
    public static HashCode combineUnordered(final Iterable<HashCode> hashCodes) {
        final Iterator<HashCode> iterator = hashCodes.iterator();
        Preconditions.checkArgument(iterator.hasNext(), (Object)"Must be at least 1 hash code to combine.");
        final byte[] resultBytes = new byte[iterator.next().bits() / 8];
        for (final HashCode hashCode : hashCodes) {
            final byte[] nextBytes = hashCode.asBytes();
            Preconditions.checkArgument(nextBytes.length == resultBytes.length, (Object)"All hashcodes must have the same bit length.");
            for (int i = 0; i < nextBytes.length; ++i) {
                final byte[] array = resultBytes;
                final int n = i;
                array[n] += nextBytes[i];
            }
        }
        return HashCodes.fromBytes(resultBytes);
    }
    
    static int checkPositiveAndMakeMultipleOf32(final int bits) {
        Preconditions.checkArgument(bits > 0, (Object)"Number of bits must be positive");
        return bits + 31 & 0xFFFFFFE0;
    }
    
    static {
        MURMUR3_32 = new Murmur3_32HashFunction(0);
        MURMUR3_128 = new Murmur3_128HashFunction(0);
        MD5 = new MessageDigestHashFunction("MD5");
        SHA_1 = new MessageDigestHashFunction("SHA-1");
        SHA_256 = new MessageDigestHashFunction("SHA-256");
        SHA_512 = new MessageDigestHashFunction("SHA-512");
    }
    
    private static class ConcatenatedHashFunction extends AbstractCompositeHashFunction
    {
        final int bits;
        
        ConcatenatedHashFunction(final HashFunction[] functions) {
            super(functions);
            int bitSum = 0;
            for (final HashFunction f : this.functions) {
                bitSum += f.bits();
            }
            this.bits = bitSum;
        }
        
        @Override
        HashCode makeHash(final Hasher[] hashers) {
            final byte[] bytes = new byte[this.bits / 8];
            final ByteBuffer buffer = ByteBuffer.wrap(bytes);
            for (final Hasher hasher : hashers) {
                buffer.put(hasher.hash().asBytes());
            }
            return HashCodes.fromBytes(bytes);
        }
        
        public int bits() {
            return this.bits;
        }
    }
}
