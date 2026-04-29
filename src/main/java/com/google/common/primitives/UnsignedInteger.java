// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.primitives;

import javax.annotation.Nullable;
import com.google.common.annotations.GwtIncompatible;
import java.math.BigInteger;
import com.google.common.base.Preconditions;
import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.Beta;

@Beta
@GwtCompatible(emulated = true)
public final class UnsignedInteger extends Number implements Comparable<UnsignedInteger>
{
    public static final UnsignedInteger ZERO;
    public static final UnsignedInteger ONE;
    public static final UnsignedInteger MAX_VALUE;
    private final int value;
    
    private UnsignedInteger(final int value) {
        this.value = (value & -1);
    }
    
    public static UnsignedInteger asUnsigned(final int value) {
        return new UnsignedInteger(value);
    }
    
    public static UnsignedInteger valueOf(final long value) {
        Preconditions.checkArgument((value & 0xFFFFFFFFL) == value, "value (%s) is outside the range for an unsigned integer value", value);
        return asUnsigned((int)value);
    }
    
    public static UnsignedInteger valueOf(final BigInteger value) {
        Preconditions.checkNotNull(value);
        Preconditions.checkArgument(value.signum() >= 0 && value.bitLength() <= 32, "value (%s) is outside the range for an unsigned integer value", value);
        return asUnsigned(value.intValue());
    }
    
    public static UnsignedInteger valueOf(final String string) {
        return valueOf(string, 10);
    }
    
    public static UnsignedInteger valueOf(final String string, final int radix) {
        return asUnsigned(UnsignedInts.parseUnsignedInt(string, radix));
    }
    
    public UnsignedInteger add(final UnsignedInteger val) {
        Preconditions.checkNotNull(val);
        return asUnsigned(this.value + val.value);
    }
    
    public UnsignedInteger subtract(final UnsignedInteger val) {
        Preconditions.checkNotNull(val);
        return asUnsigned(this.value - val.value);
    }
    
    @GwtIncompatible("Does not truncate correctly")
    public UnsignedInteger multiply(final UnsignedInteger val) {
        Preconditions.checkNotNull(val);
        return asUnsigned(this.value * val.value);
    }
    
    public UnsignedInteger divide(final UnsignedInteger val) {
        Preconditions.checkNotNull(val);
        return asUnsigned(UnsignedInts.divide(this.value, val.value));
    }
    
    public UnsignedInteger remainder(final UnsignedInteger val) {
        Preconditions.checkNotNull(val);
        return asUnsigned(UnsignedInts.remainder(this.value, val.value));
    }
    
    @Override
    public int intValue() {
        return this.value;
    }
    
    @Override
    public long longValue() {
        return UnsignedInts.toLong(this.value);
    }
    
    @Override
    public float floatValue() {
        return (float)this.longValue();
    }
    
    @Override
    public double doubleValue() {
        return (double)this.longValue();
    }
    
    public BigInteger bigIntegerValue() {
        return BigInteger.valueOf(this.longValue());
    }
    
    public int compareTo(final UnsignedInteger other) {
        Preconditions.checkNotNull(other);
        return UnsignedInts.compare(this.value, other.value);
    }
    
    @Override
    public int hashCode() {
        return this.value;
    }
    
    @Override
    public boolean equals(@Nullable final Object obj) {
        if (obj instanceof UnsignedInteger) {
            final UnsignedInteger other = (UnsignedInteger)obj;
            return this.value == other.value;
        }
        return false;
    }
    
    @Override
    public String toString() {
        return this.toString(10);
    }
    
    public String toString(final int radix) {
        return UnsignedInts.toString(this.value, radix);
    }
    
    static {
        ZERO = asUnsigned(0);
        ONE = asUnsigned(1);
        MAX_VALUE = asUnsigned(-1);
    }
}
