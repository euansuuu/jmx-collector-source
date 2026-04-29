// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.math;

import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;
import java.math.RoundingMode;
import com.google.common.base.Preconditions;
import java.math.BigInteger;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.annotations.Beta;

@Beta
public final class BigIntegerMath
{
    @VisibleForTesting
    static final int SQRT2_PRECOMPUTE_THRESHOLD = 256;
    @VisibleForTesting
    static final BigInteger SQRT2_PRECOMPUTED_BITS;
    
    public static boolean isPowerOfTwo(final BigInteger x) {
        Preconditions.checkNotNull(x);
        return x.signum() > 0 && x.getLowestSetBit() == x.bitLength() - 1;
    }
    
    public static int log2(final BigInteger x, final RoundingMode mode) {
        MathPreconditions.checkPositive("x", Preconditions.checkNotNull(x));
        final int logFloor = x.bitLength() - 1;
        switch (mode) {
            case UNNECESSARY: {
                MathPreconditions.checkRoundingUnnecessary(isPowerOfTwo(x));
            }
            case DOWN:
            case FLOOR: {
                return logFloor;
            }
            case UP:
            case CEILING: {
                return isPowerOfTwo(x) ? logFloor : (logFloor + 1);
            }
            case HALF_DOWN:
            case HALF_UP:
            case HALF_EVEN: {
                if (logFloor >= 256) {
                    final BigInteger x2 = x.pow(2);
                    final int logX2Floor = x2.bitLength() - 1;
                    return (logX2Floor < 2 * logFloor + 1) ? logFloor : (logFloor + 1);
                }
                final BigInteger halfPower = BigIntegerMath.SQRT2_PRECOMPUTED_BITS.shiftRight(256 - logFloor);
                if (x.compareTo(halfPower) <= 0) {
                    return logFloor;
                }
                return logFloor + 1;
            }
            default: {
                throw new AssertionError();
            }
        }
    }
    
    public static int log10(final BigInteger x, final RoundingMode mode) {
        MathPreconditions.checkPositive("x", x);
        if (fitsInLong(x)) {
            return LongMath.log10(x.longValue(), mode);
        }
        final List<BigInteger> powersOf10 = new ArrayList<BigInteger>(10);
        for (BigInteger powerOf10 = BigInteger.TEN; x.compareTo(powerOf10) >= 0; powerOf10 = powerOf10.pow(2)) {
            powersOf10.add(powerOf10);
        }
        BigInteger floorPow = BigInteger.ONE;
        int floorLog = 0;
        for (int i = powersOf10.size() - 1; i >= 0; --i) {
            final BigInteger powOf10 = powersOf10.get(i);
            floorLog *= 2;
            final BigInteger tenPow = powOf10.multiply(floorPow);
            if (x.compareTo(tenPow) >= 0) {
                floorPow = tenPow;
                ++floorLog;
            }
        }
        switch (mode) {
            case UNNECESSARY: {
                MathPreconditions.checkRoundingUnnecessary(floorPow.equals(x));
            }
            case DOWN:
            case FLOOR: {
                return floorLog;
            }
            case UP:
            case CEILING: {
                return floorPow.equals(x) ? floorLog : (floorLog + 1);
            }
            case HALF_DOWN:
            case HALF_UP:
            case HALF_EVEN: {
                final BigInteger x2 = x.pow(2);
                final BigInteger halfPowerSquared = floorPow.pow(2).multiply(BigInteger.TEN);
                return (x2.compareTo(halfPowerSquared) <= 0) ? floorLog : (floorLog + 1);
            }
            default: {
                throw new AssertionError();
            }
        }
    }
    
    public static BigInteger sqrt(final BigInteger x, final RoundingMode mode) {
        MathPreconditions.checkNonNegative("x", x);
        if (fitsInLong(x)) {
            return BigInteger.valueOf(LongMath.sqrt(x.longValue(), mode));
        }
        final BigInteger sqrtFloor = sqrtFloor(x);
        switch (mode) {
            case UNNECESSARY: {
                MathPreconditions.checkRoundingUnnecessary(sqrtFloor.pow(2).equals(x));
            }
            case DOWN:
            case FLOOR: {
                return sqrtFloor;
            }
            case UP:
            case CEILING: {
                return sqrtFloor.pow(2).equals(x) ? sqrtFloor : sqrtFloor.add(BigInteger.ONE);
            }
            case HALF_DOWN:
            case HALF_UP:
            case HALF_EVEN: {
                final BigInteger halfSquare = sqrtFloor.pow(2).add(sqrtFloor);
                return (halfSquare.compareTo(x) >= 0) ? sqrtFloor : sqrtFloor.add(BigInteger.ONE);
            }
            default: {
                throw new AssertionError();
            }
        }
    }
    
    private static BigInteger sqrtFloor(final BigInteger x) {
        final int log2 = log2(x, RoundingMode.FLOOR);
        BigInteger sqrt0;
        if (log2 < 1023) {
            sqrt0 = sqrtApproxWithDoubles(x);
        }
        else {
            final int shift = log2 - 52 & 0xFFFFFFFE;
            sqrt0 = sqrtApproxWithDoubles(x.shiftRight(shift)).shiftLeft(shift >> 1);
        }
        BigInteger sqrt2 = sqrt0.add(x.divide(sqrt0)).shiftRight(1);
        if (sqrt0.equals(sqrt2)) {
            return sqrt0;
        }
        do {
            sqrt0 = sqrt2;
            sqrt2 = sqrt0.add(x.divide(sqrt0)).shiftRight(1);
        } while (sqrt2.compareTo(sqrt0) < 0);
        return sqrt0;
    }
    
    private static BigInteger sqrtApproxWithDoubles(final BigInteger x) {
        return DoubleMath.roundToBigInteger(Math.sqrt(DoubleUtils.bigToDouble(x)), RoundingMode.HALF_EVEN);
    }
    
    public static BigInteger divide(final BigInteger p, final BigInteger q, final RoundingMode mode) {
        final BigDecimal pDec = new BigDecimal(p);
        final BigDecimal qDec = new BigDecimal(q);
        return pDec.divide(qDec, 0, mode).toBigIntegerExact();
    }
    
    public static BigInteger factorial(final int n) {
        MathPreconditions.checkNonNegative("n", n);
        if (n < LongMath.FACTORIALS.length) {
            return BigInteger.valueOf(LongMath.FACTORIALS[n]);
        }
        final int approxSize = IntMath.divide(n * IntMath.log2(n, RoundingMode.CEILING), 64, RoundingMode.CEILING);
        final ArrayList<BigInteger> bignums = new ArrayList<BigInteger>(approxSize);
        final int startingNumber = LongMath.FACTORIALS.length;
        long product = LongMath.FACTORIALS[startingNumber - 1];
        int shift = Long.numberOfTrailingZeros(product);
        product >>= shift;
        int productBits = LongMath.log2(product, RoundingMode.FLOOR) + 1;
        int bits = LongMath.log2(startingNumber, RoundingMode.FLOOR) + 1;
        int nextPowerOfTwo = 1 << bits - 1;
        for (long num = startingNumber; num <= n; ++num) {
            if ((num & (long)nextPowerOfTwo) != 0x0L) {
                nextPowerOfTwo <<= 1;
                ++bits;
            }
            final int tz = Long.numberOfTrailingZeros(num);
            final long normalizedNum = num >> tz;
            shift += tz;
            final int normalizedBits = bits - tz;
            if (normalizedBits + productBits >= 64) {
                bignums.add(BigInteger.valueOf(product));
                product = 1L;
                productBits = 0;
            }
            product *= normalizedNum;
            productBits = LongMath.log2(product, RoundingMode.FLOOR) + 1;
        }
        if (product > 1L) {
            bignums.add(BigInteger.valueOf(product));
        }
        return listProduct(bignums).shiftLeft(shift);
    }
    
    static BigInteger listProduct(final List<BigInteger> nums) {
        return listProduct(nums, 0, nums.size());
    }
    
    static BigInteger listProduct(final List<BigInteger> nums, final int start, final int end) {
        switch (end - start) {
            case 0: {
                return BigInteger.ONE;
            }
            case 1: {
                return nums.get(start);
            }
            case 2: {
                return nums.get(start).multiply(nums.get(start + 1));
            }
            case 3: {
                return nums.get(start).multiply(nums.get(start + 1)).multiply(nums.get(start + 2));
            }
            default: {
                final int m = end + start >>> 1;
                return listProduct(nums, start, m).multiply(listProduct(nums, m, end));
            }
        }
    }
    
    public static BigInteger binomial(final int n, int k) {
        MathPreconditions.checkNonNegative("n", n);
        MathPreconditions.checkNonNegative("k", k);
        Preconditions.checkArgument(k <= n, "k (%s) > n (%s)", k, n);
        if (k > n >> 1) {
            k = n - k;
        }
        if (k < LongMath.BIGGEST_BINOMIALS.length && n <= LongMath.BIGGEST_BINOMIALS[k]) {
            return BigInteger.valueOf(LongMath.binomial(n, k));
        }
        BigInteger result = BigInteger.ONE;
        for (int i = 0; i < k; ++i) {
            result = result.multiply(BigInteger.valueOf(n - i));
            result = result.divide(BigInteger.valueOf(i + 1));
        }
        return result;
    }
    
    static boolean fitsInLong(final BigInteger x) {
        return x.bitLength() <= 63;
    }
    
    private BigIntegerMath() {
    }
    
    static {
        SQRT2_PRECOMPUTED_BITS = new BigInteger("16a09e667f3bcc908b2fb1366ea957d3e3adec17512775099da2f590b0667322a", 16);
    }
}
