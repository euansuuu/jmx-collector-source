// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.math;

import java.math.BigInteger;
import com.google.common.base.Preconditions;
import com.google.common.annotations.VisibleForTesting;

final class DoubleUtils
{
    static final long SIGNIFICAND_MASK = 4503599627370495L;
    static final long EXPONENT_MASK = 9218868437227405312L;
    static final long SIGN_MASK = Long.MIN_VALUE;
    static final int SIGNIFICAND_BITS = 52;
    static final int EXPONENT_BIAS = 1023;
    static final int MIN_DOUBLE_EXPONENT = -1022;
    static final int MAX_DOUBLE_EXPONENT = 1023;
    static final long IMPLICIT_BIT = 4503599627370496L;
    private static final long ONE_BITS;
    
    private DoubleUtils() {
    }
    
    static double next(final double x, final boolean up) {
        if (x == 0.0) {
            return up ? Double.MIN_VALUE : -4.9E-324;
        }
        long bits = Double.doubleToRawLongBits(x);
        if (x < 0.0 == up) {
            --bits;
        }
        else {
            ++bits;
        }
        return Double.longBitsToDouble(bits);
    }
    
    @VisibleForTesting
    static int getExponent(final double d) {
        final long bits = Double.doubleToRawLongBits(d);
        int exponent = (int)((bits & 0x7FF0000000000000L) >> 52);
        exponent -= 1023;
        return exponent;
    }
    
    static strictfp double scalb(final double d, final int scale) {
        final int exponent = getExponent(d);
        switch (exponent) {
            case 1024: {
                return d;
            }
            case -1023: {
                return d * StrictMath.pow(2.0, scale);
            }
            default: {
                final int newExponent = exponent + scale;
                if (-1022 <= newExponent & newExponent <= 1023) {
                    long bits = Double.doubleToRawLongBits(d);
                    bits &= 0x800FFFFFFFFFFFFFL;
                    bits |= (long)(newExponent + 1023) << 52;
                    return Double.longBitsToDouble(bits);
                }
                return d * StrictMath.pow(2.0, scale);
            }
        }
    }
    
    static long getSignificand(final double d) {
        Preconditions.checkArgument(isFinite(d), (Object)"not a normal value");
        final int exponent = getExponent(d);
        long bits = Double.doubleToRawLongBits(d);
        bits &= 0xFFFFFFFFFFFFFL;
        return (exponent == -1023) ? (bits << 1) : (bits | 0x10000000000000L);
    }
    
    static boolean isFinite(final double d) {
        return getExponent(d) <= 1023;
    }
    
    static boolean isNormal(final double d) {
        return getExponent(d) >= -1022;
    }
    
    static double scaleNormalize(final double x) {
        final long significand = Double.doubleToRawLongBits(x) & 0xFFFFFFFFFFFFFL;
        return Double.longBitsToDouble(significand | DoubleUtils.ONE_BITS);
    }
    
    static double bigToDouble(final BigInteger x) {
        final BigInteger absX = x.abs();
        final int exponent = absX.bitLength() - 1;
        if (exponent < 63) {
            return (double)x.longValue();
        }
        if (exponent > 1023) {
            return x.signum() * Double.POSITIVE_INFINITY;
        }
        final int shift = exponent - 52 - 1;
        final long twiceSignifFloor = absX.shiftRight(shift).longValue();
        long signifFloor = twiceSignifFloor >> 1;
        signifFloor &= 0xFFFFFFFFFFFFFL;
        final boolean increment = (twiceSignifFloor & 0x1L) != 0x0L && ((signifFloor & 0x1L) != 0x0L || absX.getLowestSetBit() < shift);
        final long signifRounded = increment ? (signifFloor + 1L) : signifFloor;
        long bits = (long)(exponent + 1023) << 52;
        bits += signifRounded;
        bits |= ((long)x.signum() & Long.MIN_VALUE);
        return Double.longBitsToDouble(bits);
    }
    
    static {
        ONE_BITS = Double.doubleToRawLongBits(1.0);
    }
}
