// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.hash;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Preconditions;
import com.google.common.annotations.Beta;
import java.io.Serializable;

@Beta
public final class BloomFilter<T> implements Serializable
{
    private final BloomFilterStrategies.BitArray bits;
    private final int numHashFunctions;
    private final Funnel<T> funnel;
    private final Strategy strategy;
    private static final double LN2;
    private static final double LN2_SQUARED;
    
    private BloomFilter(final BloomFilterStrategies.BitArray bits, final int numHashFunctions, final Funnel<T> funnel, final Strategy strategy) {
        Preconditions.checkArgument(numHashFunctions > 0, (Object)"numHashFunctions zero or negative");
        this.bits = Preconditions.checkNotNull(bits);
        this.numHashFunctions = numHashFunctions;
        this.funnel = Preconditions.checkNotNull(funnel);
        this.strategy = strategy;
    }
    
    public boolean mightContain(final T object) {
        return this.strategy.mightContain(object, this.funnel, this.numHashFunctions, this.bits);
    }
    
    public void put(final T object) {
        this.strategy.put(object, this.funnel, this.numHashFunctions, this.bits);
    }
    
    @VisibleForTesting
    int getHashCount() {
        return this.numHashFunctions;
    }
    
    @VisibleForTesting
    double computeExpectedFalsePositiveRate(final int insertions) {
        return Math.pow(1.0 - Math.exp(-this.numHashFunctions * (insertions / (double)this.bits.size())), this.numHashFunctions);
    }
    
    public static <T> BloomFilter<T> create(final Funnel<T> funnel, final int expectedInsertions, final double falsePositiveProbability) {
        Preconditions.checkNotNull(funnel);
        Preconditions.checkArgument(expectedInsertions > 0, (Object)"Expected insertions must be positive");
        Preconditions.checkArgument(falsePositiveProbability > 0.0 & falsePositiveProbability < 1.0, (Object)"False positive probability in (0.0, 1.0)");
        final int numBits = optimalNumOfBits(expectedInsertions, falsePositiveProbability);
        final int numHashFunctions = optimalNumOfHashFunctions(expectedInsertions, numBits);
        return new BloomFilter<T>(new BloomFilterStrategies.BitArray(numBits), numHashFunctions, funnel, BloomFilterStrategies.MURMUR128_MITZ_32);
    }
    
    public static <T> BloomFilter<T> create(final Funnel<T> funnel, final int expectedInsertions) {
        return create(funnel, expectedInsertions, 0.03);
    }
    
    @VisibleForTesting
    static int optimalNumOfHashFunctions(final int n, final int m) {
        return Math.max(1, (int)Math.round(m / n * BloomFilter.LN2));
    }
    
    @VisibleForTesting
    static int optimalNumOfBits(final int n, final double p) {
        return (int)(-n * Math.log(p) / BloomFilter.LN2_SQUARED);
    }
    
    private Object writeReplace() {
        return new SerialForm((BloomFilter<Object>)this);
    }
    
    static {
        LN2 = Math.log(2.0);
        LN2_SQUARED = BloomFilter.LN2 * BloomFilter.LN2;
    }
    
    private static class SerialForm<T> implements Serializable
    {
        final long[] data;
        final int numHashFunctions;
        final Funnel<T> funnel;
        final Strategy strategy;
        private static final long serialVersionUID = 1L;
        
        SerialForm(final BloomFilter<T> bf) {
            this.data = ((BloomFilter<Object>)bf).bits.data;
            this.numHashFunctions = ((BloomFilter<Object>)bf).numHashFunctions;
            this.funnel = (Funnel<T>)((BloomFilter<Object>)bf).funnel;
            this.strategy = ((BloomFilter<Object>)bf).strategy;
        }
        
        Object readResolve() {
            return new BloomFilter(new BloomFilterStrategies.BitArray(this.data), this.numHashFunctions, this.funnel, this.strategy, null);
        }
    }
    
    interface Strategy extends Serializable
    {
         <T> void put(final T p0, final Funnel<? super T> p1, final int p2, final BloomFilterStrategies.BitArray p3);
        
         <T> boolean mightContain(final T p0, final Funnel<? super T> p1, final int p2, final BloomFilterStrategies.BitArray p3);
    }
}
