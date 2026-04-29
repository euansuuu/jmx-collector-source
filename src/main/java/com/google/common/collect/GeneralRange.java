// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import com.google.common.base.Objects;
import com.google.common.base.Preconditions;
import javax.annotation.Nullable;
import java.util.Comparator;
import com.google.common.annotations.GwtCompatible;
import java.io.Serializable;

@GwtCompatible(serializable = true)
final class GeneralRange<T> implements Serializable
{
    private final Comparator<? super T> comparator;
    private final boolean hasLowerBound;
    @Nullable
    private final T lowerEndpoint;
    private final BoundType lowerBoundType;
    private final boolean hasUpperBound;
    @Nullable
    private final T upperEndpoint;
    private final BoundType upperBoundType;
    private transient GeneralRange<T> reverse;
    
    static <T extends Comparable> GeneralRange<T> from(final Range<T> range) {
        final T lowerEndpoint = (T)(range.hasLowerBound() ? range.lowerEndpoint() : null);
        final BoundType lowerBoundType = range.hasLowerBound() ? range.lowerBoundType() : BoundType.OPEN;
        final T upperEndpoint = (T)(range.hasUpperBound() ? range.upperEndpoint() : null);
        final BoundType upperBoundType = range.hasUpperBound() ? range.upperBoundType() : BoundType.OPEN;
        return new GeneralRange<T>(Ordering.natural(), range.hasLowerBound(), lowerEndpoint, lowerBoundType, range.hasUpperBound(), upperEndpoint, upperBoundType);
    }
    
    static <T> GeneralRange<T> all(final Comparator<? super T> comparator) {
        return new GeneralRange<T>(comparator, false, null, BoundType.OPEN, false, null, BoundType.OPEN);
    }
    
    static <T> GeneralRange<T> downTo(final Comparator<? super T> comparator, @Nullable final T endpoint, final BoundType boundType) {
        return new GeneralRange<T>(comparator, true, endpoint, boundType, false, null, BoundType.OPEN);
    }
    
    static <T> GeneralRange<T> upTo(final Comparator<? super T> comparator, @Nullable final T endpoint, final BoundType boundType) {
        return new GeneralRange<T>(comparator, false, null, BoundType.OPEN, true, endpoint, boundType);
    }
    
    static <T> GeneralRange<T> range(final Comparator<? super T> comparator, @Nullable final T lower, final BoundType lowerType, @Nullable final T upper, final BoundType upperType) {
        return new GeneralRange<T>(comparator, true, lower, lowerType, true, upper, upperType);
    }
    
    private GeneralRange(final Comparator<? super T> comparator, final boolean hasLowerBound, @Nullable final T lowerEndpoint, final BoundType lowerBoundType, final boolean hasUpperBound, @Nullable final T upperEndpoint, final BoundType upperBoundType) {
        this.comparator = Preconditions.checkNotNull(comparator);
        this.hasLowerBound = hasLowerBound;
        this.hasUpperBound = hasUpperBound;
        this.lowerEndpoint = lowerEndpoint;
        this.lowerBoundType = Preconditions.checkNotNull(lowerBoundType);
        this.upperEndpoint = upperEndpoint;
        this.upperBoundType = Preconditions.checkNotNull(upperBoundType);
        if (hasLowerBound) {
            comparator.compare((Object)lowerEndpoint, (Object)lowerEndpoint);
        }
        if (hasUpperBound) {
            comparator.compare((Object)upperEndpoint, (Object)upperEndpoint);
        }
        if (hasLowerBound && hasUpperBound) {
            final int cmp = comparator.compare((Object)lowerEndpoint, (Object)upperEndpoint);
            Preconditions.checkArgument(cmp <= 0, "lowerEndpoint (%s) > upperEndpoint (%s)", lowerEndpoint, upperEndpoint);
            if (cmp == 0) {
                Preconditions.checkArgument(lowerBoundType != BoundType.OPEN | upperBoundType != BoundType.OPEN);
            }
        }
    }
    
    Comparator<? super T> comparator() {
        return this.comparator;
    }
    
    boolean hasLowerBound() {
        return this.hasLowerBound;
    }
    
    boolean hasUpperBound() {
        return this.hasUpperBound;
    }
    
    boolean isEmpty() {
        return (this.hasUpperBound() && this.tooLow(this.upperEndpoint)) || (this.hasLowerBound() && this.tooHigh(this.lowerEndpoint));
    }
    
    boolean tooLow(@Nullable final T t) {
        if (!this.hasLowerBound()) {
            return false;
        }
        final T lbound = this.lowerEndpoint;
        final int cmp = this.comparator.compare((Object)t, (Object)lbound);
        return cmp < 0 | (cmp == 0 & this.lowerBoundType == BoundType.OPEN);
    }
    
    boolean tooHigh(@Nullable final T t) {
        if (!this.hasUpperBound()) {
            return false;
        }
        final T ubound = this.upperEndpoint;
        final int cmp = this.comparator.compare((Object)t, (Object)ubound);
        return cmp > 0 | (cmp == 0 & this.upperBoundType == BoundType.OPEN);
    }
    
    boolean contains(@Nullable final T t) {
        return !this.tooLow(t) && !this.tooHigh(t);
    }
    
    GeneralRange<T> intersect(final GeneralRange<T> other) {
        Preconditions.checkNotNull(other);
        Preconditions.checkArgument(this.comparator.equals(other.comparator));
        boolean hasLowBound = this.hasLowerBound;
        T lowEnd = this.lowerEndpoint;
        BoundType lowType = this.lowerBoundType;
        if (!this.hasLowerBound()) {
            hasLowBound = other.hasLowerBound;
            lowEnd = other.lowerEndpoint;
            lowType = other.lowerBoundType;
        }
        else if (other.hasLowerBound()) {
            final int cmp = this.comparator.compare((Object)this.lowerEndpoint, (Object)other.lowerEndpoint);
            if (cmp < 0 || (cmp == 0 && other.lowerBoundType == BoundType.OPEN)) {
                lowEnd = other.lowerEndpoint;
                lowType = other.lowerBoundType;
            }
        }
        boolean hasUpBound = this.hasUpperBound;
        T upEnd = this.upperEndpoint;
        BoundType upType = this.upperBoundType;
        if (!this.hasUpperBound()) {
            hasUpBound = other.hasUpperBound;
            upEnd = other.upperEndpoint;
            upType = other.upperBoundType;
        }
        else if (other.hasUpperBound()) {
            final int cmp2 = this.comparator.compare((Object)this.upperEndpoint, (Object)other.upperEndpoint);
            if (cmp2 > 0 || (cmp2 == 0 && other.upperBoundType == BoundType.OPEN)) {
                upEnd = other.upperEndpoint;
                upType = other.upperBoundType;
            }
        }
        if (hasLowBound && hasUpBound) {
            final int cmp2 = this.comparator.compare((Object)lowEnd, (Object)upEnd);
            if (cmp2 > 0 || (cmp2 == 0 && lowType == BoundType.OPEN && upType == BoundType.OPEN)) {
                lowEnd = upEnd;
                lowType = BoundType.OPEN;
                upType = BoundType.CLOSED;
            }
        }
        return new GeneralRange<T>(this.comparator, hasLowBound, lowEnd, lowType, hasUpBound, upEnd, upType);
    }
    
    @Override
    public boolean equals(@Nullable final Object obj) {
        if (obj instanceof GeneralRange) {
            final GeneralRange<?> r = (GeneralRange<?>)obj;
            return this.comparator.equals(r.comparator) && this.hasLowerBound == r.hasLowerBound && this.hasUpperBound == r.hasUpperBound && this.lowerBoundType.equals(r.lowerBoundType) && this.upperBoundType.equals(r.upperBoundType) && Objects.equal(this.lowerEndpoint, r.lowerEndpoint) && Objects.equal(this.upperEndpoint, r.upperEndpoint);
        }
        return false;
    }
    
    @Override
    public int hashCode() {
        return Objects.hashCode(this.comparator, this.lowerEndpoint, this.lowerBoundType, this.upperEndpoint, this.upperBoundType);
    }
    
    public GeneralRange<T> reverse() {
        GeneralRange<T> result = this.reverse;
        if (result == null) {
            result = new GeneralRange<T>(Ordering.from(this.comparator).reverse(), this.hasUpperBound, this.upperEndpoint, this.upperBoundType, this.hasLowerBound, this.lowerEndpoint, this.lowerBoundType);
            result.reverse = this;
            return this.reverse = result;
        }
        return result;
    }
    
    @Override
    public String toString() {
        final StringBuilder builder = new StringBuilder();
        builder.append(this.comparator).append(":");
        switch (this.lowerBoundType) {
            case CLOSED: {
                builder.append('[');
                break;
            }
            case OPEN: {
                builder.append('(');
                break;
            }
        }
        if (this.hasLowerBound()) {
            builder.append(this.lowerEndpoint);
        }
        else {
            builder.append("-\u221e");
        }
        builder.append(',');
        if (this.hasUpperBound()) {
            builder.append(this.upperEndpoint);
        }
        else {
            builder.append("\u221e");
        }
        switch (this.upperBoundType) {
            case CLOSED: {
                builder.append(']');
                break;
            }
            case OPEN: {
                builder.append(')');
                break;
            }
        }
        return builder.toString();
    }
}
