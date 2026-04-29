// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.math;

import com.google.common.base.Preconditions;
import java.math.BigInteger;
import java.math.RoundingMode;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.annotations.Beta;

@Beta
public final class DoubleMath
{
    private static final double MIN_INT_AS_DOUBLE = -2.147483648E9;
    private static final double MAX_INT_AS_DOUBLE = 2.147483647E9;
    private static final double MIN_LONG_AS_DOUBLE = -9.223372036854776E18;
    private static final double MAX_LONG_AS_DOUBLE_PLUS_ONE = 9.223372036854776E18;
    private static final double LN_2;
    @VisibleForTesting
    static final int MAX_FACTORIAL = 170;
    @VisibleForTesting
    static final double[] EVERY_SIXTEENTH_FACTORIAL;
    
    static double roundIntermediate(final double x, final RoundingMode mode) {
        if (!DoubleUtils.isFinite(x)) {
            throw new ArithmeticException("input is infinite or NaN");
        }
        switch (mode) {
            case UNNECESSARY: {
                MathPreconditions.checkRoundingUnnecessary(isMathematicalInteger(x));
                return x;
            }
            case FLOOR: {
                return (x >= 0.0) ? x : Math.floor(x);
            }
            case CEILING: {
                return (x >= 0.0) ? Math.ceil(x) : x;
            }
            case DOWN: {
                return x;
            }
            case UP: {
                return (x >= 0.0) ? Math.ceil(x) : Math.floor(x);
            }
            case HALF_EVEN: {
                return Math.rint(x);
            }
            case HALF_UP: {
                if (isMathematicalInteger(x)) {
                    return x;
                }
                return (x >= 0.0) ? (x + 0.5) : (x - 0.5);
            }
            case HALF_DOWN: {
                if (isMathematicalInteger(x)) {
                    return x;
                }
                if (x >= 0.0) {
                    final double z = x + 0.5;
                    return (z == x) ? x : DoubleUtils.next(z, false);
                }
                final double z = x - 0.5;
                return (z == x) ? x : DoubleUtils.next(z, true);
            }
            default: {
                throw new AssertionError();
            }
        }
    }
    
    public static int roundToInt(final double x, final RoundingMode mode) {
        final double z = roundIntermediate(x, mode);
        MathPreconditions.checkInRange(z > -2.147483649E9 & z < 2.147483648E9);
        return (int)z;
    }
    
    public static long roundToLong(final double x, final RoundingMode mode) {
        final double z = roundIntermediate(x, mode);
        MathPreconditions.checkInRange(-9.223372036854776E18 - z < 1.0 & z < 9.223372036854776E18);
        return (long)z;
    }
    
    public static BigInteger roundToBigInteger(double x, final RoundingMode mode) {
        x = roundIntermediate(x, mode);
        if (-9.223372036854776E18 - x < 1.0 & x < 9.223372036854776E18) {
            return BigInteger.valueOf((long)x);
        }
        final int exponent = DoubleUtils.getExponent(x);
        if (exponent < 0) {
            return BigInteger.ZERO;
        }
        final long significand = DoubleUtils.getSignificand(x);
        final BigInteger result = BigInteger.valueOf(significand).shiftLeft(exponent - 52);
        return (x < 0.0) ? result.negate() : result;
    }
    
    public static boolean isPowerOfTwo(final double x) {
        return x > 0.0 && DoubleUtils.isFinite(x) && LongMath.isPowerOfTwo(DoubleUtils.getSignificand(x));
    }
    
    public static double log2(final double x) {
        return Math.log(x) / DoubleMath.LN_2;
    }
    
    public static int log2(final double x, final RoundingMode mode) {
        Preconditions.checkArgument(x > 0.0 && DoubleUtils.isFinite(x), (Object)"x must be positive and finite");
        final int exponent = DoubleUtils.getExponent(x);
        if (!DoubleUtils.isNormal(x)) {
            return log2(x * 4.503599627370496E15, mode) - 52;
        }
        boolean increment = false;
        switch (mode) {
            case UNNECESSARY: {
                MathPreconditions.checkRoundingUnnecessary(isPowerOfTwo(x));
            }
            case FLOOR: {
                increment = false;
                break;
            }
            case CEILING: {
                increment = !isPowerOfTwo(x);
                break;
            }
            case DOWN: {
                increment = (exponent < 0 & !isPowerOfTwo(x));
                break;
            }
            case UP: {
                increment = (exponent >= 0 & !isPowerOfTwo(x));
                break;
            }
            case HALF_EVEN:
            case HALF_UP:
            case HALF_DOWN: {
                final double xScaled = DoubleUtils.scaleNormalize(x);
                increment = (xScaled * xScaled > 2.0);
                break;
            }
            default: {
                throw new AssertionError();
            }
        }
        return increment ? (exponent + 1) : exponent;
    }
    
    public static boolean isMathematicalInteger(final double x) {
        return DoubleUtils.isFinite(x) && (x == 0.0 || 52 - Long.numberOfTrailingZeros(DoubleUtils.getSignificand(x)) <= DoubleUtils.getExponent(x));
    }
    
    public static double factorial(final int n) {
        MathPreconditions.checkNonNegative("n", n);
        if (n > 170) {
            return Double.POSITIVE_INFINITY;
        }
        double accum = 1.0;
        for (int i = 1 + (n & 0xFFFFFFF0); i <= n; ++i) {
            accum *= i;
        }
        return accum * DoubleMath.EVERY_SIXTEENTH_FACTORIAL[n >> 4];
    }
    
    static {
        LN_2 = Math.log(2.0);
        EVERY_SIXTEENTH_FACTORIAL = new double[] { 1.0, 2.0922789888E13, 2.631308369336935E35, 1.2413915592536073E61, 1.2688693218588417E89, 7.156945704626381E118, 9.916779348709496E149, 1.974506857221074E182, 3.856204823625804E215, 5.5502938327393044E249, 4.7147236359920616E284 };
    }
}
