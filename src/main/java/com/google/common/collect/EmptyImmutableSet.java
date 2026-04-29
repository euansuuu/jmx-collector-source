// 
// Decompiled by Procyon v0.6.0
// 

package com.google.common.collect;

import java.util.Iterator;
import java.util.Set;
import javax.annotation.Nullable;
import java.util.Collection;
import com.google.common.annotations.GwtCompatible;

@GwtCompatible(serializable = true, emulated = true)
final class EmptyImmutableSet extends ImmutableSet<Object>
{
    static final EmptyImmutableSet INSTANCE;
    private static final Object[] EMPTY_ARRAY;
    private static final long serialVersionUID = 0L;
    
    private EmptyImmutableSet() {
    }
    
    public int size() {
        return 0;
    }
    
    @Override
    public boolean isEmpty() {
        return true;
    }
    
    @Override
    public boolean contains(final Object target) {
        return false;
    }
    
    @Override
    public UnmodifiableIterator<Object> iterator() {
        return Iterators.emptyIterator();
    }
    
    @Override
    boolean isPartialView() {
        return false;
    }
    
    @Override
    public Object[] toArray() {
        return EmptyImmutableSet.EMPTY_ARRAY;
    }
    
    @Override
    public <T> T[] toArray(final T[] a) {
        if (a.length > 0) {
            a[0] = null;
        }
        return a;
    }
    
    @Override
    public boolean containsAll(final Collection<?> targets) {
        return targets.isEmpty();
    }
    
    @Override
    public boolean equals(@Nullable final Object object) {
        if (object instanceof Set) {
            final Set<?> that = (Set<?>)object;
            return that.isEmpty();
        }
        return false;
    }
    
    @Override
    public final int hashCode() {
        return 0;
    }
    
    @Override
    boolean isHashCodeFast() {
        return true;
    }
    
    @Override
    public String toString() {
        return "[]";
    }
    
    Object readResolve() {
        return EmptyImmutableSet.INSTANCE;
    }
    
    static {
        INSTANCE = new EmptyImmutableSet();
        EMPTY_ARRAY = new Object[0];
    }
}
