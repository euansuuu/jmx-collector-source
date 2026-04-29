// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.math;

import com.google.common.base.Preconditions;
import java.math.BigInteger;
import com.google.common.annotations.GwtCompatible;

@GwtCompatible
final class MathPreconditions
{
    static int checkPositive(final String role, final int x) {
        if (x <= 0) {
            throw new IllegalArgumentException(role + " (" + x + ") must be > 0");
        }
        return x;
    }
    
    static long checkPositive(final String role, final long x) {
        if (x <= 0L) {
            throw new IllegalArgumentException(role + " (" + x + ") must be > 0");
        }
        return x;
    }
    
    static BigInteger checkPositive(final String role, final BigInteger x) {
        if (x.signum() <= 0) {
            throw new IllegalArgumentException(role + " (" + x + ") must be > 0");
        }
        return x;
    }
    
    static int checkNonNegative(final String role, final int x) {
        if (x < 0) {
            throw new IllegalArgumentException(role + " (" + x + ") must be >= 0");
        }
        return x;
    }
    
    static long checkNonNegative(final String role, final long x) {
        if (x < 0L) {
            throw new IllegalArgumentException(role + " (" + x + ") must be >= 0");
        }
        return x;
    }
    
    static BigInteger checkNonNegative(final String role, final BigInteger x) {
        if (Preconditions.checkNotNull(x).signum() < 0) {
            throw new IllegalArgumentException(role + " (" + x + ") must be >= 0");
        }
        return x;
    }
    
    static void checkRoundingUnnecessary(final boolean condition) {
        if (!condition) {
            throw new ArithmeticException("mode was UNNECESSARY, but rounding was necessary");
        }
    }
    
    static void checkInRange(final boolean condition) {
        if (!condition) {
            throw new ArithmeticException("not in range");
        }
    }
    
    static void checkNoOverflow(final boolean condition) {
        if (!condition) {
            throw new ArithmeticException("overflow");
        }
    }
    
    private MathPreconditions() {
    }
}
